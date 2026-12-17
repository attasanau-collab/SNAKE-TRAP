package com.snakeandtrap.ui;

import com.snakeandtrap.game.GameBoard;
import com.snakeandtrap.model.*;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameSettings;
import javafx.animation.AnimationTimer;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.*;
import java.util.function.IntConsumer;

/**
 * Interactive 360-Degree Orbitable 3D Fantasy Board Renderer:
 * - Drag mouse anywhere on the board to freely rotate 360° (Yaw) & tilt (Pitch)
 * - Smooth animated Reset View returning cleanly to default hero angle
 * - True camera-space depth sorting for 3D board slab walls, 100 tiles, and 3D standing pawns
 * - Step-by-step tile hopping animation (never skips tiles!)
 * - Exact rotated 3D inverse ray-picking so Trap Placement clicks work at ANY angle
 */
public class BoardCanvas extends Canvas {

    private static final double DEFAULT_YAW = 0.0;
    private static final double DEFAULT_PITCH = 34.0;
    private static final double CAM_DIST = 16.5;

    private GameState currentState;
    private String localPlayerId;
    private boolean trapPlacementMode = false;
    private int hoveredTile = -1;
    private IntConsumer onTileClicked;

    // Interactive 3D Orbit Camera State
    private double yawDeg = DEFAULT_YAW;
    private double pitchDeg = DEFAULT_PITCH;
    private boolean resettingCamera = false;
    private double pressX, pressY, lastDragX, lastDragY;
    private boolean wasDragged = false;

    private static class TokenAnimState {
        int currentTile;
        int targetTile;
        double stepProgress = 1.0;
        final Deque<Integer> pathQueue = new ArrayDeque<>();
        int lastKnownServerTile;

        TokenAnimState(int startTile) {
            this.currentTile = startTile;
            this.targetTile = startTile;
            this.lastKnownServerTile = startTile;
        }
    }

    private final Map<String, TokenAnimState> tokenStates = new HashMap<>();
    private final AnimationTimer animationTimer;
    private long lastFrameNanos = 0;
    private double pulsePhase = 0;

