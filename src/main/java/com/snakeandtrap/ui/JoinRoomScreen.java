package com.snakeandtrap.ui;

import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.util.GameSettings;
import com.snakeandtrap.util.NetworkConfig;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Join Room Screen (Part 4):
 * Supports joining by exact Room ID (Public or Private) AND browsing live Public Rooms on a Server.
 */
public class JoinRoomScreen {

    private final StackPane root;
    private final ListView<String> publicRoomsList = new ListView<>();
    private final List<Room> cachedRooms = new ArrayList<>();

    public JoinRoomScreen() {
        root = new StackPane();
        root.setPadding(new Insets(26));

        VBox card = new VBox(16);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(720);
        card.getStyleClass().add("panel-card");

        Label header = new Label("🚪  เข้าร่วมห้องเล่นหลายคน");
        header.getStyleClass().add("section-header");

        // Server connection inputs
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        grid.setAlignment(Pos.CENTER);

        TextField playerNameField = new TextField(GameSettings.getInstance().getPlayerName());
        playerNameField.setPrefWidth(220);

        TextField serverIpField = new TextField(NetworkConfig.DEFAULT_HOST);
        serverIpField.setPromptText("IP เครื่อง Host (เช่น 192.168.1.10)");
        serverIpField.setPrefWidth(220);

        TextField portField = new TextField(String.valueOf(NetworkConfig.DEFAULT_PORT));
        portField.setPrefWidth(110);

        TextField roomIdField = new TextField();
        roomIdField.setPromptText("รหัสห้อง 6 หลัก (เช่น AB12CD)");
        roomIdField.setPrefWidth(220);

        grid.add(lbl("ชื่อผู้เล่น:"), 0, 0);
        grid.add(playerNameField, 1, 0);
        grid.add(lbl("รหัสห้อง (Room ID):"), 2, 0);
        grid.add(roomIdField, 3, 0);

        grid.add(lbl("Server IP:"), 0, 1);
        grid.add(serverIpField, 1, 1);
        grid.add(lbl("พอร์ต TCP:"), 2, 1);
        grid.add(portField, 3, 1);

        Button joinByIdBtn = new Button("เข้าร่วมด้วย Room ID");
        joinByIdBtn.getStyleClass().add("btn-gold");
        joinByIdBtn.setPrefWidth(220);
        SceneManager.addHoverAnimation(joinByIdBtn);

        Button refreshBtn = new Button("↻  ค้นหาห้องสาธารณะ");
        refreshBtn.getStyleClass().add("btn-emerald");
        refreshBtn.setPrefWidth(230);
        SceneManager.addHoverAnimation(refreshBtn);

        HBox topActions = new HBox(14, joinByIdBtn, refreshBtn);
        topActions.setAlignment(Pos.CENTER);

        // Public Room Browser
        Label listTitle = new Label("รายการห้องสาธารณะบนเซิร์ฟเวอร์:");
        listTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542;");
        publicRoomsList.setPrefHeight(180);
        publicRoomsList.setPlaceholder(new Label("กดปุ่ม 'ค้นหาห้องสาธารณะ' เพื่อดูรายการห้องจาก Server IP ด้านบน"));

        Button joinSelectedBtn = new Button("เข้าร่วมห้องที่เลือก");
        joinSelectedBtn.getStyleClass().add("btn-orange");
        joinSelectedBtn.setPrefWidth(250);
        SceneManager.addHoverAnimation(joinSelectedBtn);

        Button backBtn = new Button("←  ย้อนกลับ");
        backBtn.getStyleClass().add("btn-primary");
        backBtn.setPrefWidth(150);
        SceneManager.addHoverAnimation(backBtn);

        joinByIdBtn.setOnAction(e -> {
            SoundManager.playClick();
            String roomId = roomIdField.getText().trim().toUpperCase();
            if (roomId.isEmpty()) {
                SceneManager.getInstance().showToast("Please enter a Room ID.", true);
                return;
            }
            connectAndRun(serverIpField.getText(), portField.getText(), playerNameField.getText(), () ->
                    ConnectionManager.getInstance().joinRoom(roomId));
        });

        refreshBtn.setOnAction(e -> {
            SoundManager.playClick();
            connectAndRun(serverIpField.getText(), portField.getText(), playerNameField.getText(), () -> {
                ConnectionManager.getInstance().requestPublicRooms();
                SceneManager.getInstance().showToast("Fetching public rooms...", false);
            });
        });

        joinSelectedBtn.setOnAction(e -> {
            SoundManager.playClick();
            int idx = publicRoomsList.getSelectionModel().getSelectedIndex();
            if (idx < 0 || idx >= cachedRooms.size()) {
                SceneManager.getInstance().showToast("Select a public room from the list first.", true);
                return;
            }
            Room chosen = cachedRooms.get(idx);
            connectAndRun(serverIpField.getText(), portField.getText(), playerNameField.getText(), () ->
                    ConnectionManager.getInstance().joinRoom(chosen.getRoomId()));
        });

        backBtn.setOnAction(e -> {
            SoundManager.playClick();
            SceneManager.getInstance().showMultiplayerMenu();
        });

        HBox bottomBar = new HBox(16, backBtn, joinSelectedBtn);
        bottomBar.setAlignment(Pos.CENTER);

        card.getChildren().addAll(header, grid, topActions, listTitle, publicRoomsList, bottomBar);
        root.getChildren().add(card);
    }

    private void connectAndRun(String ip, String portStr, String name, Runnable action) {
        String safeName = name == null ? "" : name.trim();
        if (safeName.isEmpty()) {
            SceneManager.getInstance().showToast("Please enter your player name.", true);
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portStr.trim());
        } catch (NumberFormatException ex) {
            SceneManager.getInstance().showToast("Invalid TCP port number.", true);
            return;
        }
        GameSettings.getInstance().setPlayerName(safeName);
        ConnectionManager cm = ConnectionManager.getInstance();
        try {
            if (!cm.isConnected() || !ip.trim().equals(cm.getLastHost()) || port != cm.getLastPort()) {
                cm.connectToServer(ip.trim(), port, safeName);
            }
            action.run();
        } catch (Exception ex) {
            SceneManager.getInstance().showToast("Could not connect to " + ip + ":" + port + " — " + ex.getMessage(), true);
        }
    }

    public void updatePublicRooms(List<Room> rooms) {
        cachedRooms.clear();
        publicRoomsList.getItems().clear();
        if (rooms == null || rooms.isEmpty()) {
            publicRoomsList.setPlaceholder(new Label("No open public rooms found on this server."));
            return;
        }
        for (Room r : rooms) {
            cachedRooms.add(r);
            String row = String.format("[%s]  %s   —   Players: %d/%d",
                    r.getRoomId(), r.getRoomName(), r.getCurrentPlayerCount(), r.getMaxPlayers());
            publicRoomsList.getItems().add(row);
        }
    }

    private Label lbl(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542;");
        return l;
    }

    public Parent getRoot() {
        return root;
    }
}
