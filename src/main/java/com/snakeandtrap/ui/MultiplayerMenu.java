package com.snakeandtrap.ui;

import com.snakeandtrap.util.GameSettings;
import com.snakeandtrap.util.NetworkConfig;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Play With Friends hub showing LAN/Wi-Fi IP address, Player Name, and Create/Join Room navigation.
 */
public class MultiplayerMenu {

    private final StackPane root;

    public MultiplayerMenu() {
        root = new StackPane();
        root.setPadding(new Insets(30));

        VBox card = new VBox(18);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(600);
        card.getStyleClass().add("panel-card");

        Label header = new Label("⚔  PLAY WITH FRIENDS (LAN / WI-FI)");
        header.getStyleClass().add("section-header");

        Label desc = new Label("Host a TCP game server directly on your PC or join a friend's Room ID on the same Wi-Fi / LAN.");
        desc.setWrapText(true);
        desc.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 14px;");

        HBox ipBanner = new HBox(12);
        ipBanner.setAlignment(Pos.CENTER);
        ipBanner.getStyleClass().add("panel-emerald");
        Label ipLabel = new Label("Your Local LAN IP:  " + NetworkConfig.getLocalLanAddress() + "   |   Default Port: " + NetworkConfig.DEFAULT_PORT);
        ipLabel.setStyle("-fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 14px;");
        ipBanner.getChildren().add(ipLabel);

        VBox nameBox = new VBox(6);
        Label nameLbl = new Label("Your Display Name");
        nameLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542;");
        TextField nameField = new TextField(GameSettings.getInstance().getPlayerName());
        nameField.setPromptText("Enter your player name...");
        nameField.textProperty().addListener((obs, o, n) -> GameSettings.getInstance().setPlayerName(n));
        nameBox.getChildren().addAll(nameLbl, nameField);

        Button createBtn = new Button("🏰  CREATE ROOM (HOST)");
        createBtn.getStyleClass().add("btn-gold");
        createBtn.setPrefWidth(260);
        createBtn.setPrefHeight(50);
        SceneManager.addHoverAnimation(createBtn);
        createBtn.setOnAction(e -> {
            SoundManager.playClick();
            GameSettings.getInstance().setPlayerName(nameField.getText());
            SceneManager.getInstance().showCreateRoomScreen();
        });

        Button joinBtn = new Button("🚪  JOIN ROOM");
        joinBtn.getStyleClass().add("btn-emerald");
        joinBtn.setPrefWidth(260);
        joinBtn.setPrefHeight(50);
        SceneManager.addHoverAnimation(joinBtn);
        joinBtn.setOnAction(e -> {
            SoundManager.playClick();
            GameSettings.getInstance().setPlayerName(nameField.getText());
            SceneManager.getInstance().showJoinRoomScreen();
        });

        HBox actions = new HBox(16, createBtn, joinBtn);
        actions.setAlignment(Pos.CENTER);

        Button backBtn = new Button("←  BACK TO MAIN MENU");
        backBtn.getStyleClass().add("btn-primary");
        backBtn.setPrefWidth(220);
        SceneManager.addHoverAnimation(backBtn);
        backBtn.setOnAction(e -> {
            SoundManager.playClick();
            SceneManager.getInstance().showMainMenu();
        });

        card.getChildren().addAll(header, desc, ipBanner, nameBox, actions, backBtn);
        root.getChildren().add(card);
    }

    public Parent getRoot() {
        return root;
    }
}
