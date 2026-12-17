package com.snakeandtrap.game;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.util.Constants;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative catalog and validation manager for all 25 cards in SNAKE & TRAP.
 */
public class CardManager {

    private final Map<Integer, Card> catalog = new LinkedHashMap<>();

    public CardManager() {
        registerAllCards();
    }

    private void registerAllCards() {
        // ==========================================
        // A. TRAP CARDS (1 - 10) — Price: 3 Coins
        // ==========================================
        add(new Card(1, "Pitfall", CardType.TRAP,
                "Hides a deep pitfall. Victim falls back 3 tiles.",
                Constants.TRAP_CARD_PRICE, "PITFALL", 1, "🕳"));

        add(new Card(2, "Bomb", CardType.TRAP,
                "Plants an explosive mine. Victim blasts back 5 tiles.",
                Constants.TRAP_CARD_PRICE, "BOMB", 1, "💣"));

        add(new Card(3, "Sticky Trap", CardType.TRAP,
                "Coats a tile in tar. Victim skips their next turn.",
                Constants.TRAP_CARD_PRICE, "STICKY_TRAP", 1, "🕸"));

        add(new Card(4, "Ice Trap", CardType.TRAP,
                "Freezes the tile solid. Victim is frozen for 1 turn.",
                Constants.TRAP_CARD_PRICE, "ICE_TRAP", 1, "❄"));

        add(new Card(5, "Storm", CardType.TRAP,
                "Unleashes a gale vortex. Blows victim back 4 tiles.",
                Constants.TRAP_CARD_PRICE, "STORM", 1, "🌪"));

        add(new Card(6, "Swap Position", CardType.TRAP,
                "Dimensional rune. Swaps your tile with whoever steps on it.",
                Constants.TRAP_CARD_PRICE, "SWAP_POSITION", 1, "⇄"));

        add(new Card(7, "Coin Theft", CardType.TRAP,
                "Pickpocket snare. Steals 3 coins from victim for you.",
                Constants.TRAP_CARD_PRICE, "COIN_THEFT", 1, "💰"));

        add(new Card(8, "Giant Snake", CardType.TRAP,
                "Ambush viper! Bites victim and drags them back 6 tiles.",
                Constants.TRAP_CARD_PRICE, "GIANT_SNAKE", 1, "🐍"));

        add(new Card(9, "Slippery Ground", CardType.TRAP,
                "Oily surface. Victim slides back randomly 2 to 4 tiles.",
                Constants.TRAP_CARD_PRICE, "SLIPPERY_GROUND", 1, "💧"));

        add(new Card(10, "Curse", CardType.TRAP,
                "Dark hex. Victim loses 3 coins and suffers a Curse.",
                Constants.TRAP_CARD_PRICE, "CURSE", 1, "☠"));

        // ==========================================
        // B. LUCK CARDS (11 - 20) — Price: 4 Coins
        // ==========================================
        add(new Card(11, "Lucky Coin", CardType.LUCK,
                "Fortune smiles upon you. Immediately gain 3 coins.",
                Constants.LUCK_CARD_PRICE, "LUCKY_COIN", 1, "🪙"));

        add(new Card(12, "Golden Bonus", CardType.LUCK,
                "Royal treasury gift. Immediately gain 5 coins.",
                Constants.LUCK_CARD_PRICE, "GOLDEN_BONUS", 1, "👑"));

        add(new Card(13, "Jump Forward", CardType.LUCK,
                "Spring boots! Dash forward 3 tiles immediately.",
                Constants.LUCK_CARD_PRICE, "JUMP_FORWARD", 1, "⚡"));

        add(new Card(14, "Protection", CardType.LUCK,
                "Arcane barrier. Negates the next trap you step on.",
                Constants.LUCK_CARD_PRICE, "PROTECTION", 1, "🛡"));

        add(new Card(15, "Golden Shield", CardType.LUCK,
                "Gilded ward. Protects your coins from theft & steals.",
                Constants.LUCK_CARD_PRICE, "GOLDEN_SHIELD", 1, "⚜"));

        add(new Card(16, "Dice Reroll", CardType.LUCK,
                "Loaded fate. Grants an extra dice roll on your turn.",
                Constants.LUCK_CARD_PRICE, "DICE_REROLL", 1, "🎲"));

        add(new Card(17, "Teleport", CardType.LUCK,
                "Blink spell. Randomly warps forward 4 to 8 tiles.",
                Constants.LUCK_CARD_PRICE, "TELEPORT", 1, "✨"));

        add(new Card(18, "Recovery", CardType.LUCK,
                "Purifying elixir. Removes Frozen, Stuck, and Curse effects.",
                Constants.LUCK_CARD_PRICE, "RECOVERY", 1, "💚"));

        add(new Card(19, "Lucky Dice", CardType.LUCK,
                "Roll a bonus golden die (1-6) and collect that many coins.",
                Constants.LUCK_CARD_PRICE, "LUCKY_DICE", 1, "🍀"));

        add(new Card(20, "Curse Removal", CardType.LUCK,
                "Dispel charm. Removes Curse (or grants +1 coin if clean).",
                Constants.LUCK_CARD_PRICE, "CURSE_REMOVAL", 1, "✦"));

        // ==========================================
        // C. SPECIAL CARDS (21 - 25) — Price: 5 Coins
        // ==========================================
        add(new Card(21, "Double Trap", CardType.SPECIAL,
                "Master trapper! Permanently increases your trap limit by +1 and grants a bonus Pitfall card if space allows.",
                Constants.SPECIAL_CARD_PRICE, "DOUBLE_TRAP", 1, "⚙"));

        add(new Card(22, "Steal Luck", CardType.SPECIAL,
                "Pick an opponent and steal up to 3 coins from them.",
                Constants.SPECIAL_CARD_PRICE, "STEAL_LUCK", 1, "🖐"));

        add(new Card(23, "Time Rewind", CardType.SPECIAL,
                "Chrono crystal. Rewind back to your previous tile position.",
                Constants.SPECIAL_CARD_PRICE, "TIME_REWIND", 1, "⏳"));

        add(new Card(24, "Golden Ladder", CardType.SPECIAL,
                "Architect's blessing. Constructs a brand-new Golden Ladder on the board.",
                Constants.SPECIAL_CARD_PRICE, "GOLDEN_LADDER", 1, "🪜"));

        add(new Card(25, "Snake Call", CardType.SPECIAL,
                "Serpent flute. Summons a new dangerous Snake onto the board.",
                Constants.SPECIAL_CARD_PRICE, "SNAKE_CALL", 1, "🐉"));
    }

