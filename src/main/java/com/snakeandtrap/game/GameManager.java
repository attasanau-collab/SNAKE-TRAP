package com.snakeandtrap.game;

import com.snakeandtrap.model.*;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameLogger;

import java.util.*;

/**
 * Authoritative Server-Side Game Engine coordinating all subsystems:
 * Board, Dice, CardManager, CardEffect, CardShop, TrapManager, RandomEventManager,
 * TurnManager, and VictoryManager.
 */
public class GameManager {

    private final String roomId;
    private final String roomName;
    private final GameBoard board;
    private final Dice dice;
    private final CardManager cardManager;
    private final CardEffect cardEffect;
    private final CardShop cardShop;
    private final TrapManager trapManager;
    private final RandomEventManager randomEventManager;
    private final TurnManager turnManager;
    private final VictoryManager victoryManager;

    private final List<Player> players = new ArrayList<>();
    private final Deque<String> actionLog = new ArrayDeque<>();
    private static final int MAX_LOG_ENTRIES = 35;

    private GameState.Phase phase = GameState.Phase.LOBBY;
    private boolean doubleRewardActive = false;
    private int lastDiceRoll = 0;
    private String lastDicePlayerId = null;
    private String lastEventTitle = null;
    private String lastEventDescription = null;
    private String lastSoundCue = null;
    private String lastTriggeredTrapMessage = null;
    private int lastTriggeredTrapTile = 0;
    private int lastTriggeredTrapCardId = 0;
    private String winnerId = null;
    private String winnerName = null;
    private List<Player> rankings = new ArrayList<>();

    public GameManager(String roomId, String roomName) {
        this(roomId, roomName, new Dice(), new GameBoard(), new RandomEventManager());
    }

