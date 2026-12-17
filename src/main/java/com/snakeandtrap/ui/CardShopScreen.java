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
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.util.List;

/**
 * ร้านค้าการ์ดในเกม (Thai default) พร้อมการ์ดแนวยาวและคำอธิบายใต้ภาพการ์ด
 */
public class CardShopScreen {

    private final StackPane overlay;
    private final Label balanceLabel = new Label();
    private final Label handInfoLabel = new Label();
    private final FlowPane stockGrid = new FlowPane(16, 16);
    private final Runnable onClose;

    public CardShopScreen(GameState state, String localPlayerId, Runnable onClose) {
        this.onClose = onClose;
        this.overlay = new StackPane();
        this.overlay.setStyle("-fx-background-color: rgba(5, 10, 20, 0.80);");
        this.overlay.setPadding(new Insets(22));

        VBox modal = new VBox(14);
        modal.setMaxWidth(920);
        modal.setMaxHeight(690);
        modal.getStyleClass().add("panel-card");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("🛒  ร้านค้าการ์ดเวทมนตร์");
        title.getStyleClass().add("section-header");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        balanceLabel.getStyleClass().add("room-id-badge");
        header.getChildren().addAll(title, sp, balanceLabel);

        Label subtitle = new Label("สุ่มเปลี่ยนสินค้าทุก 3 รอบ  •  การ์ดกับดัก 3 เหรียญ  |  การ์ดโชค 4 เหรียญ  |  การ์ดพิเศษ 5 เหรียญ  •  ถือได้สูงสุด 5 ใบไม่ซ้ำ");
        subtitle.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 13px;");
        handInfoLabel.setStyle("-fx-text-fill: #42A66C; -fx-font-weight: bold; -fx-font-size: 13.5px;");

        stockGrid.setAlignment(Pos.CENTER);
        stockGrid.setPadding(new Insets(8));
        ScrollPane stockScroll = new ScrollPane(stockGrid);
        stockScroll.setFitToWidth(true);
        VBox.setVgrow(stockScroll, Priority.ALWAYS);

        Button closeBtn = new Button("✖  ยกเลิก / ปิดร้านค้า");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setPrefWidth(220);
        SceneManager.addHoverAnimation(closeBtn);
        closeBtn.setOnAction(e -> {
            SoundManager.playClick();
            if (this.onClose != null) this.onClose.run();
        });

        HBox footer = new HBox(closeBtn);
        footer.setAlignment(Pos.CENTER);

        modal.getChildren().addAll(header, subtitle, handInfoLabel, stockScroll, footer);
        overlay.getChildren().add(modal);

        refresh(state, localPlayerId);
    }

    public void refresh(GameState state, String localPlayerId) {
        if (state == null) return;
        Player me = state.getPlayerById(localPlayerId);
        boolean myTurn = localPlayerId != null && localPlayerId.equals(state.getCurrentTurnPlayerId());

        int coins = me != null ? me.getCoins() : 0;
        int handSize = me != null ? me.getHand().size() : 0;
        balanceLabel.setText("🪙 " + coins + " เหรียญ");
        handInfoLabel.setText("การ์ดบนมือคุณ: " + handSize + " / " + Constants.MAX_HAND_SIZE + " ใบ"
                + (myTurn ? "  •  สามารถซื้อการ์ดได้ตอนนี้!" : "  •  รอให้ถึงเทิร์นของคุณก่อนจึงจะซื้อได้"));

        stockGrid.getChildren().clear();
        List<Card> stock = state.getShopStock();
        if (stock == null || stock.isEmpty()) {
            Label empty = new Label("สินค้าหมดแล้ว! ร้านค้าจะสุ่มเติมใหม่ในรอบถัดไป (ทุก 3 รอบ)");
            empty.setStyle("-fx-text-fill: #F5C542; -fx-font-size: 15px; -fx-font-weight: bold;");
            stockGrid.getChildren().add(empty);
            return;
        }

        for (Card card : stock) {
            stockGrid.getChildren().add(buildShopCard(card, me, myTurn));
        }
    }

    private VBox buildShopCard(Card card, Player me, boolean myTurn) {
        VBox wrapper = new VBox(8);
        wrapper.setAlignment(Pos.TOP_CENTER);

        CardView cardView = new CardView(card, CardView.Size.PORTRAIT, true);

        boolean canAfford = me != null && me.getCoins() >= card.getPrice();
        boolean handHasSpace = me != null && me.getHand().size() < Constants.MAX_HAND_SIZE;
        boolean alreadyOwned = me != null && me.hasCardInHand(card.getId());

        Button buyBtn = new Button("ซื้อการ์ด  (" + card.getPrice() + " 🪙)");
        buyBtn.getStyleClass().add("btn-gold");
        buyBtn.setPrefWidth(184);

        if (!myTurn) {
            buyBtn.setDisable(true);
            buyBtn.setText("รอเทิร์นของคุณ");
        } else if (alreadyOwned) {
            buyBtn.setDisable(true);
            buyBtn.setText("มีการ์ดนี้แล้ว");
        } else if (!handHasSpace) {
            buyBtn.setDisable(true);
            buyBtn.setText("การ์ดเต็มมือ (5/5)");
        } else if (!canAfford) {
            buyBtn.setDisable(true);
            buyBtn.setText("เหรียญไม่พอ (" + card.getPrice() + " 🪙)");
        }

        buyBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().buyCard(card.getId());
        });

        wrapper.getChildren().addAll(cardView, buyBtn);
        return wrapper;
    }

    public Parent getRoot() {
        return overlay;
    }
}
