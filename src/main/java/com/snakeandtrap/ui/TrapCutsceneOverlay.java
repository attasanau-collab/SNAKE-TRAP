package com.snakeandtrap.ui;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.util.GameSettings;
import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Epic Full-Screen Cinematic Cutscene Overlay for:
 * 1. Placing a Secret Trap ("วางกับดักลับสำเร็จ!") — Spinning arcane magic circle + gold/crimson ember burst + slamming card
 * 2. Triggering a Trap ("กับดักทำงาน!!") — Dramatic screen shake + shockwaves + elemental particle explosion + revealed trap card!
 */
public class TrapCutsceneOverlay extends StackPane {

    public enum Mode {
        TRAP_PLACED,
        TRAP_TRIGGERED
    }

    private static class Particle {
        double x, y, vx, vy, size, life, maxLife;
        Color color;
    }

    private final Canvas fxCanvas = new Canvas(1366, 768);
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();
    private AnimationTimer fxTimer;
    private double elapsed = 0;
    private final Mode mode;
    private final Color primaryFx;
    private final Color secondaryFx;

    public static void play(Mode mode, Card card, String headline, String detailText) {
        if (!GameSettings.getInstance().isAnimationsEnabled()) return;
        TrapCutsceneOverlay overlay = new TrapCutsceneOverlay(mode, card, headline, detailText);
        SceneManager.getInstance().showModalOverlay(overlay);
        overlay.startAnimation();
    }

