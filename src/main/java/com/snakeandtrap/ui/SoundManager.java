package com.snakeandtrap.ui;

import com.snakeandtrap.util.GameSettings;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure Java procedural sound effect synthesizer (zero external audio files needed).
 * Generates crisp fantasy sound effects for dice, coins, ladders, snakes, cards, traps, and victory.
 */
public final class SoundManager {

    private static final float SAMPLE_RATE = 22050f;
    private static final ExecutorService AUDIO_POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SoundManager-Audio");
        t.setDaemon(true);
        return t;
    });

    private SoundManager() {}

    public static void playCue(String cue) {
        if (cue == null || !GameSettings.getInstance().isSoundEnabled()) return;
        switch (cue.toUpperCase()) {
            case "DICE" -> playDiceRoll();
            case "COIN" -> playCoinPickup();
            case "LADDER" -> playLadderClimb();
            case "SNAKE" -> playSnakeBite();
            case "CARD" -> playCardUse();
            case "TRAP" -> playTrapTrigger();
            case "VICTORY" -> playVictoryFanfare();
            case "CLICK" -> playClick();
            default -> {}
        }
    }

    public static void playClick() {
        playNotes(new double[][]{{660, 45}});
    }

    public static void playDiceRoll() {
        playNotes(new double[][]{{280, 40}, {360, 40}, {310, 40}, {420, 45}, {520, 60}});
    }

    public static void playCoinPickup() {
        playNotes(new double[][]{{987.77, 70}, {1318.51, 130}});
    }

    public static void playLadderClimb() {
        playNotes(new double[][]{{392.0, 70}, {493.88, 70}, {587.33, 70}, {783.99, 140}});
    }

    public static void playSnakeBite() {
        playNotes(new double[][]{{520.0, 75}, {410.0, 75}, {310.0, 85}, {210.0, 140}});
    }

    public static void playCardUse() {
        playNotes(new double[][]{{523.25, 65}, {659.25, 65}, {783.99, 100}});
    }

    public static void playTrapTrigger() {
        playNotes(new double[][]{{240.0, 80}, {180.0, 90}, {130.0, 140}});
    }

    public static void playVictoryFanfare() {
        playNotes(new double[][]{
                {523.25, 110}, {659.25, 110}, {783.99, 110},
                {1046.50, 220}, {783.99, 100}, {1046.50, 320}
        });
    }

    private static void playNotes(double[][] freqDurationPairs) {
        GameSettings settings = GameSettings.getInstance();
        if (!settings.isSoundEnabled() || settings.getSoundVolume() <= 0.01) return;
        double volume = settings.getSoundVolume();

        AUDIO_POOL.submit(() -> {
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                    line.open(format);
                    line.start();
                    for (double[] pair : freqDurationPairs) {
                        double freq = pair[0];
                        int durationMs = (int) pair[1];
                        int numSamples = (int) (durationMs * SAMPLE_RATE / 1000.0);
                        byte[] buf = new byte[numSamples];
                        for (int i = 0; i < numSamples; i++) {
                            double env = 1.0 - ((double) i / numSamples) * 0.65; // smooth decay envelope
                            double angle = 2.0 * Math.PI * i * freq / SAMPLE_RATE;
                            double wave = Math.sin(angle) * 0.75 + Math.sin(angle * 2) * 0.25;
                            buf[i] = (byte) (wave * 95.0 * volume * env);
                        }
                        line.write(buf, 0, buf.length);
                    }
                    line.drain();
                }
            } catch (Exception ignored) {
                // Gracefully ignore on headless / no-audio-device systems
            }
        });
    }
}