    public BoardCanvas(double width, double height) {
        super(width, height);
        setCursor(Cursor.OPEN_HAND);

        setOnMousePressed(e -> {
            pressX = e.getX();
            pressY = e.getY();
            lastDragX = pressX;
            lastDragY = pressY;
            wasDragged = false;
            resettingCamera = false;
            setCursor(Cursor.CLOSED_HAND);
        });

        setOnMouseDragged(e -> {
            double dx = e.getX() - lastDragX;
            double dy = e.getY() - lastDragY;
            lastDragX = e.getX();
            lastDragY = e.getY();
            if (Math.hypot(e.getX() - pressX, e.getY() - pressY) > 5.0) {
                wasDragged = true;
            }
            yawDeg = normalizeAngle(yawDeg + dx * 0.45);
            pitchDeg = Math.max(14.0, Math.min(62.0, pitchDeg + dy * 0.30));
            render();
        });

        setOnMouseReleased(e -> setCursor(trapPlacementMode ? Cursor.CROSSHAIR : Cursor.OPEN_HAND));

        setOnMouseMoved(e -> {
            int tile = screenToTile(e.getX(), e.getY());
            if (tile != hoveredTile) {
                hoveredTile = tile;
                render();
            }
        });

        setOnMouseExited(e -> {
            hoveredTile = -1;
            render();
        });

        setOnMouseClicked(e -> {
            if (wasDragged) return;
            int tile = screenToTile(e.getX(), e.getY());
            if (tile >= 1 && tile <= 100 && onTileClicked != null) {
                onTileClicked.accept(tile);
            }
        });

        animationTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastFrameNanos == 0) lastFrameNanos = now;
                double dt = Math.min(0.05, (now - lastFrameNanos) / 1_000_000_000.0);
                lastFrameNanos = now;
                pulsePhase += dt * 4.0;
                updateCameraReset(dt);
                updateStepAnimations(dt);
                render();
            }
        };
        animationTimer.start();
    }

    public void resetCameraView() {
        resettingCamera = true;
    }

    private void updateCameraReset(double dt) {
        if (!resettingCamera) return;
        double diffYaw = normalizeAngle(DEFAULT_YAW - yawDeg);
        double diffPitch = DEFAULT_PITCH - pitchDeg;
        if (Math.abs(diffYaw) < 0.4 && Math.abs(diffPitch) < 0.4) {
            yawDeg = DEFAULT_YAW;
            pitchDeg = DEFAULT_PITCH;
            resettingCamera = false;
        } else {
            double k = Math.min(1.0, dt * 10.0);
            yawDeg = normalizeAngle(yawDeg + diffYaw * k);
            pitchDeg += diffPitch * k;
        }
    }

    private static double normalizeAngle(double deg) {
        double a = deg % 360.0;
        if (a > 180.0) a -= 360.0;
        if (a < -180.0) a += 360.0;
        return a;
    }

    public void stopAnimation() {
        animationTimer.stop();
    }

    public void setOnTileClicked(IntConsumer listener) {
        this.onTileClicked = listener;
    }

    public void setTrapPlacementMode(boolean active) {
        this.trapPlacementMode = active;
        setCursor(active ? Cursor.CROSSHAIR : Cursor.OPEN_HAND);
        render();
    }

    public void updateState(GameState state, String localPlayerId) {
        this.currentState = state;
        this.localPlayerId = localPlayerId;
        if (state != null && state.getPlayers() != null) {
            for (Player p : state.getPlayers()) {
                TokenAnimState anim = tokenStates.get(p.getPlayerId());
                if (anim == null) {
                    tokenStates.put(p.getPlayerId(), new TokenAnimState(p.getPosition()));
                } else if (p.getPosition() != anim.lastKnownServerTile) {
                    enqueueMovementPath(anim, p);
                    anim.lastKnownServerTile = p.getPosition();
                }
            }
        }
        render();
    }

    private void enqueueMovementPath(TokenAnimState anim, Player p) {
        int finalDest = p.getPosition();
        if (!GameSettings.getInstance().isAnimationsEnabled()) {
            anim.pathQueue.clear();
            anim.currentTile = finalDest;
            anim.targetTile = finalDest;
            anim.stepProgress = 1.0;
            return;
        }

        List<Integer> serverPath = p.getLastMovePath();
        int startFrom = anim.pathQueue.isEmpty() ? anim.targetTile : anim.pathQueue.peekLast();

        if (serverPath != null && serverPath.size() >= 2 && serverPath.get(0) == startFrom
                && serverPath.get(serverPath.size() - 1) == finalDest) {
            for (int i = 1; i < serverPath.size(); i++) {
                anim.pathQueue.addLast(serverPath.get(i));
            }
        } else {
            int diff = finalDest - startFrom;
            if (Math.abs(diff) <= 12) {
                int dir = diff > 0 ? 1 : -1;
                for (int t = startFrom + dir; t != finalDest + dir; t += dir) {
                    anim.pathQueue.addLast(t);
                }
            } else {
                anim.pathQueue.addLast(finalDest);
            }
        }
    }

    private void updateStepAnimations(double dt) {
        double speed = 4.6 * GameSettings.getInstance().getAnimationSpeed();
        for (TokenAnimState anim : tokenStates.values()) {
            if (anim.stepProgress < 1.0) {
                anim.stepProgress = Math.min(1.0, anim.stepProgress + dt * speed);
                if (anim.stepProgress >= 1.0) {
                    anim.currentTile = anim.targetTile;
                }
            }
            if (anim.stepProgress >= 1.0 && !anim.pathQueue.isEmpty()) {
                anim.currentTile = anim.targetTile;
                anim.targetTile = anim.pathQueue.pollFirst();
                anim.stepProgress = 0.0;
            }
        }
    }

    // =========================================================================
    // FULL 360° 3D ORBIT CAMERA PROJECTION & EXACT INVERSE RAY PICKING
    // =========================================================================

    private double getFocalScale() {
        return Math.min(getWidth() * 1.48, getHeight() * 1.78);
    }

    /**
     * Projects (wx, wy, wz) -> [screenX, screenY, focalScaleAtDepth, zCam]
     */
    private double[] project3D(double wx, double wy, double wz) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosY = Math.cos(yawRad), sinY = Math.sin(yawRad);
        double cosP = Math.cos(pitchRad), sinP = Math.sin(pitchRad);

        // Orbit around Z axis (360° spin)
        double rx = wx * cosY - wy * sinY;
        double ry = wx * sinY + wy * cosY;

        // Tilt around X axis (pitch)
        double yCam = ry * cosP - wz * sinP;
        double zCam = ry * sinP + wz * cosP;

        double depth = Math.max(2.0, CAM_DIST - zCam);
        double f = getFocalScale() / depth;
        double sx = getWidth() * 0.5 + rx * f;
        double sy = getHeight() * 0.51 + yCam * f;
        return new double[]{sx, sy, f, zCam};
    }

    private int screenToTile(double sx, double sy) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosY = Math.cos(yawRad), sinY = Math.sin(yawRad);
        double cosP = Math.cos(pitchRad), sinP = Math.sin(pitchRad);

        double focal = getFocalScale();
        double dx = sx - getWidth() * 0.5;
        double dy = sy - getHeight() * 0.51;

        double denom = focal * cosP + dy * sinP;
        if (Math.abs(denom) < 1e-6) return -1;

        double ry = (dy * CAM_DIST) / denom;
        double depth = CAM_DIST - ry * sinP;
        double rx = (dx * depth) / focal;

        // Un-rotate yaw (-yawDeg)
        double wx = rx * cosY + ry * sinY;
        double wy = -rx * sinY + ry * cosY;

        int col = (int) Math.floor(wx + 5.0);
        int visualRow = (int) Math.floor(wy + 5.0);
        if (col < 0 || col > 9 || visualRow < 0 || visualRow > 9) return -1;

        int row = 9 - visualRow;
        int offset = (row % 2 == 0) ? col : (9 - col);
        return row * 10 + offset + 1;
    }

    private double[] tileWorldCenter(int tileNum) {
        int row = GameBoard.getRowForTile(tileNum);
        int col = GameBoard.getColForTile(tileNum);
        return new double[]{col - 4.5, (9 - row) - 4.5};
    }

    // =========================================================================
    // DEPTH-SORTED 3D RENDERING
    // =========================================================================

    public void render() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        gc.clearRect(0, 0, w, h);

        // Ambient warm temple tabletop spotlight behind the 3D board
        gc.setFill(new javafx.scene.paint.RadialGradient(0, 0, w * 0.5, h * 0.48, Math.max(w, h) * 0.58, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#1B4643", 0.55)),
                new Stop(0.55, Color.web("#0D1E31", 0.25)),
                new Stop(1, Color.TRANSPARENT)));
        gc.fillRect(0, 0, w, h);

        // Subtle floating golden magic dust motes around the 3D tabletop
        for (int i = 0; i < 18; i++) {
            double mx = ((i * 0.173 + pulsePhase * 0.008 * (i % 2 == 0 ? 1 : -1)) % 1.0 + 1.0) % 1.0 * w;
            double my = ((i * 0.237 - pulsePhase * 0.011) % 1.0 + 1.0) % 1.0 * h;
            double a = 0.14 + 0.16 * Math.sin(pulsePhase + i * 1.7);
            gc.setFill(Color.web("#F5C542", Math.max(0.05, a)));
            gc.fillOval(mx, my, 2.8, 2.8);
        }

        draw3DBoardBase(gc);

        if (currentState == null || currentState.getTiles() == null || currentState.getTiles().isEmpty()) {
            return;
        }

        // Depth-sort all 100 tiles back-to-front by camera Z so 360° rotation never causes z-fighting
        List<Tile> sortedTiles = new ArrayList<>(currentState.getTiles());
        sortedTiles.sort(Comparator.comparingDouble(t -> {
            double[] wc = tileWorldCenter(t.getNumber());
            return project3D(wc[0], wc[1], 0)[3];
        }));
        for (Tile tile : sortedTiles) {
            draw3DTile(gc, tile);
        }

        if (currentState.getLadders() != null) {
            for (Ladder ladder : currentState.getLadders()) draw3DLadder(gc, ladder);
        }
        if (currentState.getSnakes() != null) {
            for (Snake snake : currentState.getSnakes()) draw3DSnake(gc, snake);
        }
        if (currentState.getVisibleTraps() != null) {
            for (Trap trap : currentState.getVisibleTraps()) draw3DTrapBadge(gc, trap);
        }
        if (trapPlacementMode && hoveredTile > Constants.START_TILE && hoveredTile < Constants.FINISH_TILE) {
            draw3DPlacementHighlight(gc, hoveredTile);
        }

        draw3DPlayers(gc);
    }

    private void draw3DBoardBase(GraphicsContext gc) {
        double p = 5.28;
        double d = -0.58;

        double[] c0t = project3D(-p, -p, 0), c1t = project3D(p, -p, 0), c2t = project3D(p, p, 0), c3t = project3D(-p, p, 0);
        double[] c0b = project3D(-p, -p, d), c1b = project3D(p, -p, d), c2b = project3D(p, p, d), c3b = project3D(-p, p, d);

        // Soft shadow under board
        gc.setFill(Color.rgb(0, 0, 0, 0.48));
        gc.fillPolygon(
                new double[]{c0b[0], c1b[0], c2b[0], c3b[0]},
                new double[]{c0b[1] + 12, c1b[1] + 12, c2b[1] + 12, c3b[1] + 12}, 4);

        // 4 Side Walls sorted back-to-front by camera Z!
        record Wall(double[] tA, double[] tB, double[] bB, double[] bA, double zAvg, Color color) {}
        List<Wall> walls = new ArrayList<>();
        walls.add(new Wall(c0t, c1t, c1b, c0b, (c0t[3] + c1t[3]) * 0.5, Color.web("#3D2411")));
        walls.add(new Wall(c1t, c2t, c2b, c1b, (c1t[3] + c2t[3]) * 0.5, Color.web("#2E1A0C")));
        walls.add(new Wall(c2t, c3t, c3b, c2b, (c2t[3] + c3t[3]) * 0.5, Color.web("#523117")));
        walls.add(new Wall(c3t, c0t, c0b, c3b, (c3t[3] + c0t[3]) * 0.5, Color.web("#2E1A0C")));
        walls.sort(Comparator.comparingDouble(Wall::zAvg));

        for (Wall w : walls) {
            gc.setFill(w.color());
            gc.fillPolygon(new double[]{w.tA()[0], w.tB()[0], w.bB()[0], w.bA()[0]},
                    new double[]{w.tA()[1], w.tB()[1], w.bB()[1], w.bA()[1]}, 4);
            gc.setStroke(Color.web("#F5C542", 0.55));
            gc.setLineWidth(1.4);
            gc.strokePolygon(new double[]{w.tA()[0], w.tB()[0], w.bB()[0], w.bA()[0]},
                    new double[]{w.tA()[1], w.tB()[1], w.bB()[1], w.bA()[1]}, 4);
        }

        // Top Deck Rim with ornate gold bevel + brass corner studs
        gc.setFill(new LinearGradient(c0t[0], c0t[1], c2t[0], c2t[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#2B1B12")), new Stop(0.5, Color.web("#1C120D")), new Stop(1, Color.web("#2B1B12"))));
        gc.fillPolygon(new double[]{c0t[0], c1t[0], c2t[0], c3t[0]},
                new double[]{c0t[1], c1t[1], c2t[1], c3t[1]}, 4);
        gc.setStroke(Color.web("#F5C542", 0.95));
        gc.setLineWidth(2.8);
        gc.strokePolygon(new double[]{c0t[0], c1t[0], c2t[0], c3t[0]},
                new double[]{c0t[1], c1t[1], c2t[1], c3t[1]}, 4);

        // 4 Brass Corner Rivets on the 3D board frame
        double[][] corners = {c0t, c1t, c2t, c3t};
        for (double[] cr : corners) {
            gc.setFill(Color.web("#F5C542"));
            gc.fillOval(cr[0] - 4, cr[1] - 4, 8, 8);
            gc.setFill(Color.web("#FFFBEB"));
            gc.fillOval(cr[0] - 2, cr[1] - 2, 3, 3);
        }
    }

    private void draw3DTile(GraphicsContext gc, Tile tile) {
        double wx0 = tile.getCol() - 5.0 + 0.03;
        double wx1 = tile.getCol() - 4.0 - 0.03;
        double wy0 = (9 - tile.getRow()) - 5.0 + 0.03;
        double wy1 = (9 - tile.getRow()) - 4.0 - 0.03;
        double zTop = (tile.getType() == TileType.FINISH || tile.getType() == TileType.SHOP) ? 0.07 : 0.02;

        double[] p00 = project3D(wx0, wy0, zTop);
        double[] p10 = project3D(wx1, wy0, zTop);
        double[] p11 = project3D(wx1, wy1, zTop);
        double[] p01 = project3D(wx0, wy1, zTop);

        Color baseColor = ((tile.getRow() + tile.getCol()) % 2 == 0)
                ? Color.web("#1A2B48") : Color.web("#1E3E3B");

        Color fill = switch (tile.getType()) {
            case START -> Color.web("#1F5B4C");
            case FINISH -> Color.web("#6B4E16");
            case SHOP -> Color.web("#4B286D");
            case COIN -> Color.web("#2F3E28");
            case BONUS -> Color.web("#453C1A");
            case TRAP -> Color.web("#471E2A");
            case SPECIAL -> Color.web("#2E2356");
            case SNAKE -> Color.web("#391D28");
            case LADDER -> Color.web("#1C4236");
            default -> baseColor;
        };

        gc.setFill(fill);
        gc.fillPolygon(new double[]{p00[0], p10[0], p11[0], p01[0]},
                new double[]{p00[1], p10[1], p11[1], p01[1]}, 4);

        Color borderColor = switch (tile.getType()) {
            case FINISH -> Color.web("#F5C542", 0.95);
            case SHOP -> Color.web("#C084FC", 0.95);
            default -> Color.web("#F5C542", 0.22);
        };
        gc.setStroke(borderColor);
        gc.setLineWidth(tile.getType() == TileType.FINISH || tile.getType() == TileType.SHOP ? 2.0 : 1.0);
        gc.strokePolygon(new double[]{p00[0], p10[0], p11[0], p01[0]},
                new double[]{p00[1], p10[1], p11[1], p01[1]}, 4);

        double[] center = project3D((wx0 + wx1) * 0.5, (wy0 + wy1) * 0.5, zTop);
        double tilePx = Math.hypot(p10[0] - p00[0], p10[1] - p00[1]);

        // Tile Number cleanly positioned slightly top-left of tile center
        gc.setFill(Color.web("#CBD5E1", 0.90));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8.5, tilePx * 0.20)));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(String.valueOf(tile.getNumber()),
                (p00[0] * 0.55 + center[0] * 0.45),
                (p00[1] * 0.55 + center[1] * 0.45));

        double cx = center[0];
        double cy = center[1] + tilePx * 0.08;
        switch (tile.getType()) {
            case START -> {
                gc.setFill(Color.web("#42A66C"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(9, tilePx * 0.24)));
                gc.fillText("เริ่ม", cx, cy);
            }
            case FINISH -> {
                gc.setFill(Color.web("#F5C542"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(11, tilePx * 0.32)));
                gc.fillText("★", cx, cy - tilePx * 0.12);
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.17)));
                gc.fillText("เส้นชัย", cx, cy + tilePx * 0.17);
            }
            case SHOP -> {
                double bw = tilePx * 0.46;
                double bh = tilePx * 0.22;
                gc.setFill(Color.web("#F5C542"));
                gc.fillRoundRect(cx - bw / 2, cy - tilePx * 0.20, bw, bh, 4, 4);
                gc.setFill(Color.web("#101827"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(7.5, tilePx * 0.14)));
                gc.fillText("SHOP", cx, cy - tilePx * 0.09);
                gc.setFill(Color.web("#F3E8FF"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(7.5, tilePx * 0.15)));
                gc.fillText("ร้านค้า", cx, cy + tilePx * 0.17);
            }
            case COIN -> {
                double r = tilePx * 0.16;
                gc.setFill(Color.web("#F5C542"));
                gc.fillOval(cx - r, cy - r, r * 2, r * 2);
                gc.setStroke(Color.web("#FFF2A6"));
                gc.setLineWidth(1.2);
                gc.strokeOval(cx - r, cy - r, r * 2, r * 2);
                gc.setFill(Color.web("#101827"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(7.5, tilePx * 0.16)));
                gc.fillText("+2", cx, cy);
            }
            case BONUS -> {
                gc.setFill(Color.web("#F28C28"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.21)));
                gc.fillText("✦+" + Math.max(3, tile.getCoinValue()), cx, cy);
            }
            case TRAP -> {
                gc.setFill(Color.web("#D94B4B"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.23)));
                gc.fillText("▲", cx, cy);
            }
            case SPECIAL -> {
                gc.setFill(Color.web("#A78BFA"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.26)));
                gc.fillText("❖", cx, cy);
            }
            default -> {}
        }

        if (trapPlacementMode && tile.getNumber() > 1 && tile.getNumber() < 100) {
            gc.setStroke(Color.web("#F28C28", 0.30 + 0.15 * Math.sin(pulsePhase)));
            gc.setLineWidth(1.5);
            gc.strokePolygon(new double[]{p00[0], p10[0], p11[0], p01[0]},
                    new double[]{p00[1], p10[1], p11[1], p01[1]}, 4);
        }
    }

    private void draw3DLadder(GraphicsContext gc, Ladder ladder) {
        double[] wStart = tileWorldCenter(ladder.getBottomTile());
        double[] wEnd = tileWorldCenter(ladder.getTopTile());

        double dx = wEnd[0] - wStart[0];
        double dy = wEnd[1] - wStart[1];
        double len = Math.hypot(dx, dy);
        if (len < 0.01) return;
        double nx = -dy / len * 0.17;
        double ny = dx / len * 0.17;

        double[] s1 = project3D(wStart[0] + nx + 0.07, wStart[1] + ny + 0.07, 0.02);
        double[] e1 = project3D(wEnd[0] + nx + 0.07, wEnd[1] + ny + 0.07, 0.02);
        double[] s2 = project3D(wStart[0] - nx + 0.07, wStart[1] - ny + 0.07, 0.02);
        double[] e2 = project3D(wEnd[0] - nx + 0.07, wEnd[1] - ny + 0.07, 0.02);
        gc.setStroke(Color.rgb(0, 0, 0, 0.42));
        gc.setLineWidth(4.5);
        gc.strokeLine(s1[0], s1[1], e1[0], e1[1]);
        gc.strokeLine(s2[0], s2[1], e2[0], e2[1]);

        double z = 0.14;
        double[] r1s = project3D(wStart[0] + nx, wStart[1] + ny, z);
        double[] r1e = project3D(wEnd[0] + nx, wEnd[1] + ny, z);
        double[] r2s = project3D(wStart[0] - nx, wStart[1] - ny, z);
        double[] r2e = project3D(wEnd[0] - nx, wEnd[1] - ny, z);

        Color railColor = ladder.isGolden() ? Color.web("#F5C542") : Color.web("#D49B54");
        Color rungColor = ladder.isGolden() ? Color.web("#FFF0A8") : Color.web("#E6B87A");

        int rungs = Math.max(4, (int) (len * 2.4));
        gc.setStroke(rungColor);
        gc.setLineWidth(2.8);
        for (int i = 1; i < rungs; i++) {
            double t = (double) i / rungs;
            double rx = wStart[0] + dx * t;
            double ry = wStart[1] + dy * t;
            double[] ra = project3D(rx - nx, ry - ny, z);
            double[] rb = project3D(rx + nx, ry + ny, z);
            gc.strokeLine(ra[0], ra[1], rb[0], rb[1]);
        }

        gc.setStroke(railColor);
        gc.setLineWidth(4.2);
        gc.strokeLine(r1s[0], r1s[1], r1e[0], r1e[1]);
        gc.strokeLine(r2s[0], r2s[1], r2e[0], r2e[1]);
    }

    private void draw3DSnake(GraphicsContext gc, Snake snake) {
        double[] wHead = tileWorldCenter(snake.getHeadTile());
        double[] wTail = tileWorldCenter(snake.getTailTile());

        double dx = wTail[0] - wHead[0];
        double dy = wTail[1] - wHead[1];
        double len = Math.hypot(dx, dy);
        if (len < 0.01) return;
        double nx = -dy / len * 0.78;
        double ny = dx / len * 0.78;

        double c1x = wHead[0] + dx * 0.33 + nx;
        double c1y = wHead[1] + dy * 0.33 + ny;
        double c2x = wHead[0] + dx * 0.66 - nx;
        double c2y = wHead[1] + dy * 0.66 - ny;

        double[] shH = project3D(wHead[0] + 0.08, wHead[1] + 0.08, 0.02);
        double[] sh1 = project3D(c1x + 0.08, c1y + 0.08, 0.02);
        double[] sh2 = project3D(c2x + 0.08, c2y + 0.08, 0.02);
        double[] shT = project3D(wTail[0] + 0.08, wTail[1] + 0.08, 0.02);

        double[] pH = project3D(wHead[0], wHead[1], 0.22);
        double[] p1 = project3D(c1x, c1y, 0.14);
        double[] p2 = project3D(c2x, c2y, 0.10);
        double[] pT = project3D(wTail[0], wTail[1], 0.05);

        Color bodyColor = snake.isSpecial() ? Color.web("#E11D48") : Color.web("#D94B4B");
        Color stripeColor = snake.isSpecial() ? Color.web("#F5C542") : Color.web("#F28C28");

        gc.save();
        gc.setStroke(Color.rgb(0, 0, 0, 0.42));
        gc.setLineWidth(9.0);
        gc.beginPath();
        gc.moveTo(shH[0], shH[1]);
        gc.bezierCurveTo(sh1[0], sh1[1], sh2[0], sh2[1], shT[0], shT[1]);
        gc.stroke();

        gc.setStroke(new LinearGradient(pH[0], pH[1], pT[0], pT[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, bodyColor), new Stop(1, Color.web("#7F1D1D"))));
        gc.setLineWidth(7.8);
        gc.beginPath();
        gc.moveTo(pH[0], pH[1]);
        gc.bezierCurveTo(p1[0], p1[1], p2[0], p2[1], pT[0], pT[1]);
        gc.stroke();

        gc.setStroke(stripeColor);
        gc.setLineWidth(2.8);
        gc.setLineDashes(8, 8);
        gc.beginPath();
        gc.moveTo(pH[0], pH[1]);
        gc.bezierCurveTo(p1[0], p1[1], p2[0], p2[1], pT[0], pT[1]);
        gc.stroke();
        gc.setLineDashes(null);

        double hr = 8.5;
        gc.setFill(bodyColor);
        gc.fillOval(pH[0] - hr, pH[1] - hr, hr * 2, hr * 2);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(1.4);
        gc.strokeOval(pH[0] - hr, pH[1] - hr, hr * 2, hr * 2);
        gc.setFill(Color.web("#FEF08A"));
        gc.fillOval(pH[0] - 4, pH[1] - 3, 3, 3);
        gc.fillOval(pH[0] + 1.5, pH[1] - 3, 3, 3);
        gc.restore();
    }

    private void draw3DTrapBadge(GraphicsContext gc, Trap trap) {
        double[] wc = tileWorldCenter(trap.getTileNumber());
        double[] p = project3D(wc[0], wc[1], 0.06);
        double r = 12;
        gc.setFill(Color.web("#D94B4B", 0.42));
        gc.fillOval(p[0] - r, p[1] - r * 0.78, r * 2, r * 1.56);
        gc.setStroke(Color.web("#F28C28", 0.95));
        gc.setLineWidth(2.0);
        gc.strokeOval(p[0] - r, p[1] - r * 0.78, r * 2, r * 1.56);
        gc.setFill(Color.web("#FFF1D6"));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, 9.5));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText("กับดัก", p[0], p[1]);
    }

    private void draw3DPlacementHighlight(GraphicsContext gc, int tileNum) {
        int row = GameBoard.getRowForTile(tileNum);
        int col = GameBoard.getColForTile(tileNum);
        double wx0 = col - 5.0 + 0.03;
        double wx1 = col - 4.0 - 0.03;
        double wy0 = (9 - row) - 5.0 + 0.03;
        double wy1 = (9 - row) - 4.0 - 0.03;
        double[] p00 = project3D(wx0, wy0, 0.09);
        double[] p10 = project3D(wx1, wy0, 0.09);
        double[] p11 = project3D(wx1, wy1, 0.09);
        double[] p01 = project3D(wx0, wy1, 0.09);

        gc.setFill(Color.web("#F28C28", 0.45));
        gc.fillPolygon(new double[]{p00[0], p10[0], p11[0], p01[0]},
                new double[]{p00[1], p10[1], p11[1], p01[1]}, 4);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(2.8);
        gc.strokePolygon(new double[]{p00[0], p10[0], p11[0], p01[0]},
                new double[]{p00[1], p10[1], p11[1], p01[1]}, 4);
    }

    private void draw3DPlayers(GraphicsContext gc) {
        List<Player> players = currentState.getPlayers();
        if (players == null || players.isEmpty()) return;

        Map<Integer, List<Player>> grouped = new HashMap<>();
        for (Player p : players) {
            TokenAnimState anim = tokenStates.computeIfAbsent(p.getPlayerId(), k -> new TokenAnimState(p.getPosition()));
            grouped.computeIfAbsent(anim.targetTile, k -> new ArrayList<>()).add(p);
        }

        double[][] offsets = {{-0.22, -0.20}, {0.22, -0.20}, {-0.22, 0.20}, {0.22, 0.20}};

        record DrawPawn(Player player, double wx, double wy, double hopZ, double camZ) {}
        List<DrawPawn> pawns = new ArrayList<>();

        for (Player p : players) {
            TokenAnimState anim = tokenStates.computeIfAbsent(p.getPlayerId(), k -> new TokenAnimState(p.getPosition()));
            double[] fromW = tileWorldCenter(anim.currentTile);
            double[] toW = tileWorldCenter(anim.targetTile);

            double t = anim.stepProgress;
            double wx = fromW[0] + (toW[0] - fromW[0]) * t;
            double wy = fromW[1] + (toW[1] - fromW[1]) * t;
            double hopZ = (anim.currentTile != anim.targetTile) ? Math.sin(t * Math.PI) * 0.58 : 0.0;

            List<Player> peers = grouped.getOrDefault(anim.targetTile, List.of(p));
            int idx = peers.indexOf(p);
            if (peers.size() == 2) {
                wx += (idx == 0 ? -0.21 : 0.21);
            } else if (peers.size() >= 3) {
                int slot = Math.min(idx, 3);
                wx += offsets[slot][0];
                wy += offsets[slot][1];
            }
            double camZ = project3D(wx, wy, 0)[3];
            pawns.add(new DrawPawn(p, wx, wy, hopZ, camZ));
        }

        // Depth-sort pawns back-to-front by camera Z at ANY 360° orbit angle!
        pawns.sort(Comparator.comparingDouble(DrawPawn::camZ));

        for (DrawPawn dp : pawns) {
            drawStanding3DPawn(gc, dp.player(), dp.wx(), dp.wy(), dp.hopZ());
        }
    }

    private void drawStanding3DPawn(GraphicsContext gc, Player p, double wx, double wy, double hopZ) {
        double[] ground = project3D(wx, wy, 0.04);
        double[] base = project3D(wx, wy, 0.08 + hopZ);
        double[] head = project3D(wx, wy, 0.54 + hopZ);
        double scale = Math.max(0.75, ground[2] / 48.0);

        boolean isCurrentTurn = p.getPlayerId().equals(currentState.getCurrentTurnPlayerId());
        Color tokenColor = Color.web(Constants.getPlayerHexColor(p.getColor()));

        if (isCurrentTurn) {
            double rx = (15 + 2.5 * Math.sin(pulsePhase)) * scale;
            double ry = rx * 0.65;
            gc.setStroke(Color.web("#F5C542", 0.95));
            gc.setLineWidth(2.6);
            gc.strokeOval(ground[0] - rx, ground[1] - ry, rx * 2, ry * 2);
        }

        double shadowScale = Math.max(0.55, 1.0 - hopZ * 0.55);
        double srX = 11.5 * scale * shadowScale;
        double srY = 7.2 * scale * shadowScale;
        gc.setFill(Color.rgb(0, 0, 0, 0.50));
        gc.fillOval(ground[0] - srX, ground[1] - srY, srX * 2, srY * 2);

        double bw = 11.0 * scale;
        double bh = 6.5 * scale;
        gc.setFill(tokenColor.darker());
        gc.fillOval(base[0] - bw, base[1] - bh, bw * 2, bh * 2);
        gc.setStroke(Color.web("#FFFFFF", 0.85));
        gc.setLineWidth(1.4);
        gc.strokeOval(base[0] - bw, base[1] - bh, bw * 2, bh * 2);

        gc.setFill(new LinearGradient(base[0] - bw, base[1], base[0] + bw, base[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, tokenColor.brighter()), new Stop(0.55, tokenColor), new Stop(1, tokenColor.darker().darker())));
        gc.fillPolygon(
                new double[]{base[0] - bw * 0.82, base[0] + bw * 0.82, head[0] + bw * 0.36, head[0] - bw * 0.36},
                new double[]{base[1], base[1], head[1] + 3 * scale, head[1] + 3 * scale}, 4);

        double hr = 8.2 * scale;
        gc.setFill(tokenColor);
        gc.fillOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);
        gc.setStroke(p.isHasProtection() ? Color.web("#67E8F9") : Color.web("#FFFFFF", 0.92));
        gc.setLineWidth(1.8);
        gc.strokeOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);

        gc.setFill(Color.web("#FFFFFF", 0.45));
        gc.fillOval(head[0] - hr * 0.55, head[1] - hr * 0.60, hr * 0.55, hr * 0.45);

        String initial = (p.getName() != null && !p.getName().isBlank())
                ? p.getName().substring(0, 1).toUpperCase() : "P";
        gc.setFill(Color.web("#0F172A"));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.EXTRA_BOLD, Math.max(8, hr * 1.15)));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(initial, head[0], head[1] + 0.5);
    }
}
