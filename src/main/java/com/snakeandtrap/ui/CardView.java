package com.snakeandtrap.ui;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Tall Portrait Fantasy Trading Card component.
 * Every card is rendered as a true vertical playing card:
 *   [ Header Ribbon: Name + Coin Cost ]
 *   [ Center Artwork Frame (bespoke art for all 25 cards) ]
 *   [ Category Emblem Strip ]
 *   [ Description Box directly below the card image ]
 */
public class CardView extends VBox {

    public enum Size {
        // Slimmer, sleeker bottom hand cards so they feel crisp and give the 3D board more room
        PORTRAIT(184, 286, 158, 114, 13.0, 11.5),      // Card Selection & Card Shop
        HAND_PORTRAIT(132, 208, 110, 78, 11.5, 10.5),  // Tall card
        BOTTOM_HAND(118, 150, 98, 52, 10.8, 9.6),      // Sleek slim 5 cards in bottom-right
        PREVIEW(226, 326, 196, 136, 14.5, 12.5);       // Large Inspector Preview

        final double width;
        final double height;
        final double artWidth;
        final double artHeight;
        final double titleFont;
        final double descFont;

        Size(double width, double height, double artWidth, double artHeight, double titleFont, double descFont) {
            this.width = width;
            this.height = height;
            this.artWidth = artWidth;
            this.artHeight = artHeight;
            this.titleFont = titleFont;
            this.descFont = descFont;
        }
    }

    private final Card card;
    private final Label statusBadge;
    private boolean selected;

