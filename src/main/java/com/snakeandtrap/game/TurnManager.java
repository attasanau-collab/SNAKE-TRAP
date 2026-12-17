package com.snakeandtrap.game;

import com.snakeandtrap.model.Player;

import java.util.List;

/**
 * Manages player turn ordering, round progression, and turn ownership checks.
 */
public class TurnManager {

    private int currentTurnIndex = 0;
    private int roundNumber = 1;

    public void reset() {
        this.currentTurnIndex = 0;
        this.roundNumber = 1;
    }

    public int getCurrentTurnIndex() {
        return currentTurnIndex;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public Player getCurrentPlayer(List<Player> players) {
        if (players == null || players.isEmpty()) return null;
        if (currentTurnIndex >= players.size()) {
            currentTurnIndex = 0;
        }
        return players.get(currentTurnIndex);
    }

    public boolean isPlayersTurn(List<Player> players, String playerId) {
        Player current = getCurrentPlayer(players);
        return current != null && current.getPlayerId().equals(playerId);
    }

    /**
     * Advances to the next active/connected player.
     * @return true if a brand-new round started.
     */
    public boolean advanceTurn(List<Player> players) {
        if (players == null || players.isEmpty()) return false;

        boolean newRound = false;
        int checked = 0;
        do {
            currentTurnIndex++;
            if (currentTurnIndex >= players.size()) {
                currentTurnIndex = 0;
                roundNumber++;
                newRound = true;
            }
            checked++;
            Player next = players.get(currentTurnIndex);
            if (next.isConnected() || next.isBot()) {
                next.setRolledThisTurn(false);
                break;
            }
        } while (checked < players.size());

        Player active = getCurrentPlayer(players);
        if (active != null) {
            active.setRolledThisTurn(false);
            active.setCanShopThisTurn(false);
        }
        return newRound;
    }
}
