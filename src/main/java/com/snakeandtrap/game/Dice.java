package com.snakeandtrap.game;

import com.snakeandtrap.util.Constants;

import java.security.SecureRandom;
import java.util.Random;

/**
 * Authoritative 6-sided server-side dice generator.
 */
public class Dice {

    private final Random random;

    public Dice() {
        this.random = new SecureRandom();
    }

    public Dice(Random random) {
        this.random = random != null ? random : new SecureRandom();
    }

    /**
     * Rolls a fair 6-sided die returning 1..6.
     */
    public int roll() {
        return random.nextInt(Constants.DICE_MAX - Constants.DICE_MIN + 1) + Constants.DICE_MIN;
    }

    public int nextInt(int bound) {
        return random.nextInt(bound);
    }

    public int nextIntRange(int minInclusive, int maxInclusive) {
        return random.nextInt(maxInclusive - minInclusive + 1) + minInclusive;
    }
}
