package com.snakeandtrap.ui;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.Constants;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * หน้าจอเล่นเกมหลักแบบ Balanced Studio Layout:
 * - ด้านบน: ชื่อห้อง, รอบที่, แถบสถานะเทิร์นโดดเด่น, ปุ่มออก
 * - ด้านซ้าย: ผู้เล่นทุกคน + การ์ดด้านหลังขนาดเล็กของเพื่อน (ครบ 4 คนไม่แออัด)
 * - ตรงกลาง: กระดาน 3D Perspective ขนาดใหญ่ชัดเต็มตา เดินทีละช่อง
 * - ด้านขวา: คำอธิบายสัญลักษณ์บนกระดาน + บันทึกเหตุการณ์ (ตัดบรรทัดอัตโนมัติ ไม่มีแถบเลื่อนแนวนอน)
 * - ด้านล่างซ้าย: ลูกเต๋า 3D + ปุ่มทอยลูกเต๋า / จบเทิร์น / ร้านค้า 25 ใบ
 * - ด้านล่างขวา: แถวการ์ดแนวยาว 5 ใบของคุณเรียงแนวนอนพร้อม Hover Lift + ปุ่มใช้การ์ด
 */
public class GameScreen {

    private final BorderPane root;
    private final BoardCanvas boardCanvas;

    // Top HUD
    private final Label roomTitleLabel = new Label();
    private final Label roundBadge = new Label();
    private final Label turnBannerLabel = new Label();
    private final Label eventBannerLabel = new Label();

    // Left Panel (Players + Friends' Mini Card Backs)
    private final VBox playerRosterBox = new VBox(8);

    // Right Panel (Legend + Word-Wrapped Action Log)
    private final ListView<String> actionLogList = new ListView<>();

    // Center Trap Mode Banner
    private final HBox trapModeBar = new HBox(12);
    private final Label trapModeLabel = new Label();

    // Bottom-Left (3D Dice & Controls)
    private final Dice3DView dice3DView = new Dice3DView(92);
    private final Button rollDiceBtn = new Button("ทอยลูกเต๋า 3D");
    private final Button endTurnBtn = new Button("จบเทิร์น");
    private final Button shopBtn = new Button("ร้านค้า (25 ใบ)");
    private final Label diceResultLabel = new Label("พร้อมทอยลูกเต๋า");

    // Bottom-Right (Player's 5 Horizontal Cards)
    private final Label myHandHeaderLabel = new Label("การ์ดบนมือของคุณ (0 / 5 ใบ)");
    private final HBox myCardsRow = new HBox(10);
    private final Button useCardBtn = new Button("ใช้การ์ดที่เลือก");

    private GameState currentState;
    private Card selectedHandCard;
    private Card pendingTrapCard;
    private CardShopScreen openShopModal;
    private int lastAnimatedRollSignature = -1;
    private boolean autoOpenedShopForCurrentTurn = false;
    private String lastTriggeredTrapSignature = "";
    private final com.snakeandtrap.game.CardManager cardCatalog = new com.snakeandtrap.game.CardManager();

