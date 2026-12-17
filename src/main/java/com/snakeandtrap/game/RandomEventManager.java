package com.snakeandtrap.game;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.Player;

import java.security.SecureRandom;
import java.util.List;
import java.util.Random;

/**
 * Handles all 8 Random Events that trigger every 3 game rounds (Part 13).
 */
public class RandomEventManager {

    public enum EventType {
        SNAKE_MIGRATION("Snake Migration"),
        LADDER_SHIFT("Ladder Shift"),
        COIN_RAIN("Coin Rain"),
        TREASURE_HUNT("Treasure Hunt"),
        TRAP_STORM("Trap Storm"),
        LUCKY_DAY("Lucky Day"),
        BAD_LUCK("Bad Luck"),
        DOUBLE_REWARD("Double Reward");

        private final String displayName;

        EventType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public record EventOutcome(EventType type, String title, String description) {}

    private final Random random;

    public RandomEventManager() {
        this(new SecureRandom());
    }

    public RandomEventManager(Random random) {
        this.random = random != null ? random : new SecureRandom();
    }

    public EventOutcome triggerRandomEvent(GameManager game) {
        EventType[] all = EventType.values();
        EventType chosen = all[random.nextInt(all.length)];
        return executeEvent(chosen, game);
    }

    public EventOutcome executeEvent(EventType type, GameManager game) {
        List<Player> players = game.getPlayers();
        return switch (type) {
            case SNAKE_MIGRATION -> {
                game.getBoard().rerollSnakes();
                yield new EventOutcome(type, type.getDisplayName(),
                        "All snakes slithered to brand-new tiles across the board!");
            }
            case LADDER_SHIFT -> {
                game.getBoard().rerollLadders();
                yield new EventOutcome(type, type.getDisplayName(),
                        "Mystic winds relocated every ladder on the board!");
            }
            case COIN_RAIN -> {
                for (Player p : players) {
                    p.addCoins(2);
                }
                yield new EventOutcome(type, type.getDisplayName(),
                        "Gold showers from the sky! Every player received +2 coins.");
            }
            case TREASURE_HUNT -> {
                List<Integer> spawned = game.getBoard().spawnTreasureTiles(4);
                yield new EventOutcome(type, type.getDisplayName(),
                        "Hidden treasures surfaced on tiles " + spawned + " (+4 coins each)!");
            }
            case TRAP_STORM -> {
                List<Card> trapCards = game.getCardManager().getCardsByType(CardType.TRAP);
                int placed = 0;
                for (int attempts = 0; attempts < 50 && placed < 3; attempts++) {
                    int tile = random.nextInt(94) + 4;
                    Card trapCard = trapCards.get(random.nextInt(trapCards.size()));
                    if (game.getTrapManager().placeStormTrap(tile, trapCard) != null) {
                        placed++;
                    }
                }
                yield new EventOutcome(type, type.getDisplayName(),
                        "A Trap Storm scattered " + placed + " dangerous traps across the board!");
            }
            case LUCKY_DAY -> {
                for (Player p : players) {
                    p.addCoins(2);
                    p.setHasProtection(true);
                }
                yield new EventOutcome(type, type.getDisplayName(),
                        "Lucky Day! Every player gained +2 coins and a Protection Shield!");
            }
            case BAD_LUCK -> {
                if (!players.isEmpty()) {
                    Player unlucky = players.get(random.nextInt(players.size()));
                    int lost = unlucky.deductCoins(2);
                    yield new EventOutcome(type, type.getDisplayName(),
                            "Bad Luck struck " + unlucky.getName() + "! Lost " + lost + " coins.");
                }
                yield new EventOutcome(type, type.getDisplayName(), "A chill wind blew past.");
            }
            case DOUBLE_REWARD -> {
                game.setDoubleRewardActive(true);
                yield new EventOutcome(type, type.getDisplayName(),
                        "Double Reward active! All coin rewards are doubled for this round!");
            }
        };
    }
}
