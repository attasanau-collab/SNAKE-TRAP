package com.snakeandtrap.model;

import java.io.Serializable;

/**
 * Represents a single tile (1..100) on the 10x10 boustrophedon board.
 */
public class Tile implements Serializable {

    private static final long serialVersionUID = 1L;

    private int number;
    private int row; // 0 = bottom (1..10), 9 = top (91..100)
    private int col; // 0 = left, 9 = right
    private TileType type;
    private int coinValue;

    public Tile() {}

    public Tile(int number, int row, int col, TileType type, int coinValue) {
        this.number = number;
        this.row = row;
        this.col = col;
        this.type = type;
        this.coinValue = coinValue;
    }

    public Tile copy() {
        return new Tile(number, row, col, type, coinValue);
    }

    public int getNumber() {
        return number;
    }

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    public TileType getType() {
        return type;
    }

    public void setType(TileType type) {
        this.type = type;
    }

    public int getCoinValue() {
        return coinValue;
    }

    public void setCoinValue(int coinValue) {
        this.coinValue = Math.max(0, coinValue);
    }
}
