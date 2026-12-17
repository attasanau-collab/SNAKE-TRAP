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
 * หน้าจอเล่นเกมหลัก (Thai default):
 * - ตรงกลาง: กระดาน 10x10 พร้อมงู บันได เหรียญ กับดัก และตัวละครเคลื่อนไหว
 * - ด้านซ้าย: รายชื่อผู้เล่น สี ตำแหน่ง เหรียญ สถานะ
 * - ด้านขวา: รูปการ์ดแนวยาว (Portrait Cards) พร้อมภาพและคำอธิบายใต้ภาพ + ปุ่มใช้การ์ด & ร้านค้า
 * - ด้านล่าง: ลูกเต๋า 3D หมุนจริง (Dice3DView) + ปุ่มทอยลูกเต๋า + บันทึกเหตุการณ์
 */
public class GameScreen {

    private final BorderPane root;
    private final BoardCanvas boardCanvas;

    // Top HUD
    private final Label roomTitleLabel = new Label();
    private final Label roundLabel = new Label();
    private final Label turnBannerLabel = new Label();
    private final Label eventBannerLabel = new Label();

    // Left Panel (Players)
    private final VBox playerRosterBox = new VBox(10);

    // Center Trap Mode Banner
    private final HBox trapModeBar = new HBox(12);
    private final Label trapModeLabel = new Label();

    // Right Panel (Tall Portrait Hand Cards & Shop)
    private final FlowPane handGrid = new FlowPane(10, 10);
    private final Label selectedCardInfo = new Label("คลิกเลือกการ์ดด้านบนเพื่อใช้งาน");
    private final Button useCardBtn = new Button("✨  ใช้การ์ดที่เลือก");
    private final Button shopBtn = new Button("🛒  ร้านค้า");

    // Bottom HUD (3D Dice & Log)
    private final Dice3DView dice3DView = new Dice3DView(86);
    private final Button rollDiceBtn = new Button("🎲  ทอยลูกเต๋า 3D");
    private final Button endTurnBtn = new Button("⏭  จบเทิร์น");
    private final Label diceResultLabel = new Label("พร้อมทอยลูกเต๋า");
    private final ListView<String> actionLogList = new ListView<>();

    private GameState currentState;
    private Card selectedHandCard;
    private Card pendingTrapCard;
    private CardShopScreen openShopModal;
    private int lastAnimatedRollSignature = -1;

