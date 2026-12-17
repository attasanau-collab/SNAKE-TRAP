package com.snakeandtrap.util;

/**
 * Runtime user preferences managed via SettingsScreen.
 */
public final class GameSettings {

    private static final GameSettings INSTANCE = new GameSettings();

    private boolean soundEnabled = true;
    private double soundVolume = 0.75; // 0.0 to 1.0
    private boolean animationsEnabled = true;
    private double animationSpeed = 1.0; // 0.6 = slow, 1.0 = normal, 1.8 = fast
    private int screenWidth = Constants.DEFAULT_WIDTH;
    private int screenHeight = Constants.DEFAULT_HEIGHT;
    private String playerName = "นักผจญภัย";
    private String language = "TH";

    private GameSettings() {}

    public static GameSettings getInstance() {
        return INSTANCE;
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public void setSoundEnabled(boolean soundEnabled) {
        this.soundEnabled = soundEnabled;
    }

    public double getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(double soundVolume) {
        this.soundVolume = Math.max(0.0, Math.min(1.0, soundVolume));
    }

    public boolean isAnimationsEnabled() {
        return animationsEnabled;
    }

    public void setAnimationsEnabled(boolean animationsEnabled) {
        this.animationsEnabled = animationsEnabled;
    }

    public double getAnimationSpeed() {
        return animationSpeed;
    }

    public void setAnimationSpeed(double animationSpeed) {
        this.animationSpeed = Math.max(0.4, Math.min(2.5, animationSpeed));
    }

    public int getScreenWidth() {
        return screenWidth;
    }

    public int getScreenHeight() {
        return screenHeight;
    }

    public void setResolution(int width, int height) {
        this.screenWidth = width;
        this.screenHeight = height;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        if (playerName != null && !playerName.isBlank()) {
            this.playerName = playerName.trim();
        }
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        if (language != null && !language.isBlank()) {
            this.language = language;
        }
    }
}
