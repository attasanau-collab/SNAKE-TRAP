package com.snakeandtrap.model;

import com.snakeandtrap.util.Constants;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Full runtime state of a player in a SNAKE & TRAP match.
 */
public class Player implements Serializable {

    private static final long serialVersionUID = 1L;

    private String playerId;
    private String name;
    private String color; // RED, BLUE, GREEN, YELLOW
    private int position = Constants.START_TILE;
    private int previousPosition = Constants.START_TILE;
    private int coins = Constants.STARTING_COINS;
    private List<Card> hand = new ArrayList<>();
    private int handCount;
    private boolean canShopThisTurn;
    private List<Integer> lastMovePath = new ArrayList<>();

    // Room & Connection Flags
    private boolean host;
    private boolean ready;
    private boolean cardsConfirmed;
    private boolean connected = true;
    private boolean bot;

    // Status Effects
    private int skipTurns;         // Sticky Trap
    private int frozenTurns;       // Ice Trap
    private boolean cursed;        // Curse Trap (-1 coin/turn until cleansed)
    private boolean hasProtection; // Protection card (blocks next trap)
    private boolean hasGoldenShield; // Golden Shield card (blocks coin theft)
    private int extraTrapLimit;    // Double Trap bonus trap capacity
    private boolean hasRerollCharge; // Dice Reroll allowance
    private boolean rolledThisTurn;

    // Match Statistics (for VictoryScreen)
    private int cardsUsed;
    private int trapsPlaced;
    private int trapsTriggered;
    private int coinsEarned;
    private int snakesHit;
    private int laddersClimbed;
    private int rollsCount;

    public Player() {}

    public Player(String playerId, String name, String color) {
        this.playerId = playerId;
        this.name = name;
        this.color = color;
        this.position = Constants.START_TILE;
        this.previousPosition = Constants.START_TILE;
        this.coins = Constants.STARTING_COINS;
    }

    public Player copy(boolean includeHand) {
        Player p = new Player(playerId, name, color);
        p.position = this.position;
        p.previousPosition = this.previousPosition;
        p.coins = this.coins;
        p.handCount = this.hand != null ? this.hand.size() : this.handCount;
        p.canShopThisTurn = this.canShopThisTurn;
        if (this.lastMovePath != null) {
            p.lastMovePath = new ArrayList<>(this.lastMovePath);
        }
        if (includeHand && this.hand != null) {
            for (Card c : this.hand) {
                p.hand.add(c.copy());
            }
        }
        p.host = this.host;
        p.ready = this.ready;
        p.cardsConfirmed = this.cardsConfirmed;
        p.connected = this.connected;
        p.bot = this.bot;
        p.skipTurns = this.skipTurns;
        p.frozenTurns = this.frozenTurns;
        p.cursed = this.cursed;
        p.hasProtection = this.hasProtection;
        p.hasGoldenShield = this.hasGoldenShield;
        p.extraTrapLimit = this.extraTrapLimit;
        p.hasRerollCharge = this.hasRerollCharge;
        p.rolledThisTurn = this.rolledThisTurn;
        p.cardsUsed = this.cardsUsed;
        p.trapsPlaced = this.trapsPlaced;
        p.trapsTriggered = this.trapsTriggered;
        p.coinsEarned = this.coinsEarned;
        p.snakesHit = this.snakesHit;
        p.laddersClimbed = this.laddersClimbed;
        p.rollsCount = this.rollsCount;
        return p;
    }

    public void addCoins(int amount) {
        if (amount <= 0) return;
        this.coins += amount;
        this.coinsEarned += amount;
    }

    /**
     * Deducts coins without ever letting balance go negative.
     * @return actual coins deducted
     */
    public int deductCoins(int amount) {
        if (amount <= 0) return 0;
        int actual = Math.min(this.coins, amount);
        this.coins = Math.max(0, this.coins - actual);
        return actual;
    }

    public boolean hasCardInHand(int cardId) {
        return hand.stream().anyMatch(c -> c.getId() == cardId);
    }

    public Card getCardFromHand(int cardId) {
        return hand.stream().filter(c -> c.getId() == cardId).findFirst().orElse(null);
    }

    public boolean removeCardFromHand(int cardId) {
        return hand.removeIf(c -> c.getId() == cardId);
    }

    public boolean addCardToHand(Card card) {
        if (card == null) return false;
        if (hand.size() >= Constants.MAX_HAND_SIZE) return false;
        if (hasCardInHand(card.getId())) return false;
        hand.add(card.copy());
        return true;
    }

    public int getMaxTrapLimit() {
        return Constants.MAX_TRAPS_PER_PLAYER + extraTrapLimit;
    }

    public void clearNegativeStatuses() {
        this.skipTurns = 0;
        this.frozenTurns = 0;
        this.cursed = false;
    }

    public boolean hasNegativeStatus() {
        return skipTurns > 0 || frozenTurns > 0 || cursed;
    }

