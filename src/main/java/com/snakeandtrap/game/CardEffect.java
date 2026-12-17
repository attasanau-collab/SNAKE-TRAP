package com.snakeandtrap.game;

import com.snakeandtrap.model.*;
import com.snakeandtrap.util.Constants;

/**
 * Separated Card Effect engine executing all 25 card abilities on the server.
 * Zero UI coupling; operates strictly on authoritative GameManager state.
 */
public class CardEffect {

    /**
     * Executes an immediate Luck or Special card played from a player's hand.
     * @return descriptive log message of what happened.
     */
    public String applyActiveCard(Card card, Player actor, Player target, GameManager game) {
        if (card == null || actor == null || game == null) {
            throw new IllegalArgumentException("Invalid card execution parameters.");
        }

        return switch (card.getAbilityKey()) {
            // ===== LUCK CARDS (11 - 20) =====
            case "LUCKY_COIN" -> {
                int gain = game.applyCoinReward(actor, 3);
                game.setLastSoundCue("COIN");
                yield actor.getName() + " ใช้การ์ด เหรียญนำโชค รับเพิ่ม +" + gain + " เหรียญ!";
            }
            case "GOLDEN_BONUS" -> {
                int gain = game.applyCoinReward(actor, 5);
                game.setLastSoundCue("COIN");
                yield actor.getName() + " ใช้การ์ด โบนัสทองคำ รับเพิ่ม +" + gain + " เหรียญ!";
            }
            case "JUMP_FORWARD" -> {
                actor.setPreviousPosition(actor.getPosition());
                int dest = Math.min(Constants.FINISH_TILE, actor.getPosition() + 3);
                actor.setPosition(dest);
                game.setLastSoundCue("CARD");
                String extra = game.resolveLandingEffects(actor, 0);
                yield actor.getName() + " ใช้การ์ด กระโดดไปข้างหน้า พุ่งไปยังช่อง " + actor.getPosition() + "!" + extra;
            }
            case "PROTECTION" -> {
                actor.setHasProtection(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " เปิดใช้ เกราะป้องกัน (ป้องกันกับดักได้ 1 ครั้ง)!";
            }
            case "GOLDEN_SHIELD" -> {
                actor.setHasGoldenShield(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " เปิดใช้ โล่ทองคำ (ป้องกันการถูกขโมยเหรียญ)!";
            }
            case "DICE_REROLL" -> {
                actor.setHasRerollCharge(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " ใช้การ์ด ทอยลูกเต๋าใหม่ (ปลดล็อกสิทธิ์ทอยเพิ่มในเทิร์นนี้)!";
            }
            case "TELEPORT" -> {
                actor.setPreviousPosition(actor.getPosition());
                int jump = game.getDice().nextIntRange(4, 8);
                int dest = Math.min(Constants.FINISH_TILE, actor.getPosition() + jump);
                actor.setPosition(dest);
                game.setLastSoundCue("CARD");
                String extra = game.resolveLandingEffects(actor, 0);
                yield actor.getName() + " ใช้การ์ด วาร์ปไปข้างหน้า (+" + jump + ") ไปยังช่อง " + actor.getPosition() + "!" + extra;
            }
            case "RECOVERY" -> {
                actor.clearNegativeStatuses();
                game.setLastSoundCue("CARD");
                yield actor.getName() + " ใช้การ์ด ฟื้นฟูสถานะ ล้างสถานะผิดปกติทั้งหมดแล้ว!";
            }
            case "LUCKY_DICE" -> {
                int bonusRoll = game.getDice().roll();
                int gain = game.applyCoinReward(actor, bonusRoll);
                game.setLastSoundCue("COIN");
                yield actor.getName() + " ทอย ลูกเต๋านำโชค ได้ " + bonusRoll + " แต้ม รับ +" + gain + " เหรียญ!";
            }
            case "CURSE_REMOVAL" -> {
                game.setLastSoundCue("CARD");
                if (actor.isCursed()) {
                    actor.setCursed(false);
                    yield actor.getName() + " ใช้การ์ด ล้างคำสาป ลบคำสาปสำเร็จ!";
                } else {
                    int gain = game.applyCoinReward(actor, 1);
                    yield actor.getName() + " ใช้การ์ด ล้างคำสาป (ไม่มีคำสาป ได้รับพร +" + gain + " เหรียญ)!";
                }
            }

            // ===== SPECIAL CARDS (21 - 25) =====
            case "DOUBLE_TRAP" -> {
                actor.setExtraTrapLimit(actor.getExtraTrapLimit() + 1);
                game.setLastSoundCue("CARD");
                String bonusMsg = "";
                if (actor.getHand().size() < Constants.MAX_HAND_SIZE && !actor.hasCardInHand(1)) {
                    Card pitfall = game.getCardManager().getCardById(1);
                    actor.addCardToHand(pitfall);
                    bonusMsg = " และได้รับการ์ดหลุมพรางเพิ่มฟรี!";
                }
                yield actor.getName() + " ใช้การ์ด กับดักคู่! วางกับดักสูงสุดเพิ่มเป็น " + actor.getMaxTrapLimit() + " จุด" + bonusMsg;
            }
            case "STEAL_LUCK" -> {
                if (target == null || target.getPlayerId().equals(actor.getPlayerId())) {
                    throw new IllegalArgumentException("กรุณาเลือกผู้เล่นเป้าหมายสำหรับการ์ดขโมยโชค");
                }
                game.setLastSoundCue("CARD");
                if (target.isHasGoldenShield()) {
                    target.setHasGoldenShield(false);
                    yield actor.getName() + " ใช้ ขโมยโชค ใส่ " + target.getName() + " แต่ถูกโล่ทองคำป้องกันไว้ได้!";
                }
                int stolen = target.deductCoins(3);
                actor.addCoins(stolen);
                yield actor.getName() + " ใช้ ขโมยโชค ขโมย " + stolen + " เหรียญจาก " + target.getName() + "!";
            }
            case "TIME_REWIND" -> {
                int oldPos = actor.getPosition();
                int targetPos = actor.getPreviousPosition();
                actor.setPosition(targetPos);
                actor.setPreviousPosition(oldPos);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " ใช้ ย้อนเวลา จากช่อง " + oldPos + " กลับไปยังช่อง " + targetPos + "!";
            }
            case "GOLDEN_LADDER" -> {
                Ladder ladder = game.getBoard().addRandomLadder(true);
                game.setLastSoundCue("LADDER");
                if (ladder != null) {
                    yield actor.getName() + " สร้าง บันไดทอง ใหม่บนกระดาน (ช่อง " + ladder.getBottomTile() + " -> " + ladder.getTopTile() + ")!";
                }
                yield actor.getName() + " ใช้ บันไดทอง แต่ไม่มีช่องว่างสำหรับสร้างบันไดเพิ่ม";
            }
            case "SNAKE_CALL" -> {
                Snake snake = game.getBoard().addRandomSnake(true);
                game.setLastSoundCue("SNAKE");
                if (snake != null) {
                    yield actor.getName() + " ใช้ เรียกงู! งูตัวใหม่โผล่ขึ้นบนกระดาน (ช่อง " + snake.getHeadTile() + " -> " + snake.getTailTile() + ")!";
                }
                yield actor.getName() + " ใช้ เรียกงู แต่ไม่มีช่องว่างสำหรับสร้างงูเพิ่ม";
            }
            default -> throw new IllegalArgumentException("ไม่รู้จักความสามารถการ์ด: " + card.getAbilityKey());
        };
    }

    /**
     * Executes a Trap card (1 - 10) when a player steps onto its tile.
     */
    public String applyTrapTrigger(Trap trap, Player victim, Player owner, GameManager game) {
        if (victim.isHasProtection()) {
            victim.setHasProtection(false);
            game.setLastSoundCue("CARD");
            return victim.getName() + " เหยียบ " + trap.getCardName() + " (ช่อง " + trap.getTileNumber() + ") แต่เกราะป้องกันช่วยกันไว้ได้!";
        }

        victim.incrementTrapsTriggered();
        game.setLastSoundCue("TRAP");

        return switch (trap.getAbilityKey()) {
            case "PITFALL" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 3);
                victim.setPosition(next);
                yield victim.getName() + " ตกหลุมพราง! ถอยหลัง 3 ช่องไปยังช่อง " + next;
            }
            case "BOMB" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 5);
                victim.setPosition(next);
                yield victim.getName() + " เหยียบกับดักระเบิด! กระเด็นถอยหลัง 5 ช่องไปยังช่อง " + next;
            }
            case "STICKY_TRAP" -> {
                victim.setSkipTurns(victim.getSkipTurns() + 1);
                yield victim.getName() + " ติดกับดักเหนียว! หยุดเดิน 1 เทิร์น";
            }
            case "ICE_TRAP" -> {
                victim.setFrozenTurns(victim.getFrozenTurns() + 1);
                yield victim.getName() + " เหยียบกับดักน้ำแข็ง! ถูกแช่แข็ง 1 เทิร์น";
            }
            case "STORM" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 4);
                victim.setPosition(next);
                yield victim.getName() + " โดนพายุหมุนพัด! ถอยหลัง 4 ช่องไปยังช่อง " + next;
            }
            case "SWAP_POSITION" -> {
                if (owner != null && !owner.getPlayerId().equals(victim.getPlayerId())) {
                    int victimPos = victim.getPosition();
                    int ownerPos = owner.getPosition();
                    victim.setPosition(ownerPos);
                    owner.setPosition(victimPos);
                    yield victim.getName() + " เหยียบกับดักสลับตำแหน่ง! สลับช่องกับ " + owner.getName() + " (" + victimPos + " <-> " + ownerPos + ")";
                } else {
                    int next = Math.max(Constants.START_TILE, victim.getPosition() - 2);
                    victim.setPosition(next);
                    yield victim.getName() + " เหยียบรูนสลับและถอยไปยังช่อง " + next;
                }
            }
            case "COIN_THEFT" -> {
                if (victim.isHasGoldenShield()) {
                    victim.setHasGoldenShield(false);
                    yield victim.getName() + " เหยียบกับดักขโมยเหรียญ แต่โล่ทองคำช่วยป้องกันไว้ได้!";
                }
                int stolen = victim.deductCoins(3);
                if (owner != null) {
                    owner.addCoins(stolen);
                    yield victim.getName() + " โดนกับดักขโมยเหรียญ! " + owner.getName() + " ขโมยไป " + stolen + " เหรียญ!";
                }
                yield victim.getName() + " โดนกับดักพายุขโมยเหรียญ เสียไป " + stolen + " เหรียญ!";
            }
            case "GIANT_SNAKE" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 6);
                victim.setPosition(next);
                victim.incrementSnakesHit();
                game.setLastSoundCue("SNAKE");
                yield victim.getName() + " ถูกงูยักษ์ดักกัด! ลากถอยหลัง 6 ช่องไปยังช่อง " + next;
            }
            case "SLIPPERY_GROUND" -> {
                int back = game.getDice().nextIntRange(2, 4);
                int next = Math.max(Constants.START_TILE, victim.getPosition() - back);
                victim.setPosition(next);
                yield victim.getName() + " ลื่นบนพื้นลื่น! ไถลถอยหลัง " + back + " ช่องไปยังช่อง " + next;
            }
            case "CURSE" -> {
                int lost = victim.deductCoins(3);
                victim.setCursed(true);
                yield victim.getName() + " เหยียบกับดักคำสาป! เสีย " + lost + " เหรียญและติดคำสาป!";
            }
            default -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 2);
                victim.setPosition(next);
                yield victim.getName() + " เหยียบกับดัก ถอยไปยังช่อง " + next;
            }
        };
    }
}
