package com.snakeandtrap.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Interactive How To Play Rulebook Screen.
 */
public class HowToPlayScreen {

    private final StackPane root;

    public HowToPlayScreen() {
        root = new StackPane();
        root.setPadding(new Insets(26));

        VBox card = new VBox(16);
        card.setMaxWidth(860);
        card.setMaxHeight(660);
        card.getStyleClass().add("panel-card");

        Label header = new Label("📜  HOW TO PLAY — SNAKE & TRAP");
        header.getStyleClass().add("section-header");

        VBox content = new VBox(14);
        content.setPadding(new Insets(6));
        content.getChildren().addAll(
                ruleSection("1. Objective & 10x10 Board",
                        "Race from Tile 1 (START) to Tile 100 (FINISH) in a classic Snake Pattern (Row 1 goes left-to-right, Row 2 goes right-to-left, alternating upwards). "
                                + "Roll a 6-sided die on your turn. If your roll exceeds 100, you remain on your current tile. The first player to land exactly on Tile 100 wins!"),
                ruleSection("2. 25 Strategy Cards & Starting Draft",
                        "Before the match begins, every player drafts 5 unique cards from 25 total cards:\n"
                                + "• TRAP CARDS (10 cards — 3 Coins): Secretly placed on tiles 2–99 (max 3 active traps per player). Opponents CANNOT see your traps until they step on them!\n"
                                + "• LUCK CARDS (10 cards — 4 Coins): Instant buffs, extra coins, Protection shields, Dice Reroll, Teleport, and Recovery.\n"
                                + "• SPECIAL CARDS (5 cards — 5 Coins): Game-changers including Double Trap, Steal Luck, Time Rewind, Golden Ladder, and Snake Call."),
                ruleSection("3. Economy & Rotating Card Shop",
                        "Everyone starts with 5 Coins. Earn coins from Coin Tiles (+2), Bonus Tiles (+3), Luck Cards, and Random Events. "
                                + "Spend coins in the Card Shop on your turn (max 5 cards in hand, no duplicate cards). Shop stock refreshes every 3 rounds!"),
                ruleSection("4. Dynamic Snakes, Ladders & Random Events",
                        "Each match spawns 5 random non-overlapping Snakes and 5 Ladders. Every 3 rounds, a Random Event shakes up the board: "
                                + "Snake Migration, Ladder Shift, Coin Rain, Treasure Hunt, Trap Storm, Lucky Day, Bad Luck, or Double Reward!"),
                ruleSection("5. Playing with Friends over LAN / Wi-Fi",
                        "One player clicks CREATE ROOM (with 'Host TCP Server on this PC' checked) and shares their LAN IP and 6-character Room ID. "
                                + "Friends on the same Wi-Fi click JOIN ROOM, enter the Host's LAN IP and Room ID (or browse Public Rooms), pick unique colors, click Ready, and start!")
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(480);

        Button backBtn = new Button("←  BACK TO MAIN MENU");
        backBtn.getStyleClass().add("btn-gold");
        backBtn.setPrefWidth(240);
        SceneManager.addHoverAnimation(backBtn);
        backBtn.setOnAction(e -> {
            SoundManager.playClick();
            SceneManager.getInstance().showMainMenu();
        });

        VBox footer = new VBox(backBtn);
        footer.setAlignment(Pos.CENTER);

        card.getChildren().addAll(header, scroll, footer);
        root.getChildren().add(card);
    }

    private VBox ruleSection(String title, String body) {
        VBox box = new VBox(5);
        box.getStyleClass().add("panel-emerald");
        Label t = new Label(title);
        t.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #F5C542;");
        Label b = new Label(body);
        b.setWrapText(true);
        b.setStyle("-fx-font-size: 13.5px; -fx-text-fill: #E2E8F0; -fx-line-spacing: 3;");
        box.getChildren().addAll(t, b);
        return box;
    }

    public Parent getRoot() {
        return root;
    }
}
