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
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.Random;

/**
 * AAA Illuminated Fantasy Title Screen:
 * Full-bleed 60 FPS atmospheric canvas with rotating golden astrolabe rings,
 * floating firefly embers, stylized serpent & golden ladder artwork,
 * and a sleek Obsidian-Glass hero launcher dock.
 */
public class MainMenu {

    private final StackPane root;
    private AnimationTimer bgTimer;
    private final double[][] embers = new double[42][5]; // x, y, vx, vy, size

    public MainMenu() {
        root = new StackPane();
        Random rnd = new Random(77);
        for (int i = 0; i < embers.length; i++) {
            embers[i][0] = rnd.nextDouble();
            embers[i][1] = rnd.nextDouble();
            embers[i][2] = (rnd.nextDouble() - 0.5) * 0.015;
            embers[i][3] = -0.012 - rnd.nextDouble() * 0.022;
            embers[i][4] = 2.0 + rnd.nextDouble() * 4.0;
        }

        // Full-bleed animated background canvas
        Canvas bgCanvas = new Canvas(1366, 768);
        bgCanvas.setManaged(false);
        root.widthProperty().addListener((obs, o, n) -> bgCanvas.setWidth(n.doubleValue()));
        root.heightProperty().addListener((obs, o, n) -> bgCanvas.setHeight(n.doubleValue()));
        startBackgroundAnimation(bgCanvas);

        // Foreground Hero Composition
        VBox heroContainer = new VBox(22);
        heroContainer.setAlignment(Pos.CENTER);
        heroContainer.setPadding(new Insets(28));

        // 1. Grand Embossed Emblem & Title (Floating cleanly over the astrolabe!)
        VBox titleBlock = new VBox(6);
        titleBlock.setAlignment(Pos.CENTER);

        Label superTag = new Label("✦  ROYAL FANTASY TABLETOP  ✦");
        superTag.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #F5C542; -fx-letter-spacing: 3px;");

        Label title = new Label(Constants.GAME_TITLE);
        title.getStyleClass().add("title-gold");

        Label tagline = new Label("เกมกระดาน 3D งู บันได การ์ด 25 ใบ และกับดักลับ  •  LAN / Wi-Fi Multiplayer");
        tagline.setStyle("-fx-font-size: 15px; -fx-text-fill: #E2E8F0; -fx-font-weight: bold;");

        titleBlock.getChildren().addAll(superTag, title, tagline);

        // 2. Frosted Obsidian-Glass Action Deck
        VBox menuDeck = new VBox(14);
        menuDeck.setAlignment(Pos.CENTER);
        menuDeck.setMaxWidth(560);
        menuDeck.setPadding(new Insets(24, 30, 22, 30));
        menuDeck.getStyleClass().add("panel-card");

        // Primary Hero CTAs
        Button playBtn = makeButton("▶   เริ่มเล่นทันที (QUICK MATCH)", "btn-gold", 500, 52);
        playBtn.setStyle("-fx-font-size: 17px;");

        Button friendsBtn = makeButton("★   เล่นกับเพื่อนผ่าน LAN / WI-FI", "btn-emerald", 500, 48);
        friendsBtn.setStyle("-fx-font-size: 15.5px;");

        // Secondary 2x2 Action Grid
        Button createRoomBtn = makeButton("+  สร้างห้องเกม", "btn-primary", 243, 44);
        Button joinRoomBtn = makeButton("»  เข้าร่วมห้อง", "btn-primary", 243, 44);
        HBox roomRow = new HBox(14, createRoomBtn, joinRoomBtn);
        roomRow.setAlignment(Pos.CENTER);

        Button howToPlayBtn = makeButton("?  วิธีเล่น & กติกา", "btn-primary", 243, 44);
        Button settingsBtn = makeButton("⚙  ตั้งค่าเกม", "btn-primary", 243, 44);
        HBox utilRow = new HBox(14, howToPlayBtn, settingsBtn);
        utilRow.setAlignment(Pos.CENTER);

        // Subtle Footer Row: LAN IP Pill + Exit Button
        HBox bottomRow = new HBox(14);
        bottomRow.setAlignment(Pos.CENTER);
        bottomRow.setPadding(new Insets(6, 0, 0, 0));

        Label lanPill = new Label("LAN IP: " + NetworkConfig.getLocalLanAddress() + "  •  Java 21 + 3D");
        lanPill.setStyle("-fx-background-color: rgba(8, 14, 26, 0.85); -fx-text-fill: #94A3B8; "
                + "-fx-font-size: 12px; -fx-padding: 7 14; -fx-background-radius: 10; "
                + "-fx-border-color: rgba(148, 163, 184, 0.25); -fx-border-radius: 10;");

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button exitBtn = makeButton("✕  ออกจากเกม", "btn-danger", 145, 36);
        bottomRow.getChildren().addAll(lanPill, sp, exitBtn);

        // Wire Actions
        playBtn.setOnAction(e -> { SoundManager.playClick(); launchQuickMatch(); });
        friendsBtn.setOnAction(e -> { SoundManager.playClick(); stopBackground(); SceneManager.getInstance().showMultiplayerMenu(); });
        createRoomBtn.setOnAction(e -> { SoundManager.playClick(); stopBackground(); SceneManager.getInstance().showCreateRoomScreen(); });
        joinRoomBtn.setOnAction(e -> { SoundManager.playClick(); stopBackground(); SceneManager.getInstance().showJoinRoomScreen(); });
        howToPlayBtn.setOnAction(e -> { SoundManager.playClick(); stopBackground(); SceneManager.getInstance().showHowToPlayScreen(); });
        settingsBtn.setOnAction(e -> { SoundManager.playClick(); stopBackground(); SceneManager.getInstance().showSettingsScreen(); });
        exitBtn.setOnAction(e -> {
            SoundManager.playClick();
            stopBackground();
            ConnectionManager.getInstance().shutdownAll();
            Platform.exit();
        });

        menuDeck.getChildren().addAll(playBtn, friendsBtn, roomRow, utilRow, bottomRow);
        heroContainer.getChildren().addAll(titleBlock, menuDeck);

        root.getChildren().addAll(bgCanvas, heroContainer);
    }