    private TrapCutsceneOverlay(Mode mode, Card card, String headline, String detailText) {
        this.mode = mode;
        this.primaryFx = resolvePrimaryColor(mode, card);
        this.secondaryFx = resolveSecondaryColor(mode, card);

        setStyle("-fx-background-color: rgba(6, 10, 20, 0.72);");
        setAlignment(Pos.CENTER);

        fxCanvas.setManaged(false);
        widthProperty().addListener((o, oldV, newV) -> fxCanvas.setWidth(newV.doubleValue()));
        heightProperty().addListener((o, oldV, newV) -> fxCanvas.setHeight(newV.doubleValue()));

        // Center Dramatic Presentation Stack
        VBox centerStage = new VBox(14);
        centerStage.setAlignment(Pos.CENTER);
        centerStage.setMaxWidth(680);
        centerStage.setPadding(new Insets(24));

        // Glowing Slash Title Banner
        Label titleLbl = new Label(headline);
        titleLbl.setStyle("-fx-font-size: 34px; -fx-font-weight: bold; -fx-text-fill: "
                + (mode == Mode.TRAP_TRIGGERED ? "#FEF08A" : "#F5C542")
                + "; -fx-effect: dropshadow(gaussian, " + toHex(primaryFx) + ", 26, 0.75, 0, 0);");

        // Large Dramatic Card Visual
        StackPane cardHolder = new StackPane();
        if (card != null) {
            CardView bigCard = new CardView(card, CardView.Size.PREVIEW, true);
            bigCard.setSelected(true, mode == Mode.TRAP_TRIGGERED ? "ACTIVATED!" : "HIDDEN TRAP");
            cardHolder.getChildren().add(bigCard);
        }

        // Detail Banner
        Label detailLbl = new Label(detailText);
        detailLbl.setWrapText(true);
        detailLbl.setAlignment(Pos.CENTER);
        detailLbl.setMaxWidth(640);
        detailLbl.setStyle("-fx-background-color: rgba(15, 23, 42, 0.92); -fx-text-fill: #FFFFFF; "
                + "-fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 10 24; -fx-background-radius: 18; "
                + "-fx-border-color: " + toHex(primaryFx) + "; -fx-border-width: 2; -fx-border-radius: 18;");

        Label skipHint = new Label("(คลิกที่ใดก็ได้เพื่อข้าม)");
        skipHint.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11.5px;");

        centerStage.getChildren().addAll(titleLbl, cardHolder, detailLbl, skipHint);
        getChildren().addAll(fxCanvas, centerStage);

        // Allow instant click-to-skip
        setOnMouseClicked(e -> dismiss());

        // Entrance Slam + Screen Shake Animation on centerStage
        centerStage.setScaleX(0.35);
        centerStage.setScaleY(0.35);
        centerStage.setOpacity(0);

        ScaleTransition slam = new ScaleTransition(Duration.millis(240), centerStage);
        slam.setToX(1.06);
        slam.setToY(1.06);
        slam.setInterpolator(Interpolator.EASE_OUT);

        ScaleTransition settle = new ScaleTransition(Duration.millis(120), centerStage);
        settle.setToX(1.0);
        settle.setToY(1.0);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), centerStage);
        fadeIn.setToValue(1.0);

        SequentialTransition cardEntrance = new SequentialTransition(slam, settle);
        ParallelTransition enter = new ParallelTransition(cardEntrance, fadeIn);
        enter.play();

        // Dramatic screen shake when a Trap is Triggered!
        if (mode == Mode.TRAP_TRIGGERED) {
            Timeline shake = new Timeline(
                    new KeyFrame(Duration.millis(0), new KeyValue(centerStage.translateXProperty(), 0)),
                    new KeyFrame(Duration.millis(45), new KeyValue(centerStage.translateXProperty(), -14)),
                    new KeyFrame(Duration.millis(90), new KeyValue(centerStage.translateXProperty(), 14)),
                    new KeyFrame(Duration.millis(135), new KeyValue(centerStage.translateXProperty(), -10)),
                    new KeyFrame(Duration.millis(180), new KeyValue(centerStage.translateXProperty(), 10)),
                    new KeyFrame(Duration.millis(225), new KeyValue(centerStage.translateXProperty(), -5)),
                    new KeyFrame(Duration.millis(270), new KeyValue(centerStage.translateXProperty(), 0))
            );
            shake.setDelay(Duration.millis(120));
            shake.play();
        }
    }

    private void startAnimation() {
        spawnInitialBurst();
        fxTimer = new AnimationTimer() {
            private long last = 0;

            @Override
            public void handle(long now) {
                if (last == 0) last = now;
                double dt = Math.min(0.05, (now - last) / 1_000_000_000.0);
                last = now;
                elapsed += dt;
                renderFx(dt);
            }
        };
        fxTimer.start();

        double holdSeconds = (mode == Mode.TRAP_TRIGGERED) ? 2.15 : 1.65;
        PauseTransition hold = new PauseTransition(Duration.seconds(holdSeconds));
        hold.setOnFinished(e -> {
            FadeTransition fadeOut = new FadeTransition(Duration.millis(260), this);
            fadeOut.setToValue(0);
            fadeOut.setOnFinished(ev -> dismiss());
            fadeOut.play();
        });
        hold.play();
    }

    private void spawnInitialBurst() {
        double w = Math.max(1200, getWidth());
        double h = Math.max(700, getHeight());
        double cx = w / 2.0;
        double cy = h / 2.0;

        int count = (mode == Mode.TRAP_TRIGGERED) ? 95 : 65;
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            double angle = random.nextDouble() * Math.PI * 2.0;
            double speed = (mode == Mode.TRAP_TRIGGERED ? 160 : 95) + random.nextDouble() * 340;
            p.x = cx + (random.nextDouble() - 0.5) * 40;
            p.y = cy + (random.nextDouble() - 0.5) * 40;
            p.vx = Math.cos(angle) * speed;
            p.vy = Math.sin(angle) * speed;
            p.size = 3.5 + random.nextDouble() * 7.5;
            p.maxLife = 0.7 + random.nextDouble() * 1.1;
            p.life = p.maxLife;
            p.color = (i % 2 == 0) ? primaryFx : secondaryFx;
            particles.add(p);
        }
    }

    private void renderFx(double dt) {
        double w = fxCanvas.getWidth();
        double h = fxCanvas.getHeight();
        if (w <= 0 || h <= 0) return;
        double cx = w / 2.0;
        double cy = h / 2.0;

        GraphicsContext gc = fxCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        // 1. Radiant Energy Aura Backdrop
        double pulse = 0.55 + 0.15 * Math.sin(elapsed * 8.0);
        gc.setFill(new RadialGradient(0, 0, cx, cy, Math.min(w, h) * 0.52, false, CycleMethod.NO_CYCLE,
                new Stop(0, primaryFx.deriveColor(0, 1, 1, 0.36 * pulse)),
                new Stop(0.55, secondaryFx.deriveColor(0, 1, 1, 0.14)),
                new Stop(1, Color.TRANSPARENT)));
        gc.fillRect(0, 0, w, h);

        // 2. Spinning Arcane Magic Circle / Shockwave Rings
        gc.save();
        gc.translate(cx, cy);
        gc.rotate(elapsed * (mode == Mode.TRAP_TRIGGERED ? 95 : 55));

        double rOuter = 235 + Math.sin(elapsed * 5) * 8;
        double rInner = 185;
        gc.setStroke(primaryFx.deriveColor(0, 1, 1, 0.75));
        gc.setLineWidth(3.0);
        gc.strokeOval(-rOuter, -rOuter, rOuter * 2, rOuter * 2);

        gc.setStroke(secondaryFx.deriveColor(0, 1, 1, 0.65));
        gc.setLineWidth(2.0);
        gc.setLineDashes(16, 10);
        gc.strokeOval(-rInner, -rInner, rInner * 2, rInner * 2);
        gc.setLineDashes(null);

        // 8-point arcane rune star lines
        gc.setStroke(primaryFx.deriveColor(0, 1, 1, 0.38));
        gc.setLineWidth(1.8);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            gc.strokeLine(Math.cos(a) * rInner, Math.sin(a) * rInner,
                    Math.cos(a) * (rOuter + 24), Math.sin(a) * (rOuter + 24));
        }
        gc.restore();

        // 3. Expanding Shockwave Ring on entry
        if (elapsed < 0.75) {
            double p = elapsed / 0.75;
            double sr = 60 + p * 460;
            gc.setStroke(secondaryFx.deriveColor(0, 1, 1, (1.0 - p) * 0.85));
            gc.setLineWidth(7.0 * (1.0 - p) + 1.0);
            gc.strokeOval(cx - sr, cy - sr, sr * 2, sr * 2);
        }

        // 4. Speed Slash Rays for Trap Triggered
        if (mode == Mode.TRAP_TRIGGERED && elapsed < 0.55) {
            double alpha = (1.0 - elapsed / 0.55) * 0.75;
            gc.setStroke(Color.web("#FEF08A", alpha));
            gc.setLineWidth(4.0);
            gc.strokeLine(cx - 460, cy - 180, cx + 460, cy + 180);
            gc.strokeLine(cx + 460, cy - 180, cx - 460, cy + 180);
        }

        // 5. Update & Draw Glowing Particles
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle pt = particles.get(i);
            pt.life -= dt;
            if (pt.life <= 0) {
                particles.remove(i);
                continue;
            }
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            pt.vx *= 0.96;
            pt.vy *= 0.96;
            double a = Math.max(0, pt.life / pt.maxLife);
            gc.setFill(pt.color.deriveColor(0, 1, 1, a));
            gc.fillOval(pt.x - pt.size / 2, pt.y - pt.size / 2, pt.size, pt.size);
        }
    }

    private void dismiss() {
        if (fxTimer != null) {
            fxTimer.stop();
            fxTimer = null;
        }
        SceneManager.getInstance().closeModalOverlay(this);
    }

    private static Color resolvePrimaryColor(Mode mode, Card card) {
        if (mode == Mode.TRAP_PLACED) return Color.web("#F28C28");
        if (card == null) return Color.web("#EF4444");
        return switch (card.getAbilityKey()) {
            case "ICE_TRAP", "SLIPPERY_GROUND" -> Color.web("#38BDF8");
            case "STORM" -> Color.web("#60A5FA");
            case "CURSE", "SWAP_POSITION" -> Color.web("#A855F7");
            case "COIN_THEFT" -> Color.web("#F5C542");
            default -> Color.web("#EF4444");
        };
    }

    private static Color resolveSecondaryColor(Mode mode, Card card) {
        if (mode == Mode.TRAP_PLACED) return Color.web("#F5C542");
        if (card != null && ("ICE_TRAP".equals(card.getAbilityKey()) || "STORM".equals(card.getAbilityKey()))) {
            return Color.web("#E0F2FE");
        }
        return Color.web("#F5C542");
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X",
                (int) (c.getRed() * 255), (int) (c.getGreen() * 255), (int) (c.getBlue() * 255));
    }
}
