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
 * Custom JavaFX 10x10 Fantasy Board renderer with:
 * - Boustrophedon (Snake pattern) tiles 1..100 with badges (Coins, Bonus, Trap, Special, Start, Finish)
 * - Curved scaly Snakes & wooden/golden Ladders
 * - Owner-only secret Trap runes & interactive Trap Placement mode highlighting
 * - Smooth animated player tokens with non-overlapping quadrant offsets when multiple share a tile
 */
public class BoardCanvas extends Canvas {

    private GameState currentState;
    private String localPlayerId;
    private boolean trapPlacementMode = false;
    private int hoveredTile = -1;
    private IntConsumer onTileClicked;

    // Animated visual positions (tile number as double for smooth movement)
    private final Map<String, double[]> animatedCoords = new HashMap<>();
    private final AnimationTimer animationTimer;
    private long lastFrameNanos = 0;
    private double pulsePhase = 0;

    public BoardCanvas(double size) {
        super(size, size);

        setOnMouseMoved(e -> {
            int tile = pixelToTile(e.getX(), e.getY());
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
            int tile = pixelToTile(e.getX(), e.getY());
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
                updateTokenInterpolation(dt);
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
                if (!animatedCoords.containsKey(p.getPlayerId())) {
                    double[] target = tileCenter(p.getPosition());
                    animatedCoords.put(p.getPlayerId(), new double[]{target[0], target[1]});
                }
            }
        }
        render();
    }

    private void updateTokenInterpolation(double dt) {
        if (currentState == null || currentState.getPlayers() == null) return;
        boolean animate = GameSettings.getInstance().isAnimationsEnabled();
        double speed = 8.5 * GameSettings.getInstance().getAnimationSpeed();

        for (Player p : currentState.getPlayers()) {
            double[] target = tileCenter(p.getPosition());
            double[] cur = animatedCoords.computeIfAbsent(p.getPlayerId(), k -> new double[]{target[0], target[1]});
            if (!animate) {
                cur[0] = target[0];
                cur[1] = target[1];
            } else {
                double factor = Math.min(1.0, dt * speed);
                cur[0] += (target[0] - cur[0]) * factor;
                cur[1] += (target[1] - cur[1]) * factor;
            }
        }
    }

    private double getTileSize() {
        return Math.min(getWidth(), getHeight()) / 10.0;
    }

    private double[] tileCenter(int tileNum) {
        double ts = getTileSize();
        int row = GameBoard.getRowForTile(tileNum); // 0 bottom .. 9 top
        int col = GameBoard.getColForTile(tileNum); // 0 left .. 9 right
        double x = (col + 0.5) * ts;
        double y = (9 - row + 0.5) * ts;
        return new double[]{x, y};
    }

    private int pixelToTile(double px, double py) {
        double ts = getTileSize();
        int col = (int) (px / ts);
        int visualRow = (int) (py / ts);
        if (col < 0 || col > 9 || visualRow < 0 || visualRow > 9) return -1;
        int row = 9 - visualRow;
        int offset = (row % 2 == 0) ? col : (9 - col);
        return row * 10 + offset + 1;
    }

    public void render() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        double ts = getTileSize();

        // Outer golden board frame backdrop
        gc.setFill(Color.web("#0B1220"));
        gc.fillRect(0, 0, w, h);

        if (currentState == null || currentState.getTiles() == null || currentState.getTiles().isEmpty()) {
            drawEmptyGrid(gc, ts);
            return;
        }

        // 1. Draw all 100 Tiles
        for (Tile tile : currentState.getTiles()) {
            drawTile(gc, tile, ts);
        }

        // 2. Draw Ladders (underneath players)
        if (currentState.getLadders() != null) {
            for (Ladder ladder : currentState.getLadders()) {
                drawLadder(gc, ladder, ts);
            }
        }

        // 3. Draw Snakes (curvy fantasy serpents)
        if (currentState.getSnakes() != null) {
            for (Snake snake : currentState.getSnakes()) {
                drawSnake(gc, snake, ts);
            }
        }

        // 4. Draw Visible Secret Traps (only viewer's own traps are sent by server!)
        if (currentState.getVisibleTraps() != null) {
            for (Trap trap : currentState.getVisibleTraps()) {
                drawTrapBadge(gc, trap, ts);
            }
        }

        // 5. Trap Placement Mode overlay highlight
        if (trapPlacementMode && hoveredTile > Constants.START_TILE && hoveredTile < Constants.FINISH_TILE) {
            drawPlacementHighlight(gc, hoveredTile, ts);
        }

        // 6. Draw Player Tokens with non-overlapping offsets when sharing a tile
        drawPlayers(gc, ts);

