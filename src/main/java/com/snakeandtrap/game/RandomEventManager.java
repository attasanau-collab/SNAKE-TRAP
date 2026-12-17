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
        SNAKE_MIGRATION("งูย้ายถิ่น (Snake Migration)"),
        LADDER_SHIFT("บันไดเคลื่อนย้าย (Ladder Shift)"),
        COIN_RAIN("ฝนเหรียญทอง (Coin Rain)"),
        TREASURE_HUNT("ล่าขุมทรัพย์ (Treasure Hunt)"),
        TRAP_STORM("พายุกับดัก (Trap Storm)"),
        LUCKY_DAY("วันมหาโชค (Lucky Day)"),
        BAD_LUCK("โชคร้ายมาเยือน (Bad Luck)"),
        DOUBLE_REWARD("รางวัลคูณสอง (Double Reward)");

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
                        "งูทุกตัวเลื้อยย้ายไปตำแหน่งใหม่ทั่วทั้งกระดาน!");
            }
            case LADDER_SHIFT -> {
                game.getBoard().rerollLadders();
                yield new EventOutcome(type, type.getDisplayName(),
                        "สายลมลึกลับเคลื่อนย้ายบันไดทุกอันไปยังตำแหน่งใหม่!");
            }
            case COIN_RAIN -> {
                for (Player p : players) {
                    p.addCoins(2);
                }
                yield new EventOutcome(type, type.getDisplayName(),
                        "เหรียญทองโปรยปรายลงมา! ผู้เล่นทุกคนได้รับ +2 เหรียญ");
            }
            case TREASURE_HUNT -> {
                List<Integer> spawned = game.getBoard().spawnTreasureTiles(4);
                yield new EventOutcome(type, type.getDisplayName(),
                        "พบขุมทรัพย์โบนัสผุดขึ้นที่ช่อง " + spawned + " (+4 เหรียญต่อช่อง)!");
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
                        "พายุกับดักโปรยกับดักปริศนา " + placed + " จุดลงบนกระดาน!");
            }
            case LUCKY_DAY -> {
                for (Player p : players) {
                    p.addCoins(2);
                    p.setHasProtection(true);
                }
                yield new EventOutcome(type, type.getDisplayName(),
                        "วันมหาโชค! ผู้เล่นทุกคนได้รับ +2 เหรียญ พร้อมโล่ป้องกันกับดัก!");
            }
            case BAD_LUCK -> {
                if (!players.isEmpty()) {
                    Player unlucky = players.get(random.nextInt(players.size()));
                    int lost = unlucky.deductCoins(2);
                    yield new EventOutcome(type, type.getDisplayName(),
                            "โชคร้ายตกใส่ " + unlucky.getName() + "! เสียเหรียญไป " + lost + " เหรียญ");
                }
                yield new EventOutcome(type, type.getDisplayName(), "ลมหนาวพัดผ่านกระดาน");
            }
            case DOUBLE_REWARD -> {
                game.setDoubleRewardActive(true);
                yield new EventOutcome(type, type.getDisplayName(),
                        "รางวัลคูณสองทำงาน! เหรียญทั้งหมดที่เก็บได้ในรอบนี้จะเพิ่มเป็น 2 เท่า!");
            }
        };
    }
}