    public GameScreen(GameState initialState) {
        root = new BorderPane();

        // ===== TOP BAR =====
        HBox topBar = new HBox(16);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-hud-bar");

        roomTitleLabel.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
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

        VBox topWrapper = new VBox(topBar, eventBannerLabel);
        root.setTop(topWrapper);

        // ===== LEFT PANEL: PLAYERS =====
        VBox leftPanel = new VBox(12);
        leftPanel.setPrefWidth(235);
        leftPanel.setPadding(new Insets(12));
        leftPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(leftPanel, new Insets(8, 6, 8, 10));

        Label leftTitle = new Label("⚔  ผู้เล่นในเกม");
        leftTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        leftPanel.getChildren().addAll(leftTitle, playerRosterBox);
        root.setLeft(leftPanel);

        // ===== CENTER: 10x10 BOARD CANVAS =====
        boardCanvas = new BoardCanvas(520);
        boardCanvas.setOnTileClicked(this::handleBoardTileClicked);

        trapModeBar.setAlignment(Pos.CENTER);
        trapModeBar.setPadding(new Insets(7, 14, 7, 14));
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
        boardFrame.setPadding(new Insets(4));

        VBox centerBox = new VBox(6, trapModeBar, boardFrame);
        centerBox.setAlignment(Pos.CENTER);
        VBox.setVgrow(boardFrame, Priority.ALWAYS);

        boardFrame.widthProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        boardFrame.heightProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        root.setCenter(centerBox);

        // ===== RIGHT PANEL: TALL PORTRAIT HAND CARDS & SHOP =====
        VBox rightPanel = new VBox(10);
        rightPanel.setPrefWidth(318);
        rightPanel.setPadding(new Insets(12));
        rightPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(rightPanel, new Insets(8, 10, 8, 6));

        HBox handHeader = new HBox(8);
        handHeader.setAlignment(Pos.CENTER_LEFT);
        Label handTitle = new Label("🃏  การ์ดบนมือ");
        handTitle.setStyle("-fx-font-size: 15.5px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        Region hSp = new Region();
        HBox.setHgrow(hSp, Priority.ALWAYS);
        shopBtn.getStyleClass().add("btn-gold");
        shopBtn.setPadding(new Insets(6, 12, 6, 12));
        shopBtn.setStyle("-fx-font-size: 12.5px;");
        SceneManager.addHoverAnimation(shopBtn);
        shopBtn.setOnAction(e -> {
            SoundManager.playClick();
            openCardShop();
        });
        handHeader.getChildren().addAll(handTitle, hSp, shopBtn);

        handGrid.setAlignment(Pos.TOP_CENTER);
        handGrid.setPadding(new Insets(4, 2, 6, 2));
        ScrollPane handScroll = new ScrollPane(handGrid);
        handScroll.setFitToWidth(true);
        VBox.setVgrow(handScroll, Priority.ALWAYS);

        selectedCardInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #F5C542; -fx-font-weight: bold;");
        selectedCardInfo.setWrapText(true);

        useCardBtn.getStyleClass().add("btn-orange");
        useCardBtn.setMaxWidth(Double.MAX_VALUE);
        useCardBtn.setPrefHeight(40);
        useCardBtn.setDisable(true);
        SceneManager.addHoverAnimation(useCardBtn);
        useCardBtn.setOnAction(e -> handleUseSelectedCard());

        rightPanel.getChildren().addAll(handHeader, handScroll, selectedCardInfo, useCardBtn);
        root.setRight(rightPanel);

        // ===== BOTTOM BAR: 3D DICE & ACTION LOG =====
        HBox bottomBar = new HBox(18);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.getStyleClass().add("bottom-hud-bar");
        bottomBar.setPrefHeight(112);

        rollDiceBtn.getStyleClass().add("btn-gold");
        rollDiceBtn.setPrefWidth(180);
        rollDiceBtn.setPrefHeight(48);
        SceneManager.addHoverAnimation(rollDiceBtn);
        rollDiceBtn.setOnAction(e -> {
            exitTrapPlacementMode();
            dice3DView.startSpinPreview();
            ConnectionManager.getInstance().rollDice();
        });

        endTurnBtn.getStyleClass().add("btn-emerald");
        endTurnBtn.setPrefWidth(135);
        endTurnBtn.setPrefHeight(48);
        endTurnBtn.setVisible(false);
        endTurnBtn.setManaged(false);
        endTurnBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().endTurn();
        });

        VBox diceInfo = new VBox(6, new HBox(10, rollDiceBtn, endTurnBtn), diceResultLabel);
        diceInfo.setAlignment(Pos.CENTER_LEFT);
        diceResultLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 13.5px;");

        actionLogList.setPrefHeight(88);
        HBox.setHgrow(actionLogList, Priority.ALWAYS);

        bottomBar.getChildren().addAll(dice3DView, diceInfo, actionLogList);
        root.setBottom(bottomBar);