    private Button makeButton(String text, String cls, double w, double h) {
        Button b = new Button(text);
        b.getStyleClass().add(cls);
        b.setPrefWidth(w);
        b.setPrefHeight(h);
        SceneManager.addHoverAnimation(b);
        return b;
    }

    private void launchQuickMatch() {
        try {
            stopBackground();
            ConnectionManager cm = ConnectionManager.getInstance();
            String playerName = GameSettings.getInstance().getPlayerName();
            cm.hostAndConnect(0, playerName);
            cm.createRoom("ห้องด่วนของ " + playerName, 4, true);
            new Thread(() -> {
                try {
                    Thread.sleep(250);
                    cm.addBot();
                    cm.setReady(true);
                } catch (InterruptedException ignored) {}
            }).start();
        } catch (Exception ex) {
            SceneManager.getInstance().showToast("เริ่มเกมไม่สำเร็จ: " + ex.getMessage(), true);
        }
    }

    private void startBackgroundAnimation(Canvas canvas) {
        bgTimer = new AnimationTimer() {
            private long last = 0;
            private double t = 0;

            @Override
            public void handle(long now) {
                if (last == 0) last = now;
                double dt = Math.min(0.05, (now - last) / 1_000_000_000.0);
                last = now;
                t += dt;
                drawBackdrop(canvas, t, dt);
            }
        };
        bgTimer.start();
    }

    private void stopBackground() {
        if (bgTimer != null) bgTimer.stop();
    }

    private void drawBackdrop(Canvas canvas, double t, double dt) {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;
        GraphicsContext gc = canvas.getGraphicsContext2D();

        // 1. Deep Royal Obsidian-Emerald Radial Spotlight
        gc.setFill(new RadialGradient(0, 0, w * 0.5, h * 0.34, Math.max(w, h) * 0.72, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#194542")),
                new Stop(0.42, Color.web("#0D2136")),
                new Stop(1, Color.web("#050912"))));
        gc.fillRect(0, 0, w, h);

        // 2. Rotating Golden Astrolabe / Magic Compass behind Title
        gc.save();
        gc.translate(w * 0.5, h * 0.44);
        gc.rotate(t * 6.0);
        gc.setStroke(Color.web("#F5C542", 0.14));
        gc.setLineWidth(2.0);
        double r1 = Math.min(w, h) * 0.40;
        double r2 = Math.min(w, h) * 0.32;
        gc.strokeOval(-r1, -r1, r1 * 2, r1 * 2);
        gc.setLineDashes(14, 14);
        gc.strokeOval(-r2, -r2, r2 * 2, r2 * 2);
        gc.setLineDashes(null);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            gc.strokeLine(Math.cos(a) * r2, Math.sin(a) * r2, Math.cos(a) * r1, Math.sin(a) * r1);
        }
        gc.restore();

        // 3. Stylized Golden Ladder (Left Flank) & Crimson-Gold Serpent (Right Flank)
        gc.save();
        gc.setStroke(Color.web("#F5C542", 0.22));
        gc.setLineWidth(7);
        double lx1 = w * 0.08, ly1 = h * 0.88, lx2 = w * 0.18, ly2 = h * 0.14;
        gc.strokeLine(lx1, ly1, lx2, ly2);
        gc.strokeLine(lx1 + 46, ly1 + 6, lx2 + 46, ly2 + 6);
        gc.setLineWidth(5);
        for (int i = 1; i <= 9; i++) {
            double p = i / 10.0;
            double rx = lx1 + (lx2 - lx1) * p;
            double ry = ly1 + (ly2 - ly1) * p;
            gc.strokeLine(rx, ry, rx + 46, ry + 6);
        }

        double sx = w * 0.87;
        double wave = Math.sin(t * 1.6) * 16;
        gc.setStroke(Color.web("#DC2626", 0.28));
        gc.setLineWidth(20);
        gc.beginPath();
        gc.moveTo(sx, h * 0.15);
        gc.bezierCurveTo(sx - 105 + wave, h * 0.38, sx + 95 - wave, h * 0.64, sx - 25, h * 0.88);
        gc.stroke();
        gc.setStroke(Color.web("#F5C542", 0.42));
        gc.setLineWidth(5);
        gc.setLineDashes(16, 16);
        gc.beginPath();
        gc.moveTo(sx, h * 0.15);
        gc.bezierCurveTo(sx - 105 + wave, h * 0.38, sx + 95 - wave, h * 0.64, sx - 25, h * 0.88);
        gc.stroke();
        gc.setLineDashes(null);
        gc.restore();

        // 4. Floating Golden Firefly Dust Motes
        for (double[] e : embers) {
            e[0] += e[2] * dt;
            e[1] += e[3] * dt;
            if (e[1] < -0.02) { e[1] = 1.02; e[0] = (e[0] + 0.37) % 1.0; }
            if (e[0] < 0) e[0] += 1.0;
            if (e[0] > 1) e[0] -= 1.0;
            double px = e[0] * w;
            double py = e[1] * h;
            double sz = e[4];
            double alpha = 0.25 + 0.35 * Math.sin(t * 2.5 + e[0] * 10);
            gc.setFill(Color.web("#F5C542", Math.max(0.08, alpha)));
            gc.fillOval(px - sz / 2, py - sz / 2, sz, sz);
        }
    }

    public Parent getRoot() {
        return root;
    }
}
