package com.snakeandtrap.ui;

import com.snakeandtrap.util.GameSettings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Settings Screen (Part 17):
 * Sound On/Off, Volume slider, Animations On/Off, Animation Speed, Resolution (1366x768 / 1600x900 / 1920x1080).
 */
public class SettingsScreen {

    private final StackPane root;

    public SettingsScreen() {
        GameSettings settings = GameSettings.getInstance();
        root = new StackPane();
        root.setPadding(new Insets(30));

        VBox card = new VBox(20);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(620);
        card.getStyleClass().add("panel-card");

        Label header = new Label("⚙  ตั้งค่าเกม");
        header.getStyleClass().add("section-header");

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(16);
        grid.setAlignment(Pos.CENTER);

        TextField nameField = new TextField(settings.getPlayerName());
        nameField.setPrefWidth(260);

        CheckBox soundCheck = new CheckBox("เปิดเสียงประกอบในเกม");
        soundCheck.setSelected(settings.isSoundEnabled());

        Slider volumeSlider = new Slider(0, 100, settings.getSoundVolume() * 100);
        volumeSlider.setPrefWidth(220);
        Label volLabel = new Label((int) volumeSlider.getValue() + "%");
        volLabel.setMinWidth(42);
        volumeSlider.valueProperty().addListener((obs, o, n) -> volLabel.setText(n.intValue() + "%"));
        Button testSoundBtn = new Button("🔊 ทดสอบเสียง");
        testSoundBtn.getStyleClass().add("btn-emerald");
        testSoundBtn.setOnAction(e -> {
            settings.setSoundEnabled(soundCheck.isSelected());
            settings.setSoundVolume(volumeSlider.getValue() / 100.0);
            SoundManager.playVictoryFanfare();
        });
        HBox volBox = new HBox(10, volumeSlider, volLabel, testSoundBtn);
        volBox.setAlignment(Pos.CENTER_LEFT);

        CheckBox animCheck = new CheckBox("เปิด Animation กระดานและลูกเต๋า 3D");
        animCheck.setSelected(settings.isAnimationsEnabled());

        ComboBox<String> speedBox = new ComboBox<>();
        speedBox.getItems().addAll("ช้า (0.6x)", "ปกติ (1.0x)", "เร็ว (1.8x)");
        if (settings.getAnimationSpeed() < 0.8) speedBox.setValue("ช้า (0.6x)");
        else if (settings.getAnimationSpeed() > 1.3) speedBox.setValue("เร็ว (1.8x)");
        else speedBox.setValue("ปกติ (1.0x)");
        speedBox.setPrefWidth(260);

        ComboBox<String> resBox = new ComboBox<>();
        resBox.getItems().addAll("1366 x 768 (HD)", "1600 x 900 (HD+)", "1920 x 1080 (Full HD)");
        if (settings.getScreenWidth() >= 1920) resBox.setValue("1920 x 1080 (Full HD)");
        else if (settings.getScreenWidth() >= 1600) resBox.setValue("1600 x 900 (HD+)");
        else resBox.setValue("1366 x 768 (HD)");
        resBox.setPrefWidth(260);

        grid.add(lbl("ชื่อผู้เล่นเริ่มต้น:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(lbl("ระบบเสียง:"), 0, 1);
        grid.add(soundCheck, 1, 1);
        grid.add(lbl("ระดับเสียง:"), 0, 2);
        grid.add(volBox, 1, 2);
        grid.add(lbl("แอนิเมชัน:"), 0, 3);
        grid.add(animCheck, 1, 3);
        grid.add(lbl("ความเร็วแอนิเมชัน:"), 0, 4);
        grid.add(speedBox, 1, 4);
        grid.add(lbl("ความละเอียดหน้าจอ:"), 0, 5);
        grid.add(resBox, 1, 5);

        Button saveBtn = new Button("✓  บันทึกและใช้งาน");
        saveBtn.getStyleClass().add("btn-gold");
        saveBtn.setPrefWidth(200);
        SceneManager.addHoverAnimation(saveBtn);

        Button backBtn = new Button("←  กลับหน้าหลัก");
        backBtn.getStyleClass().add("btn-primary");
        backBtn.setPrefWidth(180);
        SceneManager.addHoverAnimation(backBtn);

        saveBtn.setOnAction(e -> {
            settings.setPlayerName(nameField.getText());
            settings.setSoundEnabled(soundCheck.isSelected());
            settings.setSoundVolume(volumeSlider.getValue() / 100.0);
            settings.setAnimationsEnabled(animCheck.isSelected());

            String spd = speedBox.getValue();
            if (spd.startsWith("ช้า")) settings.setAnimationSpeed(0.6);
            else if (spd.startsWith("เร็ว")) settings.setAnimationSpeed(1.8);
            else settings.setAnimationSpeed(1.0);

            String res = resBox.getValue();
            if (res.startsWith("1920")) {
                settings.setResolution(1920, 1080);
                SceneManager.getInstance().applyResolution(1920, 1080);
            } else if (res.startsWith("1600")) {
                settings.setResolution(1600, 900);
                SceneManager.getInstance().applyResolution(1600, 900);
            } else {
                settings.setResolution(1366, 768);
                SceneManager.getInstance().applyResolution(1366, 768);
            }
            SoundManager.playCoinPickup();
            SceneManager.getInstance().showToast("บันทึกการตั้งค่าเรียบร้อยแล้ว!", false);
        });

        backBtn.setOnAction(e -> {
            SoundManager.playClick();
            SceneManager.getInstance().showMainMenu();
        });

        HBox actions = new HBox(16, backBtn, saveBtn);
        actions.setAlignment(Pos.CENTER);

        card.getChildren().addAll(header, grid, actions);
        root.getChildren().add(card);
    }

    private Label lbl(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-weight: bold; -fx-text-fill: #F5C542; -fx-font-size: 14px;");
        return l;
    }

    public Parent getRoot() {
        return root;
    }
}
