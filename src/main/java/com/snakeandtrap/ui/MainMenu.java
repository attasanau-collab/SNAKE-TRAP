package com.snakeandtrap.ui;

import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameSettings;
import com.snakeandtrap.util.NetworkConfig;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Main Menu Screen (Part 3):
 * Fantasy Board Game theme with animated snakes, ladders, coins, dice background,
 * ornate SNAKE & TRAP logo, and all 7 functional menu buttons with hover animations.
 */
public class MainMenu {

    private final StackPane root;
    private AnimationTimer bgTimer;

    public MainMenu() {
        root = new StackPane();

        // Decorative animated Fantasy Canvas background (Snakes, Ladders, Coins, Dice)
        Canvas bgCanvas = new Canvas(1920, 1080);
        bgCanvas.setManaged(false);
        root.widthProperty().addListener((obs, o, n) -> bgCanvas.setWidth(n.doubleValue()));
        root.heightProperty().addListener((obs, o, n) -> bgCanvas.setHeight(n.doubleValue()));
        startBackgroundAnimation(bgCanvas);

        // Foreground Menu Layout
        VBox centerBox = new VBox(14);
        centerBox.setAlignment(Pos.CENTER);
        centerBox.setMaxWidth(540);
        centerBox.setPadding(new Insets(26, 36, 26, 36));
        centerBox.getStyleClass().add("panel-card");

        // Logo Emblem
        Label crest = new Label("✦  ◆  ✦");
        crest.setStyle("-fx-font-size: 22px; -fx-text-fill: #F5C542;");

        Label title = new Label(Constants.GAME_TITLE);
        title.getStyleClass().add("title-gold");

        Label tagline = new Label("เกมกระดานงู บันได การ์ด และกับดัก  •  เล่นหลายคนผ่าน LAN / Wi-Fi");
        tagline.getStyleClass().add("subtitle-label");

        VBox headerBox = new VBox(4, crest, title, tagline);
        headerBox.setAlignment(Pos.CENTER);
        headerBox.setPadding(new Insets(0, 0, 10, 0));

        // Required 7 Menu Buttons (Part 3) — Thai Default, zero broken emoji boxes
        Button playBtn = createMenuButton("▶  เริ่มเล่นทันที (PLAY)", "btn-gold");
        Button friendsBtn = createMenuButton("★  เล่นกับเพื่อนผ่าน LAN / Wi-Fi", "btn-emerald");
        Button createRoomBtn = createMenuButton("+  สร้างห้อง", "btn-primary");
        Button joinRoomBtn = createMenuButton("»  เข้าร่วมห้อง", "btn-primary");
        Button howToPlayBtn = createMenuButton("?  วิธีเล่น", "btn-primary");
        Button settingsBtn = createMenuButton("⚙  ตั้งค่า", "btn-primary");
        Button exitBtn = createMenuButton("✕  ออกจากเกม", "btn-danger");

        // Wire Actions
        playBtn.setOnAction(e -> {
            SoundManager.playClick();
            launchQuickMatch();
        });
        friendsBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            SceneManager.getInstance().showMultiplayerMenu();
        });
        createRoomBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            SceneManager.getInstance().showCreateRoomScreen();
        });
        joinRoomBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            SceneManager.getInstance().showJoinRoomScreen();
        });
        howToPlayBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            SceneManager.getInstance().showHowToPlayScreen();
        });
        settingsBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            SceneManager.getInstance().showSettingsScreen();
        });
        exitBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            ConnectionManager.getInstance().shutdownAll();
            Platform.exit();
        });

        HBox subRow = new HBox(12, howToPlayBtn, settingsBtn);
        subRow.setAlignment(Pos.CENTER);
        howToPlayBtn.setPrefWidth(214);
        settingsBtn.setPrefWidth(214);

        HBox roomRow = new HBox(12, createRoomBtn, joinRoomBtn);
        roomRow.setAlignment(Pos.CENTER);
        createRoomBtn.setPrefWidth(214);
        joinRoomBtn.setPrefWidth(214);

        Label footerInfo = new Label("LAN IP ของเครื่องนี้: " + NetworkConfig.getLocalLanAddress() + "  |  ภาษาไทย (ค่าเริ่มต้น)");
        footerInfo.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 12px;");
        VBox.setMargin(footerInfo, new Insets(8, 0, 0, 0));

        centerBox.getChildren().addAll(
                headerBox,
                playBtn,
                friendsBtn,
                roomRow,
                subRow,
                exitBtn,
                footerInfo
        );

        root.getChildren().addAll(bgCanvas, centerBox);
    }

    /**
     * Quick Match launches an embedded real TCP GameServer, creates a 4-player room,
     * adds 1 Bot rival right away so the player can either Start immediately or invite LAN friends!
     */
    private void launchQuickMatch() {
        try {
            stopBackground();
            ConnectionManager cm = ConnectionManager.getInstance();
            String playerName = GameSettings.getInstance().getPlayerName();
            cm.hostAndConnect(0, playerName); // ephemeral free port so it never collides
            cm.createRoom(playerName + "'s Quick Match", 4, true);
            // Add 1 rival bot after brief handshake so player can start or add more bots/friends
            new Thread(() -> {
                try {
                    Thread.sleep(250);
                    cm.addBot();
                    cm.setReady(true);
                } catch (InterruptedException ignored) {}
            }).start();
        } catch (Exception ex) {
            SceneManager.getInstance().showToast("Failed to start Quick Match: " + ex.getMessage(), true);
        }
    }

    private Button createMenuButton(String text, String styleClass) {
        Button btn = new Button(text);
        btn.getStyleClass().add(styleClass);
        btn.setPrefWidth(440);
        btn.setPrefHeight(46);
        SceneManager.addHoverAnimation(btn);
        return btn;
    }

    private void startBackgroundAnimation(Canvas canvas) {
        bgTimer = new AnimationTimer() {
            private double t = 0;

            @Override
            public void handle(long now) {
                t += 0.016;
                drawFantasyBackdrop(canvas, t);
            }
        };
        bgTimer.start();
    }

    private void stopBackground() {
        if (bgTimer != null) {
            bgTimer.stop();
        }
    }

    private void drawFantasyBackdrop(Canvas canvas, double t) {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;
        GraphicsContext gc = canvas.getGraphicsContext2D();

        // Rich deep navy-emerald gradient
        gc.setFill(new RadialGradient(0, 0, w * 0.5, h * 0.45, Math.max(w, h) * 0.75, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#1C3B3A")),
                new Stop(0.55, Color.web("#132238")),
                new Stop(1, Color.web("#0A101D"))));
        gc.fillRect(0, 0, w, h);

        // Subtle fantasy chessboard squares in background
        gc.setStroke(Color.web("#F5C542", 0.05));
        gc.setLineWidth(1);
        double grid = 76;
        for (double x = 0; x < w; x += grid) gc.strokeLine(x, 0, x, h);
        for (double y = 0; y < h; y += grid) gc.strokeLine(0, y, w, y);

        // Decorative stylized Ladder on the left
        gc.save();
        gc.setStroke(Color.web("#F5C542", 0.25));
        gc.setLineWidth(7);
        double lx1 = w * 0.11, ly1 = h * 0.85, lx2 = w * 0.20, ly2 = h * 0.18;
        gc.strokeLine(lx1, ly1, lx2, ly2);
        gc.strokeLine(lx1 + 42, ly1 + 6, lx2 + 42, ly2 + 6);
        gc.setLineWidth(5);
        for (int i = 1; i <= 8; i++) {
            double p = i / 9.0;
            double rx = lx1 + (lx2 - lx1) * p;
            double ry = ly1 + (ly2 - ly1) * p;
            gc.strokeLine(rx, ry, rx + 42, ry + 6);
        }
        gc.restore();

        // Decorative sinuous Serpent on the right
        gc.save();
        double sx = w * 0.84;
        double wave = Math.sin(t * 1.4) * 14;
        gc.setStroke(Color.web("#D94B4B", 0.30));
        gc.setLineWidth(18);
        gc.beginPath();
        gc.moveTo(sx, h * 0.16);
        gc.bezierCurveTo(sx - 95 + wave, h * 0.38, sx + 95 - wave, h * 0.62, sx - 25, h * 0.86);
        gc.stroke();
        gc.setStroke(Color.web("#F28C28", 0.45));
        gc.setLineWidth(6);
        gc.setLineDashes(16, 16);
        gc.beginPath();
        gc.moveTo(sx, h * 0.16);
        gc.bezierCurveTo(sx - 95 + wave, h * 0.38, sx + 95 - wave, h * 0.62, sx - 25, h * 0.86);
        gc.stroke();
        gc.setLineDashes(null);
        // Snake head
        gc.setFill(Color.web("#D94B4B", 0.55));
        gc.fillOval(sx - 18, h * 0.16 - 18, 36, 36);
        gc.setFill(Color.web("#F5C542"));
        gc.fillOval(sx - 8, h * 0.16 - 6, 6, 6);
        gc.fillOval(sx + 4, h * 0.16 - 6, 6, 6);
        gc.restore();

        // Floating Golden Coins
        double[][] coins = {{0.16, 0.28, 0}, {0.82, 0.78, 1.5}, {0.22, 0.72, 2.8}, {0.77, 0.26, 4.1}};
        for (double[] c : coins) {
            double cx = w * c[0];
            double cy = h * c[1] + Math.sin(t * 1.8 + c[2]) * 10;
            gc.setFill(Color.web("#F5C542", 0.28));
            gc.fillOval(cx - 22, cy - 22, 44, 44);
            gc.setStroke(Color.web("#F5C542", 0.6));
            gc.setLineWidth(2);
            gc.strokeOval(cx - 22, cy - 22, 44, 44);
            gc.setFill(Color.web("#FFF2A6", 0.7));
            gc.setFont(Font.font("Georgia", FontWeight.BOLD, 18));
            gc.fillText("$", cx - 5, cy + 6);
        }

        // Stylized Fantasy Dice (bottom left & top right)
        drawFloatingDie(gc, w * 0.12, h * 0.62 + Math.cos(t * 1.3) * 8, 52, 6);
        drawFloatingDie(gc, w * 0.86, h * 0.50 + Math.sin(t * 1.5) * 8, 48, 5);
    }

    private void drawFloatingDie(GraphicsContext gc, double cx, double cy, double size, int pips) {
        gc.save();
        gc.setFill(Color.web("#17243A", 0.78));
        gc.fillRoundRect(cx - size / 2, cy - size / 2, size, size, 12, 12);
        gc.setStroke(Color.web("#F5C542", 0.55));
        gc.setLineWidth(2);
        gc.strokeRoundRect(cx - size / 2, cy - size / 2, size, size, 12, 12);

        gc.setFill(Color.web("#F5C542", 0.85));
        double o = size * 0.26;
        double r = size * 0.11;
        if (pips == 5 || pips == 6) {
            gc.fillOval(cx - o - r / 2, cy - o - r / 2, r, r);
            gc.fillOval(cx + o - r / 2, cy - o - r / 2, r, r);
            gc.fillOval(cx - o - r / 2, cy + o - r / 2, r, r);
            gc.fillOval(cx + o - r / 2, cy + o - r / 2, r, r);
        }
        if (pips == 5) {
            gc.fillOval(cx - r / 2, cy - r / 2, r, r);
        } else if (pips == 6) {
            gc.fillOval(cx - o - r / 2, cy - r / 2, r, r);
            gc.fillOval(cx + o - r / 2, cy - r / 2, r, r);
        }
        gc.restore();
    }

    public Parent getRoot() {
        return root;
    }
}
