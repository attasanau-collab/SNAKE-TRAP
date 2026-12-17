package com.snakeandtrap.network;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.util.NetworkConfig;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Strongly-typed, length-prefixed JSON network protocol message.
 * Prevents arbitrary ObjectInputStream deserialization and enforces strict payload byte caps (Part 20).
 */
public class NetworkMessage {

    private static final Gson GSON = new GsonBuilder().create();

    public enum Type {
        // Session & Health
        CONNECT,
        CONNECTED,
        RECONNECT,
        PING,
        PONG,
        ERROR,
        INFO,

        // Room & Lobby
        CREATE_ROOM,
        JOIN_ROOM,
        LEAVE_ROOM,
        LIST_ROOMS,
        ROOM_LIST,
        ROOM_UPDATE,
        SET_READY,
        SELECT_COLOR,
        ADD_BOT,
        REMOVE_BOT,
        START_GAME,
        RETURN_TO_LOBBY,
        PLAY_AGAIN,

        // Gameplay (Authoritative Server -> Client)
        SUBMIT_CARDS,
        ROLL_DICE,
        END_TURN,
        PLAY_CARD,
        BUY_CARD,
        GAME_STATE,
        PLAYER_DISCONNECTED,
        PLAYER_RECONNECTED
    }

    private Type type;
    private String senderId;
    private String playerName;
    private String roomId;
    private String roomName;
    private int maxPlayers;
    private boolean publicRoom;
    private String color;
    private boolean ready;
    private String message;

    // Gameplay Action Fields
    private List<Integer> cardIds;
    private int cardId;
    private Integer targetTile;
    private String targetPlayerId;

    // Authoritative Server Payloads
    private Room room;
    private List<Room> rooms;
    private GameState gameState;

    private long timestamp;

    public NetworkMessage() {
        this.timestamp = System.currentTimeMillis();
    }

    public NetworkMessage(Type type) {
        this.type = type;
        this.timestamp = System.currentTimeMillis();
    }

    public static NetworkMessage of(Type type) {
        return new NetworkMessage(type);
    }

    public static NetworkMessage error(String reason) {
        NetworkMessage msg = new NetworkMessage(Type.ERROR);
        msg.setMessage(reason);
        return msg;
    }

    public static NetworkMessage info(String text) {
        NetworkMessage msg = new NetworkMessage(Type.INFO);
        msg.setMessage(text);
        return msg;
    }

    /**
     * Writes a length-prefixed UTF-8 JSON frame to the stream.
     */
    public void writeFrame(DataOutputStream out) throws IOException {
        String json = GSON.toJson(this);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > NetworkConfig.MAX_MESSAGE_BYTES) {
            throw new IOException("Outgoing message exceeds max allowed size: " + bytes.length);
        }
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    /**
     * Reads and validates a length-prefixed UTF-8 JSON frame from the stream.
     * Enforces strict byte length limits before buffer allocation.
     */
    public static NetworkMessage readFrame(DataInputStream in) throws IOException {
        int length;
        try {
            length = in.readInt();
        } catch (EOFException e) {
            return null;
        }
        if (length <= 0 || length > NetworkConfig.MAX_MESSAGE_BYTES) {
            throw new IOException("Rejected invalid message frame length: " + length);
        }
        byte[] buffer = new byte[length];
        in.readFully(buffer);
        String json = new String(buffer, StandardCharsets.UTF_8);
        try {
            NetworkMessage msg = GSON.fromJson(json, NetworkMessage.class);
            if (msg == null || msg.getType() == null) {
                throw new IOException("Rejected malformed message with null type.");
            }
            return msg;
        } catch (JsonSyntaxException e) {
            throw new IOException("Rejected invalid JSON message syntax.", e);
        }
    }

    // Getters & Setters
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }
    public boolean isPublicRoom() { return publicRoom; }
    public void setPublicRoom(boolean publicRoom) { this.publicRoom = publicRoom; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public List<Integer> getCardIds() { return cardIds; }
    public void setCardIds(List<Integer> cardIds) { this.cardIds = cardIds; }
    public int getCardId() { return cardId; }
    public void setCardId(int cardId) { this.cardId = cardId; }
    public Integer getTargetTile() { return targetTile; }
    public void setTargetTile(Integer targetTile) { this.targetTile = targetTile; }
    public String getTargetPlayerId() { return targetPlayerId; }
    public void setTargetPlayerId(String targetPlayerId) { this.targetPlayerId = targetPlayerId; }
    public Room getRoom() { return room; }
    public void setRoom(Room room) { this.room = room; }
    public List<Room> getRooms() { return rooms; }
    public void setRooms(List<Room> rooms) { this.rooms = rooms; }
    public GameState getGameState() { return gameState; }
    public void setGameState(GameState gameState) { this.gameState = gameState; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
