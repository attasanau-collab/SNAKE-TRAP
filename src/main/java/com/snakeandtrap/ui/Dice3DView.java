package com.snakeandtrap.ui;

import com.snakeandtrap.util.GameSettings;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.Random;

/**
 * True JavaFX 3D Cube Dice widget using SubScene, PerspectiveCamera, solid inner Box,
 * and 6 high-contrast textured golden-pip faces with smooth multi-axis 3D tumble animation!
 */
public class Dice3DView extends StackPane {

    private static final double CUBE_SIZE = 54.0;
    private static final double HALF = CUBE_SIZE / 2.0;

    private final Group diceCube = new Group();
    private final Rotate rotateX = new Rotate(14, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(-18, Rotate.Y_AXIS);
    private final Rotate rotateZ = new Rotate(0, Rotate.Z_AXIS);
    private final Random random = new Random();
    private Timeline rollTimeline;
    private int currentFace = 1;

    public Dice3DView(double viewportSize) {
        setPrefSize(viewportSize, viewportSize);
        setMinSize(viewportSize, viewportSize);
        setMaxSize(viewportSize, viewportSize);
        setAlignment(Pos.CENTER);

        setStyle("-fx-background-color: radial-gradient(center 50% 50%, radius 55%, rgba(245, 197, 66, 0.22), rgba(16, 24, 39, 0.92)); "
                + "-fx-background-radius: 14; -fx-border-color: rgba(245, 197, 66, 0.55); "
                + "-fx-border-width: 1.5; -fx-border-radius: 14;");

        if (Platform.isSupported(ConditionalFeature.SCENE3D)) {
            build3DDiceSubScene(viewportSize);
        } else {
            // Graceful fallback if GPU 3D is unavailable
            Canvas fallback = new Canvas(viewportSize - 8, viewportSize - 8);
            drawFaceOnCanvas(fallback.getGraphicsContext2D(), fallback.getWidth(), 1);
            getChildren().add(fallback);
        }
    }

    private void build3DDiceSubScene(double viewportSize) {
        // Solid metallic navy-gold inner cube so seams never leak light
        Box core = new Box(CUBE_SIZE - 1.2, CUBE_SIZE - 1.2, CUBE_SIZE - 1.2);
        PhongMaterial mat = new PhongMaterial(Color.web("#162338"));
        mat.setSpecularColor(Color.web("#F5C542"));
        core.setMaterial(mat);
        diceCube.getChildren().add(core);

        // Attach 6 crisp painted faces (opposite faces sum to 7: 1-6, 2-5, 3-4)
        diceCube.getChildren().addAll(
                createFace(1, 0, 0, -HALF, 0, 0),       // Front  (-Z)
                createFace(6, 0, 0, HALF, 0, 180),      // Back   (+Z)
                createFace(2, HALF, 0, 0, 0, -90),      // Right  (+X)
                createFace(5, -HALF, 0, 0, 0, 90),      // Left   (-X)
                createFace(3, 0, -HALF, 0, -90, 0),     // Top    (-Y)
                createFace(4, 0, HALF, 0, 90, 0)        // Bottom (+Y)
        );

        diceCube.getTransforms().addAll(rotateX, rotateY, rotateZ);

        // Lighting for genuine 3D metallic sheen
        PointLight keyLight = new PointLight(Color.web("#FFF8DC"));
        keyLight.setTranslateX(-90);
        keyLight.setTranslateY(-90);
        keyLight.setTranslateZ(-180);

        AmbientLight ambient = new AmbientLight(Color.web("#8CA4C8"));

        Group world = new Group(diceCube, keyLight, ambient);

        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(34);
        camera.setNearClip(0.1);
        camera.setFarClip(1000.0);
        camera.setTranslateZ(-175);

        SubScene subScene = new SubScene(world, viewportSize - 4, viewportSize - 4, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.TRANSPARENT);
        subScene.setCamera(camera);

        getChildren().add(subScene);
        snapToFace(1);
    }

    private Node createFace(int value, double tx, double ty, double tz, double rx, double ry) {
        Image tex = renderFaceTexture(value, 128);
        ImageView iv = new ImageView(tex);
        iv.setFitWidth(CUBE_SIZE);
        iv.setFitHeight(CUBE_SIZE);
        // Center the ImageView at local origin (0,0,0) before applying 3D orientation
        iv.setTranslateX(-HALF);
        iv.setTranslateY(-HALF);

        Group holder = new Group(iv);
        holder.setTranslateX(tx);
        holder.setTranslateY(ty);
        holder.setTranslateZ(tz);
        if (rx != 0) holder.getTransforms().add(new Rotate(rx, Rotate.X_AXIS));
        if (ry != 0) holder.getTransforms().add(new Rotate(ry, Rotate.Y_AXIS));
        return holder;
    }

    /**
     * Triggers a realistic multi-axis 3D tumble animation landing smoothly on the authoritative face (1..6).
     */
    public void rollToFace(int faceValue) {
        int clamped = Math.max(1, Math.min(6, faceValue));
        this.currentFace = clamped;

        if (!GameSettings.getInstance().isAnimationsEnabled()) {
            snapToFace(clamped);
            return;
        }

        if (rollTimeline != null) {
            rollTimeline.stop();
        }

        double[] target = targetAnglesForFace(clamped);
        // Add full 360-degree spins so the die energetically tumbles in 3D space!
        double spinX = target[0] + (2 + random.nextInt(2)) * 360.0;
        double spinY = target[1] + (2 + random.nextInt(2)) * 360.0;
        double spinZ = 360.0;

        double durationMs = 720.0 / Math.max(0.5, GameSettings.getInstance().getAnimationSpeed());

        rollTimeline = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(rotateX.angleProperty(), rotateX.getAngle()),
                        new KeyValue(rotateY.angleProperty(), rotateY.getAngle()),
                        new KeyValue(rotateZ.angleProperty(), 0),
                        new KeyValue(diceCube.scaleXProperty(), 1.0),
                        new KeyValue(diceCube.scaleYProperty(), 1.0),
                        new KeyValue(diceCube.scaleZProperty(), 1.0)
                ),
                new KeyFrame(Duration.millis(durationMs * 0.45),
                        new KeyValue(diceCube.scaleXProperty(), 1.24, Interpolator.EASE_OUT),
                        new KeyValue(diceCube.scaleYProperty(), 1.24, Interpolator.EASE_OUT),
                        new KeyValue(diceCube.scaleZProperty(), 1.24, Interpolator.EASE_OUT)
                ),
                new KeyFrame(Duration.millis(durationMs),
                        new KeyValue(rotateX.angleProperty(), spinX, Interpolator.EASE_OUT),
                        new KeyValue(rotateY.angleProperty(), spinY, Interpolator.EASE_OUT),
                        new KeyValue(rotateZ.angleProperty(), spinZ, Interpolator.EASE_OUT),
                        new KeyValue(diceCube.scaleXProperty(), 1.0, Interpolator.EASE_IN),
                        new KeyValue(diceCube.scaleYProperty(), 1.0, Interpolator.EASE_IN),
                        new KeyValue(diceCube.scaleZProperty(), 1.0, Interpolator.EASE_IN)
                )
        );
        rollTimeline.setOnFinished(e -> snapToFace(clamped));
        rollTimeline.play();
    }

    /**
     * Immediately starts an energetic 3D spin while waiting for Server response.
     */
    public void startSpinPreview() {
        rollToFace(random.nextInt(6) + 1);
    }

    public void snapToFace(int faceValue) {
        int clamped = Math.max(1, Math.min(6, faceValue));
        this.currentFace = clamped;
        double[] angles = targetAnglesForFace(clamped);
        rotateX.setAngle(angles[0]);
        rotateY.setAngle(angles[1]);
        rotateZ.setAngle(0);
    }

    /**
     * Returns (rotX, rotY) that brings the requested face straight toward the viewer,
     * with a subtle isometric tilt (+11°, -13°) so 3D depth edges always remain visible!
     */
    private double[] targetAnglesForFace(int face) {
        double tiltX = 11.0;
        double tiltY = -13.0;
        return switch (face) {
            case 1 -> new double[]{tiltX, tiltY};              // Front
            case 2 -> new double[]{tiltX, 90.0 + tiltY};       // Right -> Front
            case 3 -> new double[]{90.0 + tiltX, tiltY};       // Top   -> Front
            case 4 -> new double[]{-90.0 + tiltX, tiltY};      // Bottom-> Front
            case 5 -> new double[]{tiltX, -90.0 + tiltY};      // Left  -> Front
            default -> new double[]{tiltX, 180.0 + tiltY};     // Back  -> Front (6)
        };
    }

    private Image renderFaceTexture(int value, int px) {
        Canvas c = new Canvas(px, px);
        drawFaceOnCanvas(c.getGraphicsContext2D(), px, value);
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return c.snapshot(params, new WritableImage(px, px));
    }

    private void drawFaceOnCanvas(GraphicsContext gc, double s, int value) {
        // Beveled Royal Navy & Gold fantasy die face
        gc.setFill(Color.web("#182842"));
        gc.fillRect(0, 0, s, s);

        // Inner bevel panel
        gc.setFill(Color.web("#203556"));
        gc.fillRoundRect(s * 0.08, s * 0.08, s * 0.84, s * 0.84, s * 0.16, s * 0.16);

        // Metallic gold outer border
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(s * 0.055);
        gc.strokeRoundRect(s * 0.05, s * 0.05, s * 0.90, s * 0.90, s * 0.16, s * 0.16);

        double c = s / 2.0;
        double o = s * 0.25;
        double d = s * 0.175;

        // Pips with crimson highlight on face 1 and radiant gold on faces 2-6
        Color pipColor = (value == 1) ? Color.web("#F28C28") : Color.web("#F5C542");
        switch (value) {
            case 1 -> drawPip(gc, c, c, d * 1.25, pipColor);
            case 2 -> { drawPip(gc, c - o, c - o, d, pipColor); drawPip(gc, c + o, c + o, d, pipColor); }
            case 3 -> { drawPip(gc, c - o, c - o, d, pipColor); drawPip(gc, c, c, d, pipColor); drawPip(gc, c + o, c + o, d, pipColor); }
            case 4 -> {
                drawPip(gc, c - o, c - o, d, pipColor); drawPip(gc, c + o, c - o, d, pipColor);
                drawPip(gc, c - o, c + o, d, pipColor); drawPip(gc, c + o, c + o, d, pipColor);
            }
            case 5 -> {
                drawPip(gc, c - o, c - o, d, pipColor); drawPip(gc, c + o, c - o, d, pipColor);
                drawPip(gc, c, c, d, pipColor);
                drawPip(gc, c - o, c + o, d, pipColor); drawPip(gc, c + o, c + o, d, pipColor);
            }
            default -> {
                drawPip(gc, c - o, c - o, d, pipColor); drawPip(gc, c + o, c - o, d, pipColor);
                drawPip(gc, c - o, c, d, pipColor);     drawPip(gc, c + o, c, d, pipColor);
                drawPip(gc, c - o, c + o, d, pipColor); drawPip(gc, c + o, c + o, d, pipColor);
            }
        }
    }

    private void drawPip(GraphicsContext gc, double cx, double cy, double d, Color fill) {
        gc.setFill(Color.rgb(0, 0, 0, 0.45));
        gc.fillOval(cx - d / 2 + 2, cy - d / 2 + 3, d, d);
        gc.setFill(fill);
        gc.fillOval(cx - d / 2, cy - d / 2, d, d);
        gc.setFill(Color.web("#FFFBEB", 0.55));
        gc.fillOval(cx - d * 0.28, cy - d * 0.28, d * 0.34, d * 0.34);
    }

    public int getCurrentFace() {
        return currentFace;
    }
}
