package com.snakeandtrap.network;

import com.snakeandtrap.game.GameManager;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.room.RoomManager;
import com.snakeandtrap.room.RoomPlayer;
import com.snakeandtrap.util.GameLogger;
import com.snakeandtrap.util.NetworkConfig;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.*;

/**
 * Authoritative Multiplayer TCP GameServer for SNAKE & TRAP.
 * Controls all rooms, turn order, dice rolls, card effects, traps, shop purchases,
 * heartbeat timeout detection, reconnect handling, and per-client filtered state sync.
 */
public class GameServer {

    private final int port;
    private final RoomManager roomManager = new RoomManager();
    private final Map<String, ClientHandler> clientsById = new ConcurrentHashMap<>();

    private ServerSocket serverSocket;
    private ExecutorService clientPool;
    private ScheduledExecutorService scheduler;
    private Thread acceptThread;
    private volatile boolean running = false;

    public GameServer() {
        this(NetworkConfig.DEFAULT_PORT);
    }

    public GameServer(int port) {
        this.port = port;
    }

    public synchronized void start() throws IOException {
        if (running) return;
        serverSocket = new ServerSocket(port);
        running = true;
        clientPool = Executors.newFixedThreadPool(NetworkConfig.MAX_THREAD_POOL_SIZE);
        scheduler = Executors.newScheduledThreadPool(2);

        acceptThread = new Thread(this::acceptLoop, "GameServer-Accept-" + getBoundPort());
        acceptThread.setDaemon(true);
        acceptThread.start();

        // Periodic heartbeat timeout sweep & AI Bot turn execution
        scheduler.scheduleAtFixedRate(this::checkTimeouts, 5, 5, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::tickBotTurns, 1200, 1200, TimeUnit.MILLISECONDS);

        GameLogger.info("SERVER", "SNAKE & TRAP Server started on port " + getBoundPort()
                + " (LAN IP: " + NetworkConfig.getLocalLanAddress() + ")");
    }

