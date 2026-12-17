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

    /**
     * Exposes all 25 cards in the catalog when shopping on a Shop tile.
     */
    public List<Card> getStockCopy() {
        return cardManager.getAllCards();
    }

    /**
     * Server-side validation of a card purchase from the 25-card catalog.
     * @return null if valid, or descriptive error message.
     */
    public String validatePurchase(Player player, int cardId) {
        if (player == null) return "ไม่พบผู้เล่น";
        Card card = cardManager.getCardById(cardId);
        if (card == null) {
            return "ไม่พบการ์ดนี้ในร้านค้า";
        }
        if (player.getCoins() < card.getPrice()) {
            return "เหรียญไม่พอ! ต้องการ " + card.getPrice() + " เหรียญ";
        }
        if (player.getHand().size() >= Constants.MAX_HAND_SIZE) {
            return "การ์ดบนมือเต็มแล้ว (สูงสุด " + Constants.MAX_HAND_SIZE + " ใบ)";
        }
        if (player.hasCardInHand(card.getId())) {
            return "คุณมีการ์ด '" + card.getName() + "' อยู่แล้ว (ห้ามถือซ้ำ)";
        }
        return null;
    }

    public Card purchaseCard(Player player, int cardId) {
        String error = validatePurchase(player, cardId);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        Card card = cardManager.getCardById(cardId);
        player.deductCoins(card.getPrice());
        player.addCardToHand(card);
        return card.copy();
    }

    private Card findInStock(int cardId) {
        return currentStock.stream().filter(c -> c.getId() == cardId).findFirst().orElse(null);
    }
}
