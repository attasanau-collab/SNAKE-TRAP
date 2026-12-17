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
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * หน้าจอเล่นเกมหลัก (ตามเลย์เอาต์ที่ผู้ใช้กำหนด):
 * - ด้านซ้าย: รายชื่อผู้เล่นทุกคน + การ์ดด้านหลังขนาดเล็กของเพื่อน (เห็นเฉพาะหลังการ์ดตามจำนวนที่เหลือ) + ประวัติเหตุการณ์
 * - ตรงกลาง: กระดาน 3D (BoardCanvas 3D Perspective) เดินทีละช่องไม่กระโดดข้าม + ช่องร้านค้า 🛒
 * - ด้านล่างซ้าย: ลูกเต๋า 3D หมุนจริง + ปุ่มทอยลูกเต๋า / จบเทิร์น / ร้านค้า
 * - ด้านล่างขวา: แถวรูปการ์ดแนวยาวของคุณ 5 ใบเรียงแนวนอน + ปุ่มใช้การ์ดที่เลือก
 */
public class GameScreen {

    private final BorderPane root;
    private final BoardCanvas boardCanvas;

    // Top HUD
    private final Label roomTitleLabel = new Label();
    private final Label roundLabel = new Label();
    private final Label turnBannerLabel = new Label();
    private final Label eventBannerLabel = new Label();

    // Left Panel (Players + Friends' Mini Card Backs + Event Log)
    private final VBox playerRosterBox = new VBox(8);
    private final ListView<String> actionLogList = new ListView<>();

    // Center Trap Mode Banner
    private final HBox trapModeBar = new HBox(12);
    private final Label trapModeLabel = new Label();

    // Bottom-Left (3D Dice & Controls)
    private final Dice3DView dice3DView = new Dice3DView(92);
    private final Button rollDiceBtn = new Button("🎲 ทอยลูกเต๋า 3D");
    private final Button endTurnBtn = new Button("⏭ จบเทิร์น");
    private final Button shopBtn = new Button("🛒 ร้านค้า (25 ใบ)");
    private final Label diceResultLabel = new Label("พร้อมทอยลูกเต๋า");

    // Bottom-Right (Player's 5 Horizontal Tall Portrait Cards)
    private final Label myHandHeaderLabel = new Label("🃏 การ์ดบนมือของคุณ (0/5)");
    private final HBox myCardsRow = new HBox(10);
    private final Button useCardBtn = new Button("✨ ใช้การ์ดที่เลือก");

    private GameState currentState;
    private Card selectedHandCard;
    private Card pendingTrapCard;
    private CardShopScreen openShopModal;
    private int lastAnimatedRollSignature = -1;
    private boolean autoOpenedShopForCurrentTurn = false;

