package com.snakeandtrap.ui;

import com.snakeandtrap.model.GameState;
import com.snakeandtrap.model.Player;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.util.Constants;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.List;

/**
 * Victory & Match Summary Screen (Part 16):
 * Winner celebration, Player Rankings, Coins, Cards Used, Traps & Board Stats,
 * and Play Again / Back to Lobby / Main Menu actions.
 */
public class VictoryScreen {

    private final StackPane root;
    private final Label winnerBanner = new Label();
    private final VBox rankingsBox = new VBox(10);
    private final Button playAgainBtn = new Button("🔄  เล่นอีกครั้ง");
    private final Button lobbyBtn = new Button("🏰  กลับห้อง Lobby");
    private final Label hostHintLabel = new Label();

    public VictoryScreen(GameState state) {
        root = new StackPane();
        root.setPadding(new Insets(28));

        VBox card = new VBox(18);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(820);
        card.getStyleClass().add("panel-card");

        Label trophy = new Label("🏆  ผู้ชนะการแข่งขัน!  🏆");
        trophy.getStyleClass().add("title-gold");

        winnerBanner.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #42A66C;");

        Label tableTitle = new Label("สรุปอันดับและสถิติการเล่น");
        tableTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        playAgainBtn.getStyleClass().add("btn-gold");
        playAgainBtn.setPrefWidth(200);
        playAgainBtn.setPrefHeight(46);
        SceneManager.addHoverAnimation(playAgainBtn);
        playAgainBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().playAgain();
        });

        lobbyBtn.getStyleClass().add("btn-emerald");
        lobbyBtn.setPrefWidth(200);
        lobbyBtn.setPrefHeight(46);
        SceneManager.addHoverAnimation(lobbyBtn);
        lobbyBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().returnToLobby();
        });

        Button mainMenuBtn = new Button("🏠  กลับหน้าหลัก");
        mainMenuBtn.getStyleClass().add("btn-primary");
        mainMenuBtn.setPrefWidth(190);
        mainMenuBtn.setPrefHeight(46);
        SceneManager.addHoverAnimation(mainMenuBtn);
        mainMenuBtn.setOnAction(e -> {
            SoundManager.playClick();
            ConnectionManager.getInstance().leaveRoom();
            ConnectionManager.getInstance().shutdownAll();
            SceneManager.getInstance().showMainMenu();
        });

        hostHintLabel.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 12.5px;");

        HBox buttons = new HBox(14, playAgainBtn, lobbyBtn, mainMenuBtn);
        buttons.setAlignment(Pos.CENTER);

        card.getChildren().addAll(trophy, winnerBanner, tableTitle, rankingsBox, hostHintLabel, buttons);
        root.getChildren().add(card);

        updateGameState(state);
    }

    public void updateGameState(GameState state) {
        if (state == null) return;
        winnerBanner.setText(state.getWinnerName() + " เดินถึงช่อง 100 และคว้าชัยชนะเกม SNAKE & TRAP!");

        rankingsBox.getChildren().clear();
        List<Player> list = (state.getRankings() != null && !state.getRankings().isEmpty())
                ? state.getRankings()
                : state.getPlayers();

        int rank = 1;
        for (Player p : list) {
            rankingsBox.getChildren().add(buildRankRow(rank++, p));
        }

        ConnectionManager cm = ConnectionManager.getInstance();
        Room room = cm.getCurrentRoom();
        boolean isHost = room != null && room.isHost(cm.getPlayerId());
        playAgainBtn.setDisable(!isHost);
        lobbyBtn.setDisable(!isHost);
        hostHintLabel.setText(isHost
                ? "คุณคือหัวหน้าห้อง สามารถกดเริ่มเกมใหม่หรือกลับไปหน้า Lobby ได้"
                : "รอหัวหน้าห้องกดเลือก เล่นอีกครั้ง หรือ กลับห้อง Lobby...");
    }

    private HBox buildRankRow(int rank, Player p) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 16, 10, 16));
        row.setStyle("-fx-background-color: " + (rank == 1 ? "rgba(66, 166, 108, 0.25)" : "rgba(15, 23, 42, 0.85)")
                + "; -fx-background-radius: 12; -fx-border-radius: 12; -fx-border-color: "
                + (rank == 1 ? "#F5C542" : "rgba(148, 163, 184, 0.25)") + "; -fx-border-width: 1.5;");

        String medal = switch (rank) {
            case 1 -> "🥇 #1";
            case 2 -> "🥈 #2";
            case 3 -> "🥉 #3";
            default -> "#" + rank;
        };
        Label rankLbl = new Label(medal);
        rankLbl.setMinWidth(58);
        rankLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");

        Circle dot = new Circle(11, Color.web(Constants.getPlayerHexColor(p.getColor())));
        dot.setStroke(Color.WHITE);
        dot.setStrokeWidth(1.5);

        Label nameLbl = new Label(p.getName());
        nameLbl.setMinWidth(130);
        nameLbl.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Label statsLbl = new Label(String.format(
                "ช่อง %d/100   |   🪙 %d เหรียญ   |   🃏 ใช้ %d การ์ด   |   💥 วาง %d กับดัก   |   🪜 %d / 🐍 %d",
                p.getPosition(), p.getCoins(), p.getCardsUsed(), p.getTrapsPlaced(), p.getLaddersClimbed(), p.getSnakesHit()
        ));
        statsLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #E2E8F0; -fx-font-weight: bold;");

        row.getChildren().addAll(rankLbl, dot, nameLbl, sp, statsLbl);
        return row;
    }

    public Parent getRoot() {
        return root;
    }
}
