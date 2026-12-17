package com.snakeandtrap.ui;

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

import java.util.List;
import java.util.stream.Collectors;

/**
 * ร้านค้าการ์ด 25 ใบ (เปิดใช้งานเมื่อเดินไปตกช่องร้านค้า 🛒 บนกระดาน)
 */
public class CardShopScreen {

    private final StackPane overlay;
    private final Label balanceLabel = new Label();
    private final Label handInfoLabel = new Label();
    private final FlowPane stockGrid = new FlowPane(14, 16);
    private final Runnable onClose;

    private GameState lastState;
    private String lastLocalPlayerId;
    private CardType activeFilter = null; // null = ALL 25

    public CardShopScreen(GameState state, String localPlayerId, Runnable onClose) {
        this.onClose = onClose;
        this.overlay = new StackPane();
        this.overlay.setStyle("-fx-background-color: rgba(5, 10, 20, 0.82);");
        this.overlay.setPadding(new Insets(18));

        VBox modal = new VBox(12);
        modal.setMaxWidth(980);
        modal.setMaxHeight(700);
        modal.getStyleClass().add("panel-card");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("🛒  ร้านค้าการ์ดเวทมนตร์ (เลือกซื้อได้จากทั้ง 25 ใบ)");
        title.getStyleClass().add("section-header");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        balanceLabel.getStyleClass().add("room-id-badge");
        header.getChildren().addAll(title, sp, balanceLabel);

        Label subtitle = new Label("การ์ดกับดัก 3 เหรียญ  |  การ์ดโชค 4 เหรียญ  |  การ์ดพิเศษ 5 เหรียญ  •  ถือได้สูงสุด 5 ใบไม่ซ้ำ");
        subtitle.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 13px;");
        handInfoLabel.setStyle("-fx-text-fill: #42A66C; -fx-font-weight: bold; -fx-font-size: 13.5px;");

        // Category Filter Bar for 25 cards
        HBox filterBar = new HBox(10);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getChildren().addAll(
                filterBtn("ทั้งหมด (25)", null, "btn-gold"),
                filterBtn("การ์ดกับดัก (10)", CardType.TRAP, "btn-danger"),
                filterBtn("การ์ดโชค (10)", CardType.LUCK, "btn-emerald"),
                filterBtn("การ์ดพิเศษ (5)", CardType.SPECIAL, "btn-primary")
        );

        stockGrid.setAlignment(Pos.CENTER);
        stockGrid.setPadding(new Insets(8));
        ScrollPane stockScroll = new ScrollPane(stockGrid);
        stockScroll.setFitToWidth(true);
        VBox.setVgrow(stockScroll, Priority.ALWAYS);

        Button closeBtn = new Button("✖  ปิดร้านค้า");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setPrefWidth(190);
        SceneManager.addHoverAnimation(closeBtn);
        closeBtn.setOnAction(e -> {
            SoundManager.playClick();
            if (this.onClose != null) this.onClose.run();
        });

        Button closeAndEndBtn = new Button("✓  เสร็จสิ้นและจบเทิร์น");
        closeAndEndBtn.getStyleClass().add("btn-gold");
        closeAndEndBtn.setPrefWidth(220);
        SceneManager.addHoverAnimation(closeAndEndBtn);
        closeAndEndBtn.setOnAction(e -> {
            SoundManager.playClick();
            if (this.onClose != null) this.onClose.run();
            if (lastState != null && lastLocalPlayerId != null) {
                Player me = lastState.getPlayerById(lastLocalPlayerId);
                if (me != null && me.isRolledThisTurn() && lastLocalPlayerId.equals(lastState.getCurrentTurnPlayerId())) {
                    ConnectionManager.getInstance().endTurn();
                }
            }
        });

        HBox footer = new HBox(14, closeBtn, closeAndEndBtn);
        footer.setAlignment(Pos.CENTER);

        modal.getChildren().addAll(header, subtitle, handInfoLabel, filterBar, stockScroll, footer);
        overlay.getChildren().add(modal);

        refresh(state, localPlayerId);
    }

    private Button filterBtn(String text, CardType type, String cls) {
        Button b = new Button(text);
        b.getStyleClass().add(cls);
        b.setPadding(new Insets(6, 14, 6, 14));
        b.setOnAction(e -> {
            SoundManager.playClick();
            activeFilter = type;
            refresh(lastState, lastLocalPlayerId);
        });
        return b;
    }

    public void refresh(GameState state, String localPlayerId) {
        if (state == null) return;
        this.lastState = state;
        this.lastLocalPlayerId = localPlayerId;
        Player me = state.getPlayerById(localPlayerId);
        boolean myTurn = localPlayerId != null && localPlayerId.equals(state.getCurrentTurnPlayerId());
        boolean canShop = myTurn && me != null && me.isCanShopThisTurn();

        int coins = me != null ? me.getCoins() : 0;
        int handSize = me != null ? me.getHand().size() : 0;
        balanceLabel.setText("🪙 " + coins + " เหรียญ");
        handInfoLabel.setText("การ์ดบนมือคุณ: " + handSize + " / " + Constants.MAX_HAND_SIZE + " ใบ"
                + (canShop ? "  •  🛒 คุณอยู่ที่ช่องร้านค้า! เลือกซื้อการ์ดได้เลย"
                : "  •  ดูรายการการ์ด 25 ใบ (ต้องตกช่องร้านค้า 🛒 บนกระดานก่อนจึงจะกดซื้อได้)"));

        stockGrid.getChildren().clear();
        List<Card> stock = state.getShopStock();
        if (stock == null || stock.isEmpty()) return;

        List<Card> filtered = (activeFilter == null)
                ? stock
                : stock.stream().filter(c -> c.getType() == activeFilter).collect(Collectors.toList());

        for (Card card : filtered) {
            stockGrid.getChildren().add(buildShopCard(card, me, canShop));
        }
    }

    private VBox buildShopCard(Card card, Player me, boolean canShop) {
        VBox wrapper = new VBox(8);
        wrapper.setAlignment(Pos.TOP_CENTER);

        CardView cardView = new CardView(card, CardView.Size.PORTRAIT, true);

        boolean canAfford = me != null && me.getCoins() >= card.getPrice();
        boolean handHasSpace = me != null && me.getHand().size() < Constants.MAX_HAND_SIZE;
        boolean alreadyOwned = me != null && me.hasCardInHand(card.getId());

        Button buyBtn = new Button("ซื้อการ์ด  (" + card.getPrice() + " 🪙)");
        buyBtn.getStyleClass().add("btn-gold");
        buyBtn.setPrefWidth(184);

        if (!canShop) {
            buyBtn.setDisable(true);
            buyBtn.setText("ต้องตกช่องร้านค้า 🛒");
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