    private void add(Card card) {
        catalog.put(card.getId(), card);
    }

    public List<Card> getAllCards() {
        return catalog.values().stream().map(Card::copy).collect(Collectors.toList());
    }

    public List<Card> getCardsByType(CardType type) {
        return catalog.values().stream()
                .filter(c -> c.getType() == type)
                .map(Card::copy)
                .collect(Collectors.toList());
    }

    public Card getCardById(int id) {
        Card c = catalog.get(id);
        return c != null ? c.copy() : null;
    }

    public int getTotalCardCount() {
        return catalog.size();
    }

    /**
     * Validates a player's starting 5-card selection (exact count, no duplicates, all valid IDs).
     */
    public boolean validateCardSelection(List<Integer> selectedCardIds) {
        if (selectedCardIds == null || selectedCardIds.size() != Constants.STARTING_CARD_SELECTION) {
            return false;
        }
        Set<Integer> unique = new HashSet<>(selectedCardIds);
        if (unique.size() != Constants.STARTING_CARD_SELECTION) {
            return false;
        }
        for (Integer id : unique) {
            if (id == null || !catalog.containsKey(id)) {
                return false;
            }
        }
        return true;
    }

    public List<Card> resolveSelection(List<Integer> selectedCardIds) {
        if (!validateCardSelection(selectedCardIds)) {
            throw new IllegalArgumentException("Invalid card selection: must choose 5 unique valid cards.");
        }
        List<Card> result = new ArrayList<>();
        for (int id : selectedCardIds) {
            result.add(getCardById(id));
        }
        return result;
    }
}
