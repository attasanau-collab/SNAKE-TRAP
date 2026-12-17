package com.snakeandtrap;

import com.snakeandtrap.game.*;
import com.snakeandtrap.model.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for all 25 cards, Card Selection (5 unique), Card Shop rules,
 * Trap placement/fog-of-war/triggering, and CardEffect execution (Part 21 #7, #8, #12, #13).
 */
class CardAndTrapTest {

    @Test
    void testCardCatalogHas25CardsAndEnforcesNoDuplicates() {
        CardManager cm = new CardManager();
        assertEquals(25, cm.getTotalCardCount());
        assertEquals(10, cm.getCardsByType(CardType.TRAP).size());
        assertEquals(10, cm.getCardsByType(CardType.LUCK).size());
        assertEquals(5, cm.getCardsByType(CardType.SPECIAL).size());

        assertTrue(cm.validateCardSelection(List.of(1, 5, 11, 15, 25)));
        assertFalse(cm.validateCardSelection(List.of(1, 1, 11, 15, 25)), "Duplicates must be rejected");
        assertFalse(cm.validateCardSelection(List.of(1, 2, 3, 4)), "Fewer than 5 cards must be rejected");
        assertFalse(cm.validateCardSelection(List.of(1, 2, 3, 4, 99)), "Unknown card ID must be rejected");
    }

    @Test
    void testTrapPlacementRulesFogOfWarAndTrigger() {
        GameManager gm = new GameManager("R-TRAP", "Trap Arena", new Dice(), new GameBoard(new Random(11)), new RandomEventManager());
        gm.initializePlayers(List.of(new Player("P1", "Trapper", "RED"), new Player("P2", "Victim", "BLUE")));
        // P1 gets Pitfall (1), Bomb (2), Sticky (3), Ice (4), Double Trap (21)
        gm.submitCardSelection("P1", List.of(1, 2, 3, 4, 21));
        gm.submitCardSelection("P2", List.of(11, 12, 13, 14, 15));

        // Cannot place trap on tile 1 or 100
        assertNotNull(gm.playCard("P1", 1, 1, null));
        assertNotNull(gm.playCard("P1", 1, 100, null));

        // Pick a guaranteed NORMAL tile so no random snake/ladder interferes with position check
        int safeTile = findNormalTile(gm.getBoard(), 20, 60);

        // Valid placement of Bomb (id=2) on safeTile
        assertNull(gm.playCard("P1", 2, safeTile, null));
        // Cannot place another trap on already trapped tile
        assertNotNull(gm.playCard("P1", 1, safeTile, null));

        // Fog-of-war: P1 sees their own trap, P2 does NOT see P1's secret trap!
        assertEquals(1, gm.buildStateFor("P1").getVisibleTraps().size());
        assertEquals(0, gm.buildStateFor("P2").getVisibleTraps().size());

        // Victim steps on safeTile -> Bomb knocks back 5 tiles and removes trap
        Player victim = gm.getPlayer("P2");
        victim.setPosition(safeTile);
        gm.resolveLandingEffects(victim, 0);
        assertFalse(gm.getTrapManager().hasTrapAt(safeTile), "Triggered trap must be consumed and removed");
        assertEquals(1, victim.getTrapsTriggered());
        assertTrue(victim.getPosition() != safeTile, "Bomb must move victim away from trap tile");
    }

    @Test
    void testProtectionShieldBlocksTrapAndGoldenShieldBlocksSteal() {
        GameManager gm = new GameManager("R-SHD", "Shield Test");
        gm.initializePlayers(List.of(new Player("P1", "Alice", "RED"), new Player("P2", "Bob", "BLUE")));
        gm.submitCardSelection("P1", List.of(1, 14, 15, 22, 11)); // Pitfall, Protection, GoldenShield, StealLuck, LuckyCoin
        gm.submitCardSelection("P2", List.of(2, 14, 15, 22, 12));

        // P1 activates Protection (14)
        assertNull(gm.playCard("P1", 14, null, null));
        assertTrue(gm.getPlayer("P1").isHasProtection());

        // Pick a guaranteed NORMAL tile so no random ladder/snake alters tile position
        int safeTile = findNormalTile(gm.getBoard(), 20, 60);
        gm.getTrapManager().placeTrap(gm.getPlayer("P2"), gm.getCardManager().getCardById(2), safeTile);
        gm.getPlayer("P1").setPosition(safeTile);
        gm.resolveLandingEffects(gm.getPlayer("P1"), 0);
        assertEquals(safeTile, gm.getPlayer("P1").getPosition(), "Protection shield must prevent knockback");
        assertFalse(gm.getPlayer("P1").isHasProtection(), "Protection shield is consumed on block");

        // Test Steal Luck blocked by Golden Shield
        gm.getPlayer("P2").setHasGoldenShield(true);
        int bobCoins = gm.getPlayer("P2").getCoins();
        assertNull(gm.playCard("P1", 22, null, "P2"));
        assertEquals(bobCoins, gm.getPlayer("P2").getCoins(), "Golden Shield must block Steal Luck");
        assertFalse(gm.getPlayer("P2").isHasGoldenShield());
    }

    private int findNormalTile(GameBoard board, int from, int to) {
        for (int t = from; t <= to; t++) {
            Tile tile = board.getTile(t);
            if (tile != null && tile.getType() == TileType.NORMAL
                    && board.getSnakeAtHead(t) == null && board.getLadderAtBottom(t) == null) {
                return t;
            }
        }
        return 30;
    }

    @Test
    void testCardShopValidationAndPurchase() {
        GameManager gm = new GameManager("R-SHOP", "Shop Test");
        gm.initializePlayers(List.of(new Player("P1", "Buyer", "RED"), new Player("P2", "Rival", "BLUE")));
        gm.submitCardSelection("P1", List.of(1, 2, 3, 4, 5));
        gm.submitCardSelection("P2", List.of(11, 12, 13, 14, 15));

        Player buyer = gm.getPlayer("P1");
        assertEquals(25, gm.getCardShop().getStockCopy().size(), "Shop exposes all 25 cards");
        Card shopCard = gm.getCardShop().getStockCopy().stream()
                .filter(c -> !buyer.hasCardInHand(c.getId()))
                .findFirst().orElseThrow();

        // Must land on a Shop tile first -> rejected when not on Shop tile
        assertNotNull(gm.buyCard("P1", shopCard.getId()));

        // Simulate landing on a Shop tile
        buyer.setCanShopThisTurn(true);

        // Hand is full (5/5) -> rejected
        assertNotNull(gm.buyCard("P1", shopCard.getId()));

        // Free 1 slot in hand, set coins to 0 -> rejected (insufficient funds)
        buyer.removeCardFromHand(5);
        buyer.setCoins(0);
        assertNotNull(gm.buyCard("P1", shopCard.getId()));

        // Give enough coins -> succeeds!
        buyer.setCoins(10);
        assertNull(gm.buyCard("P1", shopCard.getId()));
        assertEquals(10 - shopCard.getPrice(), buyer.getCoins());
        assertTrue(buyer.hasCardInHand(shopCard.getId()));

        // Opponent sees P1's handCount (5) for card backs, but NOT P1's actual card identities!
        GameState rivalView = gm.buildStateFor("P2");
        Player p1AsSeenByRival = rivalView.getPlayerById("P1");
        assertEquals(5, p1AsSeenByRival.getHandCount());
        assertTrue(p1AsSeenByRival.getHand().isEmpty());
    }
}
