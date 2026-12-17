package com.snakeandtrap;

import com.snakeandtrap.model.GameState;
import com.snakeandtrap.network.GameClient;
import com.snakeandtrap.network.GameServer;
import com.snakeandtrap.network.NetworkMessage;
import com.snakeandtrap.room.Room;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real TCP Multiplayer Integration Tests (Part 21 #1-#6, #19, #20 + Security Frame Check):
 * Starts an actual GameServer on an ephemeral TCP port and connects up to 5 real GameClients.
 */
class MultiplayerNetworkTest {

    private GameServer server;
    private int port;

    @BeforeEach
    void setUp() throws IOException {
        server = new GameServer(0); // bind ephemeral free port
        server.start();
        port = server.getBoundPort();
        assertTrue(server.isRunning());
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void testFullMultiplayerRoomCapacityAndStateSync() throws Exception {
        BlockingQueue<NetworkMessage> q1 = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> q2 = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> q3 = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> q4 = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> q5 = new LinkedBlockingQueue<>();

        GameClient c1 = connectClient("HostAlice", q1);
        GameClient c2 = connectClient("Bob", q2);
        GameClient c3 = connectClient("Charlie", q3);
        GameClient c4 = connectClient("Diana", q4);
        GameClient c5 = connectClient("ExtraEve", q5);

        try {
            // 1. Host creates a 4-player room
            NetworkMessage create = NetworkMessage.of(NetworkMessage.Type.CREATE_ROOM);
            create.setRoomName("LAN Championship");
            create.setMaxPlayers(4);
            create.setPublicRoom(true);
            c1.send(create);

            NetworkMessage roomCreated = awaitMessage(q1, NetworkMessage.Type.ROOM_UPDATE);
            assertNotNull(roomCreated);
            Room room = roomCreated.getRoom();
            String roomId = room.getRoomId();
            assertEquals(1, room.getCurrentPlayerCount());

            // 2. Players 2, 3, 4 join successfully
            for (GameClient c : List.of(c2, c3, c4)) {
                NetworkMessage join = NetworkMessage.of(NetworkMessage.Type.JOIN_ROOM);
                join.setRoomId(roomId);
                c.send(join);
            }

            Room fullRoom = awaitRoomWithCount(q1, 4);
            assertNotNull(fullRoom);
            assertEquals(4, fullRoom.getCurrentPlayerCount());

            // 3. 5th player must be rejected (Room Full)
            NetworkMessage join5 = NetworkMessage.of(NetworkMessage.Type.JOIN_ROOM);
            join5.setRoomId(roomId);
            c5.send(join5);
            NetworkMessage err5 = awaitMessage(q5, NetworkMessage.Type.ERROR);
            assertNotNull(err5, "5th client should receive room full error");
            assertTrue(err5.getMessage().toLowerCase().contains("full"));

            // 4. All 4 players mark Ready -> Host starts game
            for (GameClient c : List.of(c1, c2, c3, c4)) {
                NetworkMessage ready = NetworkMessage.of(NetworkMessage.Type.SET_READY);
                ready.setReady(true);
                c.send(ready);
            }
            Thread.sleep(200);
            c1.send(NetworkMessage.of(NetworkMessage.Type.START_GAME));

            GameState gs1 = awaitGamePhase(q1, GameState.Phase.CARD_SELECTION);
            GameState gs2 = awaitGamePhase(q2, GameState.Phase.CARD_SELECTION);
            assertNotNull(gs1);
            assertNotNull(gs2);

            // 5. All 4 submit 5 unique cards -> game enters PLAYING phase synchronously for everyone!
            int idx = 0;
            for (GameClient c : List.of(c1, c2, c3, c4)) {
                NetworkMessage sub = NetworkMessage.of(NetworkMessage.Type.SUBMIT_CARDS);
                sub.setCardIds(List.of(1 + idx, 5 + idx, 11 + idx, 15 + idx, 21 + idx));
                c.send(sub);
                idx++;
            }

            GameState play1 = awaitGamePhase(q1, GameState.Phase.PLAYING);
            GameState play2 = awaitGamePhase(q2, GameState.Phase.PLAYING);
            assertNotNull(play1);
            assertNotNull(play2);
            assertEquals(play1.getCurrentTurnPlayerId(), play2.getCurrentTurnPlayerId());

            // 6. Current turn player rolls dice over TCP -> both clients receive identical roll & positions!
            String firstTurnId = play1.getCurrentTurnPlayerId();
            GameClient roller = List.of(c1, c2, c3, c4).stream()
                    .filter(c -> firstTurnId.equals(c.getPlayerId())).findFirst().orElseThrow();
            roller.send(NetworkMessage.of(NetworkMessage.Type.ROLL_DICE));

            GameState afterRoll1 = awaitDiceRoll(q1);
            GameState afterRoll2 = awaitDiceRoll(q2);
            assertNotNull(afterRoll1);
            assertNotNull(afterRoll2);
            assertEquals(afterRoll1.getLastDiceRoll(), afterRoll2.getLastDiceRoll());
            assertTrue(afterRoll1.getLastDiceRoll() >= 1 && afterRoll1.getLastDiceRoll() <= 6);
            assertEquals(
                    afterRoll1.getPlayerById(firstTurnId).getPosition(),
                    afterRoll2.getPlayerById(firstTurnId).getPosition()
            );

            // 7. Disconnect detection & Reconnect handling: Bob disconnects -> Host notified -> Bob reconnects!
            String bobId = c2.getPlayerId();
            c2.disconnect();
            NetworkMessage discNotice = awaitMessage(q1, NetworkMessage.Type.PLAYER_DISCONNECTED);
            assertNotNull(discNotice, "Remaining players must be notified of disconnect");

            BlockingQueue<NetworkMessage> q2Re = new LinkedBlockingQueue<>();
            GameClient c2Re = connectClient("Bob", q2Re);
            try {
                NetworkMessage reconn = NetworkMessage.of(NetworkMessage.Type.RECONNECT);
                reconn.setRoomId(roomId);
                reconn.setSenderId(bobId);
                reconn.setPlayerName("Bob");
                c2Re.send(reconn);

                GameState rejoinedState = awaitGamePhase(q2Re, GameState.Phase.PLAYING);
                assertNotNull(rejoinedState, "Reconnected player must receive live active GameState");
                assertTrue(rejoinedState.getPlayerById(bobId).isConnected(), "Reconnected player should be marked connected");
            } finally {
                c2Re.disconnect();
            }
        } finally {
            c1.disconnect();
            c2.disconnect();
            c3.disconnect();
            c4.disconnect();
            c5.disconnect();
        }
    }

    @Test
    void testSecurityFrameLengthLimitRejectsOversizedPacket() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeInt(999_999_999); // Malicious 1GB frame header
        dos.flush();

        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(baos.toByteArray()));
        assertThrows(IOException.class, () -> NetworkMessage.readFrame(dis),
                "Protocol must reject oversized frame lengths before allocation");
    }

    private GameClient connectClient(String name, BlockingQueue<NetworkMessage> queue) throws Exception {
        GameClient client = new GameClient("127.0.0.1", port);
        client.addMessageListener(queue::offer);
        client.connect(name);
        NetworkMessage ack = awaitMessage(queue, NetworkMessage.Type.CONNECTED);
        assertNotNull(ack, name + " failed to receive CONNECTED ack");
        return client;
    }

    private NetworkMessage awaitMessage(BlockingQueue<NetworkMessage> queue, NetworkMessage.Type type) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            NetworkMessage msg = queue.poll(150, TimeUnit.MILLISECONDS);
            if (msg != null && msg.getType() == type) return msg;
        }
        return null;
    }

    private Room awaitRoomWithCount(BlockingQueue<NetworkMessage> queue, int expectedCount) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            NetworkMessage msg = queue.poll(150, TimeUnit.MILLISECONDS);
            if (msg != null && msg.getType() == NetworkMessage.Type.ROOM_UPDATE
                    && msg.getRoom() != null && msg.getRoom().getCurrentPlayerCount() == expectedCount) {
                return msg.getRoom();
            }
        }
        return null;
    }

    private GameState awaitGamePhase(BlockingQueue<NetworkMessage> queue, GameState.Phase phase) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            NetworkMessage msg = queue.poll(150, TimeUnit.MILLISECONDS);
            if (msg != null && msg.getType() == NetworkMessage.Type.GAME_STATE
                    && msg.getGameState() != null && msg.getGameState().getPhase() == phase) {
                return msg.getGameState();
            }
        }
        return null;
    }

    private GameState awaitDiceRoll(BlockingQueue<NetworkMessage> queue) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            NetworkMessage msg = queue.poll(150, TimeUnit.MILLISECONDS);
            if (msg != null && msg.getType() == NetworkMessage.Type.GAME_STATE
                    && msg.getGameState() != null && msg.getGameState().getLastDiceRoll() > 0) {
                return msg.getGameState();
            }
        }
        return null;
    }
}