    public CardView(Card card, Size size, boolean showDescriptionInside) {
        this.card = card;
        setSpacing(6);
        setAlignment(Pos.TOP_CENTER);
        setPrefSize(size.width, size.height);
        setMinSize(size.width, size.height);
        setMaxSize(size.width, size.height);
        getStyleClass().addAll(getCardStyleClass(card.getType()), "trading-card-portrait");

        // ===== 1. TOP RIBBON: CARD NAME + COST COIN =====
        HBox topRibbon = new HBox(5);
        topRibbon.setAlignment(Pos.CENTER_LEFT);
        topRibbon.setPadding(new Insets(3, 6, 3, 6));
        topRibbon.setStyle("-fx-background-color: rgba(10, 16, 29, 0.78); -fx-background-radius: 7;");

        Label nameLbl = new Label(card.getName());
        nameLbl.setStyle("-fx-font-size: " + size.titleFont + "px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");
        nameLbl.setWrapText(true);
        nameLbl.setMaxHeight(size == Size.HAND_PORTRAIT || size == Size.BOTTOM_HAND ? 26 : 34);
        HBox.setHgrow(nameLbl, Priority.ALWAYS);

        Label costGem = new Label(card.getPrice() + " $");
        costGem.setMinWidth(Region.USE_PREF_SIZE);
        costGem.setStyle("-fx-background-color: linear-gradient(to bottom, #F7D15C, #C98A14); "
                + "-fx-text-fill: #101827; -fx-font-size: " + (size == Size.HAND_PORTRAIT || size == Size.BOTTOM_HAND ? "10px" : "11px")
                + "; -fx-font-weight: bold; -fx-padding: 1 6 1 6; -fx-background-radius: 9;");

        topRibbon.getChildren().addAll(nameLbl, costGem);

        // ===== 2. CENTER ARTWORK WINDOW =====
        Canvas artCanvas = new Canvas(size.artWidth, size.artHeight);
        drawCardArtwork(artCanvas, card);

        StackPane artFrame = new StackPane(artCanvas);
        artFrame.setStyle("-fx-background-color: #09101E; -fx-border-color: rgba(245, 197, 66, 0.8); "
                + "-fx-border-width: 1.8; -fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 2;");
        artFrame.setMaxSize(size.artWidth + 6, size.artHeight + 6);

        // ===== 3. CATEGORY RIBBON =====
        HBox midRibbon = new HBox(4);
        midRibbon.setAlignment(Pos.CENTER_LEFT);
        midRibbon.setPadding(new Insets(2, 6, 2, 6));
        midRibbon.setStyle("-fx-background-color: " + getRibbonColor(card.getType()) + "; -fx-background-radius: 6;");

        Label typeLbl = new Label(card.getType().getDisplayName());
        typeLbl.setStyle("-fx-font-size: " + (size == Size.HAND_PORTRAIT ? "9.5px" : "10.5px")
                + "; -fx-font-weight: bold; -fx-text-fill: #FFF8DC;");

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        statusBadge = new Label("#" + card.getId());
        statusBadge.setStyle("-fx-font-size: " + (size == Size.HAND_PORTRAIT ? "9.5px" : "10.5px")
                + "; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        midRibbon.getChildren().addAll(typeLbl, sp, statusBadge);

        getChildren().addAll(topRibbon, artFrame, midRibbon);

        // ===== 4. DESCRIPTION PANEL DIRECTLY BELOW THE CARD IMAGE =====
        if (showDescriptionInside) {
            VBox descPanel = new VBox();
            descPanel.setAlignment(Pos.TOP_LEFT);
            descPanel.setPadding(new Insets(5, 7, 5, 7));
            descPanel.getStyleClass().add("card-desc-box");
            VBox.setVgrow(descPanel, Priority.ALWAYS);

            Label descLbl = new Label(card.getDescription());
            descLbl.setWrapText(true);
            descLbl.setStyle("-fx-font-size: " + size.descFont + "px; -fx-text-fill: #F1F5F9; -fx-line-spacing: 1.4;");
            descPanel.getChildren().add(descLbl);
            getChildren().add(descPanel);
        }
    }

    public void setSelected(boolean selected, String badgeText) {
        this.selected = selected;
        getStyleClass().remove("game-card-selected");
        if (selected) {
            getStyleClass().add("game-card-selected");
            statusBadge.setText(badgeText != null ? badgeText : "✓ เลือก");
            statusBadge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #FFF3B0;");
        } else {
            statusBadge.setText("#" + card.getId());
            statusBadge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        }
    }

    public boolean isSelected() {
        return selected;
    }

    public Card getCard() {
        return card;
    }

    private String getCardStyleClass(CardType type) {
        return switch (type) {
            case TRAP -> "game-card-trap";
            case LUCK -> "game-card-luck";
            case SPECIAL -> "game-card-special";
        };
    }

    private String getRibbonColor(CardType type) {
        return switch (type) {
            case TRAP -> "rgba(153, 27, 27, 0.90)";
            case LUCK -> "rgba(22, 101, 52, 0.90)";
            case SPECIAL -> "rgba(76, 29, 149, 0.90)";
        };
    }

    /**
     * Draws bespoke vector fantasy card artwork for every single one of the 25 cards.
     */
    public static void drawCardArtwork(Canvas canvas, Card card) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        double cx = w / 2.0;
        double cy = h / 2.0;
        double s = Math.min(w, h);

        Paint bg = switch (card.getType()) {
            case TRAP -> new RadialGradient(0, 0, cx, cy * 0.85, s * 0.85, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#9A3412")), new Stop(0.55, Color.web("#450A0A")), new Stop(1, Color.web("#18080D")));
            case LUCK -> new RadialGradient(0, 0, cx, cy * 0.85, s * 0.85, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#15803D")), new Stop(0.55, Color.web("#14532D")), new Stop(1, Color.web("#0A1D18")));
            case SPECIAL -> new RadialGradient(0, 0, cx, cy * 0.85, s * 0.85, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#6D28D9")), new Stop(0.55, Color.web("#312E81")), new Stop(1, Color.web("#0F1129")));
        };
        gc.setFill(bg);
        gc.fillRoundRect(0, 0, w, h, 6, 6);

        gc.setStroke(Color.web("#F5C542", 0.25));
        gc.setLineWidth(1.3);
        gc.strokeOval(cx - s * 0.42, cy - s * 0.42, s * 0.84, s * 0.84);

        gc.save();
        switch (card.getAbilityKey()) {
            case "PITFALL" -> {
                gc.setFill(Color.web("#78350F"));
                gc.fillRect(0, cy + s * 0.08, w, h);
                gc.setFill(Color.web("#090D16"));
                gc.fillOval(cx - s * 0.44, cy - s * 0.05, s * 0.88, s * 0.42);
                gc.setStroke(Color.web("#F28C28"));
                gc.setLineWidth(2.2);
                gc.strokeOval(cx - s * 0.44, cy - s * 0.05, s * 0.88, s * 0.42);
                drawDownArrow(gc, cx, cy - s * 0.12, s * 0.28, Color.web("#F5C542"));
            }
            case "BOMB" -> {
                double r = s * 0.28;
                gc.setFill(Color.web("#1E293B"));
                gc.fillOval(cx - r, cy - r * 0.7, r * 2, r * 2);
                gc.setStroke(Color.web("#94A3B8"));
                gc.setLineWidth(2);
                gc.strokeOval(cx - r, cy - r * 0.7, r * 2, r * 2);
                gc.setFill(Color.web("#475569"));
                gc.fillOval(cx - r * 0.55, cy - r * 0.35, r * 0.45, r * 0.45);
                gc.setStroke(Color.web("#D4A373"));
                gc.setLineWidth(2.5);
                gc.beginPath();
                gc.moveTo(cx + r * 0.1, cy - r * 0.7);
                gc.quadraticCurveTo(cx + r * 0.6, cy - r * 1.35, cx + r * 0.95, cy - r * 0.95);
                gc.stroke();
                drawStar(gc, cx + r * 0.95, cy - r * 0.95, s * 0.14, Color.web("#F5C542"), Color.web("#EF4444"));
            }
            case "STICKY_TRAP" -> {
                gc.setStroke(Color.web("#E2E8F0", 0.75));
                gc.setLineWidth(1.5);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    gc.strokeLine(cx, cy, cx + Math.cos(a) * s * 0.45, cy + Math.sin(a) * s * 0.42);
                }
                gc.strokeOval(cx - s * 0.16, cy - s * 0.16, s * 0.32, s * 0.32);
                gc.strokeOval(cx - s * 0.32, cy - s * 0.30, s * 0.64, s * 0.60);
                gc.setFill(Color.web("#F59E0B", 0.72));
                gc.fillOval(cx - s * 0.22, cy - s * 0.15, s * 0.44, s * 0.30);
            }
            case "ICE_TRAP" -> {
                gc.setStroke(Color.web("#7DD3FC"));
                gc.setLineWidth(2.8);
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3.0;
                    double ex = cx + Math.cos(a) * s * 0.36;
                    double ey = cy + Math.sin(a) * s * 0.36;
                    gc.strokeLine(cx, cy, ex, ey);
                    double mx = cx + Math.cos(a) * s * 0.22;
                    double my = cy + Math.sin(a) * s * 0.22;
                    gc.strokeLine(mx, my, mx + Math.cos(a + 0.7) * s * 0.11, my + Math.sin(a + 0.7) * s * 0.11);
                    gc.strokeLine(mx, my, mx + Math.cos(a - 0.7) * s * 0.11, my + Math.sin(a - 0.7) * s * 0.11);
                }
                gc.setFill(Color.web("#E0F2FE"));
                gc.fillOval(cx - s * 0.08, cy - s * 0.08, s * 0.16, s * 0.16);
            }
            case "STORM" -> {
                gc.setStroke(Color.web("#93C5FD"));
                gc.setLineWidth(3);
                gc.strokeOval(cx - s * 0.38, cy - s * 0.32, s * 0.76, s * 0.18);
                gc.strokeOval(cx - s * 0.28, cy - s * 0.10, s * 0.56, s * 0.16);
                gc.strokeOval(cx - s * 0.18, cy + s * 0.10, s * 0.36, s * 0.14);
                gc.strokeOval(cx - s * 0.08, cy + s * 0.26, s * 0.16, s * 0.10);
                gc.setStroke(Color.web("#F5C542"));
                gc.setLineWidth(2.8);
                gc.strokePolyline(
                        new double[]{cx + s * 0.25, cx + s * 0.10, cx + s * 0.22, cx + s * 0.05},
                        new double[]{cy - s * 0.35, cy - s * 0.05, cy - s * 0.02, cy + s * 0.32}, 4);
            }
            case "SWAP_POSITION" -> {
                gc.setFill(Color.web("#3B82F6", 0.55));
                gc.fillOval(cx - s * 0.44, cy - s * 0.20, s * 0.32, s * 0.40);
                gc.setStroke(Color.web("#93C5FD"));
                gc.setLineWidth(2.2);
                gc.strokeOval(cx - s * 0.44, cy - s * 0.20, s * 0.32, s * 0.40);
                gc.setFill(Color.web("#F28C28", 0.55));
                gc.fillOval(cx + s * 0.12, cy - s * 0.20, s * 0.32, s * 0.40);
                gc.setStroke(Color.web("#FDE047"));
                gc.strokeOval(cx + s * 0.12, cy - s * 0.20, s * 0.32, s * 0.40);
                gc.setStroke(Color.web("#FFFFFF"));
                gc.setLineWidth(2.5);
                gc.strokeLine(cx - s * 0.18, cy - s * 0.08, cx + s * 0.18, cy - s * 0.08);
                gc.strokeLine(cx + s * 0.10, cy - s * 0.15, cx + s * 0.18, cy - s * 0.08);
                gc.strokeLine(cx + s * 0.18, cy + s * 0.08, cx - s * 0.18, cy + s * 0.08);
                gc.strokeLine(cx - s * 0.10, cy + s * 0.15, cx - s * 0.18, cy + s * 0.08);
            }
            case "COIN_THEFT" -> {
                gc.setFill(Color.web("#92400E"));
                gc.fillOval(cx - s * 0.26, cy - s * 0.12, s * 0.52, s * 0.46);
                gc.setStroke(Color.web("#F5C542"));
                gc.setLineWidth(2);
                gc.strokeOval(cx - s * 0.26, cy - s * 0.12, s * 0.52, s * 0.46);
                drawCoin(gc, cx + s * 0.24, cy + s * 0.20, s * 0.13);
                drawCoin(gc, cx - s * 0.25, cy - s * 0.22, s * 0.13);
                drawCoin(gc, cx + s * 0.02, cy + s * 0.08, s * 0.14);
            }
            case "GIANT_SNAKE" -> drawCardSnake(gc, cx, cy, s, Color.web("#EF4444"), Color.web("#F5C542"));
            case "SLIPPERY_GROUND" -> {
                gc.setFill(Color.web("#0284C7", 0.78));
                gc.fillOval(cx - s * 0.44, cy - s * 0.12, s * 0.88, s * 0.42);
                gc.setStroke(Color.web("#BAE6FD"));
                gc.setLineWidth(2);
                gc.strokeOval(cx - s * 0.34, cy - s * 0.04, s * 0.68, s * 0.24);
                gc.setFill(Color.web("#E0F2FE"));
                gc.fillOval(cx - s * 0.18, cy - s * 0.28, s * 0.10, s * 0.16);
                gc.fillOval(cx + s * 0.12, cy - s * 0.32, s * 0.12, s * 0.18);
            }
            case "CURSE" -> {
                gc.setFill(Color.web("#581C87", 0.7));
                gc.fillOval(cx - s * 0.34, cy - s * 0.34, s * 0.68, s * 0.68);
                gc.setFill(Color.web("#E2E8F0"));
                gc.fillOval(cx - s * 0.20, cy - s * 0.22, s * 0.40, s * 0.34);
                gc.fillRect(cx - s * 0.11, cy + s * 0.06, s * 0.22, s * 0.16);
                gc.setFill(Color.web("#DC2626"));
                gc.fillOval(cx - s * 0.12, cy - s * 0.10, s * 0.09, s * 0.09);
                gc.fillOval(cx + s * 0.03, cy - s * 0.10, s * 0.09, s * 0.09);
            }
            case "LUCKY_COIN" -> {
                drawCoin(gc, cx - s * 0.20, cy + s * 0.06, s * 0.19);
                drawCoin(gc, cx + s * 0.20, cy + s * 0.06, s * 0.19);
                drawCoin(gc, cx, cy - s * 0.12, s * 0.22);
                drawStar(gc, cx + s * 0.30, cy - s * 0.26, s * 0.11, Color.web("#FFFBEB"), Color.web("#F5C542"));
            }
            case "GOLDEN_BONUS" -> {
                gc.setFill(Color.web("#F5C542"));
                gc.fillPolygon(
                        new double[]{cx - s * 0.34, cx - s * 0.38, cx - s * 0.14, cx, cx + s * 0.14, cx + s * 0.38, cx + s * 0.34},
                        new double[]{cy + s * 0.24, cy - s * 0.16, cy + s * 0.02, cy - s * 0.30, cy + s * 0.02, cy - s * 0.16, cy + s * 0.24}, 7);
                gc.setStroke(Color.web("#FFF3B0"));
                gc.setLineWidth(2);
                gc.strokePolygon(
                        new double[]{cx - s * 0.34, cx - s * 0.38, cx - s * 0.14, cx, cx + s * 0.14, cx + s * 0.38, cx + s * 0.34},
                        new double[]{cy + s * 0.24, cy - s * 0.16, cy + s * 0.02, cy - s * 0.30, cy + s * 0.02, cy - s * 0.16, cy + s * 0.24}, 7);
                gc.setFill(Color.web("#EF4444"));
                gc.fillOval(cx - s * 0.06, cy + s * 0.04, s * 0.12, s * 0.12);
            }
            case "JUMP_FORWARD" -> {
                gc.setStroke(Color.web("#F5C542"));
                gc.setLineWidth(4);
                for (int i = -1; i <= 1; i++) {
                    double ox = cx + i * s * 0.20;
                    gc.strokePolyline(
                            new double[]{ox - s * 0.10, ox + s * 0.08, ox - s * 0.10},
                            new double[]{cy - s * 0.24, cy, cy + s * 0.24}, 3);
                }
            }
            case "PROTECTION" -> drawShield(gc, cx, cy, s, Color.web("#38BDF8"), Color.web("#E0F2FE"));
            case "GOLDEN_SHIELD" -> drawShield(gc, cx, cy, s, Color.web("#F5C542"), Color.web("#FEF08A"));
            case "DICE_REROLL" -> {
                drawMiniDie(gc, cx - s * 0.18, cy + s * 0.05, s * 0.34, 6);
                drawMiniDie(gc, cx + s * 0.20, cy - s * 0.08, s * 0.34, 5);
            }
            case "TELEPORT" -> {
                gc.setStroke(Color.web("#C084FC"));
                gc.setLineWidth(2.6);
                gc.strokeOval(cx - s * 0.36, cy - s * 0.36, s * 0.72, s * 0.72);
                gc.setStroke(Color.web("#38BDF8"));
                gc.strokeOval(cx - s * 0.23, cy - s * 0.23, s * 0.46, s * 0.46);
                drawStar(gc, cx, cy, s * 0.20, Color.web("#FFFFFF"), Color.web("#A855F7"));
            }
            case "RECOVERY" -> {
                gc.setFill(Color.web("#22C55E"));
                gc.fillOval(cx - s * 0.24, cy - s * 0.08, s * 0.48, s * 0.44);
                gc.fillRect(cx - s * 0.09, cy - s * 0.28, s * 0.18, s * 0.22);
                gc.setStroke(Color.web("#DCFCE7"));
                gc.setLineWidth(2);
                gc.strokeOval(cx - s * 0.24, cy - s * 0.08, s * 0.48, s * 0.44);
                gc.setFill(Color.WHITE);
                gc.fillRect(cx - s * 0.04, cy + s * 0.03, s * 0.08, s * 0.22);
                gc.fillRect(cx - s * 0.11, cy + s * 0.10, s * 0.22, s * 0.08);
            }
            case "LUCKY_DICE" -> {
                gc.setFill(Color.web("#4ADE80", 0.7));
                double cr = s * 0.18;
                gc.fillOval(cx - cr * 1.4, cy - cr * 1.2, cr * 1.4, cr * 1.4);
                gc.fillOval(cx, cy - cr * 1.2, cr * 1.4, cr * 1.4);
                gc.fillOval(cx - cr * 1.4, cy, cr * 1.4, cr * 1.4);
                gc.fillOval(cx, cy, cr * 1.4, cr * 1.4);
                drawMiniDie(gc, cx, cy, s * 0.36, 6);
            }
            case "CURSE_REMOVAL" -> {
                drawStar(gc, cx, cy, s * 0.34, Color.web("#FFFBEB"), Color.web("#F5C542"));
                gc.setStroke(Color.web("#4ADE80"));
                gc.setLineWidth(2.4);
                gc.strokeOval(cx - s * 0.36, cy - s * 0.36, s * 0.72, s * 0.72);
            }
            case "DOUBLE_TRAP" -> {
                gc.setStroke(Color.web("#F28C28"));
                gc.setLineWidth(3);
                gc.strokeOval(cx - s * 0.38, cy - s * 0.20, s * 0.36, s * 0.36);
                gc.strokeOval(cx + s * 0.02, cy - s * 0.20, s * 0.36, s * 0.36);
                gc.setFill(Color.web("#F5C542"));
                gc.setFont(Font.font("Georgia", FontWeight.BOLD, s * 0.32));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("×2", cx, cy + s * 0.12);
            }
            case "STEAL_LUCK" -> {
                gc.setStroke(Color.web("#C084FC"));
                gc.setLineWidth(2.5);
                gc.strokeArc(cx - s * 0.35, cy - s * 0.30, s * 0.70, s * 0.60, 20, 260, javafx.scene.shape.ArcType.OPEN);
                drawCoin(gc, cx - s * 0.18, cy - s * 0.08, s * 0.16);
                drawCoin(gc, cx + s * 0.16, cy + s * 0.10, s * 0.16);
                drawStar(gc, cx + s * 0.24, cy - s * 0.20, s * 0.11, Color.WHITE, Color.web("#A855F7"));
            }
            case "TIME_REWIND" -> {
                gc.setFill(Color.web("#38BDF8", 0.75));
                gc.fillPolygon(new double[]{cx - s * 0.22, cx + s * 0.22, cx},
                        new double[]{cy - s * 0.28, cy - s * 0.28, cy}, 3);
                gc.fillPolygon(new double[]{cx - s * 0.22, cx + s * 0.22, cx},
                        new double[]{cy + s * 0.28, cy + s * 0.28, cy}, 3);
                gc.setStroke(Color.web("#F5C542"));
                gc.setLineWidth(2.8);
                gc.strokeLine(cx - s * 0.26, cy - s * 0.30, cx + s * 0.26, cy - s * 0.30);
                gc.strokeLine(cx - s * 0.26, cy + s * 0.30, cx + s * 0.26, cy + s * 0.30);
                gc.strokePolygon(new double[]{cx - s * 0.22, cx + s * 0.22, cx},
                        new double[]{cy - s * 0.28, cy - s * 0.28, cy}, 3);
                gc.strokePolygon(new double[]{cx - s * 0.22, cx + s * 0.22, cx},
                        new double[]{cy + s * 0.28, cy + s * 0.28, cy}, 3);
            }
            case "GOLDEN_LADDER" -> {
                gc.setStroke(Color.web("#F5C542"));
                gc.setLineWidth(4.0);
                gc.strokeLine(cx - s * 0.22, cy + s * 0.35, cx - s * 0.04, cy - s * 0.35);
                gc.strokeLine(cx + s * 0.06, cy + s * 0.35, cx + s * 0.24, cy - s * 0.35);
                gc.setStroke(Color.web("#FEF08A"));
                gc.setLineWidth(2.8);
                for (int i = 0; i < 4; i++) {
                    double t = 0.2 + i * 0.2;
                    double lx = (cx - s * 0.22) + s * 0.18 * t;
                    double ly = (cy + s * 0.35) - s * 0.70 * t;
                    gc.strokeLine(lx, ly, lx + s * 0.28, ly);
                }
                drawStar(gc, cx + s * 0.26, cy - s * 0.26, s * 0.12, Color.WHITE, Color.web("#F5C542"));
            }
            case "SNAKE_CALL" -> drawCardSnake(gc, cx, cy, s, Color.web("#A855F7"), Color.web("#F5C542"));
            default -> drawStar(gc, cx, cy, s * 0.28, Color.web("#F5C542"), Color.web("#F28C28"));
        }
        gc.restore();
    }

    private static void drawCoin(GraphicsContext gc, double cx, double cy, double r) {
        gc.setFill(Color.web("#F5C542"));
        gc.fillOval(cx - r, cy - r, r * 2, r * 2);
        gc.setStroke(Color.web("#FEF08A"));
        gc.setLineWidth(1.8);
        gc.strokeOval(cx - r, cy - r, r * 2, r * 2);
        gc.setFill(Color.web("#92400E"));
        gc.setFont(Font.font("Georgia", FontWeight.BOLD, r * 1.2));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("$", cx, cy + r * 0.42);
    }

    private static void drawShield(GraphicsContext gc, double cx, double cy, double s, Color fill, Color stroke) {
        double[] xs = {cx - s * 0.28, cx, cx + s * 0.28, cx + s * 0.24, cx, cx - s * 0.24};
        double[] ys = {cy - s * 0.24, cy - s * 0.34, cy - s * 0.24, cy + s * 0.08, cy + s * 0.34, cy + s * 0.08};
        gc.setFill(fill);
        gc.fillPolygon(xs, ys, 6);
        gc.setStroke(stroke);
        gc.setLineWidth(2.6);
        gc.strokePolygon(xs, ys, 6);
    }

    private static void drawMiniDie(GraphicsContext gc, double cx, double cy, double sz, int face) {
        gc.setFill(Color.web("#1E293B"));
        gc.fillRoundRect(cx - sz / 2, cy - sz / 2, sz, sz, 7, 7);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(2);
        gc.strokeRoundRect(cx - sz / 2, cy - sz / 2, sz, sz, 7, 7);
        gc.setFill(Color.web("#F5C542"));
        double o = sz * 0.25;
        double d = sz * 0.16;
        gc.fillOval(cx - o - d / 2, cy - o - d / 2, d, d);
        gc.fillOval(cx + o - d / 2, cy - o - d / 2, d, d);
        gc.fillOval(cx - o - d / 2, cy + o - d / 2, d, d);
        gc.fillOval(cx + o - d / 2, cy + o - d / 2, d, d);
        if (face == 5) {
            gc.fillOval(cx - d / 2, cy - d / 2, d, d);
        } else {
            gc.fillOval(cx - o - d / 2, cy - d / 2, d, d);
            gc.fillOval(cx + o - d / 2, cy - d / 2, d, d);
        }
    }

    private static void drawCardSnake(GraphicsContext gc, double cx, double cy, double s, Color body, Color eye) {
        gc.setStroke(body);
        gc.setLineWidth(s * 0.16);
        gc.beginPath();
        gc.moveTo(cx - s * 0.32, cy + s * 0.28);
        gc.bezierCurveTo(cx - s * 0.42, cy - s * 0.10, cx + s * 0.42, cy + s * 0.18, cx + s * 0.14, cy - s * 0.24);
        gc.stroke();
        gc.setStroke(eye);
        gc.setLineWidth(s * 0.05);
        gc.setLineDashes(6, 6);
        gc.beginPath();
        gc.moveTo(cx - s * 0.32, cy + s * 0.28);
        gc.bezierCurveTo(cx - s * 0.42, cy - s * 0.10, cx + s * 0.42, cy + s * 0.18, cx + s * 0.14, cy - s * 0.24);
        gc.stroke();
        gc.setLineDashes(null);
        gc.setFill(body);
        gc.fillOval(cx + s * 0.02, cy - s * 0.36, s * 0.26, s * 0.22);
        gc.setFill(eye);
        gc.fillOval(cx + s * 0.08, cy - s * 0.30, s * 0.06, s * 0.06);
        gc.fillOval(cx + s * 0.18, cy - s * 0.30, s * 0.06, s * 0.06);
    }

    private static void drawStar(GraphicsContext gc, double cx, double cy, double r, Color inner, Color outer) {
        int pts = 8;
        double[] xs = new double[pts];
        double[] ys = new double[pts];
        for (int i = 0; i < pts; i++) {
            double angle = i * Math.PI / 4.0 - Math.PI / 2.0;
            double rad = (i % 2 == 0) ? r : r * 0.38;
            xs[i] = cx + Math.cos(angle) * rad;
            ys[i] = cy + Math.sin(angle) * rad;
        }
        gc.setFill(outer);
        gc.fillPolygon(xs, ys, pts);
        gc.setFill(inner);
        gc.fillOval(cx - r * 0.32, cy - r * 0.32, r * 0.64, r * 0.64);
    }

    /**
     * Renders a small ornate face-down Card Back for friends/opponents on the left panel.
     */
    public static StackPane createMiniCardBack(double width, double height) {
        Canvas c = new Canvas(width, height);
        GraphicsContext gc = c.getGraphicsContext2D();

        gc.setFill(new LinearGradient(0, 0, width, height, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#1E3A5F")), new Stop(0.5, Color.web("#112240")), new Stop(1, Color.web("#0A1529"))));
        gc.fillRoundRect(1, 1, width - 2, height - 2, 6, 6);

        gc.setStroke(Color.web("#F5C542", 0.85));
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(1.5, 1.5, width - 3, height - 3, 6, 6);

        gc.setStroke(Color.web("#F5C542", 0.35));
        gc.setLineWidth(1.0);
        gc.strokeRoundRect(4, 4, width - 8, height - 8, 4, 4);

        // Center diamond emblem
        double cx = width / 2.0;
        double cy = height / 2.0;
        double rx = width * 0.26;
        double ry = height * 0.22;
        gc.setFill(Color.web("#F5C542", 0.85));
        gc.fillPolygon(
                new double[]{cx, cx + rx, cx, cx - rx},
                new double[]{cy - ry, cy, cy + ry, cy}, 4);
        gc.setFill(Color.web("#17243A"));
        gc.fillOval(cx - 2.5, cy - 2.5, 5, 5);

        StackPane pane = new StackPane(c);
        pane.setPrefSize(width, height);
        pane.setMaxSize(width, height);
        return pane;
    }

    private static void drawDownArrow(GraphicsContext gc, double cx, double cy, double len, Color color) {
        gc.setStroke(color);
        gc.setLineWidth(3.2);
        gc.strokeLine(cx, cy - len * 0.5, cx, cy + len * 0.5);
        gc.strokeLine(cx - len * 0.32, cy + len * 0.15, cx, cy + len * 0.5);
        gc.strokeLine(cx + len * 0.32, cy + len * 0.15, cx, cy + len * 0.5);
    }
}
