package com.snakeandtrap.network;

import com.snakeandtrap.util.GameLogger;
import com.snakeandtrap.util.NetworkConfig;

import java.io.*;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.UUID;

/**
 * Per-client TCP socket session running inside GameServer's ExecutorService thread pool.
 * Synchronizes outgoing writes to prevent packet interleaving/corruption.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final GameServer server;
    private volatile String playerId;
    private volatile String playerName = "Player";
    private volatile boolean active = true;
    private volatile long lastActivityMillis;

    private DataInputStream input;
    private DataOutputStream output;
    private final Object sendLock = new Object();

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
        this.playerId = "P-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.lastActivityMillis = System.currentTimeMillis();
    }

    @Override
    public void run() {
        try {
            socket.setSoTimeout(NetworkConfig.SOCKET_READ_TIMEOUT_MS);
            socket.setTcpNoDelay(true);
            input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

            GameLogger.info("SERVER", "Client connected from " + socket.getRemoteSocketAddress() + " assigned id=" + playerId);

            while (active && !socket.isClosed()) {
                try {
                    NetworkMessage msg = NetworkMessage.readFrame(input);
                    if (msg == null) {
                        break; // clean EOF
                    }
                    lastActivityMillis = System.currentTimeMillis();
                    server.handleMessage(this, msg);
                } catch (SocketTimeoutException timeout) {
                    if (System.currentTimeMillis() - lastActivityMillis > NetworkConfig.CLIENT_TIMEOUT_MS) {
                        GameLogger.warn("SERVER", "Client timed out: " + playerId);
                        break;
                    }
                }
            }
        } catch (IOException e) {
            if (active) {
                GameLogger.warn("SERVER", "Connection closed for " + playerId + ": " + e.getMessage());
            }
        } finally {
            close();
            server.onClientDisconnected(this);
        }
    }

    /**
     * Thread-safe synchronized send to guarantee atomic frame writes.
     */
    public boolean send(NetworkMessage message) {
        if (!active || output == null || socket.isClosed()) return false;
        synchronized (sendLock) {
            try {
                message.writeFrame(output);
                return true;
            } catch (IOException e) {
                GameLogger.warn("SERVER", "Failed to send to " + playerId + ": " + e.getMessage());
                close();
                return false;
            }
        }
    }

    public void close() {
        active = false;
        try {
            if (!socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public boolean isActive() { return active && !socket.isClosed(); }
    public long getLastActivityMillis() { return lastActivityMillis; }
}