        updateGameState(initialState);
    }

    private void resizeBoard(StackPane frame) {
        double available = Math.min(frame.getWidth(), frame.getHeight()) - 12;
        double clamped = Math.max(360, Math.min(820, available));
        boardCanvas.setWidth(clamped);
        boardCanvas.setHeight(clamped);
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
        }

        // Random Event / Trap Trigger Banner
        if (state.getLastEventTitle() != null && !state.getLastEventTitle().isBlank()) {
            eventBannerLabel.setText("⚡ เหตุการณ์สุ่ม — " + state.getLastEventTitle() + ": " + state.getLastEventDescription());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        } else if (state.getLastTriggeredTrapMessage() != null && !state.getLastTriggeredTrapMessage().isBlank()) {
            eventBannerLabel.setText("💥 กับดักทำงาน! " + state.getLastTriggeredTrapMessage());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        }

        // Board Update
        boardCanvas.updateState(state, myId);

        // Left Player Roster
        playerRosterBox.getChildren().clear();
        for (Player p : state.getPlayers()) {
            boolean active = p.getPlayerId().equals(state.getCurrentTurnPlayerId());
            boolean isLocal = p.getPlayerId().equals(myId);
            playerRosterBox.getChildren().add(buildPlayerCard(p, active, isLocal));
        }

        // Right Tall Portrait Hand Cards
        if (me != null && selectedHandCard != null && !me.hasCardInHand(selectedHandCard.getId())) {
            selectedHandCard = null;
            selectedCardInfo.setText("คลิกเลือกการ์ดด้านบนเพื่อใช้งาน");
        }
        rebuildHandPanel(me, isMyTurn);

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
            diceResultLabel.setText("ผลทอยล่าสุด: " + rollerName + " ทอยได้ " + state.getLastDiceRoll() + " แต้ม");
        }

        boolean canRoll = isMyTurn && me != null && (!me.isRolledThisTurn() || me.isHasRerollCharge());
        rollDiceBtn.setDisable(!canRoll);
        if (me != null && me.isRolledThisTurn() && me.isHasRerollCharge()) {
            rollDiceBtn.setText("🎲  ทอยลูกเต๋าใหม่");
            endTurnBtn.setVisible(true);
            endTurnBtn.setManaged(true);
        } else {
            rollDiceBtn.setText("🎲  ทอยลูกเต๋า 3D");
            endTurnBtn.setVisible(false);
            endTurnBtn.setManaged(false);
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
        box.setPadding(new Insets(9, 11, 9, 11));
        box.setStyle("-fx-background-color: " + (activeTurn ? "rgba(37, 74, 60, 0.85)" : "rgba(15, 23, 42, 0.82)")
                + "; -fx-background-radius: 11; -fx-border-radius: 11; -fx-border-width: " + (activeTurn ? "2" : "1")
                + "; -fx-border-color: " + (activeTurn ? "#F5C542" : "rgba(148,163,184,0.28)") + ";");

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Circle dot = new Circle(9, Color.web(Constants.getPlayerHexColor(p.getColor())));
        dot.setStroke(Color.WHITE);
        dot.setStrokeWidth(1.5);
        Label name = new Label(p.getName() + (isLocal ? " (คุณ)" : "") + (activeTurn ? " ◀" : ""));
        name.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #FFFFFF;");
        top.getChildren().addAll(dot, name);

        HBox stats = new HBox(12);
        Label posLbl = new Label("📍 ช่อง " + p.getPosition() + "/100");
        posLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #CBD5E1; -fx-font-weight: bold;");
        Label coinLbl = new Label("🪙 " + p.getCoins() + " เหรียญ");
        coinLbl.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #F5C542; -fx-font-weight: bold;");
        stats.getChildren().addAll(posLbl, coinLbl);

        Label statusLbl = new Label("สถานะ: " + p.getStatusSummary());
        statusLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: " + (p.hasNegativeStatus() ? "#FCA5A5" : "#94A3B8") + ";");
        statusLbl.setWrapText(true);

        box.getChildren().addAll(top, stats, statusLbl);
        return box;
    }

    private void rebuildHandPanel(Player me, boolean isMyTurn) {
        handGrid.getChildren().clear();
        if (me == null || me.getHand().isEmpty()) {
            Label empty = new Label("ไม่มีการ์ดบนมือ\nกดปุ่ม 'ร้านค้า' เพื่อซื้อการ์ดเพิ่ม!");
            empty.setWrapText(true);
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 13px; -fx-padding: 16;");
            handGrid.getChildren().add(empty);
            useCardBtn.setDisable(true);
            return;
        }

        for (Card c : me.getHand()) {
            CardView cardView = new CardView(c, CardView.Size.HAND_PORTRAIT, true);
            boolean isSel = selectedHandCard != null && selectedHandCard.getId() == c.getId();
            cardView.setSelected(isSel, "★ เลือกอยู่");
            cardView.setOnMouseClicked(e -> {
                SoundManager.playClick();
                selectedHandCard = c;
                selectedCardInfo.setText("เลือกอยู่: " + c.getName() + " (" + c.getType().getDisplayName() + ")");
                rebuildHandPanel(me, isMyTurn);
            });
            handGrid.getChildren().add(cardView);
        }

        useCardBtn.setDisable(!isMyTurn || selectedHandCard == null);
        if (selectedHandCard != null && selectedHandCard.getType() == CardType.TRAP) {
            useCardBtn.setText("📍  วางกับดักบนกระดาน");
        } else {
            useCardBtn.setText("✨  ใช้การ์ดที่เลือก");
        }
    }

    private void handleUseSelectedCard() {
        if (selectedHandCard == null || currentState == null) return;
        SoundManager.playClick();

        if (selectedHandCard.getType() == CardType.TRAP) {
            pendingTrapCard = selectedHandCard;
            trapModeLabel.setText("🎯 โหมดวางกับดัก (" + pendingTrapCard.getName() + "): คลิกเลือกช่องบนกระดาน (2–99) เพื่อซ่อนกับดัก!");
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