    public String getStatusSummary() {
        List<String> tags = new ArrayList<>();
        if (frozenTurns > 0) tags.add("แช่แข็ง");
        if (skipTurns > 0) tags.add("ติดกับดัก");
        if (cursed) tags.add("ต้องคำสาป");
        if (hasProtection) tags.add("โล่กันกับดัก");
        if (hasGoldenShield) tags.add("โล่ทอง");
        if (hasRerollCharge) tags.add("ทอยใหม่ได้");
        if (!connected) tags.add("ออฟไลน์");
        return tags.isEmpty() ? "ปกติ" : String.join(" | ", tags);
    }

    public void resetForNewGame() {
        this.position = Constants.START_TILE;
        this.previousPosition = Constants.START_TILE;
        this.coins = Constants.STARTING_COINS;
        this.hand.clear();
        this.handCount = 0;
        this.canShopThisTurn = false;
        this.lastMovePath.clear();
        this.cardsConfirmed = false;
        this.skipTurns = 0;
        this.frozenTurns = 0;
        this.cursed = false;
        this.hasProtection = false;
        this.hasGoldenShield = false;
        this.extraTrapLimit = 0;
        this.hasRerollCharge = false;
        this.rolledThisTurn = false;
        this.cardsUsed = 0;
        this.trapsPlaced = 0;
        this.trapsTriggered = 0;
        this.coinsEarned = 0;
        this.snakesHit = 0;
        this.laddersClimbed = 0;
        this.rollsCount = 0;
    }

    // Getters & Setters
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = Math.max(Constants.START_TILE, Math.min(Constants.FINISH_TILE, position)); }
    public int getPreviousPosition() { return previousPosition; }
    public void setPreviousPosition(int previousPosition) { this.previousPosition = Math.max(Constants.START_TILE, Math.min(Constants.FINISH_TILE, previousPosition)); }
    public int getCoins() { return coins; }
    public void setCoins(int coins) { this.coins = Math.max(0, coins); }
    public List<Card> getHand() { return hand; }
    public void setHand(List<Card> hand) {
        this.hand = hand != null ? new ArrayList<>(hand) : new ArrayList<>();
        this.handCount = this.hand.size();
    }
    public int getHandCount() { return !hand.isEmpty() ? hand.size() : handCount; }
    public void setHandCount(int handCount) { this.handCount = Math.max(0, handCount); }
    public boolean isCanShopThisTurn() { return canShopThisTurn; }
    public void setCanShopThisTurn(boolean canShopThisTurn) { this.canShopThisTurn = canShopThisTurn; }
    public List<Integer> getLastMovePath() { return lastMovePath; }
    public void setLastMovePath(List<Integer> lastMovePath) {
        this.lastMovePath = lastMovePath != null ? new ArrayList<>(lastMovePath) : new ArrayList<>();
    }
    public boolean isHost() { return host; }
    public void setHost(boolean host) { this.host = host; }
    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }
    public boolean isCardsConfirmed() { return cardsConfirmed; }
    public void setCardsConfirmed(boolean cardsConfirmed) { this.cardsConfirmed = cardsConfirmed; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }
    public boolean isBot() { return bot; }
    public void setBot(boolean bot) { this.bot = bot; }
    public int getSkipTurns() { return skipTurns; }
    public void setSkipTurns(int skipTurns) { this.skipTurns = Math.max(0, skipTurns); }
    public int getFrozenTurns() { return frozenTurns; }
    public void setFrozenTurns(int frozenTurns) { this.frozenTurns = Math.max(0, frozenTurns); }
    public boolean isCursed() { return cursed; }
    public void setCursed(boolean cursed) { this.cursed = cursed; }
    public boolean isHasProtection() { return hasProtection; }
    public void setHasProtection(boolean hasProtection) { this.hasProtection = hasProtection; }
    public boolean isHasGoldenShield() { return hasGoldenShield; }
    public void setHasGoldenShield(boolean hasGoldenShield) { this.hasGoldenShield = hasGoldenShield; }
    public int getExtraTrapLimit() { return extraTrapLimit; }
    public void setExtraTrapLimit(int extraTrapLimit) { this.extraTrapLimit = Math.max(0, extraTrapLimit); }
    public boolean isHasRerollCharge() { return hasRerollCharge; }
    public void setHasRerollCharge(boolean hasRerollCharge) { this.hasRerollCharge = hasRerollCharge; }
    public boolean isRolledThisTurn() { return rolledThisTurn; }
    public void setRolledThisTurn(boolean rolledThisTurn) { this.rolledThisTurn = rolledThisTurn; }
    public int getCardsUsed() { return cardsUsed; }
    public void incrementCardsUsed() { this.cardsUsed++; }
    public int getTrapsPlaced() { return trapsPlaced; }
    public void incrementTrapsPlaced() { this.trapsPlaced++; }
    public int getTrapsTriggered() { return trapsTriggered; }
    public void incrementTrapsTriggered() { this.trapsTriggered++; }
    public int getCoinsEarned() { return coinsEarned; }
    public int getSnakesHit() { return snakesHit; }
    public void incrementSnakesHit() { this.snakesHit++; }
    public int getLaddersClimbed() { return laddersClimbed; }
    public void incrementLaddersClimbed() { this.laddersClimbed++; }
    public int getRollsCount() { return rollsCount; }
    public void incrementRollsCount() { this.rollsCount++; }
}
