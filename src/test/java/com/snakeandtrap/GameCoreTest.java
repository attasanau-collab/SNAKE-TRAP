package com.snakeandtrap;

import com.snakeandtrap.game.*;
import com.snakeandtrap.model.*;
import com.snakeandtrap.util.Constants;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests covering Board (10x10 Snake pattern), Dice (1-6), Movement, Coins,
 * Snakes, Ladders, Random Events, Turn progression, and Victory (Part 21 #9-#11, #14-#18).
 */
class GameCoreTest {

    @Test
    void testBoardSnakePatternCoordinates() {
        assertEquals(0, GameBoard.getRowForTile(1));
        assertEquals(0, GameBoard.getColForTile(1));
        assertEquals(0, GameBoard.getRowForTile(10));
        assertEquals(9, GameBoard.getColForTile(10));

        // Row 1 goes right-to-left (11 is col 9, 20 is col 0)
        assertEquals(1, GameBoard.getRowForTile(11));
        assertEquals(9, GameBoard.getColForTile(11));
        assertEquals(1, GameBoard.getRowForTile(20));
        assertEquals(0, GameBoard.getColForTile(20));

        // Tile 100 is top-left (row 9, col 0)
        assertEquals(9, GameBoard.getRowForTile(100));
        assertEquals(0, GameBoard.getColForTile(100));
    }

    @Test
    void testBoardSnakesAndLaddersIntegrity() {
        for (int seed = 1; seed <= 25; seed++) {
            GameBoard board = new GameBoard(new Random(seed));
            assertEquals(5, board.getSnakes().size());
            assertEquals(5, board.getLadders().size());
            assertTrue(board.validateIntegrity(), "Board snakes/ladders must never overlap or loop (seed=" + seed + ")");

            // Dynamic mutations must also preserve integrity
            board.addRandomSnake(true);
            board.addRandomLadder(true);
            assertTrue(board.validateIntegrity());

            board.rerollSnakes();
            board.rerollLadders();
            assertTrue(board.validateIntegrity());
        }
    }

    @Test
    void testDiceAlwaysRollsBetweenOneAndSix() {
        Dice dice = new Dice();
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 500; i++) {
            int val = dice.roll();
            assertTrue(val >= 1 && val <= 6, "Dice roll out of range: " + val);
            seen[val] = true;
        }
        for (int f = 1; f <= 6; f++) {
            assertTrue(seen[f], "Face " + f + " should appear in 500 rolls");
        }
    }

    @Test
    void testPlayerMovementOverflowStaysAndVictoryAt100() {
        Dice fixedFour = new Dice(new Random(42)) {
            @Override
            public int roll() { return 4; }
        };
        GameBoard cleanBoard = new GameBoard(new Random(99));
        GameManager gm = new GameManager("ROOM01", "Test Arena", fixedFour, cleanBoard, new RandomEventManager(new Random(1)));
        Player p1 = new Player("P1", "Alice", "RED");
        Player p2 = new Player("P2", "Bob", "BLUE");
        gm.initializePlayers(List.of(p1, p2));

        assertNull(gm.submitCardSelection("P1", List.of(1, 2, 11, 12, 21)));
        assertNull(gm.submitCardSelection("P2", List.of(3, 4, 13, 14, 22)));
        assertEquals(GameState.Phase.PLAYING, gm.getPhase());

        // Starting coins = 5
        assertEquals(Constants.STARTING_COINS, gm.getPlayer("P1").getCoins());
        assertEquals(Constants.STARTING_COINS, gm.getPlayer("P2").getCoins());

        // Reject out-of-turn roll
        assertNotNull(gm.rollDice("P2"), "P2 cannot roll on P1's turn");

        // Place P1 at 98 -> roll 4 exceeds 100 -> stays at 98!
        gm.getPlayer("P1").setPosition(98);
        assertNull(gm.rollDice("P1"));
        assertEquals(98, gm.getPlayer("P1").getPosition());

        // Turn should have advanced to P2
        assertEquals("P2", gm.getTurnManager().getCurrentPlayer(gm.getPlayers()).getPlayerId());

        // Place P2 at 96 -> roll 4 lands exactly on 100 -> P2 wins!
        gm.getPlayer("P2").setPosition(96);
        assertNull(gm.rollDice("P2"));
        assertEquals(100, gm.getPlayer("P2").getPosition());
        assertEquals(GameState.Phase.FINISHED, gm.getPhase());
        assertEquals("P2", gm.getWinnerId());
        GameState finalState = gm.buildStateFor("P2");
        assertEquals("P2", finalState.getRankings().get(0).getPlayerId());
    }

    @Test
    void testSnakeAndLadderEffectsWork() {
        GameBoard board = new GameBoard(new Random(7));
        GameManager gm = new GameManager("R-SL", "SL Test", new Dice(), board, new RandomEventManager());
        gm.initializePlayers(List.of(new Player("P1", "Hero", "RED"), new Player("P2", "Rival", "BLUE")));
        gm.submitCardSelection("P1", List.of(1, 2, 11, 12, 21));
        gm.submitCardSelection("P2", List.of(3, 4, 13, 14, 22));

        Player hero = gm.getPlayer("P1");
        Snake snake = board.getSnakes().get(0);
        hero.setPosition(snake.getHeadTile());
        gm.resolveLandingEffects(hero, 0);
        assertTrue(hero.getPosition() <= snake.getTailTile() || hero.getSnakesHit() >= 1);
        assertTrue(hero.getSnakesHit() >= 1, "Landing on snake head must trigger snake bite");

        Ladder ladder = board.getLadders().get(0);
        hero.setPosition(ladder.getBottomTile());
        gm.resolveLandingEffects(hero, 0);
        assertTrue(hero.getLaddersClimbed() >= 1, "Landing on ladder bottom must trigger ladder climb");
    }

    @Test
    void testCoinsNeverNegativeAndAllRandomEventsExecute() {
        GameManager gm = new GameManager("R-EVT", "Events Test");
        gm.initializePlayers(List.of(new Player("P1", "Alice", "RED"), new Player("P2", "Bob", "BLUE")));
        gm.submitCardSelection("P1", List.of(1, 2, 11, 12, 21));
        gm.submitCardSelection("P2", List.of(3, 4, 13, 14, 22));

        Player alice = gm.getPlayer("P1");
        alice.deductCoins(999);
        assertEquals(0, alice.getCoins(), "Coin balance must never become negative");

        RandomEventManager rem = gm.getRandomEventManager();
        for (RandomEventManager.EventType type : RandomEventManager.EventType.values()) {
            RandomEventManager.EventOutcome out = rem.executeEvent(type, gm);
            assertNotNull(out.title());
            assertNotNull(out.description());
            assertTrue(gm.getBoard().validateIntegrity());
        }
        assertTrue(gm.isDoubleRewardActive(), "DOUBLE_REWARD event should activate double rewards");
        int before = alice.getCoins();
        gm.applyCoinReward(alice, 3);
        assertEquals(before + 6, alice.getCoins());
    }
}