    public GameScreen(GameState initialState) {
        root = new BorderPane();

        // ===== TOP BAR =====
        HBox topBar = new HBox(16);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-hud-bar");

        roomTitleLabel.setStyle("-fx-font-size: 16.5px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        roundLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #CBD5E1;");

        Region topSpacer1 = new Region();
        HBox.setHgrow(topSpacer1, Priority.ALWAYS);

        turnBannerLabel.getStyleClass().add("turn-banner-waiting");

        Region topSpacer2 = new Region();
        HBox.setHgrow(topSpacer2, Priority.ALWAYS);

        Button leaveBtn = new Button("ออกจากเกม");
        leaveBtn.getStyleClass().add("btn-danger");
        leaveBtn.setPadding(new Insets(6, 14, 6, 14));
        leaveBtn.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "ต้องการออกจากห้องเกมและกลับหน้าหลักหรือไม่?", ButtonType.YES, ButtonType.NO);
            confirm.setHeaderText("ออกจากเกม?");
            if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                ConnectionManager.getInstance().leaveRoom();
                ConnectionManager.getInstance().shutdownAll();
                SceneManager.getInstance().showMainMenu();
            }
        });

        topBar.getChildren().addAll(roomTitleLabel, roundLabel, topSpacer1, turnBannerLabel, topSpacer2, leaveBtn);

        eventBannerLabel.setMaxWidth(Double.MAX_VALUE);
        eventBannerLabel.setAlignment(Pos.CENTER);
        eventBannerLabel.setStyle("-fx-background-color: linear-gradient(to right, #5B1921, #92400E, #5B1921); -fx-text-fill: #FEF08A; -fx-font-weight: bold; -fx-padding: 5 14; -fx-font-size: 13px;");
        eventBannerLabel.setVisible(false);
        eventBannerLabel.setManaged(false);

        root.setTop(new VBox(topBar, eventBannerLabel));

        // ===== LEFT PANEL: PLAYERS + MINI CARD BACKS + LOG =====
        VBox leftPanel = new VBox(10);
        leftPanel.setPrefWidth(275);
        leftPanel.setPadding(new Insets(12));
        leftPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(leftPanel, new Insets(8, 6, 6, 10));

        Label leftTitle = new Label("⚔  ผู้เล่น & การ์ดของเพื่อน");
        leftTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        ScrollPane rosterScroll = new ScrollPane(playerRosterBox);
        rosterScroll.setFitToWidth(true);
        rosterScroll.setPrefHeight(260);
        VBox.setVgrow(rosterScroll, Priority.SOMETIMES);

        Label logTitle = new Label("📜 บันทึกเหตุการณ์");
        logTitle.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        actionLogList.setPrefHeight(160);
        VBox.setVgrow(actionLogList, Priority.ALWAYS);

        leftPanel.getChildren().addAll(leftTitle, rosterScroll, logTitle, actionLogList);
        root.setLeft(leftPanel);

        // ===== CENTER: 3D PERSPECTIVE BOARD =====
        boardCanvas = new BoardCanvas(760, 440);
        boardCanvas.setOnTileClicked(this::handleBoardTileClicked);

        trapModeBar.setAlignment(Pos.CENTER);
        trapModeBar.setPadding(new Insets(6, 14, 6, 14));
        trapModeBar.setStyle("-fx-background-color: rgba(217, 75, 75, 0.94); -fx-background-radius: 10; -fx-border-color: #F5C542; -fx-border-radius: 10;");
        trapModeLabel.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 13px;");
        Button cancelTrapBtn = new Button("ยกเลิก");
        cancelTrapBtn.getStyleClass().add("btn-primary");
        cancelTrapBtn.setPadding(new Insets(4, 12, 4, 12));
        cancelTrapBtn.setOnAction(e -> exitTrapPlacementMode());
        trapModeBar.getChildren().addAll(trapModeLabel, cancelTrapBtn);
        trapModeBar.setVisible(false);
        trapModeBar.setManaged(false);

        StackPane boardFrame = new StackPane(boardCanvas);
        boardFrame.setAlignment(Pos.CENTER);
        boardFrame.setPadding(new Insets(4, 12, 4, 6));

        VBox centerBox = new VBox(4, trapModeBar, boardFrame);
        centerBox.setAlignment(Pos.CENTER);
        VBox.setVgrow(boardFrame, Priority.ALWAYS);

        boardFrame.widthProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        boardFrame.heightProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        root.setCenter(centerBox);

        // ===== BOTTOM DOCK: [3D DICE CONTROLS]  |  [5 HORIZONTAL PORTRAIT CARDS ON RIGHT] =====
        HBox bottomDock = new HBox(16);
        bottomDock.setAlignment(Pos.CENTER_LEFT);
        bottomDock.getStyleClass().add("bottom-hud-bar");
        bottomDock.setPadding(new Insets(8, 16, 10, 16));

        // Bottom-Left: 3D Dice + Roll/End/Shop buttons
        rollDiceBtn.getStyleClass().add("btn-gold");
        rollDiceBtn.setPrefWidth(175);
        rollDiceBtn.setPrefHeight(44);
        SceneManager.addHoverAnimation(rollDiceBtn);
        rollDiceBtn.setOnAction(e -> {
            exitTrapPlacementMode();
            dice3DView.startSpinPreview();
            ConnectionManager.getInstance().rollDice();
        });

        endTurnBtn.getStyleClass().add("btn-emerald");
        endTurnBtn.setPrefWidth(175);
        endTurnBtn.setPrefHeight(36);
        endTurnBtn.setVisible(false);
        endTurnBtn.setManaged(false);
        endTurnBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().endTurn();
        });

        shopBtn.getStyleClass().add("btn-primary");
        shopBtn.setPrefWidth(175);
        shopBtn.setPrefHeight(36);
        SceneManager.addHoverAnimation(shopBtn);
        shopBtn.setOnAction(e -> {
            SoundManager.playClick();
            openCardShop();
        });

        diceResultLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 12.5px;");
        diceResultLabel.setWrapText(true);
        diceResultLabel.setMaxWidth(210);

        VBox diceButtonsCol = new VBox(6, rollDiceBtn, endTurnBtn, shopBtn, diceResultLabel);
        diceButtonsCol.setAlignment(Pos.CENTER_LEFT);

        HBox diceSection = new HBox(14, dice3DView, diceButtonsCol);
        diceSection.setAlignment(Pos.CENTER_LEFT);
        diceSection.setPadding(new Insets(6, 12, 6, 8));
        diceSection.setStyle("-fx-background-color: rgba(16, 24, 39, 0.72); -fx-background-radius: 14; -fx-border-color: rgba(245, 197, 66, 0.35); -fx-border-radius: 14;");

        Region bottomSpacer = new Region();
        HBox.setHgrow(bottomSpacer, Priority.ALWAYS);

        // Bottom-Right: Your 5 Horizontal Portrait Cards (exact placement from user's red drawing!)
        HBox handHeaderBar = new HBox(12);
        handHeaderBar.setAlignment(Pos.CENTER_LEFT);
        myHandHeaderLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        Region hs = new Region();
        HBox.setHgrow(hs, Priority.ALWAYS);

        useCardBtn.getStyleClass().add("btn-orange");
        useCardBtn.setPadding(new Insets(5, 16, 5, 16));
        useCardBtn.setDisable(true);
        SceneManager.addHoverAnimation(useCardBtn);
        useCardBtn.setOnAction(e -> handleUseSelectedCard());
        handHeaderBar.getChildren().addAll(myHandHeaderLabel, hs, useCardBtn);

        myCardsRow.setAlignment(Pos.CENTER_RIGHT);
        myCardsRow.setMinHeight(178);

        VBox myCardsDock = new VBox(6, handHeaderBar, myCardsRow);
        myCardsDock.setAlignment(Pos.CENTER_RIGHT);
        myCardsDock.setPadding(new Insets(6, 12, 6, 12));
        myCardsDock.setStyle("-fx-background-color: rgba(16, 24, 39, 0.78); -fx-background-radius: 14; -fx-border-color: rgba(245, 197, 66, 0.45); -fx-border-radius: 14;");

        bottomDock.getChildren().addAll(diceSection, bottomSpacer, myCardsDock);
        root.setBottom(bottomDock);

        updateGameState(initialState);
    }

    private void resizeBoard(StackPane frame) {
        double w = Math.max(460, frame.getWidth() - 18);
        double h = Math.max(320, frame.getHeight() - 12);
        boardCanvas.setWidth(w);
        boardCanvas.setHeight(h);
        boardCanvas.render();
    }

    public void updateGameState(GameState state) {
        if (state == null) return;
        this.currentState = state;
        String myId = ConnectionManager.getInstance().getPlayerId();
        Player me = state.getPlayerById(myId);
        boolean isMyTurn = myId != null && myId.equals(state.getCurrentTurnPlayerId());

        // Top HUD
        roomTitleLabel.setText("🏰 " + state.getRoomName() + "  [" + state.getRoomId() + "]");
        roundLabel.setText("รอบที่ " + state.getRoundNumber() + (state.isDoubleRewardActive() ? "  •  เหรียญ x2!" : ""));

        Player activePlayer = state.getPlayerById(state.getCurrentTurnPlayerId());
        if (isMyTurn) {
            turnBannerLabel.setText("★  ตาของคุณ (YOUR TURN)  ★");
            turnBannerLabel.getStyleClass().setAll("turn-banner-yours");
        } else {
            String waitingName = activePlayer != null ? activePlayer.getName() : "ผู้เล่นอื่น";
            turnBannerLabel.setText("⏳  รอเทิร์นของ " + waitingName);
            turnBannerLabel.getStyleClass().setAll("turn-banner-waiting");
            autoOpenedShopForCurrentTurn = false;
        }

        // Event / Trap Banner
        if (state.getLastEventTitle() != null && !state.getLastEventTitle().isBlank()) {
            eventBannerLabel.setText("⚡ เหตุการณ์สุ่ม — " + state.getLastEventTitle() + ": " + state.getLastEventDescription());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        } else if (state.getLastTriggeredTrapMessage() != null && !state.getLastTriggeredTrapMessage().isBlank()) {
            eventBannerLabel.setText("💥 กับดักทำงาน! " + state.getLastTriggeredTrapMessage());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        }

        // 3D Board Update (step-by-step tile hopping!)
        boardCanvas.updateState(state, myId);

        // Left Player Roster with Friends' Small Face-Down Card Backs!
        playerRosterBox.getChildren().clear();
        for (Player p : state.getPlayers()) {
            boolean active = p.getPlayerId().equals(state.getCurrentTurnPlayerId());
            boolean isLocal = p.getPlayerId().equals(myId);
            playerRosterBox.getChildren().add(buildPlayerCard(p, active, isLocal));
        }

        // Bottom-Right 5 Horizontal Player Cards
        if (me != null && selectedHandCard != null && !me.hasCardInHand(selectedHandCard.getId())) {
            selectedHandCard = null;
        }
        rebuildMyCardsRow(me, isMyTurn);

        // 3D Dice Animation Sync
        if (state.getLastDiceRoll() >= 1 && state.getLastDiceRoll() <= 6) {
            Player roller = state.getPlayerById(state.getLastDicePlayerId());
            String rollerName = roller != null ? roller.getName() : "ผู้เล่น";
            int totalRolls = state.getPlayers().stream().mapToInt(Player::getRollsCount).sum();
            int signature = totalRolls * 10 + state.getLastDiceRoll();
            if (signature != lastAnimatedRollSignature) {
                lastAnimatedRollSignature = signature;
                dice3DView.rollToFace(state.getLastDiceRoll());
            }
            diceResultLabel.setText("ผลล่าสุด: " + rollerName + " ได้ " + state.getLastDiceRoll() + " แต้ม");
        }

        // Turn Controls + Shop Tile Auto-Popup
        boolean canShop = isMyTurn && me != null && me.isCanShopThisTurn();
        boolean canRoll = isMyTurn && me != null && (!me.isRolledThisTurn() || me.isHasRerollCharge());
        rollDiceBtn.setDisable(!canRoll);

        if (me != null && me.isRolledThisTurn() && (me.isHasRerollCharge() || me.isCanShopThisTurn())) {
            rollDiceBtn.setText(me.isHasRerollCharge() ? "🎲 ทอยลูกเต๋าใหม่" : "🎲 ทอยแล้ว");
            endTurnBtn.setVisible(true);
            endTurnBtn.setManaged(true);
        } else {
            rollDiceBtn.setText("🎲 ทอยลูกเต๋า 3D");
            endTurnBtn.setVisible(false);
            endTurnBtn.setManaged(false);
        }

        if (canShop) {
            shopBtn.getStyleClass().setAll("btn-gold");
            shopBtn.setText("🛒 เปิดร้านค้า (ซื้อได้เลย!)");
            if (!autoOpenedShopForCurrentTurn && openShopModal == null) {
                autoOpenedShopForCurrentTurn = true;
                openCardShop();
            }
        } else {
            shopBtn.getStyleClass().setAll("btn-primary");
            shopBtn.setText("🛒 ดูร้านค้า (25 ใบ)");
        }

        // Event Log
        actionLogList.getItems().setAll(state.getActionLog());
        if (!actionLogList.getItems().isEmpty()) {
            actionLogList.scrollTo(actionLogList.getItems().size() - 1);
        }

        if (openShopModal != null) {
            openShopModal.refresh(state, myId);
        }
    }

    private VBox buildPlayerCard(Player p, boolean activeTurn, boolean isLocal) {
        VBox box = new VBox(5);
        box.setPadding(new Insets(8, 10, 8, 10));
        box.setStyle("-fx-background-color: " + (activeTurn ? "rgba(37, 74, 60, 0.85)" : "rgba(15, 23, 42, 0.84)")
                + "; -fx-background-radius: 11; -fx-border-radius: 11; -fx-border-width: " + (activeTurn ? "2" : "1")
                + "; -fx-border-color: " + (activeTurn ? "#F5C542" : "rgba(148,163,184,0.28)") + ";");

        HBox top = new HBox(7);
        top.setAlignment(Pos.CENTER_LEFT);
        Circle dot = new Circle(8, Color.web(Constants.getPlayerHexColor(p.getColor())));
        dot.setStroke(Color.WHITE);
        dot.setStrokeWidth(1.5);
        Label name = new Label(p.getName() + (isLocal ? " (คุณ)" : "") + (activeTurn ? " ◀" : ""));
        name.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #FFFFFF;");
        top.getChildren().addAll(dot, name);

        HBox stats = new HBox(10);
        Label posLbl = new Label("📍 ช่อง " + p.getPosition());
        posLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #CBD5E1; -fx-font-weight: bold;");
        Label coinLbl = new Label("🪙 " + p.getCoins() + " เหรียญ");
        coinLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #F5C542; -fx-font-weight: bold;");
        Label statusLbl = new Label(p.getStatusSummary());
        statusLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: " + (p.hasNegativeStatus() ? "#FCA5A5" : "#94A3B8") + ";");
        stats.getChildren().addAll(posLbl, coinLbl, statusLbl);

        box.getChildren().addAll(top, stats);

        // Friends/Opponents show small FACE-DOWN CARD BACKS matching their remaining handCount (never revealing faces!)
        if (!isLocal) {
            int remaining = p.getHandCount();
            HBox backsRow = new HBox(5);
            backsRow.setAlignment(Pos.CENTER_LEFT);
            backsRow.setPadding(new Insets(2, 0, 0, 0));
            Label cardCountLbl = new Label("การ์ด (" + remaining + "/5):");
            cardCountLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #94A3B8;");
            backsRow.getChildren().add(cardCountLbl);

            if (remaining == 0) {
                Label emptyLbl = new Label("หมดแล้ว");
                emptyLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B; -fx-font-style: italic;");
                backsRow.getChildren().add(emptyLbl);
            } else {
                for (int i = 0; i < remaining; i++) {
                    backsRow.getChildren().add(CardView.createMiniCardBack(22, 32));
                }
            }
            box.getChildren().add(backsRow);
        }

        return box;
    }

    private void rebuildMyCardsRow(Player me, boolean isMyTurn) {
        myCardsRow.getChildren().clear();
        int count = (me != null) ? me.getHand().size() : 0;
        myHandHeaderLabel.setText("🃏 การ์ดบนมือของคุณ (" + count + " / " + Constants.MAX_HAND_SIZE + " ใบ)");

        if (me == null || me.getHand().isEmpty()) {
            Label empty = new Label("ใช้การ์ดหมดแล้ว! เดินไปตกช่องร้านค้า (🛒) บนกระดานเพื่อซื้อการ์ดเพิ่มจากทั้ง 25 ใบ");
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 13px; -fx-padding: 36 20 36 20;");
            myCardsRow.getChildren().add(empty);
            useCardBtn.setDisable(true);
            return;
        }

        for (Card c : me.getHand()) {
            CardView cardView = new CardView(c, CardView.Size.BOTTOM_HAND, true);
            boolean isSel = selectedHandCard != null && selectedHandCard.getId() == c.getId();
            cardView.setSelected(isSel, "★ เลือกอยู่");
            cardView.setOnMouseClicked(e -> {
                SoundManager.playClick();
                selectedHandCard = c;
                rebuildMyCardsRow(me, isMyTurn);
            });
            myCardsRow.getChildren().add(cardView);
        }

        useCardBtn.setDisable(!isMyTurn || selectedHandCard == null);
        if (selectedHandCard != null && selectedHandCard.getType() == CardType.TRAP) {
            useCardBtn.setText("📍 วางกับดัก (" + selectedHandCard.getName() + ")");
        } else if (selectedHandCard != null) {
            useCardBtn.setText("✨ ใช้การ์ด (" + selectedHandCard.getName() + ")");
        } else {
            useCardBtn.setText("✨ ใช้การ์ดที่เลือก");
        }
    }

    private void handleUseSelectedCard() {
        if (selectedHandCard == null || currentState == null) return;
        SoundManager.playClick();

        if (selectedHandCard.getType() == CardType.TRAP) {
            pendingTrapCard = selectedHandCard;
            trapModeLabel.setText("🎯 โหมดวางกับดัก (" + pendingTrapCard.getName() + "): คลิกเลือกช่องบนกระดาน 3D (2–99) เพื่อซ่อนกับดัก!");
            trapModeBar.setVisible(true);
            trapModeBar.setManaged(true);
            boardCanvas.setTrapPlacementMode(true);
            return;
        }

        if (selectedHandCard.requiresTargetPlayer()) {
            String myId = ConnectionManager.getInstance().getPlayerId();
            List<Player> opponents = currentState.getPlayers().stream()
                    .filter(p -> !p.getPlayerId().equals(myId))
                    .collect(Collectors.toList());
            if (opponents.isEmpty()) return;

            ChoiceDialog<String> dialog = new ChoiceDialog<>(
                    opponents.get(0).getName(),
                    opponents.stream().map(Player::getName).collect(Collectors.toList())
            );
            dialog.setTitle("เลือกเป้าหมาย");
            dialog.setHeaderText("ใช้การ์ด " + selectedHandCard.getName());
            dialog.setContentText("เลือกผู้เล่นที่ต้องการขโมยเหรียญ:");
            Optional<String> chosenName = dialog.showAndWait();
            if (chosenName.isPresent()) {
                Player target = opponents.stream()
                        .filter(p -> p.getName().equals(chosenName.get()))
                        .findFirst().orElse(null);
                if (target != null) {
                    ConnectionManager.getInstance().playCard(selectedHandCard.getId(), null, target.getPlayerId());
                }
            }
            return;
        }

        ConnectionManager.getInstance().playCard(selectedHandCard.getId(), null, null);
    }

    private void handleBoardTileClicked(int tileNumber) {
        if (pendingTrapCard == null) return;
        if (tileNumber <= Constants.START_TILE || tileNumber >= Constants.FINISH_TILE) {
            SceneManager.getInstance().showToast("ห้ามวางกับดักบนช่องเริ่มต้น (1) หรือเส้นชัย (100)!", true);
            return;
        }
        int cardId = pendingTrapCard.getId();
        exitTrapPlacementMode();
        ConnectionManager.getInstance().playCard(cardId, tileNumber, null);
    }

    private void exitTrapPlacementMode() {
        pendingTrapCard = null;
        trapModeBar.setVisible(false);
        trapModeBar.setManaged(false);
        boardCanvas.setTrapPlacementMode(false);
    }

    private void openCardShop() {
        if (currentState == null) return;
        String myId = ConnectionManager.getInstance().getPlayerId();
        openShopModal = new CardShopScreen(currentState, myId, () -> {
            SceneManager.getInstance().closeModalOverlay(openShopModal.getRoot());
            openShopModal = null;
        });
        SceneManager.getInstance().showModalOverlay(openShopModal.getRoot());
    }

    public void cleanup() {
        boardCanvas.stopAnimation();
        if (openShopModal != null) {
            SceneManager.getInstance().closeModalOverlay(openShopModal.getRoot());
            openShopModal = null;
        }
    }

    public Parent getRoot() {
        return root;
    }
}
