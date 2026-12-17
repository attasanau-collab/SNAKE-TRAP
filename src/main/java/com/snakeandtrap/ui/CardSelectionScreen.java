package com.snakeandtrap.ui;

import com.snakeandtrap.game.CardManager;
import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.Constants;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.util.*;

/**
 * หน้าเลือกการ์ด 5 ใบจาก 25 ใบ (Thai default)
 * แสดงการ์ดขนาดแนวยาว (Portrait Trading Card) ที่มีภาพอยู่ตรงกลางและคำอธิบายอยู่ใต้ภาพการ์ด
 */
public class CardSelectionScreen {

    private final BorderPane root;
    private final CardManager cardManager = new CardManager();
    private final Set<Integer> selectedCardIds = new LinkedHashSet<>();

    private final FlowPane cardGrid = new FlowPane(16, 18);
    private final Label counterLabel = new Label("เลือกแล้ว: 0 / 5");
    private final StackPane inspectorPreviewSlot = new StackPane();
    private final Label inspectorMeta = new Label("คลิกที่การ์ดเพื่อดูรายละเอียดขนาดใหญ่และเลือกเข้าชุด");
    private final HBox playerStatusBar = new HBox(14);
    private final Button confirmBtn = new Button("✓  ยืนยันชุดการ์ด 5 ใบ");

    private CardType activeFilter = null;
    private boolean confirmed = false;

    public CardSelectionScreen(GameState initialState) {
        root = new BorderPane();
        root.setPadding(new Insets(14));

        // Top Header & Filter Tabs
        VBox topBox = new VBox(10);
        topBox.getStyleClass().add("top-hud-bar");

        HBox titleRow = new HBox(16);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("🃏  เลือกชุดการ์ดเริ่มต้น (เลือก 5 จาก 25 ใบ)");
        heading.getStyleClass().add("section-header");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        counterLabel.getStyleClass().add("room-id-badge");
        titleRow.getChildren().addAll(heading, spacer, counterLabel);

        HBox filterRow = new HBox(10);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        Button allBtn = filterBtn("ทั้งหมด (25)", null, "btn-gold");
        Button trapBtn = filterBtn("การ์ดกับดัก (10)", CardType.TRAP, "btn-danger");
        Button luckBtn = filterBtn("การ์ดโชค (10)", CardType.LUCK, "btn-emerald");
        Button specBtn = filterBtn("การ์ดพิเศษ (5)", CardType.SPECIAL, "btn-primary");
        Button randomBtn = new Button("🎲 สุ่มเร็ว 5 ใบ");
        randomBtn.getStyleClass().add("btn-orange");
        randomBtn.setOnAction(e -> {
            if (confirmed) return;
            SoundManager.playClick();
            selectedCardIds.clear();
            List<Card> all = cardManager.getAllCards();
            Collections.shuffle(all);
            for (int i = 0; i < Constants.STARTING_CARD_SELECTION; i++) {
                selectedCardIds.add(all.get(i).getId());
            }
            inspectCard(all.get(0));
            refreshGrid();
        });
        Region fSpacer = new Region();
        HBox.setHgrow(fSpacer, Priority.ALWAYS);
        filterRow.getChildren().addAll(allBtn, trapBtn, luckBtn, specBtn, fSpacer, randomBtn);

        topBox.getChildren().addAll(titleRow, filterRow);
        root.setTop(topBox);

        // Center Scrollable Tall Portrait 25-Card Gallery
        cardGrid.setPadding(new Insets(16));
        cardGrid.setAlignment(Pos.TOP_LEFT);
        ScrollPane scroll = new ScrollPane(cardGrid);
        scroll.setFitToWidth(true);
        root.setCenter(scroll);

        // Right Large Portrait Preview + Confirm Panel
        VBox rightPanel = new VBox(12);
        rightPanel.setPrefWidth(272);
        rightPanel.setAlignment(Pos.TOP_CENTER);
        rightPanel.setPadding(new Insets(14));
        rightPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(rightPanel, new Insets(10, 0, 10, 10));

        Label inspHeader = new Label("ตัวอย่างการ์ดขนาดใหญ่");
        inspHeader.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 15px;");

        inspectorPreviewSlot.setMinHeight(340);
        inspectorPreviewSlot.setAlignment(Pos.CENTER);

        inspectorMeta.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #CBD5E1;");
        inspectorMeta.setWrapText(true);

        Region rSpacer = new Region();
        VBox.setVgrow(rSpacer, Priority.ALWAYS);

        confirmBtn.getStyleClass().add("btn-gold");
        confirmBtn.setMaxWidth(Double.MAX_VALUE);
        confirmBtn.setPrefHeight(48);
        confirmBtn.setDisable(true);
        SceneManager.addHoverAnimation(confirmBtn);
        confirmBtn.setOnAction(e -> {
            if (selectedCardIds.size() != Constants.STARTING_CARD_SELECTION || confirmed) return;
            SoundManager.playCardUse();
            confirmed = true;
            confirmBtn.setDisable(true);
            confirmBtn.setText("⏳ รอผู้เล่นคนอื่นยืนยัน...");
            ConnectionManager.getInstance().submitCardSelection(new ArrayList<>(selectedCardIds));
        });

        rightPanel.getChildren().addAll(inspHeader, inspectorPreviewSlot, inspectorMeta, rSpacer, confirmBtn);
        root.setRight(rightPanel);

        // Bottom Player Confirmation Status Bar
        playerStatusBar.setAlignment(Pos.CENTER_LEFT);
        playerStatusBar.getStyleClass().add("bottom-hud-bar");
        root.setBottom(playerStatusBar);

        inspectCard(cardManager.getCardById(1));
        refreshGrid();
        updateGameState(initialState);
    }