        // Outer crisp golden frame border
        gc.setStroke(Color.web("#F5C542", 0.85));
        gc.setLineWidth(3);
        gc.strokeRect(1.5, 1.5, ts * 10 - 3, ts * 10 - 3);
    }

    private void drawEmptyGrid(GraphicsContext gc, double ts) {
        for (int num = 1; num <= 100; num++) {
            int row = GameBoard.getRowForTile(num);
            int col = GameBoard.getColForTile(num);
            double x = col * ts;
            double y = (9 - row) * ts;
            gc.setFill((row + col) % 2 == 0 ? Color.web("#17243A") : Color.web("#1D3434"));
            gc.fillRect(x, y, ts, ts);
            gc.setStroke(Color.web("#2B4162", 0.5));
            gc.strokeRect(x, y, ts, ts);
        }
    }

    private void drawTile(GraphicsContext gc, Tile tile, double ts) {
        double x = tile.getCol() * ts;
        double y = (9 - tile.getRow()) * ts;

        Color baseColor = ((tile.getRow() + tile.getCol()) % 2 == 0)
                ? Color.web("#182740")
                : Color.web("#1C3836");

        Color fill = switch (tile.getType()) {
            case START -> Color.web("#1E5245");
            case FINISH -> Color.web("#5C4312");
            case COIN -> Color.web("#2D3A28");
            case BONUS -> Color.web("#3D371B");
            case TRAP -> Color.web("#3F1D27");
            case SPECIAL -> Color.web("#2B214D");
            case SNAKE -> Color.web("#331B24");
            case LADDER -> Color.web("#1A3B31");
            default -> baseColor;
        };

        gc.setFill(fill);
        gc.fillRect(x + 1, y + 1, ts - 2, ts - 2);

        // Subtle inner bevel
        gc.setStroke(Color.web("#F5C542", tile.getType() == TileType.FINISH ? 0.85 : 0.16));
        gc.setLineWidth(tile.getType() == TileType.FINISH ? 2.2 : 1.0);
        gc.strokeRect(x + 1, y + 1, ts - 2, ts - 2);

        // Tile Number top-left
        gc.setFill(Color.web("#CBD5E1", 0.85));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, Math.max(10, ts * 0.19)));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setTextBaseline(VPos.TOP);
        gc.fillText(String.valueOf(tile.getNumber()), x + 4, y + 3);

        // Tile Special Icon Center-Bottom
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        double cx = x + ts * 0.52;
        double cy = y + ts * 0.58;

        switch (tile.getType()) {
            case START -> {
                gc.setFill(Color.web("#42A66C"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, ts * 0.22));
                gc.fillText("เริ่ม", cx, cy);
            }
            case FINISH -> {
                gc.setFill(Color.web("#F5C542"));
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, ts * 0.34));
                gc.fillText("★", cx, cy - ts * 0.10);
                gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, ts * 0.17));
                gc.fillText("เส้นชัย", cx, cy + ts * 0.22);
            }
            case COIN -> {
                gc.setFill(Color.web("#F5C542"));
                gc.fillOval(cx - ts * 0.16, cy - ts * 0.16, ts * 0.32, ts * 0.32);
                gc.setStroke(Color.web("#FFF2A6"));
                gc.setLineWidth(1.3);
                gc.strokeOval(cx - ts * 0.16, cy - ts * 0.16, ts * 0.32, ts * 0.32);
                gc.setFill(Color.web("#101827"));
                gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, ts * 0.16));
                gc.fillText("+2", cx, cy);
            }
            case BONUS -> {
                gc.setFill(Color.web("#F28C28"));
                gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, ts * 0.22));
                gc.fillText("✦+" + Math.max(3, tile.getCoinValue()), cx, cy);
            }
            case TRAP -> {
                gc.setFill(Color.web("#D94B4B"));
                gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, ts * 0.24));
                gc.fillText("▲", cx, cy);
            }
            case SPECIAL -> {
                gc.setFill(Color.web("#A78BFA"));
                gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, ts * 0.28));
                gc.fillText("❖", cx, cy);
            }
            default -> {}
        }

        // If trap placement mode is active, softly outline valid tiles
        if (trapPlacementMode && tile.getNumber() > 1 && tile.getNumber() < 100) {
            gc.setStroke(Color.web("#F28C28", 0.28 + 0.12 * Math.sin(pulsePhase)));
            gc.setLineWidth(1.4);
            gc.strokeRect(x + 2, y + 2, ts - 4, ts - 4);
        }
    }

    private void drawLadder(GraphicsContext gc, Ladder ladder, double ts) {
        double[] start = tileCenter(ladder.getBottomTile());
        double[] end = tileCenter(ladder.getTopTile());

        double dx = end[0] - start[0];
        double dy = end[1] - start[1];
        double len = Math.hypot(dx, dy);
        if (len < 1) return;

        double nx = -dy / len;
        double ny = dx / len;
        double halfWidth = ts * 0.17;

        Color railColor = ladder.isGolden() ? Color.web("#F5C542") : Color.web("#D49B54");
        Color rungColor = ladder.isGolden() ? Color.web("#FFF0A8") : Color.web("#E6B87A");

        // Shadow
        gc.setStroke(Color.rgb(0, 0, 0, 0.42));
        gc.setLineWidth(ts * 0.08);
        gc.strokeLine(start[0] + nx * halfWidth + 3, start[1] + ny * halfWidth + 3,
                end[0] + nx * halfWidth + 3, end[1] + ny * halfWidth + 3);
        gc.strokeLine(start[0] - nx * halfWidth + 3, start[1] - ny * halfWidth + 3,
                end[0] - nx * halfWidth + 3, end[1] - ny * halfWidth + 3);

        // Rungs
        int rungs = Math.max(4, (int) (len / (ts * 0.34)));
        gc.setStroke(rungColor);
        gc.setLineWidth(ts * 0.055);
        for (int i = 1; i < rungs; i++) {
            double t = (double) i / rungs;
            double rx = start[0] + dx * t;
            double ry = start[1] + dy * t;
            gc.strokeLine(rx - nx * halfWidth, ry - ny * halfWidth,
                    rx + nx * halfWidth, ry + ny * halfWidth);
        }

        // Side Rails
        gc.setStroke(railColor);
        gc.setLineWidth(ts * 0.075);
        gc.strokeLine(start[0] + nx * halfWidth, start[1] + ny * halfWidth,
                end[0] + nx * halfWidth, end[1] + ny * halfWidth);
        gc.strokeLine(start[0] - nx * halfWidth, start[1] - ny * halfWidth,
                end[0] - nx * halfWidth, end[1] - ny * halfWidth);
    }

    private void drawSnake(GraphicsContext gc, Snake snake, double ts) {
        double[] head = tileCenter(snake.getHeadTile());
        double[] tail = tileCenter(snake.getTailTile());

        double dx = tail[0] - head[0];
        double dy = tail[1] - head[1];
        double len = Math.hypot(dx, dy);
        if (len < 1) return;

        double nx = -dy / len;
        double ny = dx / len;
        double bend = ts * 0.85;

        double ctrl1X = head[0] + dx * 0.33 + nx * bend;
        double ctrl1Y = head[1] + dy * 0.33 + ny * bend;
        double ctrl2X = head[0] + dx * 0.66 - nx * bend;
        double ctrl2Y = head[1] + dy * 0.66 - ny * bend;

        Color bodyColor = snake.isSpecial() ? Color.web("#E11D48") : Color.web("#D94B4B");
        Color stripeColor = snake.isSpecial() ? Color.web("#F5C542") : Color.web("#F28C28");

        // Shadow curve
        gc.save();
        gc.setStroke(Color.rgb(0, 0, 0, 0.4));
        gc.setLineWidth(ts * 0.17);
        gc.beginPath();
        gc.moveTo(head[0] + 3, head[1] + 4);
        gc.bezierCurveTo(ctrl1X + 3, ctrl1Y + 4, ctrl2X + 3, ctrl2Y + 4, tail[0] + 3, tail[1] + 4);
        gc.stroke();

        // Main serpent body
        gc.setStroke(new LinearGradient(head[0], head[1], tail[0], tail[1], false, CycleMethod.NO_CYCLE,
                new Stop(0, bodyColor), new Stop(1, Color.web("#7F1D1D"))));
        gc.setLineWidth(ts * 0.15);
        gc.beginPath();
        gc.moveTo(head[0], head[1]);
        gc.bezierCurveTo(ctrl1X, ctrl1Y, ctrl2X, ctrl2Y, tail[0], tail[1]);
        gc.stroke();

        // Dashed scale accent
        gc.setStroke(stripeColor);
        gc.setLineWidth(ts * 0.055);
        gc.setLineDashes(ts * 0.14, ts * 0.14);
        gc.beginPath();
        gc.moveTo(head[0], head[1]);
        gc.bezierCurveTo(ctrl1X, ctrl1Y, ctrl2X, ctrl2Y, tail[0], tail[1]);
        gc.stroke();
        gc.setLineDashes(null);

        // Snake Head
        double hr = ts * 0.17;
        gc.setFill(bodyColor);
        gc.fillOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(1.3);
        gc.strokeOval(head[0] - hr, head[1] - hr, hr * 2, hr * 2);

        // Glowing Yellow Eyes
        gc.setFill(Color.web("#FEF08A"));
        gc.fillOval(head[0] - hr * 0.45, head[1] - hr * 0.35, hr * 0.32, hr * 0.32);
        gc.fillOval(head[0] + hr * 0.13, head[1] - hr * 0.35, hr * 0.32, hr * 0.32);

        // Tail tip dot
        gc.setFill(Color.web("#991B1B"));
        gc.fillOval(tail[0] - ts * 0.06, tail[1] - ts * 0.06, ts * 0.12, ts * 0.12);
        gc.restore();
    }

    private void drawTrapBadge(GraphicsContext gc, Trap trap, double ts) {
        double[] c = tileCenter(trap.getTileNumber());
        double r = ts * 0.24;
        gc.setFill(Color.web("#D94B4B", 0.32));
        gc.fillOval(c[0] - r, c[1] - r, r * 2, r * 2);
        gc.setStroke(Color.web("#F28C28", 0.95));
        gc.setLineWidth(2.0);
        gc.strokeOval(c[0] - r, c[1] - r, r * 2, r * 2);

        gc.setFill(Color.web("#FFF1D6"));
        gc.setFont(Font.font("Leelawadee UI", FontWeight.BOLD, ts * 0.16));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText("กับดัก", c[0], c[1]);
    }

    private void drawPlacementHighlight(GraphicsContext gc, int tileNum, double ts) {
        int row = GameBoard.getRowForTile(tileNum);
        int col = GameBoard.getColForTile(tileNum);
        double x = col * ts;
        double y = (9 - row) * ts;
        gc.setFill(Color.web("#F28C28", 0.35));
        gc.fillRect(x + 2, y + 2, ts - 4, ts - 4);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(3.0);
        gc.strokeRect(x + 2, y + 2, ts - 4, ts - 4);
    }

    private void drawPlayers(GraphicsContext gc, double ts) {
        List<Player> players = currentState.getPlayers();
        if (players == null || players.isEmpty()) return;

        // Group players by current tile so tokens never overlap on the same tile!
        Map<Integer, List<Player>> grouped = new HashMap<>();
        for (Player p : players) {
            grouped.computeIfAbsent(p.getPosition(), k -> new ArrayList<>()).add(p);
        }

        double[][] offsets4 = {
                {-ts * 0.21, -ts * 0.18},
                { ts * 0.21, -ts * 0.18},
                {-ts * 0.21,  ts * 0.20},
                { ts * 0.21,  ts * 0.20}
        };

        for (Player p : players) {
            List<Player> cellPeers = grouped.getOrDefault(p.getPosition(), List.of(p));
            int idx = cellPeers.indexOf(p);
            double ox = 0;
            double oy = 0;
            if (cellPeers.size() == 2) {
                ox = (idx == 0 ? -ts * 0.20 : ts * 0.20);
            } else if (cellPeers.size() >= 3) {
                int slot = Math.min(idx, 3);
                ox = offsets4[slot][0];
                oy = offsets4[slot][1];
            }

            double[] pos = animatedCoords.getOrDefault(p.getPlayerId(), tileCenter(p.getPosition()));
            double cx = pos[0] + ox;
            double cy = pos[1] + oy;
            double radius = (cellPeers.size() > 1) ? ts * 0.19 : ts * 0.24;

            boolean isCurrentTurn = p.getPlayerId().equals(currentState.getCurrentTurnPlayerId());
            if (isCurrentTurn) {
                double haloR = radius + 4 + 2.2 * Math.sin(pulsePhase);
                gc.setStroke(Color.web("#F5C542", 0.92));
                gc.setLineWidth(2.6);
                gc.strokeOval(cx - haloR, cy - haloR, haloR * 2, haloR * 2);
            }

            // Drop shadow
            gc.setFill(Color.rgb(0, 0, 0, 0.55));
            gc.fillOval(cx - radius + 2, cy - radius + 3, radius * 2, radius * 2);

            // Token disc
            Color tokenColor = Color.web(Constants.getPlayerHexColor(p.getColor()));
            gc.setFill(tokenColor);
            gc.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);

            // Metallic rim
            gc.setStroke(p.isHasProtection() ? Color.web("#67E8F9") : Color.web("#FFFFFF", 0.9));
            gc.setLineWidth(2.0);
            gc.strokeOval(cx - radius, cy - radius, radius * 2, radius * 2);

            // Player initial
            String initial = (p.getName() != null && !p.getName().isBlank())
                    ? p.getName().substring(0, 1).toUpperCase() : "P";
            gc.setFill(Color.web("#0F172A"));
            gc.setFont(Font.font("Segoe UI", FontWeight.EXTRA_BOLD, radius * 1.1));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.CENTER);
            gc.fillText(initial, cx, cy);

            // Frozen / Cursed mini indicator
            if (p.getFrozenTurns() > 0) {
                gc.setStroke(Color.web("#38BDF8"));
                gc.setLineWidth(2.2);
                gc.strokeOval(cx - radius - 2, cy - radius - 2, (radius + 2) * 2, (radius + 2) * 2);
            }
        }
    }
}
