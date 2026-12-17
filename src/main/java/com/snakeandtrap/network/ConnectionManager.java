package com.snakeandtrap.network;

import com.snakeandtrap.model.GameState;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.util.GameLogger;
import com.snakeandtrap.util.NetworkConfig;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Central client-side facade managing the active TCP GameClient, optional embedded host GameServer,
 * cached Room/GameState snapshots, reconnect credentials, and UI event listeners.
 */
public class ConnectionManager {

    private static final ConnectionManager INSTANCE = new ConnectionManager();

    private GameServer embeddedServer;
    private GameClient client;

    private volatile String lastHost = NetworkConfig.DEFAULT_HOST;
    private volatile int lastPort = NetworkConfig.DEFAULT_PORT;
    private volatile String playerId;
    private volatile String playerName = "Adventurer";
    private volatile Room currentRoom;
    private volatile GameState currentGameState;

    private final List<Consumer<NetworkMessage>> messageListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> disconnectListeners = new CopyOnWriteArrayList<>();

    private ConnectionManager() {}

    public static ConnectionManager getInstance() {
        return INSTANCE;
    }

    /**
     * Starts an embedded TCP GameServer on this machine (for Host / Quick Play)
     * and connects the local GameClient to it over real TCP.
     */
    public synchronized void hostAndConnect(int port, String playerName) throws IOException {
        shutdownAll();
        embeddedServer = new GameServer(port);
        embeddedServer.start();
        connectToServer("127.0.0.1", embeddedServer.getBoundPort(), playerName);
    }

    /**
     * Connects to a remote or local GameServer via TCP.
     */
    public synchronized void connectToServer(String host, int port, String playerName) throws IOException {
        disconnectClientOnly();
        this.lastHost = host;
        this.lastPort = port;
        this.playerName = playerName;

        client = new GameClient(host, port);
        client.addMessageListener(this::onMessageReceived);
        client.addDisconnectListener(this::onDisconnected);
        client.connect(playerName);
    }

    /**
     * Attempts to reconnect to the last known server and rejoin the active match slot.
     */
    public synchronized void attemptReconnect() throws IOException {
        if (currentRoom == null || playerId == null) {
            throw new IOException("No previous session available to reconnect.");
        }
        String savedRoomId = currentRoom.getRoomId();
        String savedPlayerId = this.playerId;
        String savedName = this.playerName;

        disconnectClientOnly();
        client = new GameClient(lastHost, lastPort);
        client.addMessageListener(this::onMessageReceived);
        client.addDisconnectListener(this::onDisconnected);
        client.connect(savedName);

        NetworkMessage reconnectMsg = NetworkMessage.of(NetworkMessage.Type.RECONNECT);
        reconnectMsg.setRoomId(savedRoomId);
        reconnectMsg.setSenderId(savedPlayerId);
        reconnectMsg.setPlayerName(savedName);
        client.send(reconnectMsg);
    }

    private void onMessageReceived(NetworkMessage msg) {
        if (msg.getType() == NetworkMessage.Type.CONNECTED) {
            this.playerId = msg.getSenderId();
        } else if (msg.getType() == NetworkMessage.Type.ROOM_UPDATE && msg.getRoom() != null) {
            this.currentRoom = msg.getRoom();
            if (!this.currentRoom.isInGame()) {
                this.currentGameState = null;
            }
        } else if (msg.getType() == NetworkMessage.Type.GAME_STATE && msg.getGameState() != null) {
            this.currentGameState = msg.getGameState();
        }

        for (Consumer<NetworkMessage> listener : messageListeners) {
            listener.accept(msg);
        }
    }

    private void onDisconnected(String reason) {
        GameLogger.warn("CONN", "Client disconnected: " + reason);
        for (Consumer<String> listener : disconnectListeners) {
            listener.accept(reason);
        }
    }

