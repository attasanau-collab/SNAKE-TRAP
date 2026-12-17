package com.snakeandtrap.game;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.model.Trap;
import com.snakeandtrap.util.Constants;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Dedicated Trap Manager handling hidden trap placement, validation, ownership limits,
 * visibility filtering (fog-of-war), and trap triggering/removal.
 */
public class TrapManager {

    private final Map<Integer, Trap> trapsByTile = new LinkedHashMap<>();
    private int trapIdSeq = 1;

    public void clear() {
        trapsByTile.clear();
    }

    public int countTrapsByOwner(String playerId) {
        if (playerId == null) return 0;
        int count = 0;
        for (Trap t : trapsByTile.values()) {
            if (playerId.equals(t.getOwnerPlayerId())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Validates all Part 12 rules:
     * - Not start tile (1) or finish tile (100)
     * - Valid board bounds
     * - No existing trap on that tile
     * - Player has not exceeded max trap limit (default 3, +1 per Double Trap)
     */
    public String validatePlacement(Player player, Card trapCard, int tileNumber) {
        if (player == null || trapCard == null) {
            return "Invalid player or card.";
        }
        if (trapCard.getType() != CardType.TRAP) {
            return "Selected card is not a Trap card.";
        }
        if (tileNumber <= Constants.START_TILE || tileNumber >= Constants.FINISH_TILE) {
            return "Cannot place traps on Start (1) or Finish (100) tiles.";
        }
        if (trapsByTile.containsKey(tileNumber)) {
            return "A trap is already placed on tile " + tileNumber + ".";
        }
        if (countTrapsByOwner(player.getPlayerId()) >= player.getMaxTrapLimit()) {
            return "You already have the maximum active traps (" + player.getMaxTrapLimit() + ").";
        }
        return null; // valid
    }

    public Trap placeTrap(Player player, Card trapCard, int tileNumber) {
        String error = validatePlacement(player, trapCard, tileNumber);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        Trap trap = new Trap(
                "T-" + (trapIdSeq++),
                tileNumber,
                player.getPlayerId(),
                trapCard.getId(),
                trapCard.getName(),
                trapCard.getAbilityKey(),
                false
        );
        trapsByTile.put(tileNumber, trap);
        player.incrementTrapsPlaced();
        return trap;
    }

    /**
     * Places a Trap Storm event trap onto an unoccupied valid tile.
     */
    public Trap placeStormTrap(int tileNumber, Card trapCard) {
        if (tileNumber <= Constants.START_TILE || tileNumber >= Constants.FINISH_TILE) return null;
        if (trapsByTile.containsKey(tileNumber)) return null;
        Trap trap = new Trap(
                "ST-" + (trapIdSeq++),
                tileNumber,
                null,
                trapCard.getId(),
                trapCard.getName() + " (Storm)",
                trapCard.getAbilityKey(),
                true
        );
        trapsByTile.put(tileNumber, trap);
        return trap;
    }

    public boolean hasTrapAt(int tileNumber) {
        return trapsByTile.containsKey(tileNumber);
    }

    public Trap getTrapAt(int tileNumber) {
        return trapsByTile.get(tileNumber);
    }

    /**
     * Consumes and removes a trap once stepped on.
     */
    public Trap consumeTrap(int tileNumber) {
        Trap removed = trapsByTile.remove(tileNumber);
        if (removed != null) {
            removed.setRevealed(true);
        }
        return removed;
    }

    /**
     * Enforces Part 12 fog-of-war: a player only sees their own secret traps (and revealed traps).
     * Opponents cannot see hidden traps until stepped on.
     */
    public List<Trap> getVisibleTrapsFor(String viewerPlayerId) {
        return trapsByTile.values().stream()
                .filter(t -> t.isRevealed() || (viewerPlayerId != null && viewerPlayerId.equals(t.getOwnerPlayerId())))
                .map(Trap::copy)
                .collect(Collectors.toList());
    }

    public Collection<Trap> getAllTraps() {
        return Collections.unmodifiableCollection(trapsByTile.values());
    }
}
