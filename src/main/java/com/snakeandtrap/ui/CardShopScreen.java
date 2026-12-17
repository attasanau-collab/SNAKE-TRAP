package com.snakeandtrap.ui;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.Constants;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.util.List;

/**
 * In-Game Card Shop Modal Screen (Part 8):
 * Displays rotating shop stock (refreshed every 3 rounds), card prices (3/4/5),
 * current player's coin balance and hand capacity, Buy & Cancel buttons.
 */
public class CardShopScreen {

    private final StackPane overlay;
    private final Label balanceLabel = new Label();
    private final Label handInfoLabel = new Label();
    private final FlowPane stockGrid = new FlowPane(14, 14);
    private final Runnable onClose;

    public CardShopScreen(GameState state, String localPlayerId, Runnable onClose) {
        this.onClose = onClose;
        this.overlay = new StackPane();
        this.overlay.setStyle("-fx-background-color: rgba(5, 10, 20, 0.78);");
        this.overlay.setPadding(new Insets(24));

        VBox modal = new VBox(16);
        modal.setMaxWidth(760);
        modal.setMaxHeight(580);
        modal.getStyleClass().add("panel-card");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("🛒  ARCANE CARD SHOP");
        title.getStyleClass().add("section-header");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        balanceLabel.getStyleClass().add("room-id-badge");
        header.getChildren().addAll(title, sp, balanceLabel);

        Label subtitle = new Label("Stock rotates every 3 rounds  •  Trap: 3c  |  Luck: 4c  |  Special: 5c  •  Max 5 unique cards in hand");
        subtitle.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 13px;");
        handInfoLabel.setStyle("-fx-text-fill: #42A66C; -fx-font-weight: bold; -fx-font-size: 13.5px;");

        stockGrid.setAlignment(Pos.CENTER);
        stockGrid.setPadding(new Insets(8));

        Button closeBtn = new Button("✖  CANCEL / CLOSE SHOP");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setPrefWidth(220);
        SceneManager.addHoverAnimation(closeBtn);
        closeBtn.setOnAction(e -> {
            SoundManager.playClick();
            if (this.onClose != null) this.onClose.run();
        });

        HBox footer = new HBox(closeBtn);
        footer.setAlignment(Pos.CENTER);

        modal.getChildren().addAll(header, subtitle, handInfoLabel, stockGrid, footer);
        overlay.getChildren().add(modal);

        refresh(state, localPlayerId);
    }

    public void refresh(GameState state, String localPlayerId) {
        if (state == null) return;
        Player me = state.getPlayerById(localPlayerId);
        boolean myTurn = localPlayerId != null && localPlayerId.equals(state.getCurrentTurnPlayerId());

        int coins = me != null ? me.getCoins() : 0;
        int handSize = me != null ? me.getHand().size() : 0;
        balanceLabel.setText("🪙 " + coins + " Coins");
        handInfoLabel.setText("Your Hand: " + handSize + " / " + Constants.MAX_HAND_SIZE
                + (myTurn ? "  •  You may purchase cards now!" : "  •  Wait for your turn to buy."));

        stockGrid.getChildren().clear();
        List<Card> stock = state.getShopStock();
        if (stock == null || stock.isEmpty()) {
            Label empty = new Label("Shop is sold out! Restocks at the next 3-round cycle.");
            empty.setStyle("-fx-text-fill: #F5C542; -fx-font-size: 15px; -fx-font-weight: bold;");
            stockGrid.getChildren().add(empty);
            return;
        }

        for (Card card : stock) {
            stockGrid.getChildren().add(buildShopCard(card, me, myTurn));
        }
    }

    private VBox buildShopCard(Card card, Player me, boolean myTurn) {
        VBox box = new VBox(8);
        box.setPrefWidth(215);
        box.setPrefHeight(178);

        String typeStyle = switch (card.getType()) {
            case TRAP -> "game-card-trap";
            case LUCK -> "game-card-luck";
            case SPECIAL -> "game-card-special";
        };
        box.getStyleClass().add(typeStyle);

        Label title = new Label(card.getIconSymbol() + "  " + card.getName());
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");
        title.setWrapText(true);

        Label meta = new Label(card.getType().getDisplayName() + "  •  🪙 " + card.getPrice() + " Coins");
        meta.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        Label desc = new Label(card.getDescription());
        desc.setStyle("-fx-font-size: 12px; -fx-text-fill: #E2E8F0;");
        desc.setWrapText(true);

        Region sp = new Region();
        VBox.setVgrow(sp, Priority.ALWAYS);

        boolean canAfford = me != null && me.getCoins() >= card.getPrice();
        boolean handHasSpace = me != null && me.getHand().size() < Constants.MAX_HAND_SIZE;
        boolean alreadyOwned = me != null && me.hasCardInHand(card.getId());

        Button buyBtn = new Button("BUY  (" + card.getPrice() + " 🪙)");
        buyBtn.getStyleClass().add("btn-gold");
        buyBtn.setMaxWidth(Double.MAX_VALUE);

        if (!myTurn) {
            buyBtn.setDisable(true);
            buyBtn.setText("WAIT FOR TURN");
        } else if (alreadyOwned) {
            buyBtn.setDisable(true);
            buyBtn.setText("ALREADY IN HAND");
        } else if (!handHasSpace) {
            buyBtn.setDisable(true);
            buyBtn.setText("HAND FULL (5/5)");
        } else if (!canAfford) {
            buyBtn.setDisable(true);
            buyBtn.setText("NEED " + card.getPrice() + " COINS");
        }

        buyBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().buyCard(card.getId());
        });

        box.getChildren().addAll(title, meta, desc, sp, buyBtn);
        return box;
    }

    public Parent getRoot() {
        return overlay;
    }
}
