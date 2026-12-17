package com.snakeandtrap.game;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.util.Constants;

import java.security.SecureRandom;
import java.util.*;
import java.util.stream.Collectors;

/**
 * In-game Card Shop that rotates stock every 3 rounds and enforces all purchase rules.
 */
public class CardShop {

    private final CardManager cardManager;
    private final Random random;
    private final List<Card> currentStock = new ArrayList<>();

    public CardShop(CardManager cardManager) {
        this(cardManager, new SecureRandom());
    }

    public CardShop(CardManager cardManager, Random random) {
        this.cardManager = cardManager;
        this.random = random != null ? random : new SecureRandom();
        refreshStock();
    }

    /**
     * Refreshes shop inventory with 6 balanced unique cards (2 Trap, 2 Luck, 2 Special).
     */
    public void refreshStock() {
        currentStock.clear();
        addRandomFromCategory(CardType.TRAP, 2);
        addRandomFromCategory(CardType.LUCK, 2);
        addRandomFromCategory(CardType.SPECIAL, 2);
    }

    private void addRandomFromCategory(CardType type, int count) {
        List<Card> pool = new ArrayList<>(cardManager.getCardsByType(type));
        Collections.shuffle(pool, random);
        for (int i = 0; i < Math.min(count, pool.size()); i++) {
            currentStock.add(pool.get(i));
        }
    }

    public List<Card> getStockCopy() {
        return currentStock.stream().map(Card::copy).collect(Collectors.toList());
    }

    /**
     * Server-side validation of a card purchase.
     * @return null if valid, or descriptive error message.
     */
    public String validatePurchase(Player player, int cardId) {
        if (player == null) return "Player not found.";
        Card card = findInStock(cardId);
        if (card == null) {
            return "Card is no longer available in the shop.";
        }
        if (player.getCoins() < card.getPrice()) {
            return "Not enough coins! Need " + card.getPrice() + " coins.";
        }
        if (player.getHand().size() >= Constants.MAX_HAND_SIZE) {
            return "Your hand is full (max " + Constants.MAX_HAND_SIZE + " cards).";
        }
        if (player.hasCardInHand(card.getId())) {
            return "You already hold '" + card.getName() + "' (no duplicate cards allowed).";
        }
        return null;
    }

    public Card purchaseCard(Player player, int cardId) {
        String error = validatePurchase(player, cardId);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        Card card = findInStock(cardId);
        player.deductCoins(card.getPrice());
        player.addCardToHand(card);
        currentStock.removeIf(c -> c.getId() == cardId);
        return card.copy();
    }

    private Card findInStock(int cardId) {
        return currentStock.stream().filter(c -> c.getId() == cardId).findFirst().orElse(null);
    }
}
