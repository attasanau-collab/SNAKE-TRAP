package com.snakeandtrap.util;

import java.util.List;

/**
 * Global game constants, rules, and Fantasy Board Game UI color palette.
 */
public final class Constants {

    private Constants() {}

    // Game Info
    public static final String GAME_TITLE = "SNAKE & TRAP";
    public static final String GAME_VERSION = "1.0.0";

    // Board Rules
    public static final int BOARD_ROWS = 10;
    public static final int BOARD_COLS = 10;
    public static final int TOTAL_TILES = 100;
    public static final int START_TILE = 1;
    public static final int FINISH_TILE = 100;

    // Player & Room Rules
    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;
    public static final int ROOM_ID_LENGTH = 6;
    public static final List<String> PLAYER_COLORS = List.of("RED", "BLUE", "GREEN", "YELLOW");

    // Economy & Card Rules
    public static final int STARTING_COINS = 5;
    public static final int TOTAL_CARDS_CATALOG = 25;
    public static final int STARTING_CARD_SELECTION = 5;
    public static final int MAX_HAND_SIZE = 5;
    public static final int MAX_TRAPS_PER_PLAYER = 3;

    // Shop Rules
    public static final int TRAP_CARD_PRICE = 3;
    public static final int LUCK_CARD_PRICE = 4;
    public static final int SPECIAL_CARD_PRICE = 5;
    public static final int SHOP_STOCK_SIZE = 6;
    public static final int SHOP_REFRESH_INTERVAL_ROUNDS = 3;

    // Board Features Rules
    public static final int INITIAL_SNAKE_COUNT = 5;
    public static final int INITIAL_LADDER_COUNT = 5;
    public static final int RANDOM_EVENT_INTERVAL_ROUNDS = 3;

    // Dice Rules
    public static final int DICE_MIN = 1;
    public static final int DICE_MAX = 6;

    // Premium Fantasy Board Game Color Palette (Part 18)
    public static final String COLOR_PRIMARY = "#17243A";
    public static final String COLOR_SECONDARY = "#254A3C";
    public static final String COLOR_GOLD = "#F5C542";
    public static final String COLOR_ORANGE = "#F28C28";
    public static final String COLOR_RED = "#D94B4B";
    public static final String COLOR_GREEN = "#42A66C";
    public static final String COLOR_BACKGROUND = "#101827";
    public static final String COLOR_PURPLE = "#7C4DFF";
    public static final String COLOR_BLUE = "#3B82F6";

    // Player Token Hex Colors
    public static String getPlayerHexColor(String colorName) {
        if (colorName == null) return COLOR_GOLD;
        return switch (colorName.toUpperCase()) {
            case "RED" -> "#E5484D";
            case "BLUE" -> "#3B82F6";
            case "GREEN" -> "#2ECC71";
            case "YELLOW" -> "#F5C542";
            default -> "#F5C542";
        };
    }

    // Supported Resolutions
    public static final int DEFAULT_WIDTH = 1366;
    public static final int DEFAULT_HEIGHT = 768;
}
