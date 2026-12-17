package com.snakeandtrap.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Immutable-like card definition for the 25 playable cards.
 */
public class Card implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private String name;
    private CardType type;
    private String description;
    private int price;
    private String abilityKey;
    private int maxUses;
    private String iconSymbol;

    public Card() {}

    public Card(int id, String name, CardType type, String description,
                int price, String abilityKey, int maxUses, String iconSymbol) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.description = description;
        this.price = price;
        this.abilityKey = abilityKey;
        this.maxUses = maxUses;
        this.iconSymbol = iconSymbol;
    }

    public Card copy() {
        return new Card(id, name, type, description, price, abilityKey, maxUses, iconSymbol);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public CardType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    public int getPrice() {
        return price;
    }

    public String getAbilityKey() {
        return abilityKey;
    }

    public int getMaxUses() {
        return maxUses;
    }

    public String getIconSymbol() {
        return iconSymbol;
    }

    public boolean requiresTileSelection() {
        return type == CardType.TRAP;
    }

    public boolean requiresTargetPlayer() {
        return "STEAL_LUCK".equals(abilityKey);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card card)) return false;
        return id == card.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name + " (" + type + ")";
    }
}
