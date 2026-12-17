package com.snakeandtrap.game;

import com.snakeandtrap.model.Ladder;
import com.snakeandtrap.model.Snake;
import com.snakeandtrap.model.Tile;
import com.snakeandtrap.model.TileType;
import com.snakeandtrap.util.Constants;

import java.security.SecureRandom;
import java.util.*;

/**
 * Manages the 10x10 boustrophedon board (tiles 1-100), special tile layouts,
 * and dynamic non-overlapping Snakes & Ladders generation.
 */
public class GameBoard {

    private final Random random;
    private final List<Tile> tiles = new ArrayList<>(Constants.TOTAL_TILES);
    private final List<Snake> snakes = new ArrayList<>();
    private final List<Ladder> ladders = new ArrayList<>();
    private int entityCounter = 1;

    public GameBoard() {
        this(new SecureRandom());
    }

    public GameBoard(Random random) {
        this.random = random != null ? random : new SecureRandom();
        initializeBoard();
    }

    public void initializeBoard() {
        tiles.clear();
        snakes.clear();
        ladders.clear();

        for (int num = 1; num <= Constants.TOTAL_TILES; num++) {
            int row = getRowForTile(num);
            int col = getColForTile(num);
            TileType type = TileType.NORMAL;
            int coinValue = 0;

            if (num == Constants.START_TILE) {
                type = TileType.START;
            } else if (num == Constants.FINISH_TILE) {
                type = TileType.FINISH;
            }
            tiles.add(new Tile(num, row, col, type, coinValue));
        }

        populateSpecialTiles();
        generateInitialSnakesAndLadders();
        syncSnakeAndLadderTileTypes();
    }

    /**
     * Bottom row is row 0 (1..10), top row is row 9 (91..100).
     */
    public static int getRowForTile(int tileNumber) {
        return (tileNumber - 1) / Constants.BOARD_COLS;
    }

    /**
     * Snake pattern: even rows (0,2,4,6,8) go left->right (0..9),
     * odd rows (1,3,5,7,9) go right->left (9..0).
     */
    public static int getColForTile(int tileNumber) {
        int row = getRowForTile(tileNumber);
        int offset = (tileNumber - 1) % Constants.BOARD_COLS;
        return (row % 2 == 0) ? offset : (Constants.BOARD_COLS - 1 - offset);
    }

    private void populateSpecialTiles() {
        // Assign balanced random Coin, Bonus, Shop, Natural Trap, and Special tiles
        Set<Integer> used = new HashSet<>();
        used.add(Constants.START_TILE);
        used.add(Constants.FINISH_TILE);

        assignRandomTiles(used, TileType.SHOP, 6, 0);
        assignRandomTiles(used, TileType.COIN, 13, 2);
        assignRandomTiles(used, TileType.BONUS, 6, 3);
        assignRandomTiles(used, TileType.SPECIAL, 5, 0);
        assignRandomTiles(used, TileType.TRAP, 5, 0);
    }

    private void assignRandomTiles(Set<Integer> used, TileType type, int count, int coinValue) {
        int placed = 0;
        int attempts = 0;
        while (placed < count && attempts < 400) {
            attempts++;
            int tileNum = random.nextInt(96) + 3; // 3..98
            if (!used.contains(tileNum)) {
                used.add(tileNum);
                Tile tile = getTile(tileNum);
                tile.setType(type);
                tile.setCoinValue(coinValue);
                placed++;
            }
        }
    }

    private void generateInitialSnakesAndLadders() {
        snakes.clear();
        ladders.clear();
        for (int i = 0; i < Constants.INITIAL_LADDER_COUNT; i++) {
            addRandomLadder(false);
        }
        for (int i = 0; i < Constants.INITIAL_SNAKE_COUNT; i++) {
            addRandomSnake(false);
        }
    }

    private Set<Integer> getOccupiedSnakeLadderEndpoints() {
        Set<Integer> occupied = new HashSet<>();
        occupied.add(Constants.START_TILE);
        occupied.add(Constants.FINISH_TILE);
        for (Snake s : snakes) {
            occupied.add(s.getHeadTile());
            occupied.add(s.getTailTile());
        }
        for (Ladder l : ladders) {
            occupied.add(l.getBottomTile());
            occupied.add(l.getTopTile());
        }
        return occupied;
    }

    /**
     * Adds a valid random snake with zero overlap and zero possibility of loops.
     */
    public Snake addRandomSnake(boolean special) {
        Set<Integer> occupied = getOccupiedSnakeLadderEndpoints();
        for (int attempt = 0; attempt < 500; attempt++) {
            int head = random.nextInt(80) + 18; // 18..97
            int drop = random.nextInt(24) + 10; // 10..33 tiles down
            int tail = head - drop;
            if (tail < 2 || head >= Constants.FINISH_TILE) continue;
            if (occupied.contains(head) || occupied.contains(tail)) continue;
            if (getRowForTile(head) == getRowForTile(tail)) continue; // must cross rows visually

            Snake snake = new Snake("S-" + (entityCounter++), head, tail, special);
            snakes.add(snake);
            syncSnakeAndLadderTileTypes();
            return snake;
        }
        return null;
    }

