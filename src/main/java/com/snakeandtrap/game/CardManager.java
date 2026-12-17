package com.snakeandtrap.game;

import com.snakeandtrap.model.Card;
import com.snakeandtrap.model.CardType;
import com.snakeandtrap.util.Constants;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative catalog and validation manager for all 25 cards in SNAKE & TRAP (Thai default).
 */
public class CardManager {

    private final Map<Integer, Card> catalog = new LinkedHashMap<>();

    public CardManager() {
        registerAllCards();
    }

    private void registerAllCards() {
        // ==========================================
        // A. การ์ดกับดักเพื่อน (1 - 10) — ราคา 3 เหรียญ
        // ==========================================
        add(new Card(1, "หลุมพราง (Pitfall)", CardType.TRAP,
                "ซ่อนหลุมพรางไว้บนช่อง ผู้เล่นที่เหยียบจะถอยหลัง 3 ช่อง",
                Constants.TRAP_CARD_PRICE, "PITFALL", 1, "🕳"));

        add(new Card(2, "กับดักระเบิด (Bomb)", CardType.TRAP,
                "วางกับดักระเบิด ผู้เล่นที่เหยียบจะถูกแรงระเบิดถอยหลัง 5 ช่อง",
                Constants.TRAP_CARD_PRICE, "BOMB", 1, "💣"));

        add(new Card(3, "กับดักเหนียว (Sticky Trap)", CardType.TRAP,
                "เคลือบยางเหนียวบนช่อง ทำให้ผู้เล่นที่เหยียบหยุดเดิน 1 เทิร์น",
                Constants.TRAP_CARD_PRICE, "STICKY_TRAP", 1, "🕸"));

        add(new Card(4, "กับดักน้ำแข็ง (Ice Trap)", CardType.TRAP,
                "แช่แข็งพื้นช่องนั้น ทำให้ผู้เล่นที่เหยียบถูกแช่แข็ง 1 เทิร์น",
                Constants.TRAP_CARD_PRICE, "ICE_TRAP", 1, "❄"));

        add(new Card(5, "พายุหมุน (Storm)", CardType.TRAP,
                "สร้างพายุหมุนพัดผู้เล่นที่เหยียบกลับไปตำแหน่งก่อนหน้า 4 ช่อง",
                Constants.TRAP_CARD_PRICE, "STORM", 1, "🌪"));

        add(new Card(6, "สลับตำแหน่ง (Swap Position)", CardType.TRAP,
                "รูนมิติลับ สลับตำแหน่งของคุณกับผู้เล่นที่เหยียบกับดักทันที",
                Constants.TRAP_CARD_PRICE, "SWAP_POSITION", 1, "⇄"));

        add(new Card(7, "ขโมยเหรียญ (Coin Theft)", CardType.TRAP,
                "กับดักล้วงกระเป๋า ขโมย 3 เหรียญจากผู้เล่นที่เหยียบมาให้คุณ",
                Constants.TRAP_CARD_PRICE, "COIN_THEFT", 1, "💰"));

        add(new Card(8, "งูยักษ์ (Giant Snake)", CardType.TRAP,
                "เรียกงูยักษ์ดักซุ่ม กัดผู้เล่นที่เหยียบให้ถอยหลัง 6 ช่อง",
                Constants.TRAP_CARD_PRICE, "GIANT_SNAKE", 1, "🐍"));

        add(new Card(9, "พื้นลื่น (Slippery Ground)", CardType.TRAP,
                "ทำให้พื้นลื่น ผู้เล่นที่เหยียบจะลื่นถอยหลังแบบสุ่ม 2–4 ช่อง",
                Constants.TRAP_CARD_PRICE, "SLIPPERY_GROUND", 1, "💧"));

        add(new Card(10, "คำสาปมืด (Curse)", CardType.TRAP,
                "สาปผู้เล่นที่เหยียบให้เสีย 3 เหรียญ และติดสถานะคำสาปต่อเนื่อง",
                Constants.TRAP_CARD_PRICE, "CURSE", 1, "☠"));

        // ==========================================
        // B. การ์ดโชคและความสามารถ (11 - 20) — ราคา 4 เหรียญ
        // ==========================================
        add(new Card(11, "เหรียญนำโชค (Lucky Coin)", CardType.LUCK,
                "รับโชคทันที ได้รับเหรียญเพิ่ม 3 เหรียญเข้ากระเป๋า",
                Constants.LUCK_CARD_PRICE, "LUCKY_COIN", 1, "🪙"));

        add(new Card(12, "โบนัสทองคำ (Golden Bonus)", CardType.LUCK,
                "คลังสมบัติมอบรางวัล ได้รับเหรียญเพิ่มทันที 5 เหรียญ",
                Constants.LUCK_CARD_PRICE, "GOLDEN_BONUS", 1, "👑"));

        add(new Card(13, "กระโดดไปข้างหน้า (Jump Forward)", CardType.LUCK,
                "รองเท้าสปริง พุ่งเดินหน้าเพิ่มทันที 3 ช่อง",
                Constants.LUCK_CARD_PRICE, "JUMP_FORWARD", 1, "⚡"));

        add(new Card(14, "เกราะป้องกัน (Protection)", CardType.LUCK,
                "สร้างโล่เวทมนตร์ ป้องกันกับดักที่เหยียบได้ 1 ครั้ง",
                Constants.LUCK_CARD_PRICE, "PROTECTION", 1, "🛡"));

        add(new Card(15, "โล่ทองคำ (Golden Shield)", CardType.LUCK,
                "สร้างเกราะทอง ป้องกันการถูกขโมยเหรียญจากผู้เล่นอื่น",
                Constants.LUCK_CARD_PRICE, "GOLDEN_SHIELD", 1, "⚜"));

        add(new Card(16, "ทอยลูกเต๋าใหม่ (Dice Reroll)", CardType.LUCK,
                "ปลดล็อกสิทธิ์ทอยลูกเต๋าใหม่ได้อีกครั้งในเทิร์นนี้",
                Constants.LUCK_CARD_PRICE, "DICE_REROLL", 1, "🎲"));

        add(new Card(17, "วาร์ปไปข้างหน้า (Teleport)", CardType.LUCK,
                "ร่ายเวทเคลื่อนย้าย สุ่มวาร์ปไปข้างหน้า 4–8 ช่องทันที",
                Constants.LUCK_CARD_PRICE, "TELEPORT", 1, "✨"));

        add(new Card(18, "ฟื้นฟูสถานะ (Recovery)", CardType.LUCK,
                "น้ำยาชำระล้าง ยกเลิกสถานะผิดปกติทั้งหมด (แช่แข็ง/ติดกับดัก/คำสาป)",
                Constants.LUCK_CARD_PRICE, "RECOVERY", 1, "💚"));

        add(new Card(19, "ลูกเต๋านำโชค (Lucky Dice)", CardType.LUCK,
                "ทอยลูกเต๋าโบนัสพิเศษ (1–6) และรับเหรียญตามแต้มที่ทอยได้",
                Constants.LUCK_CARD_PRICE, "LUCKY_DICE", 1, "🍀"));

        add(new Card(20, "ล้างคำสาป (Curse Removal)", CardType.LUCK,
                "ล้างผลคำสาปออกทันที (หากไม่ติดคำสาปจะได้รับพร +1 เหรียญ)",
                Constants.LUCK_CARD_PRICE, "CURSE_REMOVAL", 1, "✦"));

        // ==========================================
        // C. การ์ดพิเศษ (21 - 25) — ราคา 5 เหรียญ
        // ==========================================
        add(new Card(21, "กับดักคู่ (Double Trap)", CardType.SPECIAL,
                "เพิ่มจำนวนกับดักสูงสุดบนกระดาน +1 จุด พร้อมรับการ์ดหลุมพรางเพิ่ม",
                Constants.SPECIAL_CARD_PRICE, "DOUBLE_TRAP", 1, "⚙"));

        add(new Card(22, "ขโมยโชค (Steal Luck)", CardType.SPECIAL,
                "เลือกผู้เล่นเป้าหมาย 1 คน แล้วขโมยเหรียญสูงสุด 3 เหรียญ",
                Constants.SPECIAL_CARD_PRICE, "STEAL_LUCK", 1, "🖐"));

        add(new Card(23, "ย้อนเวลา (Time Rewind)", CardType.SPECIAL,
                "ผลึกกาลเวลา ย้อนตัวละครกลับไปยังตำแหน่งก่อนเดินครั้งล่าสุด",
                Constants.SPECIAL_CARD_PRICE, "TIME_REWIND", 1, "⏳"));

        add(new Card(24, "บันไดทอง (Golden Ladder)", CardType.SPECIAL,
                "สร้างบันไดสีทองพิเศษเพิ่มขึ้นใหม่บนกระดานแบบสุ่ม",
                Constants.SPECIAL_CARD_PRICE, "GOLDEN_LADDER", 1, "🪜"));

        add(new Card(25, "เรียกงู (Snake Call)", CardType.SPECIAL,
                "เป่าขลุ่ยเรียกงู สุ่มสร้างงูตัวใหม่เพิ่มขึ้นบนกระดาน",
                Constants.SPECIAL_CARD_PRICE, "SNAKE_CALL", 1, "🐉"));
    }

