package com.snakeandtrap.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Authoritative snapshot of the entire match broadcasted from Server to each Client.
 * Sensitive details (such as opponents' secret traps) are filtered per recipient by GameServer.
 */
public class GameState implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Phase {
        LOBBY,
        CARD_SELECTION,
        PLAYING,
        FINISHED
    }

    private String roomId;
    private String roomName;
    private Phase phase = Phase.LOBBY;
    private int roundNumber = 1;
    private int turnIndex = 0;
    private String currentTurnPlayerId;
    private boolean doubleRewardActive;

    private int lastDiceRoll;
    private String lastDicePlayerId;
    private String lastEventTitle;
    private String lastEventDescription;
    private String lastSoundCue; // DICE, COIN, LADDER, SNAKE, CARD, TRAP, VICTORY
    private String lastTriggeredTrapMessage;
    private int lastTriggeredTrapTile;
    private int lastTriggeredTrapCardId;

    private List<Player> players = new ArrayList<>();
    private List<Tile> tiles = new ArrayList<>();
    private List<Snake> snakes = new ArrayList<>();
    private List<Ladder> ladders = new ArrayList<>();
    private List<Trap> visibleTraps = new ArrayList<>();
    private List<Card> shopStock = new ArrayList<>();
    private List<String> actionLog = new ArrayList<>();

    private String winnerId;
    private String winnerName;
    private List<Player> rankings = new ArrayList<>();

    public GameState() {}

    public Player getPlayerById(String playerId) {
        if (playerId == null) return null;
        return players.stream().filter(p -> playerId.equals(p.getPlayerId())).findFirst().orElse(null);
    }

    // Getters & Setters
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public Phase getPhase() { return phase; }
    public void setPhase(Phase phase) { this.phase = phase; }
    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }
    public int getTurnIndex() { return turnIndex; }
    public void setTurnIndex(int turnIndex) { this.turnIndex = turnIndex; }
    public String getCurrentTurnPlayerId() { return currentTurnPlayerId; }
    public void setCurrentTurnPlayerId(String currentTurnPlayerId) { this.currentTurnPlayerId = currentTurnPlayerId; }
    public boolean isDoubleRewardActive() { return doubleRewardActive; }
    public void setDoubleRewardActive(boolean doubleRewardActive) { this.doubleRewardActive = doubleRewardActive; }
    public int getLastDiceRoll() { return lastDiceRoll; }
    public void setLastDiceRoll(int lastDiceRoll) { this.lastDiceRoll = lastDiceRoll; }
    public String getLastDicePlayerId() { return lastDicePlayerId; }
    public void setLastDicePlayerId(String lastDicePlayerId) { this.lastDicePlayerId = lastDicePlayerId; }
    public String getLastEventTitle() { return lastEventTitle; }
    public void setLastEventTitle(String lastEventTitle) { this.lastEventTitle = lastEventTitle; }
    public String getLastEventDescription() { return lastEventDescription; }
    public void setLastEventDescription(String lastEventDescription) { this.lastEventDescription = lastEventDescription; }
    public String getLastSoundCue() { return lastSoundCue; }
    public void setLastSoundCue(String lastSoundCue) { this.lastSoundCue = lastSoundCue; }
    public String getLastTriggeredTrapMessage() { return lastTriggeredTrapMessage; }
    public void setLastTriggeredTrapMessage(String lastTriggeredTrapMessage) { this.lastTriggeredTrapMessage = lastTriggeredTrapMessage; }
    public int getLastTriggeredTrapTile() { return lastTriggeredTrapTile; }
    public void setLastTriggeredTrapTile(int lastTriggeredTrapTile) { this.lastTriggeredTrapTile = lastTriggeredTrapTile; }
    public int getLastTriggeredTrapCardId() { return lastTriggeredTrapCardId; }
    public void setLastTriggeredTrapCardId(int lastTriggeredTrapCardId) { this.lastTriggeredTrapCardId = lastTriggeredTrapCardId; }
    public List<Player> getPlayers() { return players; }
    public void setPlayers(List<Player> players) { this.players = players; }
    public List<Tile> getTiles() { return tiles; }
    public void setTiles(List<Tile> tiles) { this.tiles = tiles; }
    public List<Snake> getSnakes() { return snakes; }
    public void setSnakes(List<Snake> snakes) { this.snakes = snakes; }
    public List<Ladder> getLadders() { return ladders; }
    public void setLadders(List<Ladder> ladders) { this.ladders = ladders; }
    public List<Trap> getVisibleTraps() { return visibleTraps; }
    public void setVisibleTraps(List<Trap> visibleTraps) { this.visibleTraps = visibleTraps; }
    public List<Card> getShopStock() { return shopStock; }
    public void setShopStock(List<Card> shopStock) { this.shopStock = shopStock; }
    public List<String> getActionLog() { return actionLog; }
    public void setActionLog(List<String> actionLog) { this.actionLog = actionLog; }
    public String getWinnerId() { return winnerId; }
    public void setWinnerId(String winnerId) { this.winnerId = winnerId; }
    public String getWinnerName() { return winnerName; }
    public void setWinnerName(String winnerName) { this.winnerName = winnerName; }
    public List<Player> getRankings() { return rankings; }
    public void setRankings(List<Player> rankings) { this.rankings = rankings; }
}
