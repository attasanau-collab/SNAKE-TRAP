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
 * Pre-Match Card Selection Screen (Part 6):
 * Pick 5 unique cards from all 25 cards (10 Trap, 10 Luck, 5 Special) with live counter (X/5),
 * category filter tabs, full card inspector, and synchronized player confirmation tracking.
 */
public class CardSelectionScreen {

    private final BorderPane root;
    private final CardManager cardManager = new CardManager();
    private final Set<Integer> selectedCardIds = new LinkedHashSet<>();

    private final FlowPane cardGrid = new FlowPane(12, 12);
    private final Label counterLabel = new Label("Selected: 0 / 5");
    private final Label inspectorTitle = new Label("Select a Card to Inspect");
    private final Label inspectorMeta = new Label("");
    private final Label inspectorDesc = new Label("Click any card from the 25-card gallery to inspect its ability and add or remove it from your 5-card starting deck.");
    private final HBox playerStatusBar = new HBox(14);
    private final Button confirmBtn = new Button("✓  CONFIRM 5-CARD DECK");

    private CardType activeFilter = null; // null = ALL
    private boolean confirmed = false;

    public CardSelectionScreen(GameState initialState) {
        root = new BorderPane();
        root.setPadding(new Insets(16));

        // Top Header & Filter Tabs
        VBox topBox = new VBox(10);
        topBox.getStyleClass().add("top-hud-bar");

        HBox titleRow = new HBox(16);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("🃏  DRAFT YOUR STARTING DECK (CHOOSE 5 OF 25)");
        heading.getStyleClass().add("section-header");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        counterLabel.getStyleClass().add("room-id-badge");
        titleRow.getChildren().addAll(heading, spacer, counterLabel);

        HBox filterRow = new HBox(10);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        Button allBtn = filterBtn("ALL (25)", null, "btn-gold");
        Button trapBtn = filterBtn("TRAP (10)", CardType.TRAP, "btn-danger");
        Button luckBtn = filterBtn("LUCK (10)", CardType.LUCK, "btn-emerald");
        Button specBtn = filterBtn("SPECIAL (5)", CardType.SPECIAL, "btn-primary");
        Button randomBtn = new Button("🎲 Quick Random 5");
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
            refreshGrid();
        });
        Region fSpacer = new Region();
        HBox.setHgrow(fSpacer, Priority.ALWAYS);
        filterRow.getChildren().addAll(allBtn, trapBtn, luckBtn, specBtn, fSpacer, randomBtn);

        topBox.getChildren().addAll(titleRow, filterRow);
        root.setTop(topBox);

        // Center Scrollable 25-Card Gallery
        cardGrid.setPadding(new Insets(14));
        cardGrid.setAlignment(Pos.TOP_LEFT);
        ScrollPane scroll = new ScrollPane(cardGrid);
        scroll.setFitToWidth(true);
        root.setCenter(scroll);

        // Right Inspector + Confirm Panel
        VBox rightPanel = new VBox(14);
        rightPanel.setPrefWidth(295);
        rightPanel.setPadding(new Insets(16));
        rightPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(rightPanel, new Insets(12, 0, 12, 12));

        Label inspHeader = new Label("CARD DETAILS");
        inspHeader.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 14px;");
        inspectorTitle.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");
        inspectorTitle.setWrapText(true);
        inspectorMeta.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #F28C28;");
        inspectorDesc.setStyle("-fx-font-size: 13.5px; -fx-text-fill: #E2E8F0; -fx-line-spacing: 3;");
        inspectorDesc.setWrapText(true);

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
            confirmBtn.setText("⏳ WAITING FOR OTHERS...");
            ConnectionManager.getInstance().submitCardSelection(new ArrayList<>(selectedCardIds));
        });

        rightPanel.getChildren().addAll(inspHeader, inspectorTitle, inspectorMeta, inspectorDesc, rSpacer, confirmBtn);
        root.setRight(rightPanel);

        // Bottom Player Confirmation Status Bar
        playerStatusBar.setAlignment(Pos.CENTER_LEFT);
        playerStatusBar.getStyleClass().add("bottom-hud-bar");
        root.setBottom(playerStatusBar);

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
        counterLabel.setText("Selected: " + selectedCardIds.size() + " / " + Constants.STARTING_CARD_SELECTION);
        if (!confirmed) {
            confirmBtn.setDisable(selectedCardIds.size() != Constants.STARTING_CARD_SELECTION);
        }
    }

    private VBox createCardTile(Card card) {
        VBox box = new VBox(6);
        box.setPrefWidth(168);
        box.setPrefHeight(168);
        box.setAlignment(Pos.TOP_LEFT);

        String typeStyle = switch (card.getType()) {
            case TRAP -> "game-card-trap";
            case LUCK -> "game-card-luck";
            case SPECIAL -> "game-card-special";
        };
        box.getStyleClass().add(typeStyle);
        boolean isSelected = selectedCardIds.contains(card.getId());
        if (isSelected) {
            box.getStyleClass().add("game-card-selected");
        }

        HBox head = new HBox(6);
        head.setAlignment(Pos.CENTER_LEFT);
        Label icon = new Label(card.getIconSymbol());
        icon.setStyle("-fx-font-size: 20px;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label badge = new Label(isSelected ? "✓ PICKED" : "#" + card.getId());
        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + (isSelected ? "#F5C542" : "#CBD5E1") + ";");
        head.getChildren().addAll(icon, sp, badge);

        Label name = new Label(card.getName());
        name.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");
        name.setWrapText(true);

        Label cat = new Label(card.getType().getDisplayName() + " • " + card.getPrice() + "c");
        cat.setStyle("-fx-font-size: 11px; -fx-text-fill: #F5C542; -fx-font-weight: bold;");

        Label desc = new Label(card.getDescription());
        desc.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #E2E8F0;");
        desc.setWrapText(true);

        box.getChildren().addAll(head, name, cat, desc);

        box.setOnMouseClicked(e -> {
            inspectCard(card);
            if (confirmed) return;
            SoundManager.playClick();
            if (selectedCardIds.contains(card.getId())) {
                selectedCardIds.remove(card.getId());
            } else {
                if (selectedCardIds.size() >= Constants.STARTING_CARD_SELECTION) {
                    SceneManager.getInstance().showToast("You already selected 5 cards! Deselect one first.", true);
                    return;
                }
                selectedCardIds.add(card.getId());
            }
            refreshGrid();
        });

        return box;
    }

    private void inspectCard(Card card) {
        inspectorTitle.setText(card.getIconSymbol() + "  " + card.getName());
        inspectorMeta.setText(card.getType().getDisplayName() + "  |  Shop Price: " + card.getPrice() + " Coins  |  Uses: " + card.getMaxUses());
        inspectorDesc.setText(card.getDescription());
    }

    public void updateGameState(GameState state) {
        if (state == null || state.getPlayers() == null) return;
        playerStatusBar.getChildren().clear();
        Label lbl = new Label("Deck Lock-in Status:");
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542;");
        playerStatusBar.getChildren().add(lbl);

        for (Player p : state.getPlayers()) {
            Label badge = new Label(p.getName() + ": " + (p.isCardsConfirmed() ? "✓ Confirmed" : "Picking..."));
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
