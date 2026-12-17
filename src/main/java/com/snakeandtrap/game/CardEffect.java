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
                yield actor.getName() + " played Lucky Coin and gained +" + gain + " coins!";
            }
            case "GOLDEN_BONUS" -> {
                int gain = game.applyCoinReward(actor, 5);
                game.setLastSoundCue("COIN");
                yield actor.getName() + " played Golden Bonus and received +" + gain + " coins!";
            }
            case "JUMP_FORWARD" -> {
                actor.setPreviousPosition(actor.getPosition());
                int dest = Math.min(Constants.FINISH_TILE, actor.getPosition() + 3);
                actor.setPosition(dest);
                game.setLastSoundCue("CARD");
                String extra = game.resolveLandingEffects(actor, 0);
                yield actor.getName() + " played Jump Forward to tile " + actor.getPosition() + "!" + extra;
            }
            case "PROTECTION" -> {
                actor.setHasProtection(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " activated Protection (next trap will be blocked)!";
            }
            case "GOLDEN_SHIELD" -> {
                actor.setHasGoldenShield(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " raised Golden Shield (coins protected from theft)!";
            }
            case "DICE_REROLL" -> {
                actor.setHasRerollCharge(true);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " played Dice Reroll (extra dice roll unlocked this turn)!";
            }
            case "TELEPORT" -> {
                actor.setPreviousPosition(actor.getPosition());
                int jump = game.getDice().nextIntRange(4, 8);
                int dest = Math.min(Constants.FINISH_TILE, actor.getPosition() + jump);
                actor.setPosition(dest);
                game.setLastSoundCue("CARD");
                String extra = game.resolveLandingEffects(actor, 0);
                yield actor.getName() + " cast Teleport (+" + jump + ") to tile " + actor.getPosition() + "!" + extra;
            }
            case "RECOVERY" -> {
                actor.clearNegativeStatuses();
                game.setLastSoundCue("CARD");
                yield actor.getName() + " drank Recovery elixir and cleansed all negative statuses!";
            }
            case "LUCKY_DICE" -> {
                int bonusRoll = game.getDice().roll();
                int gain = game.applyCoinReward(actor, bonusRoll);
                game.setLastSoundCue("COIN");
                yield actor.getName() + " rolled Lucky Dice (" + bonusRoll + ") and gained +" + gain + " coins!";
            }
            case "CURSE_REMOVAL" -> {
                game.setLastSoundCue("CARD");
                if (actor.isCursed()) {
                    actor.setCursed(false);
                    yield actor.getName() + " used Curse Removal and lifted the Curse!";
                } else {
                    int gain = game.applyCoinReward(actor, 1);
                    yield actor.getName() + " used Curse Removal (no curse active, blessed with +" + gain + " coin)!";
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
                    bonusMsg = " and received a bonus Pitfall trap card!";
                }
                yield actor.getName() + " used Double Trap! Max active traps increased to " + actor.getMaxTrapLimit() + bonusMsg;
            }
            case "STEAL_LUCK" -> {
                if (target == null || target.getPlayerId().equals(actor.getPlayerId())) {
                    throw new IllegalArgumentException("Steal Luck requires choosing another player.");
                }
                game.setLastSoundCue("CARD");
                if (target.isHasGoldenShield()) {
                    target.setHasGoldenShield(false);
                    yield actor.getName() + " cast Steal Luck on " + target.getName() + ", but Golden Shield blocked it!";
                }
                int stolen = target.deductCoins(3);
                actor.addCoins(stolen);
                yield actor.getName() + " cast Steal Luck and stole " + stolen + " coins from " + target.getName() + "!";
            }
            case "TIME_REWIND" -> {
                int oldPos = actor.getPosition();
                int targetPos = actor.getPreviousPosition();
                actor.setPosition(targetPos);
                actor.setPreviousPosition(oldPos);
                game.setLastSoundCue("CARD");
                yield actor.getName() + " triggered Time Rewind from tile " + oldPos + " back to tile " + targetPos + "!";
            }
            case "GOLDEN_LADDER" -> {
                Ladder ladder = game.getBoard().addRandomLadder(true);
                game.setLastSoundCue("LADDER");
                if (ladder != null) {
                    yield actor.getName() + " conjured a Golden Ladder (" + ladder.getBottomTile() + " -> " + ladder.getTopTile() + ")!";
                }
                yield actor.getName() + " played Golden Ladder, but the board had no room for another ladder.";
            }
            case "SNAKE_CALL" -> {
                Snake snake = game.getBoard().addRandomSnake(true);
                game.setLastSoundCue("SNAKE");
                if (snake != null) {
                    yield actor.getName() + " played Snake Call! A new Snake appeared (" + snake.getHeadTile() + " -> " + snake.getTailTile() + ")!";
                }
                yield actor.getName() + " played Snake Call, but the board had no room for another snake.";
            }
            default -> throw new IllegalArgumentException("Unknown card ability: " + card.getAbilityKey());
        };
    }

    /**
     * Executes a Trap card (1 - 10) when a player steps onto its tile.
     */
    public String applyTrapTrigger(Trap trap, Player victim, Player owner, GameManager game) {
        if (victim.isHasProtection()) {
            victim.setHasProtection(false);
            game.setLastSoundCue("CARD");
            return victim.getName() + " stepped on " + trap.getCardName() + " (tile " + trap.getTileNumber() + "), but Protection Shield negated it!";
        }

        victim.incrementTrapsTriggered();
        game.setLastSoundCue("TRAP");

        return switch (trap.getAbilityKey()) {
            case "PITFALL" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 3);
                victim.setPosition(next);
                yield victim.getName() + " fell into a Pitfall! Moved back 3 tiles to tile " + next + ".";
            }
            case "BOMB" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 5);
                victim.setPosition(next);
                yield victim.getName() + " triggered a Bomb! Blasted back 5 tiles to tile " + next + ".";
            }
            case "STICKY_TRAP" -> {
                victim.setSkipTurns(victim.getSkipTurns() + 1);
                yield victim.getName() + " stepped on a Sticky Trap! Must skip 1 turn.";
            }
            case "ICE_TRAP" -> {
                victim.setFrozenTurns(victim.getFrozenTurns() + 1);
                yield victim.getName() + " triggered an Ice Trap! Frozen for 1 turn.";
            }
            case "STORM" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 4);
                victim.setPosition(next);
                yield victim.getName() + " was caught in a Storm trap! Pushed back 4 tiles to tile " + next + ".";
            }
            case "SWAP_POSITION" -> {
                if (owner != null && !owner.getPlayerId().equals(victim.getPlayerId())) {
                    int victimPos = victim.getPosition();
                    int ownerPos = owner.getPosition();
                    victim.setPosition(ownerPos);
                    owner.setPosition(victimPos);
                    yield victim.getName() + " stepped on Swap Position! Swapped tiles with " + owner.getName() + " (" + victimPos + " <-> " + ownerPos + ").";
                } else {
                    int next = Math.max(Constants.START_TILE, victim.getPosition() - 2);
                    victim.setPosition(next);
                    yield victim.getName() + " hit a Swap rune and slipped back to tile " + next + ".";
                }
            }
            case "COIN_THEFT" -> {
                if (victim.isHasGoldenShield()) {
                    victim.setHasGoldenShield(false);
                    yield victim.getName() + " stepped on Coin Theft, but Golden Shield protected their coins!";
                }
                int stolen = victim.deductCoins(3);
                if (owner != null) {
                    owner.addCoins(stolen);
                    yield victim.getName() + " hit Coin Theft! " + owner.getName() + " stole " + stolen + " coins!";
                }
                yield victim.getName() + " hit a Storm Coin Theft trap and lost " + stolen + " coins!";
            }
            case "GIANT_SNAKE" -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 6);
                victim.setPosition(next);
                victim.incrementSnakesHit();
                game.setLastSoundCue("SNAKE");
                yield victim.getName() + " was ambushed by a Giant Snake! Dragged back 6 tiles to tile " + next + ".";
            }
            case "SLIPPERY_GROUND" -> {
                int back = game.getDice().nextIntRange(2, 4);
                int next = Math.max(Constants.START_TILE, victim.getPosition() - back);
                victim.setPosition(next);
                yield victim.getName() + " slipped on Slippery Ground! Slid back " + back + " tiles to tile " + next + ".";
            }
            case "CURSE" -> {
                int lost = victim.deductCoins(3);
                victim.setCursed(true);
                yield victim.getName() + " triggered a Curse! Lost " + lost + " coins and became Cursed!";
            }
            default -> {
                int next = Math.max(Constants.START_TILE, victim.getPosition() - 2);
                victim.setPosition(next);
                yield victim.getName() + " triggered a Trap and moved back to tile " + next + ".";
            }
        };
    }
}
