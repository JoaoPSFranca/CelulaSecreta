package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NetworkManagerTest {

    @Test
    void dispatchesAllCallbacksThroughUiDispatcher() {
        FakeTransport fake = new FakeTransport();
        List<String> events = new ArrayList<>();
        int[] dispatchCount = {0};

        NetworkManager manager = new NetworkManager(fake, runnable -> {
            dispatchCount[0]++;
            runnable.run();
        });
        manager.setListener(new TransportListener() {
            @Override public void onStateChanged(ConnectionState state) { events.add("state:" + state); }
            @Override public void onRoomCreated(String code, String v, int ttl) { events.add("created:" + code); }
            @Override public void onPeerJoined(String role, String code) { events.add("joined:" + role); }
            @Override public void onRoomReady(String startingRole, String code) { events.add("ready:" + startingRole); }
            @Override public void onGameMessage(NetEnvelope env) { events.add("msg:" + env.seq()); }
            @Override public void onReconnecting(int attempt, Duration delay) { events.add("reconnecting:" + attempt); }
            @Override public void onReconnected(String role) { events.add("reconnected:" + role); }
            @Override public void onPeerReconnecting(String role, int grace) { events.add("peerReconnecting:" + role); }
            @Override public void onPeerReconnected(String role) { events.add("peerReconnected:" + role); }
            @Override public void onPeerDisconnected(String role, String reason) { events.add("peerDisconnected:" + role); }
            @Override public void onResyncRequired(String reason) { events.add("resync"); }
            @Override public void onDisconnected(String reason) { events.add("disconnected"); }
            @Override public void onError(ErrorCode code, String msg) { events.add("error:" + code); }
        });

        fake.listener.onStateChanged(ConnectionState.CONNECTED);
        fake.listener.onRoomCreated("ABCDEF", "4.2.0", 600);
        fake.listener.onPeerJoined("GUEST", "ABCDEF");
        fake.listener.onRoomReady("HOST", "ABCDEF");
        fake.listener.onGameMessage(NetEnvelope.game("ABCDEF", 1, 0, null, new NetPayload.GuessCard(2, 5)));
        fake.listener.onReconnecting(1, Duration.ofSeconds(1));
        fake.listener.onReconnected("HOST");
        fake.listener.onPeerReconnecting("GUEST", 45);
        fake.listener.onPeerReconnected("GUEST");
        fake.listener.onPeerDisconnected("GUEST", "timeout");
        fake.listener.onResyncRequired("overflow");
        fake.listener.onDisconnected("fim");
        fake.listener.onError(ErrorCode.RATE_LIMITED, "limite");

        assertEquals(13, dispatchCount[0]);
        assertEquals(List.of(
                "state:CONNECTED", "created:ABCDEF", "joined:GUEST", "ready:HOST",
                "msg:1", "reconnecting:1", "reconnected:HOST", "peerReconnecting:GUEST",
                "peerReconnected:GUEST", "peerDisconnected:GUEST", "resync", "disconnected",
                "error:RATE_LIMITED"
        ), events);

        manager.hostRoom();
        manager.joinRoom("ABCDEF");
        manager.sendGame(new NetPayload.ChallengeCancel("teste"));
        manager.disconnect("sair");
        assertTrue(fake.isHosted);
        assertEquals("ABCDEF", fake.joinedCode);
        assertInstanceOf(NetPayload.ChallengeCancel.class, fake.lastPayload);
        assertEquals("sair", fake.disconnectedReason);

        fake.state = ConnectionState.CONNECTED;
        assertTrue(manager.isConnected());
        manager.shutdown();
        assertTrue(fake.closed);
        assertFalse(manager.isConnected());
    }

    @Test
    void implementsAutoCloseableAndDelegatesCloseToDisconnectAndShutdown() {
        FakeTransport fake = new FakeTransport();
        try (NetworkManager manager = new NetworkManager(fake, Runnable::run)) {
            assertInstanceOf(AutoCloseable.class, manager);
            manager.hostRoom();
        }
        assertNotNull(fake.disconnectedReason);
        assertTrue(fake.closed);
    }

    private static final class FakeTransport implements GameTransport {
        TransportListener listener;
        ConnectionState state = ConnectionState.DISCONNECTED;
        boolean isHosted;
        String joinedCode;
        NetPayload lastPayload;
        String disconnectedReason;
        boolean closed;

        @Override public void hostRoom() { isHosted = true; }
        @Override public void joinRoom(String roomCode) { joinedCode = roomCode; }
        @Override public void sendGame(NetPayload payload) { lastPayload = payload; }
        @Override public void disconnect(String reason) { disconnectedReason = reason; }
        @Override public void close() { closed = true; state = ConnectionState.CLOSED; }
        @Override public ConnectionState getState() { return state; }
        @Override public String getRole() { return "HOST"; }
        @Override public String getRoomCode() { return joinedCode; }
        @Override public void setListener(TransportListener listener) { this.listener = listener; }
    }
}