    private void add(Card card) {
        catalog.put(card.getId(), card);
    }

    public List<Card> getAllCards() {
        return catalog.values().stream().map(Card::copy).collect(Collectors.toList());
    }

    public List<Card> getCardsByType(CardType type) {
        return catalog.values().stream()
                .filter(c -> c.getType() == type)
                .map(Card::copy)
                .collect(Collectors.toList());
    }

    public Card getCardById(int id) {
        Card c = catalog.get(id);
        return c != null ? c.copy() : null;
    }

    public int getTotalCardCount() {
        return catalog.size();
    }

    public boolean validateCardSelection(List<Integer> selectedCardIds) {
        if (selectedCardIds == null || selectedCardIds.size() != Constants.STARTING_CARD_SELECTION) {
            return false;
        }
        Set<Integer> unique = new HashSet<>(selectedCardIds);
        if (unique.size() != Constants.STARTING_CARD_SELECTION) {
            return false;
        }
        for (Integer id : unique) {
            if (id == null || !catalog.containsKey(id)) {
                return false;
            }
        }
        return true;
    }

    public List<Card> resolveSelection(List<Integer> selectedCardIds) {
        if (!validateCardSelection(selectedCardIds)) {
            throw new IllegalArgumentException("กรุณาเลือกการ์ดไม่ซ้ำกันให้ครบ 5 ใบ");
        }
        List<Card> result = new ArrayList<>();
        for (int id : selectedCardIds) {
            result.add(getCardById(id));
        }
        return result;
    }
}
