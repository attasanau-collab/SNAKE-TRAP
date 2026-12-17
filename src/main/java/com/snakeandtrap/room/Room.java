package com.snakeandtrap.room;

import com.snakeandtrap.game.GameManager;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.util.Constants;

import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative multiplayer game room managing lobby players, unique colors,
 * host permissions, readiness, and its active GameManager instance.
 */
public class Room implements Serializable {

    private static final long serialVersionUID = 1L;

    private String roomId;
    private String roomName;
    private int maxPlayers;
    private boolean publicRoom;
    private String hostPlayerId;
    private boolean inGame;
    private List<RoomPlayer> players = new ArrayList<>();

    private transient GameManager gameManager;
    private transient int botCounter = 1;

    public Room() {}

    public Room(String roomId, String roomName, int maxPlayers, boolean publicRoom, String hostPlayerId) {
        this.roomId = roomId;
        this.roomName = (roomName == null || roomName.isBlank()) ? "Adventure Room" : roomName.trim();
        this.maxPlayers = Math.max(Constants.MIN_PLAYERS, Math.min(Constants.MAX_PLAYERS, maxPlayers));
        this.publicRoom = publicRoom;
        this.hostPlayerId = hostPlayerId;
        this.inGame = false;
    }

    public synchronized String addPlayer(String playerId, String name, boolean isHost, boolean isBot) {
        if (players.size() >= maxPlayers) {
            return "Room is full (" + players.size() + "/" + maxPlayers + ").";
        }
        if (inGame) {
            return "Match has already started in this room.";
        }
        if (getPlayer(playerId) != null) {
            return "Player is already in this room.";
        }
        String assignedColor = pickFirstAvailableColor();
        if (assignedColor == null) {
            return "No colors available.";
        }
        String safeName = (name == null || name.isBlank()) ? "Player " + (players.size() + 1) : name.trim();
        if (safeName.length() > 18) safeName = safeName.substring(0, 18);

        RoomPlayer rp = new RoomPlayer(playerId, safeName, assignedColor, isHost, isBot);
        if (isHost) {
            this.hostPlayerId = playerId;
        }
        players.add(rp);
        return null;
    }

    public synchronized String addBot(String requesterId) {
        if (!isHost(requesterId)) {
            return "Only the Host can add a Bot.";
        }
        if (inGame) {
            return "Cannot add bots while match is in progress.";
        }
        if (players.size() >= maxPlayers) {
            return "Room is already full.";
        }
        String botId = "BOT-" + roomId + "-" + (botCounter++);
        String botName = "Bot " + (botCounter - 1);
        return addPlayer(botId, botName, false, true);
    }

    public synchronized String removeBot(String requesterId) {
        if (!isHost(requesterId)) {
            return "Only the Host can remove a Bot.";
        }
        if (inGame) {
            return "Cannot remove bots during an active game.";
        }
        for (int i = players.size() - 1; i >= 0; i--) {
            if (players.get(i).isBot()) {
                players.remove(i);
                return null;
            }
        }
        return "No bots in room to remove.";
    }

    public synchronized void removePlayer(String playerId) {
        players.removeIf(p -> p.getPlayerId().equals(playerId));
        if (playerId.equals(hostPlayerId)) {
            // Transfer host to next human player if available
            Optional<RoomPlayer> nextHost = players.stream().filter(p -> !p.isBot()).findFirst();
            if (nextHost.isPresent()) {
                hostPlayerId = nextHost.get().getPlayerId();
                nextHost.get().setHost(true);
            } else {
                hostPlayerId = null;
            }
        }
    }

    public synchronized String selectColor(String playerId, String color) {
        if (inGame) return "Cannot change color after game starts.";
        if (color == null || !Constants.PLAYER_COLORS.contains(color.toUpperCase())) {
            return "Invalid color. Choose RED, BLUE, GREEN, or YELLOW.";
        }
        String normalized = color.toUpperCase();
        RoomPlayer target = getPlayer(playerId);
        if (target == null) return "Player not in room.";

        boolean taken = players.stream()
                .anyMatch(p -> !p.getPlayerId().equals(playerId) && normalized.equalsIgnoreCase(p.getColor()));
        if (taken) {
            return "Color " + normalized + " is already taken by another player.";
        }
        target.setColor(normalized);
        return null;
    }

