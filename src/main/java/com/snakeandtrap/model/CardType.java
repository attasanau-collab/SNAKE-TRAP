package com.snakeandtrap.model;

import com.snakeandtrap.util.Constants;

/**
 * The three card categories in SNAKE & TRAP.
 */
public enum CardType {
    TRAP("Trap Card", Constants.TRAP_CARD_PRICE, "#D94B4B", "#F28C28"),
    LUCK("Luck Card", Constants.LUCK_CARD_PRICE, "#42A66C", "#F5C542"),
    SPECIAL("Special Card", Constants.SPECIAL_CARD_PRICE, "#7C4DFF", "#3B82F6");

    private final String displayName;
    private final int defaultPrice;
    private final String primaryColor;
    private final String accentColor;

    CardType(String displayName, int defaultPrice, String primaryColor, String accentColor) {
        this.displayName = displayName;
        this.defaultPrice = defaultPrice;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getDefaultPrice() {
        return defaultPrice;
    }

    public String getPrimaryColor() {
        return primaryColor;
    }

    public String getAccentColor() {
        return accentColor;
    }
}
