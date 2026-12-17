package com.snakeandtrap.model;

import java.io.Serializable;

/**
 * A ladder connecting a lower bottom tile to a higher top tile.
 */
public class Ladder implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private int bottomTile;
    private int topTile;
    private boolean golden; // true if created via Golden Ladder card

    public Ladder() {}

    public Ladder(String id, int bottomTile, int topTile, boolean golden) {
        if (bottomTile >= topTile) {
            throw new IllegalArgumentException("Ladder bottom must be lower than top: " + bottomTile + " -> " + topTile);
        }
        this.id = id;
        this.bottomTile = bottomTile;
        this.topTile = topTile;
        this.golden = golden;
    }

    public Ladder copy() {
        return new Ladder(id, bottomTile, topTile, golden);
    }

    public String getId() {
        return id;
    }

    public int getBottomTile() {
        return bottomTile;
    }

    public int getTopTile() {
        return topTile;
    }

    public boolean isGolden() {
        return golden;
    }
}
