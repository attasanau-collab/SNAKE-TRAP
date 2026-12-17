package com.snakeandtrap.model;

import java.io.Serializable;

/**
 * A snake connecting a higher head tile to a lower tail tile.
 */
public class Snake implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private int headTile;
    private int tailTile;
    private boolean special; // true if spawned via Snake Call card

    public Snake() {}

    public Snake(String id, int headTile, int tailTile, boolean special) {
        if (headTile <= tailTile) {
            throw new IllegalArgumentException("Snake head must be higher than tail: " + headTile + " -> " + tailTile);
        }
        this.id = id;
        this.headTile = headTile;
        this.tailTile = tailTile;
        this.special = special;
    }

    public Snake copy() {
        return new Snake(id, headTile, tailTile, special);
    }

    public String getId() {
        return id;
    }

    public int getHeadTile() {
        return headTile;
    }

    public int getTailTile() {
        return tailTile;
    }

    public boolean isSpecial() {
        return special;
    }
}
