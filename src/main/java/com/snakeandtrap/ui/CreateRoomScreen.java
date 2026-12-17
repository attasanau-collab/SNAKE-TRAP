package com.snakeandtrap.ui;

import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.util.GameSettings;
import com.snakeandtrap.util.NetworkConfig;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Create Room Screen (Part 4):
 * Configure room name, max players (2-4), Public/Private mode, and either
 * host an embedded LAN TCP server directly or connect to an existing Server IP:Port.
 */
public class CreateRoomScreen {

    private final StackPane root;

    public CreateRoomScreen() {
        root = new StackPane();
        root.setPadding(new Insets(28));

        VBox card = new VBox(18);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(640);
        card.getStyleClass().add("panel-card");

        Label header = new Label("🏰  สร้างห้องเล่นหลายคน");
        header.getStyleClass().add("section-header");

        GridPane form = new GridPane();
        form.setHgap(16);
        form.setVgap(14);
        form.setAlignment(Pos.CENTER);

        TextField playerNameField = new TextField(GameSettings.getInstance().getPlayerName());
        playerNameField.setPrefWidth(300);

        TextField roomNameField = new TextField("ห้องของ " + GameSettings.getInstance().getPlayerName());
        roomNameField.setPrefWidth(300);

        ComboBox<Integer> maxPlayersBox = new ComboBox<>();
        maxPlayersBox.getItems().addAll(2, 3, 4);
        maxPlayersBox.setValue(4);
        maxPlayersBox.setPrefWidth(300);

        ToggleGroup visibilityGroup = new ToggleGroup();
        RadioButton publicRadio = new RadioButton("ห้องสาธารณะ (แสดงในรายการห้อง)");
        publicRadio.setToggleGroup(visibilityGroup);
        publicRadio.setSelected(true);
        publicRadio.setStyle("-fx-text-fill: #F1F5F9;");
        RadioButton privateRadio = new RadioButton("ห้องส่วนตัว (ต้องใช้ Room ID)");
        privateRadio.setToggleGroup(visibilityGroup);
        privateRadio.setStyle("-fx-text-fill: #F1F5F9;");
        VBox visibilityBox = new VBox(6, publicRadio, privateRadio);

        CheckBox hostEmbeddedCheck = new CheckBox("เปิดเซิร์ฟเวอร์ TCP บนเครื่องนี้เลย (LAN IP: " + NetworkConfig.getLocalLanAddress() + ")");
        hostEmbeddedCheck.setSelected(true);

        TextField serverHostField = new TextField(NetworkConfig.DEFAULT_HOST);
        serverHostField.setDisable(true);
        TextField serverPortField = new TextField(String.valueOf(NetworkConfig.DEFAULT_PORT));

        hostEmbeddedCheck.selectedProperty().addListener((obs, o, selected) -> serverHostField.setDisable(selected));

        form.add(fieldLabel("ชื่อผู้เล่น:"), 0, 0);
        form.add(playerNameField, 1, 0);
        form.add(fieldLabel("ชื่อห้อง:"), 0, 1);
        form.add(roomNameField, 1, 1);
        form.add(fieldLabel("จำนวนผู้เล่นสูงสุด (2–4):"), 0, 2);
        form.add(maxPlayersBox, 1, 2);
        form.add(fieldLabel("ประเภทห้อง:"), 0, 3);
        form.add(visibilityBox, 1, 3);
        form.add(fieldLabel("โหมดเซิร์ฟเวอร์:"), 0, 4);
        form.add(hostEmbeddedCheck, 1, 4);
        form.add(fieldLabel("Server Host IP:"), 0, 5);
        form.add(serverHostField, 1, 5);
        form.add(fieldLabel("พอร์ต TCP:"), 0, 6);
        form.add(serverPortField, 1, 6);

        Button createBtn = new Button("สร้างห้องและเข้าสู่ Lobby");
        createBtn.getStyleClass().add("btn-gold");
        createBtn.setPrefWidth(280);
        createBtn.setPrefHeight(46);
        SceneManager.addHoverAnimation(createBtn);

        Button backBtn = new Button("←  ย้อนกลับ");
        backBtn.getStyleClass().add("btn-primary");
        backBtn.setPrefWidth(140);
        backBtn.setPrefHeight(46);
        SceneManager.addHoverAnimation(backBtn);

        createBtn.setOnAction(e -> {
            SoundManager.playClick();
            String playerName = playerNameField.getText().trim();
            String roomName = roomNameField.getText().trim();
            if (playerName.isEmpty()) {
                SceneManager.getInstance().showToast("Please enter your player name.", true);
                return;
            }
            if (roomName.isEmpty()) roomName = playerName + "'s Arena";
            int port;
            try {
                port = Integer.parseInt(serverPortField.getText().trim());
                if (port < 1024 || port > 65535) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                SceneManager.getInstance().showToast("Port must be between 1024 and 65535.", true);
                return;
            }

            GameSettings.getInstance().setPlayerName(playerName);
            ConnectionManager cm = ConnectionManager.getInstance();
            try {
                if (hostEmbeddedCheck.isSelected()) {
                    cm.hostAndConnect(port, playerName);
                } else {
                    cm.connectToServer(serverHostField.getText().trim(), port, playerName);
                }
                cm.createRoom(roomName, maxPlayersBox.getValue(), publicRadio.isSelected());
            } catch (Exception ex) {
                SceneManager.getInstance().showToast("Failed to create room: " + ex.getMessage(), true);
            }
        });

        backBtn.setOnAction(e -> {
            SoundManager.playClick();
            SceneManager.getInstance().showMultiplayerMenu();
        });

        HBox buttons = new HBox(16, backBtn, createBtn);
        buttons.setAlignment(Pos.CENTER);

        card.getChildren().addAll(header, form, buttons);
        root.getChildren().add(card);
    }

    private Label fieldLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542; -fx-font-size: 14px;");
        return lbl;
    }

    public Parent getRoot() {
        return root;
    }
}
