package com.snakeandtrap.ui;

import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.room.RoomPlayer;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.NetworkConfig;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Multiplayer Room Lobby Screen (Part 5):
 * Real-time synchronized player list, unique 4-color selector (Red/Blue/Green/Yellow),
 * Ready toggle, Host controls (Add/Remove Bot, Start Game), Room ID badge, and Leave Room.
 */
public class LobbyScreen {

    private final StackPane root;
    private final Label roomNameLabel = new Label();
    private final Label roomIdBadge = new Label();
    private final Label hostInfoLabel = new Label();
    private final Label playerCountLabel = new Label();
    private final VBox playerListContainer = new VBox(10);
    private final Map<String, Button> colorButtons = new HashMap<>();

    private final Button readyBtn = new Button("✓  พร้อม");
    private final Button startBtn = new Button("▶  เริ่มเกม");
    private final Button addBotBtn = new Button("+ เพิ่มบอท");
    private final Button removeBotBtn = new Button("- ลบบอท");

    private Room currentRoom;

    public LobbyScreen(Room initialRoom) {
        this.root = new StackPane();
        this.root.setPadding(new Insets(26));

        VBox card = new VBox(18);
        card.setMaxWidth(860);
        card.getStyleClass().add("panel-card");

        // Header Row: Room Name + Room ID Badge + Copy
        HBox topRow = new HBox(16);
        topRow.setAlignment(Pos.CENTER_LEFT);

        roomNameLabel.getStyleClass().add("section-header");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        roomIdBadge.getStyleClass().add("room-id-badge");
        Button copyIdBtn = new Button("📋 คัดลอก ID");
        copyIdBtn.getStyleClass().add("btn-primary");
        copyIdBtn.setOnAction(e -> {
            if (currentRoom != null) {
                ClipboardContent cc = new ClipboardContent();
                cc.putString(currentRoom.getRoomId());
                Clipboard.getSystemClipboard().setContent(cc);
                SceneManager.getInstance().showToast("คัดลอกรหัสห้องแล้ว: " + currentRoom.getRoomId(), false);
            }
        });

        topRow.getChildren().addAll(roomNameLabel, spacer, roomIdBadge, copyIdBtn);

        // Info Sub-bar (LAN IP + Player count)
        HBox metaBar = new HBox(20);
        metaBar.setAlignment(Pos.CENTER_LEFT);
        metaBar.getStyleClass().add("panel-emerald");
        hostInfoLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 13.5px;");
        playerCountLabel.setStyle("-fx-text-fill: #E2E8F0; -fx-font-weight: bold; -fx-font-size: 13.5px;");
        Region metaSpacer = new Region();
        HBox.setHgrow(metaSpacer, Priority.ALWAYS);
        metaBar.getChildren().addAll(hostInfoLabel, metaSpacer, playerCountLabel);

        // Player Roster List
        Label playersHeader = new Label("รายชื่อผู้เล่นในห้อง");
        playersHeader.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: #F5C542;");
        playerListContainer.setMinHeight(230);

        // Unique Color Picker (Red, Blue, Green, Yellow)
        HBox colorBar = new HBox(12);
        colorBar.setAlignment(Pos.CENTER_LEFT);
        Label colorLbl = new Label("เลือกสีตัวละครของคุณ:");
        colorLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #CBD5E1; -fx-font-size: 14px;");
        colorBar.getChildren().add(colorLbl);

        for (String color : Constants.PLAYER_COLORS) {
            Button cb = new Button(color);
            cb.setPrefWidth(100);
            cb.setStyle(buildColorButtonStyle(color, false));
            SceneManager.addHoverAnimation(cb);
            cb.setOnAction(e -> {
                SoundManager.playClick();
                ConnectionManager.getInstance().selectColor(color);
            });
            colorButtons.put(color, cb);
            colorBar.getChildren().add(cb);
        }

        // Action Controls
        readyBtn.getStyleClass().add("btn-emerald");
        readyBtn.setPrefWidth(170);
        readyBtn.setPrefHeight(44);
        SceneManager.addHoverAnimation(readyBtn);
        readyBtn.setOnAction(e -> {
            SoundManager.playClick();
            RoomPlayer me = getLocalPlayer();
            if (me != null) {
                ConnectionManager.getInstance().setReady(!me.isReady());
            }
        });

        startBtn.getStyleClass().add("btn-gold");
        startBtn.setPrefWidth(210);
        startBtn.setPrefHeight(44);
        SceneManager.addHoverAnimation(startBtn);
        startBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().startGame();
        });

        addBotBtn.getStyleClass().add("btn-primary");
        addBotBtn.setPrefHeight(44);
        addBotBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().addBot();
        });

        removeBotBtn.getStyleClass().add("btn-primary");
        removeBotBtn.setPrefHeight(44);
        removeBotBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().removeBot();
        });

        Button leaveBtn = new Button("←  ออกจากห้อง");
        leaveBtn.getStyleClass().add("btn-danger");
        leaveBtn.setPrefWidth(155);
        leaveBtn.setPrefHeight(44);
        SceneManager.addHoverAnimation(leaveBtn);
        leaveBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().leaveRoom();
            ConnectionManager.getInstance().shutdownAll();
            SceneManager.getInstance().showMainMenu();
        });

        Region actionSpacer = new Region();
        HBox.setHgrow(actionSpacer, Priority.ALWAYS);

        HBox controls = new HBox(12, leaveBtn, addBotBtn, removeBotBtn, actionSpacer, readyBtn, startBtn);
        controls.setAlignment(Pos.CENTER);

        card.getChildren().addAll(topRow, metaBar, playersHeader, playerListContainer, colorBar, controls);
        root.getChildren().add(card);

        updateRoom(initialRoom);
    }

    public void updateRoom(Room room) {
        if (room == null) return;
        this.currentRoom = room;
        ConnectionManager cm = ConnectionManager.getInstance();
        String myId = cm.getPlayerId();

        roomNameLabel.setText("🏰  " + room.getRoomName());
        roomIdBadge.setText("ID: " + room.getRoomId());

        String visibility = room.isPublicRoom() ? "ห้องสาธารณะ" : "ห้องส่วนตัว";
        String networkHint = cm.isHostingEmbeddedServer()
                ? "Host LAN IP: " + NetworkConfig.getLocalLanAddress() + ":" + cm.getHostedPort()
                : "เชื่อมต่อที่: " + cm.getLastHost() + ":" + cm.getLastPort();
        hostInfoLabel.setText(visibility + "  •  " + networkHint);
        playerCountLabel.setText("ผู้เล่น: " + room.getCurrentPlayerCount() + " / " + room.getMaxPlayers() + " คน");

        // Rebuild Player Rows
        playerListContainer.getChildren().clear();
        for (RoomPlayer rp : room.getPlayers()) {
            playerListContainer.getChildren().add(buildPlayerRow(rp, rp.getPlayerId().equals(myId)));
        }

        // Update Color Picker Availability
        RoomPlayer me = getLocalPlayer();
        Set<String> takenByOthers = room.getPlayers().stream()
                .filter(p -> myId == null || !p.getPlayerId().equals(myId))
                .map(p -> p.getColor().toUpperCase())
                .collect(Collectors.toSet());

        for (String c : Constants.PLAYER_COLORS) {
            Button btn = colorButtons.get(c);
            boolean isMine = me != null && c.equalsIgnoreCase(me.getColor());
            boolean isTaken = takenByOthers.contains(c);
            btn.setDisable(isTaken);
            btn.setStyle(buildColorButtonStyle(c, isMine));
        }

        // Update Ready & Host Controls
        if (me != null) {
            readyBtn.setText(me.isReady() ? "✖  ยกเลิกพร้อม" : "✓  พร้อม");
        }
        boolean isHost = myId != null && room.isHost(myId);
        startBtn.setVisible(isHost);
        startBtn.setManaged(isHost);
        addBotBtn.setVisible(isHost);
        addBotBtn.setManaged(isHost);
        removeBotBtn.setVisible(isHost);
        removeBotBtn.setManaged(isHost);

        boolean allReady = room.getPlayers().size() >= Constants.MIN_PLAYERS
                && room.getPlayers().stream().allMatch(RoomPlayer::isReady);
        startBtn.setDisable(!isHost || !allReady);
        addBotBtn.setDisable(room.getCurrentPlayerCount() >= room.getMaxPlayers());
        boolean hasBots = room.getPlayers().stream().anyMatch(RoomPlayer::isBot);
        removeBotBtn.setDisable(!hasBots);
    }

    private HBox buildPlayerRow(RoomPlayer rp, boolean isMe) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 16, 10, 16));
        row.setStyle("-fx-background-color: " + (isMe ? "rgba(37, 74, 60, 0.72)" : "rgba(15, 23, 42, 0.85)")
                + "; -fx-background-radius: 12; -fx-border-color: "
                + (rp.isReady() ? "#42A66C" : "rgba(148, 163, 184, 0.3)")
                + "; -fx-border-radius: 12; -fx-border-width: 1.5;");

        Circle token = new Circle(14, Color.web(Constants.getPlayerHexColor(rp.getColor())));
        token.setStroke(Color.WHITE);
        token.setStrokeWidth(2);

        String roleTag = rp.isHost() ? " 👑 หัวหน้าห้อง" : (rp.isBot() ? " 🤖 บอท" : "");
        String selfTag = isMe ? " (คุณ)" : "";
        Label nameLbl = new Label(rp.getName() + selfTag + roleTag);
        nameLbl.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #F8FAFC;");

        Label colorLbl = new Label("สี: " + rp.getColor());
        colorLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: " + Constants.getPlayerHexColor(rp.getColor()) + "; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label readyLbl = new Label(rp.isReady() ? "✓ พร้อมแล้ว" : "… ยังไม่พร้อม");
        readyLbl.setStyle(rp.isReady()
                ? "-fx-background-color: #254A3C; -fx-text-fill: #42A66C; -fx-font-weight: bold; -fx-padding: 5 12; -fx-background-radius: 14;"
                : "-fx-background-color: #1E293B; -fx-text-fill: #94A3B8; -fx-font-weight: bold; -fx-padding: 5 12; -fx-background-radius: 14;");

        row.getChildren().addAll(token, nameLbl, colorLbl, spacer, readyLbl);
        return row;
    }

    private String buildColorButtonStyle(String color, boolean selected) {
        String hex = Constants.getPlayerHexColor(color);
        return "-fx-background-color: " + hex + "; -fx-text-fill: #0F172A; -fx-font-weight: bold; "
                + "-fx-background-radius: 10; -fx-border-radius: 10; -fx-cursor: hand; -fx-padding: 7 12; "
                + "-fx-border-color: " + (selected ? "#FFFFFF" : "transparent") + "; -fx-border-width: " + (selected ? "3;" : "1;");
    }

    private RoomPlayer getLocalPlayer() {
        String myId = ConnectionManager.getInstance().getPlayerId();
        return (currentRoom != null && myId != null) ? currentRoom.getPlayer(myId) : null;
    }

    public Parent getRoot() {
        return root;
    }
}