    public GameManager(String roomId, String roomName, Dice dice, GameBoard board, RandomEventManager randomEventManager) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.dice = dice;
        this.board = board;
        this.cardManager = new CardManager();
        this.cardEffect = new CardEffect();
        this.cardShop = new CardShop(cardManager);
        this.trapManager = new TrapManager();
        this.randomEventManager = randomEventManager;
        this.turnManager = new TurnManager();
        this.victoryManager = new VictoryManager();
    }

    public synchronized void initializePlayers(List<Player> initialPlayers) {
        players.clear();
        for (Player p : initialPlayers) {
            Player copy = p.copy(true);
            copy.resetForNewGame();
            players.add(copy);
        }
        board.initializeBoard();
        trapManager.clear();
        cardShop.refreshStock();
        turnManager.reset();
        actionLog.clear();
        doubleRewardActive = false;
        lastDiceRoll = 0;
        lastDicePlayerId = null;
        lastEventTitle = null;
        lastEventDescription = null;
        lastSoundCue = null;
        lastTriggeredTrapMessage = null;
        lastTriggeredTrapTile = 0;
        lastTriggeredTrapCardId = 0;
        winnerId = null;
        winnerName = null;
        rankings.clear();
        phase = GameState.Phase.CARD_SELECTION;
        log("เริ่มช่วงเลือกการ์ด! เลือกการ์ดไม่ซ้ำกัน 5 ใบจากทั้งหมด 25 ใบ");

        // Auto-select balanced starting cards for any bots
        for (Player p : players) {
            if (p.isBot()) {
                autoSelectCardsForBot(p);
            }
        }
        checkAllCardsConfirmed();
    }

    private void autoSelectCardsForBot(Player bot) {
        List<Card> all = cardManager.getAllCards();
        Collections.shuffle(all);
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < Constants.STARTING_CARD_SELECTION && i < all.size(); i++) {
            ids.add(all.get(i).getId());
        }
        bot.setHand(cardManager.resolveSelection(ids));
        bot.setCardsConfirmed(true);
    }

    /**
     * Player confirms their 5 unique starting cards.
     * @return null if accepted, or validation error message.
     */
    public synchronized String submitCardSelection(String playerId, List<Integer> cardIds) {
        if (phase != GameState.Phase.CARD_SELECTION) {
            return "Not currently in Card Selection phase.";
        }
        Player player = getPlayer(playerId);
        if (player == null) {
            return "Player not found in match.";
        }
        if (player.isCardsConfirmed()) {
            return "You already confirmed your deck.";
        }
        if (!cardManager.validateCardSelection(cardIds)) {
            return "Invalid deck: select exactly 5 unique cards.";
        }
        player.setHand(cardManager.resolveSelection(cardIds));
        player.setCardsConfirmed(true);
        log(player.getName() + " ยืนยันชุดการ์ดครบ 5 ใบแล้ว!");
        checkAllCardsConfirmed();
        return null;
    }

    private void checkAllCardsConfirmed() {
        if (players.size() >= Constants.MIN_PLAYERS && players.stream().allMatch(Player::isCardsConfirmed)) {
            phase = GameState.Phase.PLAYING;
            turnManager.reset();
            Player first = turnManager.getCurrentPlayer(players);
            log("ทุกคนพร้อมแล้ว! เริ่มเกม — ตาของ " + (first != null ? first.getName() : "") + "!");
        }
    }

    /**
     * Authoritative Dice Roll (Part 10 & Part 14).
     * @return null if successful, or error message.
     */
    public synchronized String rollDice(String playerId) {
        if (phase != GameState.Phase.PLAYING) {
            return "Game is not currently active.";
        }
        if (!turnManager.isPlayersTurn(players, playerId)) {
            return "It is not your turn!";
        }
        Player player = getPlayer(playerId);
        if (player == null) {
            return "Player not found.";
        }

        // Prevent rolling twice in same turn unless Dice Reroll charge is active
        if (player.isRolledThisTurn() && !player.isHasRerollCharge()) {
            return "You already rolled this turn!";
        }

        clearTransientTurnCues();

        // Step 2: Check Curse tick at start of roll
        if (player.isCursed() && !player.isRolledThisTurn()) {
            int lost = player.deductCoins(1);
            if (lost > 0) {
                log("คำสาปดูดเหรียญ 1 เหรียญจาก " + player.getName() + "!");
            }
        }

        // Step 2: Check Frozen / Sticky status
        if (player.getFrozenTurns() > 0) {
            player.setFrozenTurns(player.getFrozenTurns() - 1);
            log(player.getName() + " ถูกแช่แข็ง! ข้ามเทิร์นนี้");
            advanceTurnAndCheckEvents();
            return null;
        }
        if (player.getSkipTurns() > 0) {
            player.setSkipTurns(player.getSkipTurns() - 1);
            log(player.getName() + " ติดกับดักเหนียว! ข้ามเทิร์นนี้");
            advanceTurnAndCheckEvents();
            return null;
        }

        boolean isReroll = player.isRolledThisTurn() && player.isHasRerollCharge();
        if (isReroll) {
            player.setHasRerollCharge(false);
        }

        // Server rolls 1-6
        int roll = dice.roll();
        lastDiceRoll = roll;
        lastDicePlayerId = playerId;
        lastSoundCue = "DICE";
        player.incrementRollsCount();
        player.setRolledThisTurn(true);

        int startPos = player.getPosition();
        player.setPreviousPosition(startPos);
        int targetPos = startPos + roll;

        // Part 10: If roll exceeds 100, stay at current tile
        List<Integer> movePath = new ArrayList<>();
        movePath.add(startPos);
        if (targetPos > Constants.FINISH_TILE) {
            log(player.getName() + (isReroll ? " ทอยใหม่ได้ " : " ทอยได้ ") + roll + " (เกิน 100 — หยุดอยู่ที่ช่อง " + startPos + ")");
        } else {
            // Record step-by-step tile path (e.g. roll 5: 3 -> 4 -> 5 -> 6 -> 7 -> 8)
            for (int step = startPos + 1; step <= targetPos; step++) {
                movePath.add(step);
            }
            player.setPosition(targetPos);
            StringBuilder summary = new StringBuilder();
            summary.append(player.getName())
                    .append(isReroll ? " ทอยใหม่ได้ " : " ทอยได้ ")
                    .append(roll)
                    .append(" -> ช่อง ").append(targetPos);

            // Resolve landing effects (tiles, snakes, ladders, traps, shop)
            String effects = resolveLandingEffects(player, 0);
            if (player.getPosition() != targetPos) {
                movePath.add(player.getPosition());
            }
            summary.append(effects);
            log(summary.toString());
        }
        player.setLastMovePath(movePath);

        // Check victory (Tile 100)
        if (checkAndHandleVictory(player)) {
            return null;
        }

        // Pause turn if player has Dice Reroll OR landed on a Shop Tile (so they can buy from 25 cards!)
        if (!player.isHasRerollCharge() && !player.isCanShopThisTurn()) {
            advanceTurnAndCheckEvents();
        } else if (player.isCanShopThisTurn()) {
            log(player.getName() + " ตกช่องร้านค้า! เลือกซื้อการ์ดจากทั้งหมด 25 ใบได้เลย แล้วกดจบเทิร์น");
        } else {
            log(player.getName() + " สามารถกด 'ทอยลูกเต๋าใหม่' หรือ 'จบเทิร์น' ได้!");
        }
        return null;
    }

    /**
     * Allows ending a turn manually (for example, if player has an unused Dice Reroll charge after rolling).
     */
    public synchronized String endTurn(String playerId) {
        if (phase != GameState.Phase.PLAYING) {
            return "Game is not active.";
        }
        if (!turnManager.isPlayersTurn(players, playerId)) {
            return "Not your turn.";
        }
        Player player = getPlayer(playerId);
        if (player == null || !player.isRolledThisTurn()) {
            return "You must roll the dice before ending your turn.";
        }
        player.setHasRerollCharge(false);
        player.setCanShopThisTurn(false);
        advanceTurnAndCheckEvents();
        return null;
    }

    /**
     * Authoritative Card Play / Trap Placement (Part 6, 12, 20).
     */
    public synchronized String playCard(String playerId, int cardId, Integer targetTile, String targetPlayerId) {
        if (phase != GameState.Phase.PLAYING) {
            return "Game is not active.";
        }
        if (!turnManager.isPlayersTurn(players, playerId)) {
            return "You can only play cards on your turn!";
        }
        Player actor = getPlayer(playerId);
        if (actor == null) {
            return "Player not found.";
        }
        Card card = actor.getCardFromHand(cardId);
        if (card == null) {
            return "You do not own that card in your hand!";
        }

        clearTransientTurnCues();

        // Trap cards require valid tile placement
        if (card.getType() == CardType.TRAP) {
            if (targetTile == null) {
                return "Please choose a tile on the board to place this trap.";
            }
            String validationError = trapManager.validatePlacement(actor, card, targetTile);
            if (validationError != null) {
                return validationError;
            }
            trapManager.placeTrap(actor, card, targetTile);
            actor.removeCardFromHand(cardId);
            actor.incrementCardsUsed();
            lastSoundCue = "CARD";
            // Broadcast vague message so enemies don't know WHICH tile was trapped!
            log(actor.getName() + " แอบวางกับดักลับลงบนกระดานแล้ว!");
            return null;
        }

        // Luck / Special cards
        Player targetPlayer = (targetPlayerId != null) ? getPlayer(targetPlayerId) : null;
        if (card.requiresTargetPlayer() && (targetPlayer == null || targetPlayer.getPlayerId().equals(actor.getPlayerId()))) {
            return "Please select a valid target opponent for " + card.getName() + ".";
        }

        try {
            actor.removeCardFromHand(cardId);
            actor.incrementCardsUsed();
            String msg = cardEffect.applyActiveCard(card, actor, targetPlayer, this);
            log(msg);
            checkAndHandleVictory(actor);
            return null;
        } catch (IllegalArgumentException e) {
            // Refund card if validation failed
            actor.addCardToHand(card);
            return e.getMessage();
        }
    }

    /**
     * Authoritative Card Shop Purchase (Part 8 & 20).
     */
    public synchronized String buyCard(String playerId, int cardId) {
        if (phase != GameState.Phase.PLAYING) {
            return "Card Shop is only open during an active match.";
        }
        if (!turnManager.isPlayersTurn(players, playerId)) {
            return "You can only buy cards during your turn.";
        }
        Player player = getPlayer(playerId);
        if (player == null) {
            return "Player not found.";
        }
        if (!player.isCanShopThisTurn()) {
            return "ต้องเดินไปตกที่ช่องร้านค้า (🛒) บนกระดานก่อนจึงจะซื้อการ์ดได้!";
        }
        String error = cardShop.validatePurchase(player, cardId);
        if (error != null) {
            return error;
        }
        Card bought = cardShop.purchaseCard(player, cardId);
        lastSoundCue = "COIN";
        log(player.getName() + " ซื้อการ์ด '" + bought.getName() + "' ราคา " + bought.getPrice() + " เหรียญ!");
        return null;
    }

    /**
     * Resolves special tile, snake, ladder, and hidden trap effects upon landing on a tile.
     * Guarded by recursion depth so chains can never infinite-loop.
     */
    public String resolveLandingEffects(Player player, int depth) {
        if (depth > 4) return "";
        StringBuilder sb = new StringBuilder();
        int pos = player.getPosition();

        // 1. Check Hidden Player / Storm Trap FIRST!
        Trap trap = trapManager.getTrapAt(pos);
        if (trap != null) {
            // Owners do not trigger their own traps
            boolean isOwnTrap = player.getPlayerId().equals(trap.getOwnerPlayerId());
            if (!isOwnTrap) {
                Trap triggered = trapManager.consumeTrap(pos);
                Player owner = triggered.getOwnerPlayerId() != null ? getPlayer(triggered.getOwnerPlayerId()) : null;
                String trapMsg = cardEffect.applyTrapTrigger(triggered, player, owner, this);
                lastTriggeredTrapMessage = trapMsg;
                lastTriggeredTrapTile = pos;
                lastTriggeredTrapCardId = triggered.getCardId();
                sb.append(" | TRAP! ").append(trapMsg);
                if (player.getPosition() != pos) {
                    sb.append(resolveLandingEffects(player, depth + 1));
                    return sb.toString();
                }
            }
        }

        // 2. Check Snake head
        Snake snake = board.getSnakeAtHead(pos);
        if (snake != null) {
            player.setPosition(snake.getTailTile());
            player.incrementSnakesHit();
            lastSoundCue = "SNAKE";
            sb.append(" | โดนงูกัด! ไหลจากช่อง ").append(snake.getHeadTile()).append(" -> ").append(snake.getTailTile());
            sb.append(resolveLandingEffects(player, depth + 1));
            return sb.toString();
        }

        // 3. Check Ladder bottom
        Ladder ladder = board.getLadderAtBottom(pos);
        if (ladder != null) {
            player.setPosition(ladder.getTopTile());
            player.incrementLaddersClimbed();
            lastSoundCue = "LADDER";
            sb.append(" | ปีนบันได! ช่อง ").append(ladder.getBottomTile()).append(" -> ").append(ladder.getTopTile());
            sb.append(resolveLandingEffects(player, depth + 1));
            return sb.toString();
        }

        // 4. Check Tile special type (Coin, Bonus, Natural Trap, Special)
        Tile tile = board.getTile(pos);
        if (tile != null) {
            switch (tile.getType()) {
                case COIN -> {
                    int reward = applyCoinReward(player, Math.max(2, tile.getCoinValue()));
                    lastSoundCue = "COIN";
                    sb.append(" | เก็บได้ +").append(reward).append(" เหรียญ!");
                }
                case BONUS -> {
                    int reward = applyCoinReward(player, Math.max(3, tile.getCoinValue()));
                    lastSoundCue = "COIN";
                    sb.append(" | ช่องโบนัส! +").append(reward).append(" เหรียญ!");
                }
                case TRAP -> {
                    if (player.isHasProtection()) {
                        player.setHasProtection(false);
                        sb.append(" | เกราะป้องกันช่วยกันช่องอันตรายไว้ได้!");
                    } else {
                        int next = Math.max(Constants.START_TILE, player.getPosition() - 2);
                        player.setPosition(next);
                        lastSoundCue = "TRAP";
                        sb.append(" | ช่องกับดักธรรมชาติ! ถอยหลัง 2 ช่องไปที่ ").append(next);
                    }
                }
                case SHOP -> {
                    player.setCanShopThisTurn(true);
                    lastSoundCue = "COIN";
                    sb.append(" | ตกช่องร้านค้า! เปิดร้านซื้อการ์ดจาก 25 ใบได้");
                }
                case SPECIAL -> {
                    int roll = dice.nextInt(3);
                    if (roll == 0) {
                        int reward = applyCoinReward(player, 2);
                        lastSoundCue = "COIN";
                        sb.append(" | ช่องพิเศษ! รับ +").append(reward).append(" เหรียญ!");
                    } else if (roll == 1) {
                        player.setHasProtection(true);
                        sb.append(" | ช่องพิเศษ! ได้รับเกราะป้องกันกับดัก!");
                    } else {
                        int boost = Math.min(Constants.FINISH_TILE, player.getPosition() + 2);
                        player.setPosition(boost);
                        sb.append(" | สายลมพิเศษ! พุ่งไปข้างหน้า +2 ช่องถึง ").append(boost);
                    }
                }
                default -> {}
            }
        }

        return sb.toString();
    }

    public int applyCoinReward(Player player, int baseAmount) {
        int finalAmount = doubleRewardActive ? baseAmount * 2 : baseAmount;
        player.addCoins(finalAmount);
        return finalAmount;
    }

    private boolean checkAndHandleVictory(Player player) {
        if (victoryManager.hasWon(player)) {
            phase = GameState.Phase.FINISHED;
            winnerId = player.getPlayerId();
            winnerName = player.getName();
            rankings = victoryManager.computeRankings(players);
            lastSoundCue = "VICTORY";
            log("ชัยชนะ! " + player.getName() + " เดินถึงช่อง 100 และเป็นผู้ชนะ!");
            return true;
        }
        return false;
    }

    private void advanceTurnAndCheckEvents() {
        boolean newRound = turnManager.advanceTurn(players);
        if (newRound) {
            int round = turnManager.getRoundNumber();
            // Double Reward only lasts for the round in which it was triggered
            doubleRewardActive = false;

            // Part 8: Refresh Card Shop every 3 rounds
            if (round % Constants.SHOP_REFRESH_INTERVAL_ROUNDS == 0) {
                cardShop.refreshStock();
                log("ร้านค้าการ์ดสุ่มเปลี่ยนสินค้าชุดใหม่ 6 ใบแล้ว!");
            }

            // Part 13: Trigger Random Event every 3 rounds
            if (round % Constants.RANDOM_EVENT_INTERVAL_ROUNDS == 0) {
                RandomEventManager.EventOutcome outcome = randomEventManager.triggerRandomEvent(this);
                lastEventTitle = outcome.title();
                lastEventDescription = outcome.description();
                log("เหตุการณ์สุ่ม [" + outcome.title() + "]: " + outcome.description());
            }
        }
    }

    /**
     * Executes a smart automated turn if the current turn belongs to an AI Bot player.
     */
    public synchronized boolean executeBotStepIfNeeded() {
        if (phase != GameState.Phase.PLAYING) return false;
        Player current = turnManager.getCurrentPlayer(players);
        if (current == null || !current.isBot()) return false;

        // Bot optionally plays a helpful card first
        if (current.hasNegativeStatus()) {
            Card recovery = current.getHand().stream()
                    .filter(c -> "RECOVERY".equals(c.getAbilityKey()) || ("CURSE_REMOVAL".equals(c.getAbilityKey()) && current.isCursed()))
                    .findFirst().orElse(null);
            if (recovery != null) {
                playCard(current.getPlayerId(), recovery.getId(), null, null);
            }
        } else if (!current.getHand().isEmpty() && dice.nextInt(100) < 40) {
            Card chosen = current.getHand().get(dice.nextInt(current.getHand().size()));
            if (chosen.getType() == CardType.TRAP) {
                // Place trap slightly ahead of leader or random tile
                int targetTile = Math.min(96, Math.max(5, current.getPosition() + dice.nextIntRange(3, 12)));
                if (trapManager.validatePlacement(current, chosen, targetTile) == null) {
                    playCard(current.getPlayerId(), chosen.getId(), targetTile, null);
                }
            } else if (chosen.requiresTargetPlayer()) {
                Player opponent = players.stream()
                        .filter(p -> !p.getPlayerId().equals(current.getPlayerId()))
                        .max(Comparator.comparingInt(Player::getCoins)).orElse(null);
                if (opponent != null && opponent.getCoins() > 0) {
                    playCard(current.getPlayerId(), chosen.getId(), null, opponent.getPlayerId());
                }
            } else if (!"TIME_REWIND".equals(chosen.getAbilityKey()) || current.getPreviousPosition() > current.getPosition() + 5) {
                playCard(current.getPlayerId(), chosen.getId(), null, null);
            }
        }

        // Bot occasionally buys a card if rich and has room
        if (current.getHand().size() < Constants.MAX_HAND_SIZE && current.getCoins() >= 5) {
            for (Card shopCard : cardShop.getStockCopy()) {
                if (cardShop.validatePurchase(current, shopCard.getId()) == null) {
                    buyCard(current.getPlayerId(), shopCard.getId());
                    break;
                }
            }
        }

        if (phase == GameState.Phase.PLAYING && turnManager.isPlayersTurn(players, current.getPlayerId())) {
            rollDice(current.getPlayerId());
            if (phase == GameState.Phase.PLAYING && turnManager.isPlayersTurn(players, current.getPlayerId())) {
                if (current.isCanShopThisTurn() && current.getHand().size() < Constants.MAX_HAND_SIZE && current.getCoins() >= 3) {
                    List<Card> all25 = cardShop.getStockCopy();
                    Collections.shuffle(all25);
                    for (Card shopCard : all25) {
                        if (cardShop.validatePurchase(current, shopCard.getId()) == null) {
                            buyCard(current.getPlayerId(), shopCard.getId());
                            break;
                        }
                    }
                }
                if (current.isRolledThisTurn()) {
                    endTurn(current.getPlayerId());
                }
            }
        }
        return true;
    }

    public synchronized void markPlayerDisconnected(String playerId) {
        Player p = getPlayer(playerId);
        if (p != null) {
            p.setConnected(false);
            log(p.getName() + " disconnected from the match.");
            // If it was their turn, advance turn so the game doesn't stall
            if (phase == GameState.Phase.PLAYING && turnManager.isPlayersTurn(players, playerId)) {
                boolean anyConnected = players.stream().anyMatch(pl -> pl.isConnected() || pl.isBot());
                if (anyConnected) {
                    advanceTurnAndCheckEvents();
                }
            }
        }
    }

    public synchronized void markPlayerReconnected(String playerId) {
        Player p = getPlayer(playerId);
        if (p != null) {
            p.setConnected(true);
            log(p.getName() + " reconnected to the match!");
        }
    }

    /**
     * Builds a recipient-specific GameState snapshot enforcing Trap fog-of-war
     * (and keeping other players' hands private if desired, while exposing full own hand).
     */
    public synchronized GameState buildStateFor(String viewerPlayerId) {
        GameState state = new GameState();
        state.setRoomId(roomId);
        state.setRoomName(roomName);
        state.setPhase(phase);
        state.setRoundNumber(turnManager.getRoundNumber());
        state.setTurnIndex(turnManager.getCurrentTurnIndex());
        Player current = turnManager.getCurrentPlayer(players);
        state.setCurrentTurnPlayerId(current != null ? current.getPlayerId() : null);
        state.setDoubleRewardActive(doubleRewardActive);
        state.setLastDiceRoll(lastDiceRoll);
        state.setLastDicePlayerId(lastDicePlayerId);
        state.setLastEventTitle(lastEventTitle);
        state.setLastEventDescription(lastEventDescription);
        state.setLastSoundCue(lastSoundCue);
        state.setLastTriggeredTrapMessage(lastTriggeredTrapMessage);
        state.setLastTriggeredTrapTile(lastTriggeredTrapTile);
        state.setLastTriggeredTrapCardId(lastTriggeredTrapCardId);

        List<Player> playerCopies = new ArrayList<>();
        for (Player p : players) {
            boolean showHand = (viewerPlayerId == null) || viewerPlayerId.equals(p.getPlayerId());
            playerCopies.add(p.copy(showHand));
        }
        state.setPlayers(playerCopies);
        state.setTiles(board.getTilesCopy());
        state.setSnakes(board.getSnakesCopy());
        state.setLadders(board.getLaddersCopy());
        state.setVisibleTraps(trapManager.getVisibleTrapsFor(viewerPlayerId));
        state.setShopStock(cardShop.getStockCopy());
        state.setActionLog(new ArrayList<>(actionLog));
        state.setWinnerId(winnerId);
        state.setWinnerName(winnerName);
        state.setRankings(new ArrayList<>(rankings));
        return state;
    }

    private void clearTransientTurnCues() {
        lastEventTitle = null;
        lastEventDescription = null;
        lastTriggeredTrapMessage = null;
        lastTriggeredTrapTile = 0;
        lastTriggeredTrapCardId = 0;
        lastSoundCue = null;
    }

    public void log(String message) {
        GameLogger.info("GAME:" + roomId, message);
        actionLog.addLast(message);
        while (actionLog.size() > MAX_LOG_ENTRIES) {
            actionLog.removeFirst();
        }
    }

    // Accessors
    public Player getPlayer(String playerId) {
        if (playerId == null) return null;
        return players.stream().filter(p -> playerId.equals(p.getPlayerId())).findFirst().orElse(null);
    }

    public List<Player> getPlayers() { return Collections.unmodifiableList(players); }
    public GameBoard getBoard() { return board; }
    public Dice getDice() { return dice; }
    public CardManager getCardManager() { return cardManager; }
    public CardShop getCardShop() { return cardShop; }
    public TrapManager getTrapManager() { return trapManager; }
    public RandomEventManager getRandomEventManager() { return randomEventManager; }
    public TurnManager getTurnManager() { return turnManager; }
    public VictoryManager getVictoryManager() { return victoryManager; }
    public GameState.Phase getPhase() { return phase; }
    public boolean isDoubleRewardActive() { return doubleRewardActive; }
    public void setDoubleRewardActive(boolean active) { this.doubleRewardActive = active; }
    public void setLastSoundCue(String cue) { this.lastSoundCue = cue; }
    public String getWinnerId() { return winnerId; }
}
