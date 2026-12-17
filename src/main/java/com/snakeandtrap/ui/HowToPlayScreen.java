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
 * หน้าคู่มือวิธีเล่นเกม SNAKE & TRAP (ภาษาไทย)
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

        Label header = new Label("📜  วิธีเล่นเกม SNAKE & TRAP");
        header.getStyleClass().add("section-header");

        VBox content = new VBox(14);
        content.setPadding(new Insets(6));
        content.getChildren().addAll(
                ruleSection("1. เป้าหมายและกระดาน 10×10 (100 ช่อง)",
                        "แข่งขันเดินทางจากช่อง 1 (จุดเริ่มต้น) ไปยังช่อง 100 (เส้นชัย) แบบ Snake Pattern (แถวแรกซ้ายไปขวา แถวถัดไปขวาไปซ้ายสลับกัน) "
                                + "ทอยลูกเต๋า 3D ในเทิร์นของตัวเอง หากแต้มเกิน 100 จะหยุดอยู่ช่องเดิม ใครเดินถึงช่อง 100 ก่อนเป็นผู้ชนะ!"),
                ruleSection("2. ระบบการ์ด 25 ใบและการเลือกการ์ดเริ่มต้น",
                        "ก่อนเริ่มเกม ผู้เล่นทุกคนเลือกการ์ดไม่ซ้ำกันคนละ 5 ใบ จากทั้งหมด 25 ใบ:\n"
                                + "• การ์ดกับดัก (10 ใบ — 3 เหรียญ): แอบวางบนช่อง 2–99 (สูงสุด 3 จุด/คน) เพื่อนจะมองไม่เห็นจนกว่าจะเหยียบ!\n"
                                + "• การ์ดโชค (10 ใบ — 4 เหรียญ): เพิ่มเหรียญ พุ่งเดินหน้า สร้างโล่กันกับดัก โล่ทอง ทอยลูกเต๋าใหม่ วาร์ป และล้างสถานะ\n"
                                + "• การ์ดพิเศษ (5 ใบ — 5 เหรียญ): กับดักคู่, ขโมยโชค, ย้อนเวลา, สร้างบันไดทอง และเรียกงูเพิ่มบนกระดาน"),
                ruleSection("3. เหรียญเริ่มต้นและร้านค้าการ์ด",
                        "ทุกคนเริ่มด้วย 5 เหรียญ เก็บเพิ่มได้จากช่องเหรียญ (+2), ช่องโบนัส (+3), การ์ดโชค และเหตุการณ์สุ่ม "
                                + "ใช้เหรียญซื้อการ์ดในร้านค้าได้ในเทิร์นของตัวเอง (ถือบนมือได้สูงสุด 5 ใบห้ามซ้ำ) ร้านค้าจะสุ่มสินค้าชุดใหม่ทุก 3 รอบ"),
                ruleSection("4. งู บันได และเหตุการณ์สุ่มทุก 3 รอบ",
                        "ทุกแมตช์จะสุ่มงู 5 ตัวและบันได 5 อันแบบไม่ทับกัน และทุกๆ 3 รอบจะเกิดเหตุการณ์สุ่ม 1 ใน 8 แบบ เช่น งูย้ายถิ่น, บันไดเคลื่อนย้าย, ฝนเหรียญทอง, พายุกับดัก หรือรางวัลคูณสอง!"),
                ruleSection("5. การเล่นกับเพื่อนผ่าน LAN / Wi-Fi",
                        "ให้ 1 คนกด 'สร้างห้อง' (ติ๊กเปิดเซิร์ฟเวอร์ TCP บนเครื่องนี้) แล้วแจ้ง LAN IP และ Room ID 6 หลักให้เพื่อน "
                                + "เพื่อนในวง Wi-Fi เดียวกันกด 'เข้าร่วมห้อง' กรอก IP และ Room ID เลือกสีตัวละครไม่ซ้ำกัน กด 'พร้อม' แล้วเริ่มเกมได้ทันที!")
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(480);

        Button backBtn = new Button("←  กลับหน้าหลัก");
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