    // Convenience Command Senders
    public void createRoom(String roomName, int maxPlayers, boolean isPublic) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.CREATE_ROOM);
        msg.setPlayerName(playerName);
        msg.setRoomName(roomName);
        msg.setMaxPlayers(maxPlayers);
        msg.setPublicRoom(isPublic);
        send(msg);
    }

    public void joinRoom(String roomId) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.JOIN_ROOM);
        msg.setPlayerName(playerName);
        msg.setRoomId(roomId);
        send(msg);
    }

    public void requestPublicRooms() {
        send(NetworkMessage.of(NetworkMessage.Type.LIST_ROOMS));
    }

    public void leaveRoom() {
        send(NetworkMessage.of(NetworkMessage.Type.LEAVE_ROOM));
        this.currentRoom = null;
        this.currentGameState = null;
    }

    public void setReady(boolean ready) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.SET_READY);
        msg.setReady(ready);
        send(msg);
    }

    public void selectColor(String color) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.SELECT_COLOR);
        msg.setColor(color);
        send(msg);
    }

    public void addBot() {
        send(NetworkMessage.of(NetworkMessage.Type.ADD_BOT));
    }

    public void removeBot() {
        send(NetworkMessage.of(NetworkMessage.Type.REMOVE_BOT));
    }

    public void startGame() {
        send(NetworkMessage.of(NetworkMessage.Type.START_GAME));
    }

    public void returnToLobby() {
        send(NetworkMessage.of(NetworkMessage.Type.RETURN_TO_LOBBY));
    }

    public void playAgain() {
        send(NetworkMessage.of(NetworkMessage.Type.PLAY_AGAIN));
    }

    public void submitCardSelection(List<Integer> cardIds) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.SUBMIT_CARDS);
        msg.setCardIds(cardIds);
        send(msg);
    }

    public void rollDice() {
        send(NetworkMessage.of(NetworkMessage.Type.ROLL_DICE));
    }

    public void endTurn() {
        send(NetworkMessage.of(NetworkMessage.Type.END_TURN));
    }

    public void playCard(int cardId, Integer targetTile, String targetPlayerId) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.PLAY_CARD);
        msg.setCardId(cardId);
        msg.setTargetTile(targetTile);
        msg.setTargetPlayerId(targetPlayerId);
        send(msg);
    }

    public void buyCard(int cardId) {
        NetworkMessage msg = NetworkMessage.of(NetworkMessage.Type.BUY_CARD);
        msg.setCardId(cardId);
        send(msg);
    }

    public boolean send(NetworkMessage msg) {
        return client != null && client.send(msg);
    }

    public void addMessageListener(Consumer<NetworkMessage> listener) {
        messageListeners.add(listener);
    }

    public void removeMessageListener(Consumer<NetworkMessage> listener) {
        messageListeners.remove(listener);
    }

    public void addDisconnectListener(Consumer<String> listener) {
        disconnectListeners.add(listener);
    }

    public void removeDisconnectListener(Consumer<String> listener) {
        disconnectListeners.remove(listener);
    }

    public synchronized void disconnectClientOnly() {
        if (client != null) {
            client.disconnect();
            client = null;
        }
    }

    public synchronized void shutdownAll() {
        disconnectClientOnly();
        if (embeddedServer != null) {
            embeddedServer.stop();
            embeddedServer = null;
        }
        currentRoom = null;
        currentGameState = null;
        playerId = null;
    }

    public boolean isConnected() { return client != null && client.isConnected(); }
    public boolean isHostingEmbeddedServer() { return embeddedServer != null && embeddedServer.isRunning(); }
    public int getHostedPort() { return embeddedServer != null ? embeddedServer.getBoundPort() : lastPort; }
    public String getPlayerId() { return playerId != null ? playerId : (client != null ? client.getPlayerId() : null); }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public Room getCurrentRoom() { return currentRoom; }
    public GameState getCurrentGameState() { return currentGameState; }
    public String getLastHost() { return lastHost; }
    public int getLastPort() { return lastPort; }
}