    public synchronized String setReady(String playerId, boolean ready) {
        if (inGame) return "Game already started.";
        RoomPlayer rp = getPlayer(playerId);
        if (rp == null) return "Player not in room.";
        rp.setReady(ready);
        return null;
    }

    public synchronized String canStartGame(String requesterId) {
        if (!isHost(requesterId)) {
            return "Only the Host can start the game.";
        }
        if (inGame) {
            return "Game is already running.";
        }
        if (players.size() < Constants.MIN_PLAYERS) {
            return "Need at least " + Constants.MIN_PLAYERS + " players to start.";
        }
        boolean allReady = players.stream().allMatch(RoomPlayer::isReady);
        if (!allReady) {
            return "All players must be Ready before starting!";
        }
        return null;
    }

    public synchronized String startGame(String requesterId) {
        String err = canStartGame(requesterId);
        if (err != null) return err;

        this.inGame = true;
        this.gameManager = new GameManager(roomId, roomName);
        List<Player> gamePlayers = players.stream().map(RoomPlayer::toGamePlayer).collect(Collectors.toList());
        this.gameManager.initializePlayers(gamePlayers);
        return null;
    }

    public synchronized String returnToLobby(String requesterId) {
        if (!isHost(requesterId)) {
            return "Only the Host can return the room to Lobby.";
        }
        this.inGame = false;
        this.gameManager = null;
        for (RoomPlayer rp : players) {
            rp.setReady(rp.isBot());
        }
        return null;
    }

    public synchronized String playAgain(String requesterId) {
        if (!isHost(requesterId)) {
            return "Only the Host can restart the match.";
        }
        if (players.size() < Constants.MIN_PLAYERS) {
            return "Need at least " + Constants.MIN_PLAYERS + " players to play again.";
        }
        this.inGame = true;
        this.gameManager = new GameManager(roomId, roomName);
        List<Player> gamePlayers = players.stream().map(RoomPlayer::toGamePlayer).collect(Collectors.toList());
        this.gameManager.initializePlayers(gamePlayers);
        return null;
    }

    public synchronized RoomPlayer getPlayer(String playerId) {
        if (playerId == null) return null;
        return players.stream().filter(p -> playerId.equals(p.getPlayerId())).findFirst().orElse(null);
    }

    public synchronized RoomPlayer findDisconnectedPlayerByName(String name) {
        if (name == null) return null;
        return players.stream()
                .filter(p -> !p.isBot() && !p.isConnected() && name.equalsIgnoreCase(p.getName()))
                .findFirst().orElse(null);
    }

    public synchronized boolean hasHumanPlayers() {
        return players.stream().anyMatch(p -> !p.isBot() && p.isConnected());
    }

    public synchronized boolean isEmptyOfHumans() {
        return players.stream().noneMatch(p -> !p.isBot());
    }

    public boolean isHost(String playerId) {
        return hostPlayerId != null && hostPlayerId.equals(playerId);
    }

    private String pickFirstAvailableColor() {
        Set<String> used = players.stream().map(RoomPlayer::getColor).collect(Collectors.toSet());
        for (String c : Constants.PLAYER_COLORS) {
            if (!used.contains(c)) return c;
        }
        return null;
    }

    public synchronized Room snapshot() {
        Room copy = new Room(roomId, roomName, maxPlayers, publicRoom, hostPlayerId);
        copy.inGame = this.inGame;
        copy.players = this.players.stream().map(RoomPlayer::copy).collect(Collectors.toList());
        return copy;
    }

    // Getters
    public String getRoomId() { return roomId; }
    public String getRoomName() { return roomName; }
    public int getMaxPlayers() { return maxPlayers; }
    public boolean isPublicRoom() { return publicRoom; }
    public String getHostPlayerId() { return hostPlayerId; }
    public boolean isInGame() { return inGame; }
    public List<RoomPlayer> getPlayers() { return players; }
    public GameManager getGameManager() { return gameManager; }
    public int getCurrentPlayerCount() { return players.size(); }

    public synchronized GameState buildGameStateFor(String playerId) {
        return gameManager != null ? gameManager.buildStateFor(playerId) : null;
    }
}