    private Button filterBtn(String text, CardType type, String styleClass) {
        Button b = new Button(text);
        b.getStyleClass().add(styleClass);
        b.setOnAction(e -> {
            SoundManager.playClick();
            activeFilter = type;
            refreshGrid();
        });
        return b;
    }

    private void refreshGrid() {
        cardGrid.getChildren().clear();
        List<Card> list = (activeFilter == null)
                ? cardManager.getAllCards()
                : cardManager.getCardsByType(activeFilter);

        for (Card c : list) {
            cardGrid.getChildren().add(createCardTile(c));
        }
        counterLabel.setText("เลือกแล้ว: " + selectedCardIds.size() + " / " + Constants.STARTING_CARD_SELECTION);
        if (!confirmed) {
            confirmBtn.setDisable(selectedCardIds.size() != Constants.STARTING_CARD_SELECTION);
        }
    }

    private VBox createCardTile(Card card) {
        CardView cardView = new CardView(card, CardView.Size.PORTRAIT, true);
        boolean isSelected = selectedCardIds.contains(card.getId());
        cardView.setSelected(isSelected, "✓ เลือกแล้ว");

        cardView.setOnMouseClicked(e -> {
            inspectCard(card);
            if (confirmed) return;
            SoundManager.playClick();
            if (selectedCardIds.contains(card.getId())) {
                selectedCardIds.remove(card.getId());
            } else {
                if (selectedCardIds.size() >= Constants.STARTING_CARD_SELECTION) {
                    SceneManager.getInstance().showToast("คุณเลือกครบ 5 ใบแล้ว! กดยกเลิกใบเดิมก่อนเลือกใหม่", true);
                    return;
                }
                selectedCardIds.add(card.getId());
            }
            refreshGrid();
        });

        return cardView;
    }

    private void inspectCard(Card card) {
        if (card == null) return;
        inspectorPreviewSlot.getChildren().setAll(new CardView(card, CardView.Size.PREVIEW, true));
        inspectorMeta.setText(card.getType().getDisplayName()
                + "  •  ราคาในร้านค้า: " + card.getPrice() + " เหรียญ  •  ใช้ได้ " + card.getMaxUses() + " ครั้ง");
    }

    public void updateGameState(GameState state) {
        if (state == null || state.getPlayers() == null) return;
        playerStatusBar.getChildren().clear();
        Label lbl = new Label("สถานะการยืนยันการ์ด:");
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542;");
        playerStatusBar.getChildren().add(lbl);

        for (Player p : state.getPlayers()) {
            Label badge = new Label(p.getName() + ": " + (p.isCardsConfirmed() ? "✓ ยืนยันแล้ว" : "กำลังเลือก..."));
            badge.setStyle(p.isCardsConfirmed()
                    ? "-fx-background-color: #254A3C; -fx-text-fill: #42A66C; -fx-font-weight: bold; -fx-padding: 5 12; -fx-background-radius: 12;"
                    : "-fx-background-color: #1E293B; -fx-text-fill: #CBD5E1; -fx-padding: 5 12; -fx-background-radius: 12;");
            playerStatusBar.getChildren().add(badge);
        }
    }

    public Parent getRoot() {
        return root;
    }
}
