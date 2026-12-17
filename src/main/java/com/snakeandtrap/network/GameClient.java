package com.snakeandtrap.network;

import com.snakeandtrap.util.GameLogger;
import com.snakeandtrap.util.NetworkConfig;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * TCP Multiplayer GameClient with automatic Heartbeat (PING/PONG),
 * thread-safe sending, disconnect notification, and reconnect support.
 */
public class GameClient {

    private final String host;
    private final int port;
    private Socket socket;
    private DataInputStream input;
    private DataOutputStream output;
    private final Object sendLock = new Object();

    private Thread readerThread;
    private ScheduledExecutorService heartbeatExecutor;
    private volatile boolean connected = false;
    private volatile String playerId;
    private volatile String playerName;

    private final List<Consumer<NetworkMessage>> messageListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> disconnectListeners = new CopyOnWriteArrayList<>();

    public GameClient(String host, int port) {
        this.host = (host == null || host.isBlank()) ? NetworkConfig.DEFAULT_HOST : host.trim();
        this.port = port;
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

    public synchronized void connect(String playerName) throws IOException {
        if (connected) return;
        this.playerName = playerName;

        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), NetworkConfig.CONNECT_TIMEOUT_MS);
        socket.setTcpNoDelay(true);

        input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        connected = true;

        readerThread = new Thread(this::readLoop, "GameClient-Reader-" + host + ":" + port);
        readerThread.setDaemon(true);
        readerThread.start();

        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "GameClient-Heartbeat");
            t.setDaemon(true);
            return t;
        });
        heartbeatExecutor.scheduleAtFixedRate(this::sendPing,
                NetworkConfig.HEARTBEAT_INTERVAL_MS,
                NetworkConfig.HEARTBEAT_INTERVAL_MS,
                TimeUnit.MILLISECONDS);

        NetworkMessage hello = NetworkMessage.of(NetworkMessage.Type.CONNECT);
        hello.setPlayerName(playerName);
        send(hello);
        GameLogger.info("CLIENT", "Connected to server " + host + ":" + port);
    }

    private void readLoop() {
        String closeReason = "Disconnected from server.";
        try {
            while (connected && !socket.isClosed()) {
                NetworkMessage msg = NetworkMessage.readFrame(input);
                if (msg == null) {
                    closeReason = "Server closed connection.";
                    break;
                }
                if (msg.getType() == NetworkMessage.Type.CONNECTED) {
                    this.playerId = msg.getSenderId();
                    if (msg.getPlayerName() != null) {
                        this.playerName = msg.getPlayerName();
                    }
                }
                if (msg.getType() == NetworkMessage.Type.PONG) {
                    continue;
                }
                for (Consumer<NetworkMessage> listener : messageListeners) {
                    try {
                        listener.accept(msg);
                    } catch (Exception e) {
                        GameLogger.error("CLIENT", "Listener error: " + e.getMessage(), e);
                    }
                }
            }
        } catch (IOException e) {
            if (connected) {
                closeReason = "Lost connection: " + e.getMessage();
            }
        } finally {
            boolean wasConnected = connected;
            disconnectInternal();
            if (wasConnected) {
                for (Consumer<String> dl : disconnectListeners) {
                    dl.accept(closeReason);
                }
            }
        }
    }

    private void sendPing() {
        if (connected) {
            send(NetworkMessage.of(NetworkMessage.Type.PING));
        }
    }

    public boolean send(NetworkMessage message) {
        if (!connected || output == null || socket == null || socket.isClosed()) {
            return false;
        }
        synchronized (sendLock) {
            try {
                if (playerId != null && message.getSenderId() == null) {
                    message.setSenderId(playerId);
                }
                message.writeFrame(output);
                return true;
            } catch (IOException e) {
                GameLogger.warn("CLIENT", "Send failed: " + e.getMessage());
                disconnect();
                return false;
            }
        }
    }

    public synchronized void disconnect() {
        disconnectInternal();
    }

    private void disconnectInternal() {
        connected = false;
        if (heartbeatExecutor != null) {
            heartbeatExecutor.shutdownNow();
            heartbeatExecutor = null;
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
    }

    public boolean isConnected() { return connected; }
    public String getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public String getHost() { return host; }
    public int getPort() { return port; }
}
