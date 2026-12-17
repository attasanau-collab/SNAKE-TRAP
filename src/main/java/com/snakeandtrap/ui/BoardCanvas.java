package com.snakeandtrap.ui;

import com.snakeandtrap.game.GameBoard;
import com.snakeandtrap.model.*;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameSettings;
import javafx.animation.AnimationTimer;
import javafx.geometry.VPos;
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
 * 3D Perspective Fantasy Board Renderer (10x10 Snake Pattern):
 * - True 3D perspective camera projection with extruded wooden/gold 3D board slab
 * - Raised 3D tiles including Shop Stalls (🛒), Coins, Bonus, Traps, Special, Start & Finish
 * - 3D elevated Snakes & Ladders with cast board shadows
 * - 3D standing chess-pawn player tokens with STEP-BY-STEP tile hopping animation (never skips tiles!)
 * - Exact 3D inverse ray-picking so clicking tiles for Trap Placement is pixel-accurate
 */
public class BoardCanvas extends Canvas {

    private GameState currentState;
    private String localPlayerId;
    private boolean trapPlacementMode = false;
    private int hoveredTile = -1;
    private IntConsumer onTileClicked;

    // Step-by-step tile hopping state per player
    private static class TokenAnimState {
        int currentTile;
        int targetTile;
        double stepProgress = 1.0; // 0..1 between currentTile and targetTile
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

    // 3D Camera parameters (world board occupies X: [-5..+5], Y: [-5..+5], Z: 0 is board surface)
    private static final double CAM_TILT_DEG = 34.0;
    private static final double CAM_TILT_RAD = Math.toRadians(CAM_TILT_DEG);
    private static final double COS_TILT = Math.cos(CAM_TILT_RAD);
    private static final double SIN_TILT = Math.sin(CAM_TILT_RAD);
    private static final double CAM_DIST = 16.5;

