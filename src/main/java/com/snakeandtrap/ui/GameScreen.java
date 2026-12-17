package com.snakeandtrap.ui;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.Constants;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Full In-Game Interface Screen (Part 15):
 * - Top: Room Name, Room ID, Round #, Active Turn Banner ("YOUR TURN" vs "WAITING FOR PLAYER")
 * - Left: Players Roster (Token Color, Position, Coins, Active Statuses)
 * - Center: 10x10 Fantasy BoardCanvas + Trap Placement Mode banner
 * - Right: Hand Cards (up to 5), Selected Card Inspector, Use Card, Card Shop button
 * - Bottom: Visual Animated 6-Sided Die, Roll/Reroll/End Turn buttons, Last Roll info, Live Event History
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

    // Right Panel (Cards & Shop)
    private final VBox handContainer = new VBox(8);
    private final Label selectedCardTitle = new Label("No Card Selected");
    private final Label selectedCardDesc = new Label("Click a card in your hand to inspect or play it.");
    private final Button useCardBtn = new Button("✨  USE CARD");
    private final Button shopBtn = new Button("🛒  CARD SHOP");

    // Bottom HUD (Dice & Log)
    private final Canvas diceCanvas = new Canvas(64, 64);
    private final Button rollDiceBtn = new Button("🎲  ROLL DICE");
    private final Button endTurnBtn = new Button("⏭  END TURN");
    private final Label diceResultLabel = new Label("Ready to roll");
    private final ListView<String> actionLogList = new ListView<>();

    private GameState currentState;
    private Card selectedHandCard;
    private Card pendingTrapCard;
    private CardShopScreen openShopModal;
    private int displayedDieFace = 1;
    private int lastKnownRollCount = -1;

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

        Button leaveBtn = new Button("Leave");
        leaveBtn.getStyleClass().add("btn-danger");
        leaveBtn.setPadding(new Insets(6, 14, 6, 14));
        leaveBtn.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Leave the active match and return to Main Menu?", ButtonType.YES, ButtonType.NO);
            confirm.setHeaderText("Leave Match?");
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
        leftPanel.setPrefWidth(245);
        leftPanel.setPadding(new Insets(12));
        leftPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(leftPanel, new Insets(10, 6, 10, 10));

        Label leftTitle = new Label("⚔  PLAYERS");
        leftTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        leftPanel.getChildren().addAll(leftTitle, playerRosterBox);
        root.setLeft(leftPanel);

        // ===== CENTER: 10x10 BOARD CANVAS =====
        boardCanvas = new BoardCanvas(540);
        boardCanvas.setOnTileClicked(this::handleBoardTileClicked);

        trapModeBar.setAlignment(Pos.CENTER);
        trapModeBar.setPadding(new Insets(7, 14, 7, 14));
        trapModeBar.setStyle("-fx-background-color: rgba(217, 75, 75, 0.92); -fx-background-radius: 10; -fx-border-color: #F5C542; -fx-border-radius: 10;");
        trapModeLabel.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 13.5px;");
        Button cancelTrapBtn = new Button("Cancel");
        cancelTrapBtn.getStyleClass().add("btn-primary");
        cancelTrapBtn.setPadding(new Insets(4, 12, 4, 12));
        cancelTrapBtn.setOnAction(e -> exitTrapPlacementMode());
        trapModeBar.getChildren().addAll(trapModeLabel, cancelTrapBtn);
        trapModeBar.setVisible(false);
        trapModeBar.setManaged(false);

        StackPane boardFrame = new StackPane(boardCanvas);
        boardFrame.setAlignment(Pos.CENTER);
        boardFrame.setPadding(new Insets(6));

        VBox centerBox = new VBox(6, trapModeBar, boardFrame);
        centerBox.setAlignment(Pos.CENTER);
        VBox.setVgrow(boardFrame, Priority.ALWAYS);

        // Responsive board sizing for 1366x768 & 1920x1080
        boardFrame.widthProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        boardFrame.heightProperty().addListener((obs, o, n) -> resizeBoard(boardFrame));
        root.setCenter(centerBox);

        // ===== RIGHT PANEL: HAND CARDS & SHOP =====
        VBox rightPanel = new VBox(10);
        rightPanel.setPrefWidth(275);
        rightPanel.setPadding(new Insets(12));
        rightPanel.getStyleClass().add("panel-card");
        BorderPane.setMargin(rightPanel, new Insets(10, 10, 10, 6));

        HBox handHeader = new HBox(8);
        handHeader.setAlignment(Pos.CENTER_LEFT);
        Label handTitle = new Label("🃏  YOUR CARDS");
        handTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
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

        ScrollPane handScroll = new ScrollPane(handContainer);
        handScroll.setFitToWidth(true);
        VBox.setVgrow(handScroll, Priority.ALWAYS);

        VBox inspectorBox = new VBox(5);
        inspectorBox.getStyleClass().add("panel-emerald");
        selectedCardTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        selectedCardDesc.setStyle("-fx-font-size: 12px; -fx-text-fill: #E2E8F0;");
        selectedCardDesc.setWrapText(true);
        inspectorBox.getChildren().addAll(selectedCardTitle, selectedCardDesc);

        useCardBtn.getStyleClass().add("btn-orange");
        useCardBtn.setMaxWidth(Double.MAX_VALUE);
        useCardBtn.setPrefHeight(40);
        useCardBtn.setDisable(true);
        SceneManager.addHoverAnimation(useCardBtn);
        useCardBtn.setOnAction(e -> handleUseSelectedCard());

        rightPanel.getChildren().addAll(handHeader, handScroll, inspectorBox, useCardBtn);
        root.setRight(rightPanel);

        // ===== BOTTOM BAR: DICE & ACTION LOG =====
        HBox bottomBar = new HBox(18);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.getStyleClass().add("bottom-hud-bar");
        bottomBar.setPrefHeight(106);

        drawDieFace(1);

        rollDiceBtn.getStyleClass().add("btn-gold");
        rollDiceBtn.setPrefWidth(175);
        rollDiceBtn.setPrefHeight(48);
        SceneManager.addHoverAnimation(rollDiceBtn);
        rollDiceBtn.setOnAction(e -> {
            exitTrapPlacementMode();
            animateDiceRollVisual();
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

        VBox diceInfo = new VBox(5, new HBox(10, rollDiceBtn, endTurnBtn), diceResultLabel);
        diceInfo.setAlignment(Pos.CENTER_LEFT);
        diceResultLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 13px;");

        actionLogList.setPrefHeight(84);
        HBox.setHgrow(actionLogList, Priority.ALWAYS);

        bottomBar.getChildren().addAll(diceCanvas, diceInfo, actionLogList);
        root.setBottom(bottomBar);

        updateGameState(initialState);
    }

    private void resizeBoard(StackPane frame) {
        double available = Math.min(frame.getWidth(), frame.getHeight()) - 14;
        double clamped = Math.max(380, Math.min(820, available));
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
        roundLabel.setText("Round " + state.getRoundNumber() + (state.isDoubleRewardActive() ? "  •  2x COINS!" : ""));

        Player activePlayer = state.getPlayerById(state.getCurrentTurnPlayerId());
        if (isMyTurn) {
            turnBannerLabel.setText("★  YOUR TURN  ★");
            turnBannerLabel.getStyleClass().setAll("turn-banner-yours");
        } else {
            String waitingName = activePlayer != null ? activePlayer.getName() : "PLAYER";
            turnBannerLabel.setText("⏳  WAITING FOR " + waitingName.toUpperCase());
            turnBannerLabel.getStyleClass().setAll("turn-banner-waiting");
        }

        // Random Event or Trap Trigger Banner
        if (state.getLastEventTitle() != null && !state.getLastEventTitle().isBlank()) {
            eventBannerLabel.setText("⚡ RANDOM EVENT — " + state.getLastEventTitle().toUpperCase() + ": " + state.getLastEventDescription());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        } else if (state.getLastTriggeredTrapMessage() != null && !state.getLastTriggeredTrapMessage().isBlank()) {
            eventBannerLabel.setText("💥 TRAP TRIGGERED! " + state.getLastTriggeredTrapMessage());
            eventBannerLabel.setVisible(true);
            eventBannerLabel.setManaged(true);
        }

        // Update 10x10 BoardCanvas
        boardCanvas.updateState(state, myId);

        // Update Left Player Roster
        playerRosterBox.getChildren().clear();
        for (Player p : state.getPlayers()) {
            boolean active = p.getPlayerId().equals(state.getCurrentTurnPlayerId());
            boolean isLocal = p.getPlayerId().equals(myId);
            playerRosterBox.getChildren().add(buildPlayerCard(p, active, isLocal));
        }

        // Update Right Hand Cards
        if (me != null && selectedHandCard != null && !me.hasCardInHand(selectedHandCard.getId())) {
            selectedHandCard = null;
            selectedCardTitle.setText("No Card Selected");
            selectedCardDesc.setText("Click a card in your hand to inspect or play it.");
        }
        rebuildHandPanel(me, isMyTurn);

        // Update Dice & Turn Buttons
        if (state.getLastDiceRoll() >= 1 && state.getLastDiceRoll() <= 6) {
            displayedDieFace = state.getLastDiceRoll();
            drawDieFace(displayedDieFace);
            Player roller = state.getPlayerById(state.getLastDicePlayerId());
            String rollerName = roller != null ? roller.getName() : "Player";
            diceResultLabel.setText("Last Roll: " + rollerName + " rolled a " + state.getLastDiceRoll());
        }

        boolean canRoll = isMyTurn && me != null && (!me.isRolledThisTurn() || me.isHasRerollCharge());
        rollDiceBtn.setDisable(!canRoll);
        if (me != null && me.isRolledThisTurn() && me.isHasRerollCharge()) {
            rollDiceBtn.setText("🎲  REROLL DICE");
            endTurnBtn.setVisible(true);
            endTurnBtn.setManaged(true);
        } else {
            rollDiceBtn.setText("🎲  ROLL DICE");
            endTurnBtn.setVisible(false);
            endTurnBtn.setManaged(false);
        }

        // Update Action Log
        actionLogList.getItems().setAll(state.getActionLog());
        if (!actionLogList.getItems().isEmpty()) {
            actionLogList.scrollTo(actionLogList.getItems().size() - 1);
        }

        // Refresh Open Shop Modal if visible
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
        Label name = new Label(p.getName() + (isLocal ? " (You)" : "") + (activeTurn ? " ◀" : ""));
        name.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #FFFFFF;");
        top.getChildren().addAll(dot, name);

        HBox stats = new HBox(12);
        Label posLbl = new Label("📍 Tile " + p.getPosition() + "/100");
        posLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #CBD5E1; -fx-font-weight: bold;");
        Label coinLbl = new Label("🪙 " + p.getCoins());
        coinLbl.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #F5C542; -fx-font-weight: bold;");
        stats.getChildren().addAll(posLbl, coinLbl);

        Label statusLbl = new Label("Status: " + p.getStatusSummary());
        statusLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: " + (p.hasNegativeStatus() ? "#FCA5A5" : "#94A3B8") + ";");
        statusLbl.setWrapText(true);

        box.getChildren().addAll(top, stats, statusLbl);
        return box;
    }

    private void rebuildHandPanel(Player me, boolean isMyTurn) {
        handContainer.getChildren().clear();
        if (me == null || me.getHand().isEmpty()) {
            Label empty = new Label("No cards in hand. Visit the Card Shop!");
            empty.setWrapText(true);
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 12.5px; -fx-padding: 8;");
            handContainer.getChildren().add(empty);
            useCardBtn.setDisable(true);
            return;
        }

        for (Card c : me.getHand()) {
            VBox cardBox = new VBox(3);
            String cls = switch (c.getType()) {
                case TRAP -> "game-card-trap";
                case LUCK -> "game-card-luck";
                case SPECIAL -> "game-card-special";
            };
            cardBox.getStyleClass().add(cls);
            if (selectedHandCard != null && selectedHandCard.getId() == c.getId()) {
                cardBox.getStyleClass().add("game-card-selected");
            }

            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(c.getIconSymbol() + " " + c.getName());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #FFFFFF;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label typeTag = new Label(c.getType().name());
            typeTag.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
            row.getChildren().addAll(title, sp, typeTag);

            Label shortDesc = new Label(c.getDescription());
            shortDesc.setStyle("-fx-font-size: 11px; -fx-text-fill: #E2E8F0;");
            shortDesc.setWrapText(true);

            cardBox.getChildren().addAll(row, shortDesc);
            cardBox.setOnMouseClicked(e -> {
                SoundManager.playClick();
                selectedHandCard = c;
                selectedCardTitle.setText(c.getIconSymbol() + " " + c.getName() + " (" + c.getType().getDisplayName() + ")");
                selectedCardDesc.setText(c.getDescription());
                rebuildHandPanel(me, isMyTurn);
            });
            handContainer.getChildren().add(cardBox);
        }

        useCardBtn.setDisable(!isMyTurn || selectedHandCard == null);
        if (selectedHandCard != null && selectedHandCard.getType() == CardType.TRAP) {
            useCardBtn.setText("📍  PLACE TRAP ON BOARD");
        } else {
            useCardBtn.setText("✨  USE CARD");
        }
    }

    private void handleUseSelectedCard() {
        if (selectedHandCard == null || currentState == null) return;
        SoundManager.playClick();

        // Trap Card -> Enter Board Tile Selection Mode
        if (selectedHandCard.getType() == CardType.TRAP) {
            pendingTrapCard = selectedHandCard;
            trapModeLabel.setText("🎯 TRAP MODE (" + pendingTrapCard.getName() + "): Click any tile (2–99) on the board to hide your trap!");
            trapModeBar.setVisible(true);
            trapModeBar.setManaged(true);
            boardCanvas.setTrapPlacementMode(true);
            return;
        }

        // Target Opponent Card (Steal Luck)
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
            dialog.setTitle("Choose Target Player");
            dialog.setHeaderText("Cast " + selectedHandCard.getName());
            dialog.setContentText("Select an opponent to steal coins from:");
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

        // Immediate Luck / Special Card
        ConnectionManager.getInstance().playCard(selectedHandCard.getId(), null, null);
    }

    private void handleBoardTileClicked(int tileNumber) {
        if (pendingTrapCard == null) return;
        if (tileNumber <= Constants.START_TILE || tileNumber >= Constants.FINISH_TILE) {
            SceneManager.getInstance().showToast("Cannot place traps on Start (1) or Finish (100)!", true);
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

    private void animateDiceRollVisual() {
        Random rnd = new Random();
        Timeline tl = new Timeline();
        for (int i = 0; i < 7; i++) {
            tl.getKeyFrames().add(new KeyFrame(Duration.millis(i * 45), e -> drawDieFace(rnd.nextInt(6) + 1)));
        }
        tl.setOnFinished(e -> drawDieFace(displayedDieFace));
        tl.play();
    }

    private void drawDieFace(int value) {
        GraphicsContext gc = diceCanvas.getGraphicsContext2D();
        double s = diceCanvas.getWidth();
        gc.clearRect(0, 0, s, s);

        gc.setFill(Color.web("#1B2D47"));
        gc.fillRoundRect(3, 3, s - 6, s - 6, 14, 14);
        gc.setStroke(Color.web("#F5C542"));
        gc.setLineWidth(2.4);
        gc.strokeRoundRect(3, 3, s - 6, s - 6, 14, 14);

        gc.setFill(Color.web("#F5C542"));
        double c = s / 2.0;
        double o = s * 0.25;
        double r = s * 0.14;

        switch (value) {
            case 1 -> pip(gc, c, c, r);
            case 2 -> { pip(gc, c - o, c - o, r); pip(gc, c + o, c + o, r); }
            case 3 -> { pip(gc, c - o, c - o, r); pip(gc, c, c, r); pip(gc, c + o, c + o, r); }
            case 4 -> {
                pip(gc, c - o, c - o, r); pip(gc, c + o, c - o, r);
                pip(gc, c - o, c + o, r); pip(gc, c + o, c + o, r);
            }
            case 5 -> {
                pip(gc, c - o, c - o, r); pip(gc, c + o, c - o, r);
                pip(gc, c, c, r);
                pip(gc, c - o, c + o, r); pip(gc, c + o, c + o, r);
            }
            default -> {
                pip(gc, c - o, c - o, r); pip(gc, c + o, c - o, r);
                pip(gc, c - o, c, r);     pip(gc, c + o, c, r);
                pip(gc, c - o, c + o, r); pip(gc, c + o, c + o, r);
            }
        }
    }

    private void pip(GraphicsContext gc, double cx, double cy, double d) {
        gc.fillOval(cx - d / 2, cy - d / 2, d, d);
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