    /**
     * Adds a valid random ladder with zero overlap and zero possibility of loops.
     */
    public Ladder addRandomLadder(boolean golden) {
        Set<Integer> occupied = getOccupiedSnakeLadderEndpoints();
        for (int attempt = 0; attempt < 500; attempt++) {
            int bottom = random.nextInt(76) + 3; // 3..78
            int climb = random.nextInt(24) + 10; // 10..33 tiles up
            int top = bottom + climb;
            if (top >= Constants.FINISH_TILE || bottom <= Constants.START_TILE) continue;
            if (occupied.contains(bottom) || occupied.contains(top)) continue;
            if (getRowForTile(bottom) == getRowForTile(top)) continue; // must climb rows

            Ladder ladder = new Ladder("L-" + (entityCounter++), bottom, top, golden);
            ladders.add(ladder);
            syncSnakeAndLadderTileTypes();
            return ladder;
        }
        return null;
    }

    /**
     * Random Event: Snake Migration — re-randomizes all snakes safely.
     */
    public void rerollSnakes() {
        int count = Math.max(Constants.INITIAL_SNAKE_COUNT, snakes.size());
        clearTileTypes(TileType.SNAKE);
        snakes.clear();
        for (int i = 0; i < count; i++) {
            addRandomSnake(false);
        }
        syncSnakeAndLadderTileTypes();
    }

    /**
     * Random Event: Ladder Shift — re-randomizes all ladders safely.
     */
    public void rerollLadders() {
        int count = Math.max(Constants.INITIAL_LADDER_COUNT, ladders.size());
        clearTileTypes(TileType.LADDER);
        ladders.clear();
        for (int i = 0; i < count; i++) {
            addRandomLadder(false);
        }
        syncSnakeAndLadderTileTypes();
    }

    /**
     * Random Event: Treasure Hunt — converts normal tiles into bonus coin tiles.
     */
    public List<Integer> spawnTreasureTiles(int count) {
        List<Integer> spawned = new ArrayList<>();
        Set<Integer> occupied = getOccupiedSnakeLadderEndpoints();
        int attempts = 0;
        while (spawned.size() < count && attempts < 300) {
            attempts++;
            int tileNum = random.nextInt(94) + 4;
            Tile t = getTile(tileNum);
            if (!occupied.contains(tileNum) && t.getType() == TileType.NORMAL) {
                t.setType(TileType.BONUS);
                t.setCoinValue(4);
                spawned.add(tileNum);
            }
        }
        return spawned;
    }

    private void clearTileTypes(TileType target) {
        for (Tile t : tiles) {
            if (t.getType() == target) {
                t.setType(TileType.NORMAL);
            }
        }
    }

    private void syncSnakeAndLadderTileTypes() {
        clearTileTypes(TileType.SNAKE);
        clearTileTypes(TileType.LADDER);
        for (Snake s : snakes) {
            Tile headTile = getTile(s.getHeadTile());
            if (headTile != null) {
                headTile.setType(TileType.SNAKE);
                headTile.setCoinValue(0);
            }
        }
        for (Ladder l : ladders) {
            Tile bottomTile = getTile(l.getBottomTile());
            if (bottomTile != null) {
                bottomTile.setType(TileType.LADDER);
                bottomTile.setCoinValue(0);
            }
        }
    }

    public Tile getTile(int tileNumber) {
        if (tileNumber < 1 || tileNumber > Constants.TOTAL_TILES) return null;
        return tiles.get(tileNumber - 1);
    }

    public Snake getSnakeAtHead(int tileNumber) {
        return snakes.stream().filter(s -> s.getHeadTile() == tileNumber).findFirst().orElse(null);
    }

    public Ladder getLadderAtBottom(int tileNumber) {
        return ladders.stream().filter(l -> l.getBottomTile() == tileNumber).findFirst().orElse(null);
    }

    public List<Tile> getTilesCopy() {
        List<Tile> copy = new ArrayList<>(tiles.size());
        for (Tile t : tiles) copy.add(t.copy());
        return copy;
    }

    public List<Snake> getSnakesCopy() {
        List<Snake> copy = new ArrayList<>(snakes.size());
        for (Snake s : snakes) copy.add(s.copy());
        return copy;
    }

    public List<Ladder> getLaddersCopy() {
        List<Ladder> copy = new ArrayList<>(ladders.size());
        for (Ladder l : ladders) copy.add(l.copy());
        return copy;
    }

    public List<Snake> getSnakes() {
        return Collections.unmodifiableList(snakes);
    }

    public List<Ladder> getLadders() {
        return Collections.unmodifiableList(ladders);
    }

    /**
     * Validates that no snake or ladder overlaps endpoints and no loops exist.
     */
    public boolean validateIntegrity() {
        Set<Integer> endpoints = new HashSet<>();
        for (Snake s : snakes) {
            if (s.getHeadTile() <= s.getTailTile() || s.getHeadTile() >= Constants.FINISH_TILE || s.getTailTile() <= Constants.START_TILE) {
                return false;
            }
            if (!endpoints.add(s.getHeadTile()) || !endpoints.add(s.getTailTile())) {
                return false;
            }
        }
        for (Ladder l : ladders) {
            if (l.getBottomTile() >= l.getTopTile() || l.getBottomTile() <= Constants.START_TILE || l.getTopTile() >= Constants.FINISH_TILE) {
                return false;
            }
            if (!endpoints.add(l.getBottomTile()) || !endpoints.add(l.getTopTile())) {
                return false;
            }
        }
        return true;
    }
}
