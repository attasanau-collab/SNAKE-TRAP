package com.snakeandtrap.room;

import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameLogger;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Thread-safe manager for all active multiplayer Rooms on the GameServer.
 */
public class RoomManager {

    private static final String ROOM_ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final Map<String, Room> roomsById = new ConcurrentHashMap<>();
    private final Map<String, String> playerToRoomId = new ConcurrentHashMap<>();

    public synchronized Room createRoom(String hostPlayerId, String hostName, String roomName, int maxPlayers, boolean publicRoom) {
        leaveRoom(hostPlayerId);

        String roomId = generateUniqueRoomId();
        Room room = new Room(roomId, roomName, maxPlayers, publicRoom, hostPlayerId);
        String err = room.addPlayer(hostPlayerId, hostName, true, false);
        if (err != null) {
            throw new IllegalStateException(err);
        }
        roomsById.put(roomId, room);
        playerToRoomId.put(hostPlayerId, roomId);
        GameLogger.info("ROOM", "Created room " + roomId + " ('" + room.getRoomName() + "', max=" + room.getMaxPlayers() + ", public=" + publicRoom + ") by " + hostName);
        return room;
    }

    public synchronized String joinRoom(String roomId, String playerId, String playerName) {
        if (roomId == null || roomId.isBlank()) {
            return "Room ID cannot be empty.";
        }
        String normalizedId = roomId.trim().toUpperCase();
        Room room = roomsById.get(normalizedId);
        if (room == null) {
            return "Room '" + normalizedId + "' was not found.";
        }

        // Check reconnect case for disconnected player in an active game
        if (room.isInGame()) {
            RoomPlayer disconnected = room.getPlayer(playerId);
            if (disconnected == null) {
                disconnected = room.findDisconnectedPlayerByName(playerName);
            }
            if (disconnected != null && !disconnected.isConnected()) {
                disconnected.setConnected(true);
                playerToRoomId.put(disconnected.getPlayerId(), normalizedId);
                if (room.getGameManager() != null) {
                    room.getGameManager().markPlayerReconnected(disconnected.getPlayerId());
                }
                return null;
            }
            return "Match already in progress in room '" + normalizedId + "'.";
        }

        leaveRoom(playerId);
        String err = room.addPlayer(playerId, playerName, false, false);
        if (err != null) {
            return err;
        }
        playerToRoomId.put(playerId, normalizedId);
        GameLogger.info("ROOM", playerName + " joined room " + normalizedId);
        return null;
    }

    public synchronized Room leaveRoom(String playerId) {
        if (playerId == null) return null;
        String roomId = playerToRoomId.remove(playerId);
        if (roomId == null) return null;

        Room room = roomsById.get(roomId);
        if (room == null) return null;

        if (room.isInGame()) {
            RoomPlayer rp = room.getPlayer(playerId);
            if (rp != null) rp.setConnected(false);
            if (room.getGameManager() != null) {
                room.getGameManager().markPlayerDisconnected(playerId);
            }
            if (!room.hasHumanPlayers()) {
                roomsById.remove(roomId);
                GameLogger.info("ROOM", "Closed abandoned in-game room " + roomId);
                return null;
            }
        } else {
            room.removePlayer(playerId);
            if (room.isEmptyOfHumans()) {
                roomsById.remove(roomId);
                GameLogger.info("ROOM", "Closed empty lobby room " + roomId);
                return null;
            }
        }
        return room;
    }

    public Room getRoom(String roomId) {
        if (roomId == null) return null;
        return roomsById.get(roomId.trim().toUpperCase());
    }

    public Room getRoomForPlayer(String playerId) {
        if (playerId == null) return null;
        String roomId = playerToRoomId.get(playerId);
        return roomId != null ? roomsById.get(roomId) : null;
    }

    public void remapPlayerId(String oldPlayerId, String newPlayerId, String roomId) {
        if (oldPlayerId != null) playerToRoomId.remove(oldPlayerId);
        if (newPlayerId != null && roomId != null) playerToRoomId.put(newPlayerId, roomId);
    }

    public List<Room> getPublicRoomSnapshots() {
        return roomsById.values().stream()
                .filter(r -> r.isPublicRoom() && !r.isInGame())
                .map(Room::snapshot)
                .collect(Collectors.toList());
    }

    public Collection<Room> getAllRooms() {
        return Collections.unmodifiableCollection(roomsById.values());
    }

    private String generateUniqueRoomId() {
        String id;
        do {
            StringBuilder sb = new StringBuilder(Constants.ROOM_ID_LENGTH);
            for (int i = 0; i < Constants.ROOM_ID_LENGTH; i++) {
                sb.append(ROOM_ID_CHARS.charAt(random.nextInt(ROOM_ID_CHARS.length())));
            }
            id = sb.toString();
        } while (roomsById.containsKey(id));
        return id;
    }
}