    public BoardCanvas(double width, double height) {
        super(width, height);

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
                updateStepAnimations(dt);
                render();
            }
        };
        animationTimer.start();
    }

    public void stopAnimation() {
        animationTimer.stop();
    }

    public void setOnTileClicked(IntConsumer listener) {
        this.onTileClicked = listener;
    }

    public void setTrapPlacementMode(boolean active) {
        this.trapPlacementMode = active;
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

    /**
     * Enqueues exact tile-by-tile steps so the token walks one tile at a time (e.g. roll 5 -> 5 hops!).
     */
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
            // Walk step-by-step if within 12 tiles, otherwise smooth glide (e.g. long snake/ladder)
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
        double speed = 4.6 * GameSettings.getInstance().getAnimationSpeed(); // ~0.22s per tile hop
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
    // 3D PERSPECTIVE CAMERA PROJECTION & EXACT INVERSE TILE PICKING
    // =========================================================================

    private double getFocalScale() {
        return Math.min(getWidth() * 1.42, getHeight() * 1.72);
    }

    private double[] project3D(double wx, double wy, double wz) {
        // Rotate world (wy, wz) around X axis by CAM_TILT_RAD
        // World Y: -5 (back/top row 91..100) to +5 (front/bottom row 1..10)
        // World Z: +Z rises UP out of the board
        double yRot = wy * COS_TILT - wz * SIN_TILT;
        double zRot = wy * SIN_TILT + wz * COS_TILT;
        double depth = CAM_DIST - zRot;
        double f = getFocalScale() / depth;
        double sx = getWidth() * 0.5 + wx * f;
        double sy = getHeight() * 0.51 + yRot * f;
        return new double[]{sx, sy, f};
    }

    /**
     * Exact mathematical inverse of project3D for plane z = 0, allowing pixel-accurate mouse clicks on the 3D board!
     */
    private int screenToTile(double sx, double sy) {
        double focal = getFocalScale();
        double dx = sx - getWidth() * 0.5;
        double dy = sy - getHeight() * 0.51;

        double denom = focal * COS_TILT + dy * SIN_TILT;
        if (Math.abs(denom) < 1e-6) return -1;

        double wy = (dy * CAM_DIST) / denom;
        double depth = CAM_DIST - wy * SIN_TILT;
        double wx = (dx * depth) / focal;

        int col = (int) Math.floor(wx + 5.0);
        int visualRow = (int) Math.floor(wy + 5.0); // 0 = top (row 9), 9 = bottom (row 0)
        if (col < 0 || col > 9 || visualRow < 0 || visualRow > 9) return -1;

        int row = 9 - visualRow;
        int offset = (row % 2 == 0) ? col : (9 - col);
        return row * 10 + offset + 1;
    }

    private double[] tileWorldCenter(int tileNum) {
        int row = GameBoard.getRowForTile(tileNum); // 0 bottom .. 9 top
        int col = GameBoard.getColForTile(tileNum); // 0 left .. 9 right
        double wx = col - 4.5;
        double wy = (9 - row) - 4.5;
        return new double[]{wx, wy};
    }

    // =========================================================================
    // 3D BOARD RENDERING PIPELINE (Painter's Algorithm Back-to-Front)
    // =========================================================================

    public void render() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        gc.clearRect(0, 0, w, h);

        // 1. Draw 3D Extruded Wooden & Gold Board Slab (drop shadow + thick front/side walls)
        draw3DBoardBase(gc);

        if (currentState == null || currentState.getTiles() == null || currentState.getTiles().isEmpty()) {
            return;
        }

        // 2. Draw all 100 3D Tiles back-to-front (visualRow 0 -> 9)
        for (int visualRow = 0; visualRow < 10; visualRow++) {
            int row = 9 - visualRow;
            for (int col = 0; col < 10; col++) {
                int offset = (row % 2 == 0) ? col : (9 - col);
                int tileNum = row * 10 + offset + 1;
                Tile tile = currentState.getTiles().get(tileNum - 1);
                draw3DTile(gc, tile);
            }
        }

        // 3. Draw 3D Ladders (elevated rails & cast shadows)
        if (currentState.getLadders() != null) {
            for (Ladder ladder : currentState.getLadders()) {
                draw3DLadder(gc, ladder);
            }
        }

        // 4. Draw 3D Snakes (elevated coiled serpents & shadows)
        if (currentState.getSnakes() != null) {
            for (Snake snake : currentState.getSnakes()) {
                draw3DSnake(gc, snake);
            }
        }

        // 5. Draw Owner's Visible Secret Traps
        if (currentState.getVisibleTraps() != null) {
            for (Trap trap : currentState.getVisibleTraps()) {
                draw3DTrapBadge(gc, trap);
            }
        }

        // 6. Trap Placement Hover Highlight
        if (trapPlacementMode && hoveredTile > Constants.START_TILE && hoveredTile < Constants.FINISH_TILE) {
            draw3DPlacementHighlight(gc, hoveredTile);
        }

        // 7. Draw 3D Standing Chess-Pawn Player Tokens sorted back-to-front (by world Y)
        draw3DPlayers(gc);
    }

    private void draw3DBoardBase(GraphicsContext gc) {
        double pad = 0.28;
        double slabDepth = -0.58;

        double[] blTop = project3D(-5 - pad, 5 + pad, 0);
        double[] brTop = project3D(5 + pad, 5 + pad, 0);
        double[] trTop = project3D(5 + pad, -5 - pad, 0);
        double[] tlTop = project3D(-5 - pad, -5 - pad, 0);

        double[] blBot = project3D(-5 - pad, 5 + pad, slabDepth);
        double[] brBot = project3D(5 + pad, 5 + pad, slabDepth);
        double[] trBot = project3D(5 + pad, -5 - pad, slabDepth);
        double[] tlBot = project3D(-5 - pad, -5 - pad, slabDepth);

        // Ambient table shadow under 3D slab
        gc.setFill(Color.rgb(0, 0, 0, 0.52));
        gc.fillPolygon(
                new double[]{blBot[0] - 12, brBot[0] + 12, trBot[0] + 10, tlBot[0] - 10},
                new double[]{blBot[1] + 14, brBot[1] + 14, trBot[1] + 10, tlBot[1] + 10}, 4);

        // Front 3D extruded mahogany-gold wall
        gc.setFill(new LinearGradient(0, blTop[1], 0, blBot[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#6B4423")), new Stop(0.5, Color.web("#3E2511")), new Stop(1, Color.web("#1F1208"))));
        gc.fillPolygon(
                new double[]{blTop[0], brTop[0], brBot[0], blBot[0]},
                new double[]{blTop[1], brTop[1], brBot[1], blBot[1]}, 4);
        gc.setStroke(Color.web("#F5C542", 0.7));
        gc.setLineWidth(1.8);
        gc.strokePolygon(
                new double[]{blTop[0], brTop[0], brBot[0], blBot[0]},
                new double[]{blTop[1], brTop[1], brBot[1], blBot[1]}, 4);

        // Left & Right beveled 3D side walls
        gc.setFill(Color.web("#2B190B"));
        gc.fillPolygon(
                new double[]{tlTop[0], blTop[0], blBot[0], tlBot[0]},
                new double[]{tlTop[1], blTop[1], blBot[1], tlBot[1]}, 4);
        gc.fillPolygon(
                new double[]{trTop[0], brTop[0], brBot[0], trBot[0]},
                new double[]{trTop[1], brTop[1], brBot[1], trBot[1]}, 4);

        // Top wooden/gold deck rim
        gc.setFill(Color.web("#221712"));
        gc.fillPolygon(
                new double[]{tlTop[0], trTop[0], brTop[0], blTop[0]},
                new double[]{tlTop[1], trTop[1], brTop[1], blTop[1]}, 4);
        gc.setStroke(Color.web("#F5C542", 0.9));
        gc.setLineWidth(2.6);
        gc.strokePolygon(
                new double[]{tlTop[0], trTop[0], brTop[0], blTop[0]},
                new double[]{tlTop[1], trTop[1], brTop[1], blTop[1]}, 4);
    }

    private void draw3DTile(GraphicsContext gc, Tile tile) {
        double wx0 = tile.getCol() - 5.0 + 0.03;
        double wx1 = tile.getCol() - 4.0 - 0.03;
        double wy0 = (9 - tile.getRow()) - 5.0 + 0.03;
        double wy1 = (9 - tile.getRow()) - 4.0 - 0.03;

        double zTop = (tile.getType() == TileType.FINISH || tile.getType() == TileType.SHOP) ? 0.08 : 0.02;

        double[] p00 = project3D(wx0, wy0, zTop);
        double[] p10 = project3D(wx1, wy0, zTop);
        double[] p11 = project3D(wx1, wy1, zTop);
        double[] p01 = project3D(wx0, wy1, zTop);

        Color baseColor = ((tile.getRow() + tile.getCol()) % 2 == 0)
                ? Color.web("#1A2B48")
                : Color.web("#1E3E3B");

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

        // 3D front bevel for raised special tiles
        if (zTop > 0.03) {
            double[] b01 = project3D(wx0, wy1, 0);
            double[] b11 = project3D(wx1, wy1, 0);
            gc.setFill(fill.darker().darker());
            gc.fillPolygon(new double[]{p01[0], p11[0], b11[0], b01[0]},
                    new double[]{p01[1], p11[1], b11[1], b01[1]}, 4);
        }

        // Top tile surface quad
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

        // Tile Number top-left
        double[] center = project3D((wx0 + wx1) * 0.5, (wy0 + wy1) * 0.5, zTop);
        double tilePx = Math.abs(p11[0] - p01[0]);

        gc.setFill(Color.web("#CBD5E1", 0.88));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(9, tilePx * 0.19)));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setTextBaseline(VPos.TOP);
        gc.fillText(String.valueOf(tile.getNumber()), p00[0] + 3, p00[1] + 1);

        // Tile Special Badges
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        double cx = center[0];
        double cy = center[1] + tilePx * 0.06;

        switch (tile.getType()) {
            case START -> {
                gc.setFill(Color.web("#42A66C"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.24));
                gc.fillText("เริ่ม", cx, cy);
            }
            case FINISH -> {
                gc.setFill(Color.web("#F5C542"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.34));
                gc.fillText("★", cx, cy - tilePx * 0.12);
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.17));
                gc.fillText("เส้นชัย", cx, cy + tilePx * 0.18);
            }
            case SHOP -> {
                double bw = tilePx * 0.44;
                double bh = tilePx * 0.22;
                gc.setFill(Color.web("#F5C542"));
                gc.fillRoundRect(cx - bw / 2, cy - tilePx * 0.22, bw, bh, 4, 4);
                gc.setFill(Color.web("#101827"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.14)));
                gc.fillText("SHOP", cx, cy - tilePx * 0.11);
                gc.setFill(Color.web("#F3E8FF"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, Math.max(8, tilePx * 0.16)));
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
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.16));
                gc.fillText("+2", cx, cy);
            }
            case BONUS -> {
                gc.setFill(Color.web("#F28C28"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.21));
                gc.fillText("✦+" + Math.max(3, tile.getCoinValue()), cx, cy);
            }
            case TRAP -> {
                gc.setFill(Color.web("#D94B4B"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.23));
                gc.fillText("▲", cx, cy);
            }
            case SPECIAL -> {
                gc.setFill(Color.web("#A78BFA"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, tilePx * 0.26));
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

        // Cast shadow on board surface (z=0.02)
        double[] s1 = project3D(wStart[0] + nx + 0.08, wStart[1] + ny + 0.08, 0.02);
        double[] e1 = project3D(wEnd[0] + nx + 0.08, wEnd[1] + ny + 0.08, 0.02);
        double[] s2 = project3D(wStart[0] - nx + 0.08, wStart[1] - ny + 0.08, 0.02);
        double[] e2 = project3D(wEnd[0] - nx + 0.08, wEnd[1] - ny + 0.08, 0.02);
        gc.setStroke(Color.rgb(0, 0, 0, 0.42));
        gc.setLineWidth(4.5);
        gc.strokeLine(s1[0], s1[1], e1[0], e1[1]);
        gc.strokeLine(s2[0], s2[1], e2[0], e2[1]);

        // Elevated 3D ladder rails (z=0.14)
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

        // Board cast shadow (z=0.02)
        double[] shH = project3D(wHead[0] + 0.08, wHead[1] + 0.08, 0.02);
        double[] sh1 = project3D(c1x + 0.08, c1y + 0.08, 0.02);
        double[] sh2 = project3D(c2x + 0.08, c2y + 0.08, 0.02);
        double[] shT = project3D(wTail[0] + 0.08, wTail[1] + 0.08, 0.02);

        // Elevated 3D serpent curve (head rises to z=0.22!)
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

        // Elevated 3D Serpent Head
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
        gc.setFill(Color.web("#D94B4B", 0.38));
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

        gc.setFill(Color.web("#F28C28", 0.42));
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

        // Group players by visual tile for non-overlapping quadrant offsets
        Map<Integer, List<Player>> grouped = new HashMap<>();
        for (Player p : players) {
            TokenAnimState anim = tokenStates.computeIfAbsent(p.getPlayerId(), k -> new TokenAnimState(p.getPosition()));
            grouped.computeIfAbsent(anim.targetTile, k -> new ArrayList<>()).add(p);
        }

        double[][] offsets = {{-0.22, -0.20}, {0.22, -0.20}, {-0.22, 0.20}, {0.22, 0.20}};

        // Compute world coordinates for each player & sort back-to-front (smaller wy drawn first!)
        record DrawPawn(Player player, double wx, double wy, double hopZ) {}
        List<DrawPawn> pawns = new ArrayList<>();

        for (Player p : players) {
            TokenAnimState anim = tokenStates.computeIfAbsent(p.getPlayerId(), k -> new TokenAnimState(p.getPosition()));
            double[] fromW = tileWorldCenter(anim.currentTile);
            double[] toW = tileWorldCenter(anim.targetTile);

            double t = anim.stepProgress;
            double wx = fromW[0] + (toW[0] - fromW[0]) * t;
            double wy = fromW[1] + (toW[1] - fromW[1]) * t;
            // Parabolic 3D jump arc on every single tile step!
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
            pawns.add(new DrawPawn(p, wx, wy, hopZ));
        }

        pawns.sort(Comparator.comparingDouble(DrawPawn::wy));

        for (DrawPawn dp : pawns) {
            drawStanding3DPawn(gc, dp.player(), dp.wx(), dp.wy(), dp.hopZ());
        }
    }

    /**
     * Draws a 3D standing chess-pawn piece (cast ground shadow, metallic pedestal base,
     * tapered 3D body, glossy spherical head, active-turn glowing golden halo ring).
     */
    private void drawStanding3DPawn(GraphicsContext gc, Player p, double wx, double wy, double hopZ) {
        double[] ground = project3D(wx, wy, 0.04);
        double[] base = project3D(wx, wy, 0.08 + hopZ);
        double[] head = project3D(wx, wy, 0.54 + hopZ);
        double scale = Math.max(0.75, ground[2] / 48.0);

        boolean isCurrentTurn = p.getPlayerId().equals(currentState.getCurrentTurnPlayerId());
        Color tokenColor = Color.web(Constants.getPlayerHexColor(p.getColor()));

        // Active-turn glowing 3D ring on the tile floor
        if (isCurrentTurn) {
            double rx = (15 + 2.5 * Math.sin(pulsePhase)) * scale;
            double ry = rx * 0.65;
            gc.setStroke(Color.web("#F5C542", 0.95));
            gc.setLineWidth(2.6);
            gc.strokeOval(ground[0] - rx, ground[1] - ry, rx * 2, ry * 2);
        }

        // Ground shadow shrinks slightly when pawn hops higher in Z
        double shadowScale = Math.max(0.55, 1.0 - hopZ * 0.55);
        double srX = 11.5 * scale * shadowScale;
        double srY = 7.2 * scale * shadowScale;
        gc.setFill(Color.rgb(0, 0, 0, 0.50));
        gc.fillOval(ground[0] - srX, ground[1] - srY, srX * 2, srY * 2);

        // 3D Pedestal Base
        double bw = 11.0 * scale;
        double bh = 6.5 * scale;
        gc.setFill(tokenColor.darker());
        gc.fillOval(base[0] - bw, base[1] - bh, bw * 2, bh * 2);
        gc.setStroke(Color.web("#FFFFFF", 0.85));
        gc.setLineWidth(1.4);
        gc.strokeOval(base[0] - bw, base[1] - bh, bw * 2, bh * 2);

        // 3D Tapered Pawn Body
        gc.setFill(new LinearGradient(base[0] - bw, base[1], base[0] + bw, base[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, tokenColor.brighter()), new Stop(0.55, tokenColor), new Stop(1, tokenColor.darker().darker())));
        gc.fillPolygon(
                new double[]{base[0] - bw * 0.82, base[0] + bw * 0.82, head[0] + bw * 0.36, head[0] - bw * 0.36},
                new double[]{base[1], base[1], head[1] + 3 * scale, head[1] + 3 * scale}, 4);

        // 3D Spherical Pawn Head
        double hr = 8.2 * scale;
        gc.setFill(tokenColor);
        gc.fillOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);
        gc.setStroke(p.isHasProtection() ? Color.web("#67E8F9") : Color.web("#FFFFFF", 0.92));
        gc.setLineWidth(1.8);
        gc.strokeOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);

        // Specular 3D highlight on pawn head
        gc.setFill(Color.web("#FFFFFF", 0.45));
        gc.fillOval(head[0] - hr * 0.55, head[1] - hr * 0.60, hr * 0.55, hr * 0.45);

        // Player Initial on head
        String initial = (p.getName() != null && !p.getName().isBlank())
                ? p.getName().substring(0, 1).toUpperCase() : "P";
        gc.setFill(Color.web("#0F172A"));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.EXTRA_BOLD, Math.max(8, hr * 1.15)));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(initial, head[0], head[1] + 0.5);
    }
}