    public GameScreen(GameState initialState) {
        root = new BorderPane();

        // ===== TOP BAR =====
        HBox topBar = new HBox(14);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-hud-bar");

        roomTitleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        roundBadge.setStyle("-fx-background-color: rgba(245, 197, 66, 0.16); -fx-text-fill: #F5C542; "
                + "-fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 4 12; -fx-background-radius: 14; "
                + "-fx-border-color: rgba(245, 197, 66, 0.45); -fx-border-radius: 14;");

        Region topSpacer1 = new Region();
        HBox.setHgrow(topSpacer1, Priority.ALWAYS);

        turnBannerLabel.getStyleClass().add("turn-banner-waiting");

        Region topSpacer2 = new Region();
        HBox.setHgrow(topSpacer2, Priority.ALWAYS);

        Button leaveBtn = new Button("ออกจากเกม");
        leaveBtn.getStyleClass().add("btn-danger");
        leaveBtn.setPadding(new Insets(6, 16, 6, 16));
        SceneManager.addHoverAnimation(leaveBtn);
        leaveBtn.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "ต้องการออกจากห้องเกมและกลับหน้าหลักหรือไม่?", ButtonType.YES, ButtonType.NO);
            confirm.setHeaderText("ออกจากเกม?");
            if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                ConnectionManager.getInstance().leaveRoom();
                ConnectionManager.getInstance().shutdownAll();
                SceneManager.getInstance().showMainMenu();
            }
        });

        topBar.getChildren().addAll(roomTitleLabel, roundBadge, topSpacer1, turnBannerLabel, topSpacer2, leaveBtn);

        eventBannerLabel.setMaxWidth(Double.MAX_VALUE);
        eventBannerLabel.setAlignment(Pos.CENTER);
        eventBannerLabel.setStyle("-fx-background-color: linear-gradient(to right, #5B1921, #92400E, #5B1921); -fx-text-fill: #FEF08A; -fx-font-weight: bold; -fx-padding: 5 14; -fx-font-size: 13px;");
        eventBannerLabel.setVisible(false);
        eventBannerLabel.setManaged(false);

        root.setTop(new VBox(topBar, eventBannerLabel));

        // ===== LEFT SIDEBAR: DEDICATED TO PLAYERS & FRIENDS' CARD BACKS =====
        VBox leftPanel = new VBox(10);
        leftPanel.setPrefWidth(262);
        leftPanel.setPadding(new Insets(12));
        leftPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(leftPanel, new Insets(8, 4, 6, 10));

        Label leftTitle = new Label("ผู้เล่นและการ์ดของเพื่อน");
        leftTitle.setStyle("-fx-font-size: 14.5px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        ScrollPane rosterScroll = new ScrollPane(playerRosterBox);
        rosterScroll.setFitToWidth(true);
        VBox.setVgrow(rosterScroll, Priority.ALWAYS);

        leftPanel.getChildren().addAll(leftTitle, rosterScroll);
        root.setLeft(leftPanel);

        // ===== CENTER: LARGE 3D PERSPECTIVE BOARD =====
        boardCanvas = new BoardCanvas(720, 440);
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
        boardFrame.setPadding(new Insets(2, 6, 2, 6));

        // 3D Camera Orbit Hint + Reset View Button overlaid cleanly at top-right of board
        Button resetCamBtn = new Button("↺ รีเซ็ตมุมมอง 3D");
        resetCamBtn.getStyleClass().add("btn-primary");
        resetCamBtn.setPadding(new Insets(4, 12, 4, 12));
        resetCamBtn.setStyle("-fx-font-size: 11.5px;");
        SceneManager.addHoverAnimation(resetCamBtn);
        resetCamBtn.setOnAction(e -> {
            SoundManager.playClick();
            boardCanvas.resetCameraView();
        });

        Label orbitHint = new Label("ลากเมาส์บนกระดานเพื่อหมุน 360°");
        orbitHint.setStyle("-fx-text-fill: rgba(203, 213, 225, 0.78); -fx-font-size: 11.5px;");

        HBox camBar = new HBox(10, orbitHint, resetCamBtn);
        camBar.setAlignment(Pos.CENTER_RIGHT);
        camBar.setPadding(new Insets(2, 12, 0, 12));

        VBox centerBox = new VBox(3, camBar, trapModeBar, boardFrame);
        centerBox.setAlignment(Pos.CENTER);
        VBox.setVgrow(boardFrame, Priority.ALWAYS);

        boardFrame.widthProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        boardFrame.heightProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        root.setCenter(centerBox);

        // ===== RIGHT SIDEBAR: BOARD LEGEND + CLEAN WORD-WRAPPED EVENT LOG =====
        VBox rightPanel = new VBox(10);
        rightPanel.setPrefWidth(252);
        rightPanel.setPadding(new Insets(12));
        rightPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(rightPanel, new Insets(8, 10, 6, 4));

        Label legendTitle = new Label("สัญลักษณ์บนกระดาน");
        legendTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        GridPane legendGrid = new GridPane();
        legendGrid.setHgap(10);
        legendGrid.setVgap(5);
        legendGrid.setPadding(new Insets(6, 8, 6, 8));
        legendGrid.setStyle("-fx-background-color: rgba(11, 18, 32, 0.72); -fx-background-radius: 10;");
        legendGrid.add(legendChip("#F5C542", "+2 เหรียญ"), 0, 0);
        legendGrid.add(legendChip("#A855F7", "ช่องร้านค้า"), 1, 0);
        legendGrid.add(legendChip("#F28C28", "ช่องโบนัส +3"), 0, 1);
        legendGrid.add(legendChip("#D94B4B", "งู / กับดัก"), 1, 1);
        legendGrid.add(legendChip("#42A66C", "บันไดขึ้น"), 0, 2);
        legendGrid.add(legendChip("#818CF8", "ช่องพิเศษ"), 1, 2);

        Label logTitle = new Label("บันทึกเหตุการณ์ล่าสุด");
        logTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        // Word-wrapped cells so log NEVER overflows horizontally
        actionLogList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item);
                    setWrapText(true);
                    setPrefWidth(205);
                }
            }
        });
        VBox.setVgrow(actionLogList, Priority.ALWAYS);

        rightPanel.getChildren().addAll(legendTitle, legendGrid, logTitle, actionLogList);
        root.setRight(rightPanel);

        // ===== BOTTOM DOCK: [3D DICE & CONTROLS] | [YOUR 5 HORIZONTAL CARDS] =====
        HBox bottomDock = new HBox(14);
        bottomDock.setAlignment(Pos.CENTER_LEFT);
        bottomDock.getStyleClass().add("bottom-hud-bar");
        bottomDock.setPadding(new Insets(8, 12, 10, 12));

        // Bottom-Left: 3D Dice + Action Buttons
        rollDiceBtn.getStyleClass().add("btn-gold");
        rollDiceBtn.setPrefWidth(164);
        rollDiceBtn.setPrefHeight(42);
        SceneManager.addHoverAnimation(rollDiceBtn);
        rollDiceBtn.setOnAction(e -> {
            exitTrapPlacementMode();
            dice3DView.startSpinPreview();
            ConnectionManager.getInstance().rollDice();
        });

        endTurnBtn.getStyleClass().add("btn-emerald");
        endTurnBtn.setPrefWidth(164);
        endTurnBtn.setPrefHeight(34);
        endTurnBtn.setVisible(false);
        endTurnBtn.setManaged(false);
        endTurnBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().endTurn();
        });

        shopBtn.getStyleClass().add("btn-primary");
        shopBtn.setPrefWidth(164);
        shopBtn.setPrefHeight(36);
        SceneManager.addHoverAnimation(shopBtn);
        shopBtn.setOnAction(e -> {
            SoundManager.playClick();
            openCardShop();
        });

        diceResultLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 12px;");
        diceResultLabel.setWrapText(true);
        diceResultLabel.setMaxWidth(168);

        VBox diceButtonsCol = new VBox(6, rollDiceBtn, endTurnBtn, shopBtn, diceResultLabel);
        diceButtonsCol.setAlignment(Pos.CENTER_LEFT);

        HBox diceSection = new HBox(12, dice3DView, diceButtonsCol);
        diceSection.setAlignment(Pos.CENTER_LEFT);
        diceSection.setPrefWidth(286);
        diceSection.setPadding(new Insets(8, 12, 8, 10));
        diceSection.setStyle("-fx-background-color: rgba(16, 24, 39, 0.80); -fx-background-radius: 14; "
                + "-fx-border-color: rgba(245, 197, 66, 0.38); -fx-border-radius: 14;");

        // Bottom-Right: Your 5 Horizontal Cards spanning full remaining width cleanly
        HBox handHeaderBar = new HBox(12);
        handHeaderBar.setAlignment(Pos.CENTER_LEFT);
        myHandHeaderLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        Region hs = new Region();
        HBox.setHgrow(hs, Priority.ALWAYS);

        useCardBtn.getStyleClass().add("btn-orange");
        useCardBtn.setPadding(new Insets(5, 18, 5, 18));
        useCardBtn.setDisable(true);
        SceneManager.addHoverAnimation(useCardBtn);
        useCardBtn.setOnAction(e -> handleUseSelectedCard());
        handHeaderBar.getChildren().addAll(myHandHeaderLabel, hs, useCardBtn);

        myCardsRow.setAlignment(Pos.CENTER);
        myCardsRow.setMinHeight(154);

        VBox myCardsDock = new VBox(6, handHeaderBar, myCardsRow);
        myCardsDock.setAlignment(Pos.CENTER);
        myCardsDock.setPadding(new Insets(7, 12, 7, 12));
        myCardsDock.setStyle("-fx-background-color: rgba(16, 24, 39, 0.82); -fx-background-radius: 14; "
                + "-fx-border-color: rgba(245, 197, 66, 0.45); -fx-border-radius: 14;");
        HBox.setHgrow(myCardsDock, Priority.ALWAYS);

        bottomDock.getChildren().addAll(diceSection, myCardsDock);
        root.setBottom(bottomDock);

        updateGameState(initialState);
    }

    private HBox legendChip(String hex, String text) {
        Circle dot = new Circle(5, Color.web(hex));
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #E2E8F0;");
        HBox row = new HBox(6, dot, lbl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void resizeBoard(StackPane frame) {
        double w = Math.max(480, frame.getWidth() - 12);
        double h = Math.max(320, frame.getHeight() - 8);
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
        roomTitleLabel.setText(state.getRoomName() + "  [" + state.getRoomId() + "]");
        roundBadge.setText("รอบที่ " + state.getRoundNumber() + (state.isDoubleRewardActive() ? "  •  เหรียญ x2!" : ""));

        Player activePlayer = state.getPlayerById(state.getCurrentTurnPlayerId());
        if (isMyTurn) {
            turnBannerLabel.setText("★  ตาของคุณ (YOUR TURN)  ★");
            turnBannerLabel.getStyleClass().setAll("turn-banner-yours");
        } else {
            String waitingName = activePlayer != null ? activePlayer.getName() : "ผู้เล่นอื่น";
            turnBannerLabel.setText("รอเทิร์นของ " + waitingName);
            turnBannerLabel.getStyleClass().setAll("turn-banner-waiting");
            autoOpenedShopForCurrentTurn = false;
        }

        // Event / Trap Banner
        if (state.getLastEventTitle() != null && !state.getLastEventTitle().isBlank()) {
            eventBannerLabel.setText("เหตุการณ์สุ่ม — " + state.getLastEventTitle() + ": " + state.getLastEventDescription());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        } else if (state.getLastTriggeredTrapMessage() != null && !state.getLastTriggeredTrapMessage().isBlank()) {
            eventBannerLabel.setText("กับดักทำงาน! " + state.getLastTriggeredTrapMessage());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);

            // Launch EPIC Trap Triggered Cutscene once per unique trigger!
            String sig = state.getRoundNumber() + ":" + state.getLastTriggeredTrapTile() + ":" + state.getLastTriggeredTrapMessage();
            if (!sig.equals(lastTriggeredTrapSignature)) {
                lastTriggeredTrapSignature = sig;
                Card trapCard = cardCatalog.getCardById(state.getLastTriggeredTrapCardId());
                TrapCutsceneOverlay.play(
                        TrapCutsceneOverlay.Mode.TRAP_TRIGGERED,
                        trapCard,
                        "✦  กับดักทำงาน!!  ✦",
                        state.getLastTriggeredTrapMessage()
                );
            }
        }

        // 3D Board Update
        boardCanvas.updateState(state, myId);

        // Left Player Roster + Friends' Mini Card Backs
        playerRosterBox.getChildren().clear();
        for (Player p : state.getPlayers()) {
            boolean active = p.getPlayerId().equals(state.getCurrentTurnPlayerId());
            boolean isLocal = p.getPlayerId().equals(myId);
            playerRosterBox.getChildren().add(buildPlayerCard(p, active, isLocal));
        }

        // Bottom-Right 5 Horizontal Cards
        if (me != null && selectedHandCard != null && !me.hasCardInHand(selectedHandCard.getId())) {
            selectedHandCard = null;
        }
        rebuildMyCardsRow(me, isMyTurn);

        // 3D Dice Sync
        if (state.getLastDiceRoll() >= 1 && state.getLastDiceRoll() <= 6) {
            Player roller = state.getPlayerById(state.getLastDicePlayerId());
            String rollerName = roller != null ? roller.getName() : "ผู้เล่น";
            int totalRolls = state.getPlayers().stream().mapToInt(Player::getRollsCount).sum();
            int signature = totalRolls * 10 + state.getLastDiceRoll();
            if (signature != lastAnimatedRollSignature) {
                lastAnimatedRollSignature = signature;
                dice3DView.rollToFace(state.getLastDiceRoll());
            }
            diceResultLabel.setText("ล่าสุด: " + rollerName + " ได้ " + state.getLastDiceRoll() + " แต้ม");
        }

        boolean canShop = isMyTurn && me != null && me.isCanShopThisTurn();
        boolean canRoll = isMyTurn && me != null && (!me.isRolledThisTurn() || me.isHasRerollCharge());
        rollDiceBtn.setDisable(!canRoll);

        if (me != null && me.isRolledThisTurn() && (me.isHasRerollCharge() || me.isCanShopThisTurn())) {
            rollDiceBtn.setText(me.isHasRerollCharge() ? "ทอยลูกเต๋าใหม่" : "ทอยแล้ว");
            endTurnBtn.setVisible(true);
            endTurnBtn.setManaged(true);
        } else {
            rollDiceBtn.setText("ทอยลูกเต๋า 3D");
            endTurnBtn.setVisible(false);
            endTurnBtn.setManaged(false);
        }

        if (canShop) {
            shopBtn.getStyleClass().setAll("btn-gold");
            shopBtn.setText("เปิดร้านค้า (ซื้อได้เลย!)");
            if (!autoOpenedShopForCurrentTurn && openShopModal == null) {
                autoOpenedShopForCurrentTurn = true;
                openCardShop();
            }
        } else {
            shopBtn.getStyleClass().setAll("btn-primary");
            shopBtn.setText("ดูร้านค้า (25 ใบ)");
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
        box.setStyle("-fx-background-color: " + (activeTurn ? "rgba(37, 74, 60, 0.88)" : "rgba(15, 23, 42, 0.85)")
                + "; -fx-background-radius: 12; -fx-border-radius: 12; -fx-border-width: " + (activeTurn ? "2" : "1")
                + "; -fx-border-color: " + (activeTurn ? "#F5C542" : "rgba(148,163,184,0.26)") + ";");

        HBox top = new HBox(7);
        top.setAlignment(Pos.CENTER_LEFT);
        Circle dot = new Circle(7.5, Color.web(Constants.getPlayerHexColor(p.getColor())));
        dot.setStroke(Color.WHITE);
        dot.setStrokeWidth(1.5);
        Label name = new Label(p.getName() + (isLocal ? " (คุณ)" : ""));
        name.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #FFFFFF;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label tilePill = new Label("ช่อง " + p.getPosition());
        tilePill.setStyle("-fx-background-color: rgba(255,255,255,0.10); -fx-text-fill: #E2E8F0; "
                + "-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 2 7; -fx-background-radius: 8;");
        top.getChildren().addAll(dot, name, sp, tilePill);

        HBox stats = new HBox(8);
        stats.setAlignment(Pos.CENTER_LEFT);
        Label coinLbl = new Label(p.getCoins() + " เหรียญ");
        coinLbl.setStyle("-fx-background-color: rgba(245, 197, 66, 0.18); -fx-text-fill: #F5C542; "
                + "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-padding: 1 7; -fx-background-radius: 8;");
        Label statusLbl = new Label(p.getStatusSummary());
        statusLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: " + (p.hasNegativeStatus() ? "#FCA5A5" : "#94A3B8") + ";");
        stats.getChildren().addAll(coinLbl, statusLbl);

        box.getChildren().addAll(top, stats);

        if (!isLocal) {
            int remaining = p.getHandCount();
            HBox backsRow = new HBox(5);
            backsRow.setAlignment(Pos.CENTER_LEFT);
            backsRow.setPadding(new Insets(2, 0, 0, 0));
            Label cardCountLbl = new Label("การ์ด " + remaining + "/5:");
            cardCountLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #94A3B8;");
            backsRow.getChildren().add(cardCountLbl);

            if (remaining == 0) {
                Label emptyLbl = new Label("หมดแล้ว");
                emptyLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B; -fx-font-style: italic;");
                backsRow.getChildren().add(emptyLbl);
            } else {
                for (int i = 0; i < remaining; i++) {
                    backsRow.getChildren().add(CardView.createMiniCardBack(22, 31));
                }
            }
            box.getChildren().add(backsRow);
        }

        return box;
    }

    private void rebuildMyCardsRow(Player me, boolean isMyTurn) {
        myCardsRow.getChildren().clear();
        int count = (me != null) ? me.getHand().size() : 0;
        myHandHeaderLabel.setText("การ์ดบนมือของคุณ (" + count + " / " + Constants.MAX_HAND_SIZE + " ใบ)");

        if (me == null || me.getHand().isEmpty()) {
            Label empty = new Label("ใช้การ์ดหมดแล้ว — เดินไปตกช่องร้านค้า (SHOP) บนกระดานเพื่อซื้อการ์ดเพิ่มจากทั้ง 25 ใบ");
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 13px; -fx-padding: 36 20 36 20;");
            myCardsRow.getChildren().add(empty);
            useCardBtn.setDisable(true);
            return;
        }

        for (Card c : me.getHand()) {
            CardView cardView = new CardView(c, CardView.Size.BOTTOM_HAND, true);
            boolean isSel = selectedHandCard != null && selectedHandCard.getId() == c.getId();
            cardView.setSelected(isSel, "✓ เลือก");

            // Smooth hover lift animation on player hand cards
            cardView.setOnMouseEntered(e -> {
                TranslateTransition tt = new TranslateTransition(Duration.millis(110), cardView);
                tt.setToY(-7);
                tt.play();
            });
            cardView.setOnMouseExited(e -> {
                TranslateTransition tt = new TranslateTransition(Duration.millis(110), cardView);
                tt.setToY(0);
                tt.play();
            });

            cardView.setOnMouseClicked(e -> {
                SoundManager.playClick();
                selectedHandCard = c;
                rebuildMyCardsRow(me, isMyTurn);
            });
            myCardsRow.getChildren().add(cardView);
        }

        useCardBtn.setDisable(!isMyTurn || selectedHandCard == null);
        if (selectedHandCard != null && selectedHandCard.getType() == CardType.TRAP) {
            useCardBtn.setText("วางกับดัก: " + selectedHandCard.getName());
        } else if (selectedHandCard != null) {
            useCardBtn.setText("ใช้การ์ด: " + selectedHandCard.getName());
        } else {
            useCardBtn.setText("ใช้การ์ดที่เลือก");
        }
    }

    private void handleUseSelectedCard() {
        if (selectedHandCard == null || currentState == null) return;
        SoundManager.playClick();

        if (selectedHandCard.getType() == CardType.TRAP) {
            pendingTrapCard = selectedHandCard;
            trapModeLabel.setText("โหมดวางกับดัก (" + pendingTrapCard.getName() + "): คลิกเลือกช่องบนกระดาน 3D (2–99) เพื่อซ่อนกับดัก");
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
        Card placedCard = pendingTrapCard;
        int cardId = placedCard.getId();
        exitTrapPlacementMode();
        ConnectionManager.getInstance().playCard(cardId, tileNumber, null);

        // Launch EPIC Trap Placement Cutscene!
        SoundManager.playCardUse();
        TrapCutsceneOverlay.play(
                TrapCutsceneOverlay.Mode.TRAP_PLACED,
                placedCard,
                "✦  ซ่อนกับดักลับสำเร็จ!  ✦",
                "วางการ์ด \"" + placedCard.getName() + "\" ไว้ที่ช่อง " + tileNumber + " — เพื่อนจะมองไม่เห็นจนกว่าจะเหยียบ!"
        );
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