    public int getBoundPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public boolean isRunning() {
        return running;
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, this);
                clientsById.put(handler.getPlayerId(), handler);
                clientPool.submit(handler);
            } catch (IOException e) {
                if (running) {
                    GameLogger.error("SERVER", "Accept error: " + e.getMessage());
                }
            }
        }
    }

    public synchronized void stop() {
        if (!running) return;
        running = false;
        GameLogger.info("SERVER", "Shutting down GameServer...");
        for (ClientHandler handler : clientsById.values()) {
            handler.close();
        }
        clientsById.clear();
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {}
        if (scheduler != null) scheduler.shutdownNow();
        if (clientPool != null) clientPool.shutdownNow();
    }

    /**
     * Authoritative server message router with strict input validation.
     */
    public void handleMessage(ClientHandler client, NetworkMessage msg) {
        if (msg == null || msg.getType() == null) {
            client.send(NetworkMessage.error("Malformed command."));
            return;
        }

        switch (msg.getType()) {
            case PING -> {
                NetworkMessage pong = NetworkMessage.of(NetworkMessage.Type.PONG);
                pong.setSenderId(client.getPlayerId());
                client.send(pong);
            }

            case CONNECT -> {
                String name = sanitizeName(msg.getPlayerName());
                client.setPlayerName(name);
                NetworkMessage ack = NetworkMessage.of(NetworkMessage.Type.CONNECTED);
                ack.setSenderId(client.getPlayerId());
                ack.setPlayerName(name);
                ack.setMessage("Connected to SNAKE & TRAP Server.");
                client.send(ack);
            }

            case RECONNECT -> handleReconnect(client, msg);

            case LIST_ROOMS -> {
                NetworkMessage list = NetworkMessage.of(NetworkMessage.Type.ROOM_LIST);
                list.setRooms(roomManager.getPublicRoomSnapshots());
                client.send(list);
            }

            case CREATE_ROOM -> {
                String name = sanitizeName(msg.getPlayerName() != null ? msg.getPlayerName() : client.getPlayerName());
                client.setPlayerName(name);
                Room room = roomManager.createRoom(
                        client.getPlayerId(),
                        name,
                        msg.getRoomName(),
                        msg.getMaxPlayers(),
                        msg.isPublicRoom()
                );
                broadcastRoomUpdate(room);
            }

            case JOIN_ROOM -> {
                String name = sanitizeName(msg.getPlayerName() != null ? msg.getPlayerName() : client.getPlayerName());
                client.setPlayerName(name);
                String err = roomManager.joinRoom(msg.getRoomId(), client.getPlayerId(), name);
                if (err != null) {
                    client.send(NetworkMessage.error(err));
                } else {
                    Room room = roomManager.getRoom(msg.getRoomId());
                    if (room != null) {
                        broadcastRoomUpdate(room);
                        if (room.isInGame()) {
                            broadcastGameState(room);
                        }
                    }
                }
            }

            case LEAVE_ROOM -> {
                Room room = roomManager.leaveRoom(client.getPlayerId());
                if (room != null) {
                    broadcastRoomUpdate(room);
                    if (room.isInGame()) {
                        broadcastGameState(room);
                    }
                }
                client.send(NetworkMessage.info("Left room."));
            }

            case SET_READY -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.setReady(client.getPlayerId(), msg.isReady());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastRoomUpdate(room);
            }

            case SELECT_COLOR -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.selectColor(client.getPlayerId(), msg.getColor());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastRoomUpdate(room);
            }

            case ADD_BOT -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.addBot(client.getPlayerId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastRoomUpdate(room);
            }

            case REMOVE_BOT -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.removeBot(client.getPlayerId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastRoomUpdate(room);
            }

            case START_GAME -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.startGame(client.getPlayerId());
                if (err != null) {
                    client.send(NetworkMessage.error(err));
                } else {
                    broadcastRoomUpdate(room);
                    broadcastGameState(room);
                }
            }

            case RETURN_TO_LOBBY -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.returnToLobby(client.getPlayerId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastRoomUpdate(room);
            }

            case PLAY_AGAIN -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null) {
                    client.send(NetworkMessage.error("You are not in a room."));
                    return;
                }
                String err = room.playAgain(client.getPlayerId());
                if (err != null) {
                    client.send(NetworkMessage.error(err));
                } else {
                    broadcastRoomUpdate(room);
                    broadcastGameState(room);
                }
            }

            case SUBMIT_CARDS -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null || room.getGameManager() == null) {
                    client.send(NetworkMessage.error("No active match found."));
                    return;
                }
                String err = room.getGameManager().submitCardSelection(client.getPlayerId(), msg.getCardIds());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastGameState(room);
            }

            case ROLL_DICE -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null || room.getGameManager() == null) {
                    client.send(NetworkMessage.error("No active match found."));
                    return;
                }
                String err = room.getGameManager().rollDice(client.getPlayerId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastGameState(room);
            }

            case END_TURN -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null || room.getGameManager() == null) {
                    client.send(NetworkMessage.error("No active match found."));
                    return;
                }
                String err = room.getGameManager().endTurn(client.getPlayerId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastGameState(room);
            }

            case PLAY_CARD -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null || room.getGameManager() == null) {
                    client.send(NetworkMessage.error("No active match found."));
                    return;
                }
                String err = room.getGameManager().playCard(
                        client.getPlayerId(), msg.getCardId(), msg.getTargetTile(), msg.getTargetPlayerId()
                );
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastGameState(room);
            }

            case BUY_CARD -> {
                Room room = roomManager.getRoomForPlayer(client.getPlayerId());
                if (room == null || room.getGameManager() == null) {
                    client.send(NetworkMessage.error("No active match found."));
                    return;
                }
                String err = room.getGameManager().buyCard(client.getPlayerId(), msg.getCardId());
                if (err != null) client.send(NetworkMessage.error(err));
                else broadcastGameState(room);
            }

            default -> client.send(NetworkMessage.error("Unsupported command type: " + msg.getType()));
        }
    }

    private void handleReconnect(ClientHandler client, NetworkMessage msg) {
        String targetRoomId = msg.getRoomId();
        String desiredPlayerId = msg.getSenderId();
        String name = sanitizeName(msg.getPlayerName());

        Room room = roomManager.getRoom(targetRoomId);
        if (room == null) {
            client.send(NetworkMessage.error("Cannot reconnect: room " + targetRoomId + " no longer exists."));
            return;
        }
        RoomPlayer rp = room.getPlayer(desiredPlayerId);
        if (rp == null) {
            rp = room.findDisconnectedPlayerByName(name);
        }
        if (rp == null || rp.isConnected()) {
            client.send(NetworkMessage.error("No disconnected slot found to reconnect in room " + targetRoomId + "."));
            return;
        }

        // Rebind client handler to the original playerId
        String tempId = client.getPlayerId();
        clientsById.remove(tempId);
        client.setPlayerId(rp.getPlayerId());
        client.setPlayerName(rp.getName());
        clientsById.put(rp.getPlayerId(), client);

        rp.setConnected(true);
        roomManager.remapPlayerId(tempId, rp.getPlayerId(), room.getRoomId());
        if (room.getGameManager() != null) {
            room.getGameManager().markPlayerReconnected(rp.getPlayerId());
        }

        NetworkMessage ack = NetworkMessage.of(NetworkMessage.Type.CONNECTED);
        ack.setSenderId(rp.getPlayerId());
        ack.setPlayerName(rp.getName());
        ack.setRoomId(room.getRoomId());
        ack.setMessage("Reconnected to room " + room.getRoomId() + "!");
        client.send(ack);

        broadcastRoomUpdate(room);
        if (room.isInGame()) {
            broadcastGameState(room);
        }
    }

    public void onClientDisconnected(ClientHandler client) {
        clientsById.remove(client.getPlayerId(), client);
        Room affected = roomManager.leaveRoom(client.getPlayerId());
        if (affected != null) {
            NetworkMessage notice = NetworkMessage.of(NetworkMessage.Type.PLAYER_DISCONNECTED);
            notice.setSenderId(client.getPlayerId());
            notice.setPlayerName(client.getPlayerName());
            notice.setMessage(client.getPlayerName() + " disconnected.");
            broadcastToRoom(affected, notice);
            broadcastRoomUpdate(affected);
            if (affected.isInGame()) {
                broadcastGameState(affected);
            }
        }
    }

    private void checkTimeouts() {
        long now = System.currentTimeMillis();
        for (ClientHandler client : clientsById.values()) {
            if (now - client.getLastActivityMillis() > NetworkConfig.CLIENT_TIMEOUT_MS) {
                GameLogger.warn("SERVER", "Disconnecting timed-out client " + client.getPlayerId());
                client.close();
            }
        }
    }

    private void tickBotTurns() {
        for (Room room : roomManager.getAllRooms()) {
            if (room.isInGame() && room.getGameManager() != null) {
                GameManager gm = room.getGameManager();
                if (gm.getPhase() == GameState.Phase.PLAYING && gm.executeBotStepIfNeeded()) {
                    broadcastGameState(room);
                }
            }
        }
    }

    private void broadcastRoomUpdate(Room room) {
        Room snapshot = room.snapshot();
        NetworkMessage update = NetworkMessage.of(NetworkMessage.Type.ROOM_UPDATE);
        update.setRoomId(snapshot.getRoomId());
        update.setRoom(snapshot);
        broadcastToRoom(room, update);
    }

    private void broadcastGameState(Room room) {
        if (room == null || room.getGameManager() == null) return;
        for (RoomPlayer rp : room.snapshot().getPlayers()) {
            if (rp.isBot() || !rp.isConnected()) continue;
            ClientHandler handler = clientsById.get(rp.getPlayerId());
            if (handler != null && handler.isActive()) {
                GameState recipientState = room.buildGameStateFor(rp.getPlayerId());
                NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.GAME_STATE);
                msg.setRoomId(room.getRoomId());
                msg.setGameState(recipientState);
                handler.send(msg);
            }
        }
    }

    private void broadcastToRoom(Room room, NetworkMessage msg) {
        for (RoomPlayer rp : room.snapshot().getPlayers()) {
            if (rp.isBot()) continue;
            ClientHandler handler = clientsById.get(rp.getPlayerId());
            if (handler != null && handler.isActive()) {
                handler.send(msg);
            }
        }
    }

    private String sanitizeName(String raw) {
        if (raw == null || raw.isBlank()) return "Adventurer";
        String trimmed = raw.trim().replaceAll("[\\r\\n\\t]", "");
        return trimmed.length() > 18 ? trimmed.substring(0, 18) : trimmed;
    }

    public RoomManager getRoomManager() {
        return roomManager;
    }
}
