package com.snakeandtrap.game;

import com.snakeandtrap.model.Player;
import com.snakeandtrap.util.Constants;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Determines match victory (tile 100) and computes final ranked player standings.
 */
public class VictoryManager {

    public boolean hasWon(Player player) {
        return player != null && player.getPosition() >= Constants.FINISH_TILE;
    }

    public Player findWinner(List<Player> players) {
        if (players == null) return null;
        return players.stream().filter(this::hasWon).findFirst().orElse(null);
    }

    /**
     * Computes final rankings sorted by:
     * 1. Board tile position (highest first)
     * 2. Coins held (highest first)
     * 3. Cards used (highest first)
     */
    public List<Player> computeRankings(List<Player> players) {
        List<Player> ranked = new ArrayList<>();
        if (players == null) return ranked;
        for (Player p : players) {
            ranked.add(p.copy(false));
        }
        ranked.sort(Comparator
                .comparingInt(Player::getPosition).reversed()
                .thenComparingInt(Player::getCoins).reversed()
                .thenComparingInt(Player::getCardsUsed).reversed());
        return ranked;
    }
}
