package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RelayWebSocketTransportTest {

    private final MessageCodec codec = new MessageCodec();
    private final List<RelayWebSocketTransport> transports = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (RelayWebSocketTransport t : transports) {
            t.close();
        }
        transports.clear();
    }

    private NetConfig fastConfig(int maxFrameBytes, Duration pingInterval, Duration pongTimeout) {
        return new NetConfig(
                URI.create("ws://127.0.0.1:8080/ws"),
                false,
                Duration.ofSeconds(2),
                pingInterval,
                pongTimeout,
                Duration.ofSeconds(5),
                maxFrameBytes,
                Duration.ofSeconds(2)
        );
    }

    @Test
    void handlesFragmentedAndOversizedOnTextFrames() {
        FakeWebSocket ws = new FakeWebSocket(true);
        AtomicReference<WebSocket.Listener> capturedListener = new AtomicReference<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(512, Duration.ofSeconds(10), Duration.ofSeconds(30)),
                new ReconnectPolicy(),
                (uri, l) -> {
                    capturedListener.set(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        List<String> createdRooms = new ArrayList<>();
        List<ErrorCode> errors = new ArrayList<>();
        transport.setListener(new TransportListener() {
            @Override public void onRoomCreated(String code, String v, int ttl) { createdRooms.add(code); }
            @Override public void onError(ErrorCode code, String msg) { errors.add(code); }
        });

        transport.hostRoom();
        WebSocket.Listener wsListener = capturedListener.get();
        assertNotNull(wsListener);

        // Envia RoomCreated fragmentado em 3 pedaços
        String roomCreatedJson = codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "secret-tok", ProtocolConstants.CONTENT_VERSION, 600)));
        int cut1 = roomCreatedJson.length() / 3;
        int cut2 = (roomCreatedJson.length() * 2) / 3;
        wsListener.onText(ws, roomCreatedJson.substring(0, cut1), false);
        wsListener.onText(ws, roomCreatedJson.substring(cut1, cut2), false);
        wsListener.onText(ws, roomCreatedJson.substring(cut2), true);

        assertEquals(List.of("AB23CD"), createdRooms);
        assertEquals(ConnectionState.WAITING_PEER, transport.getState());

        // Envia frame oversized fragmentado (> 512 bytes) -> deve reportar PAYLOAD_TOO_LARGE
        wsListener.onText(ws, "{\"x\":\"" + "A".repeat(300), false);
        wsListener.onText(ws, "B".repeat(300) + "\"}", true);
        assertEquals(List.of(ErrorCode.PAYLOAD_TOO_LARGE), errors);

        // Conexão continua operacional após frame rejeitado
        String readyJson = codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomReady("HOST", "AB23CD")));
        wsListener.onText(ws, readyJson, true);
        assertEquals(ConnectionState.CONNECTED, transport.getState());
    }

    @Test
    void serializesConcurrentSendsInStrictFifoOrder() {
        FakeWebSocket ws = new FakeWebSocket(false);
        AtomicReference<WebSocket.Listener> capturedListener = new AtomicReference<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(ProtocolConstants.MAX_PAYLOAD_BYTES, Duration.ofSeconds(10), Duration.ofSeconds(30)),
                new ReconnectPolicy(),
                (uri, l) -> {
                    capturedListener.set(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        transport.hostRoom();
        // Completa o CreateRoom inicial
        assertEquals(1, ws.sentFrames.size());
        ws.completeNextSend();

        capturedListener.get().onText(ws, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "tok-host", ProtocolConstants.CONTENT_VERSION, 600))), true);
        capturedListener.get().onText(ws, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomReady("HOST", "AB23CD"))), true);

        // Enfileira 3 mensagens sem completar a 1ª -> apenas 1 sendText deve estar em voo!
        transport.sendGame(new NetPayload.AskQuestion(1, "P1"));
        transport.sendGame(new NetPayload.AskQuestion(2, "P2"));
        transport.sendGame(new NetPayload.AskQuestion(3, "P3"));

        assertEquals(2, ws.sentFrames.size(), "Não pode sobrepor sendText enquanto envio anterior está pendente");
        assertFalse(ws.overlapDetected.get());

        ws.completeNextSend();
        assertEquals(3, ws.sentFrames.size());
        ws.completeNextSend();
        assertEquals(4, ws.sentFrames.size());
        ws.completeNextSend();

        assertFalse(ws.overlapDetected.get());
        assertEquals(1L, codec.decode(ws.sentFrames.get(1)).seq());
        assertEquals(2L, codec.decode(ws.sentFrames.get(2)).seq());
        assertEquals(3L, codec.decode(ws.sentFrames.get(3)).seq());
    }

    @Test
    void pingPongTimeoutTriggersReconnectAndResumeRoom() throws Exception {
        BlockingQueue<FakeWebSocket> openedSockets = new LinkedBlockingQueue<>();
        BlockingQueue<WebSocket.Listener> openedListeners = new LinkedBlockingQueue<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(ProtocolConstants.MAX_PAYLOAD_BYTES, Duration.ofMillis(60), Duration.ofMillis(160)),
                new ReconnectPolicy(Duration.ofMillis(30), Duration.ofMillis(100), Duration.ofSeconds(3), 0.0, () -> 0.5),
                (uri, l) -> {
                    FakeWebSocket ws = new FakeWebSocket(true);
                    openedSockets.add(ws);
                    openedListeners.add(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        BlockingQueue<Integer> reconnectingAttempts = new LinkedBlockingQueue<>();
        transport.setListener(new TransportListener() {
            @Override public void onReconnecting(int attempt, Duration nextDelay) { reconnectingAttempts.add(attempt); }
        });

        transport.hostRoom();
        FakeWebSocket ws1 = openedSockets.poll(2, TimeUnit.SECONDS);
        WebSocket.Listener l1 = openedListeners.poll(2, TimeUnit.SECONDS);
        assertNotNull(ws1);
        l1.onText(ws1, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "tok-host", ProtocolConstants.CONTENT_VERSION, 600))), true);
        l1.onText(ws1, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomReady("HOST", "AB23CD"))), true);

        // Sem responder PONG, deve emitir Ping, atingir pongTimeout, abortar ws1 e abrir ws2 com ResumeRoom
        Integer attempt = reconnectingAttempts.poll(2, TimeUnit.SECONDS);
        assertEquals(1, attempt);
        assertTrue(ws1.aborted.get());
        assertTrue(ws1.sentFrames.stream().anyMatch(f -> codec.decode(f).payload() instanceof NetPayload.Ping));

        FakeWebSocket ws2 = openedSockets.poll(2, TimeUnit.SECONDS);
        assertNotNull(ws2);
        String firstOnWs2 = ws2.awaitFrame(2, TimeUnit.SECONDS);
        NetEnvelope resumeEnv = codec.decode(firstOnWs2);
        NetPayload.ResumeRoom resume = assertInstanceOf(NetPayload.ResumeRoom.class, resumeEnv.payload());
        assertEquals("AB23CD", resume.roomCode());
        assertEquals("tok-host", resume.resumeToken());
    }

    @Test
    void disconnectRaceWithOnCloseDoesNotTriggerReconnect() {
        FakeWebSocket ws = new FakeWebSocket(true);
        AtomicReference<WebSocket.Listener> capturedListener = new AtomicReference<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(ProtocolConstants.MAX_PAYLOAD_BYTES, Duration.ofSeconds(10), Duration.ofSeconds(30)),
                new ReconnectPolicy(),
                (uri, l) -> {
                    capturedListener.set(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        AtomicInteger reconnectCalls = new AtomicInteger();
        AtomicInteger disconnectCalls = new AtomicInteger();
        transport.setListener(new TransportListener() {
            @Override public void onReconnecting(int attempt, Duration nextDelay) { reconnectCalls.incrementAndGet(); }
            @Override public void onDisconnected(String reason) { disconnectCalls.incrementAndGet(); }
        });

        transport.hostRoom();
        capturedListener.get().onText(ws, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "tok-host", ProtocolConstants.CONTENT_VERSION, 600))), true);

        transport.disconnect("Cancelado");
        // Simula onClose tardio do socket antigo
        capturedListener.get().onClose(ws, 1000, "closed");

        assertEquals(ConnectionState.DISCONNECTED, transport.getState());
        assertEquals(0, reconnectCalls.get());
        assertEquals(1, disconnectCalls.get());
        assertTrue(ws.sentFrames.stream().anyMatch(f -> codec.decode(f).payload() instanceof NetPayload.LeaveRoom));
    }

    @Test
    void gameAbortedIsNotRecordedInReplayBufferOnSend() {
        FakeWebSocket ws = new FakeWebSocket(true);
        AtomicReference<WebSocket.Listener> capturedListener = new AtomicReference<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(ProtocolConstants.MAX_PAYLOAD_BYTES, Duration.ofSeconds(10), Duration.ofSeconds(30)),
                new ReconnectPolicy(),
                (uri, l) -> {
                    capturedListener.set(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        transport.hostRoom();
        capturedListener.get().onText(ws, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "tok-host", ProtocolConstants.CONTENT_VERSION, 600))), true);
        capturedListener.get().onText(ws, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomReady("HOST", "AB23CD"))), true);

        transport.sendGame(new NetPayload.AskQuestion(1, "P1"));
        assertEquals(1, transport.pendingOutboundSnapshot().size());

        transport.sendGame(new NetPayload.GameAborted("Saindo"));
        // GameAborted foi enviado com seq=2, mas NÃO foi adicionado ao SeqReplayBuffer!
        assertEquals(1, transport.pendingOutboundSnapshot().size());
        assertTrue(transport.pendingOutboundSnapshot().stream()
                .noneMatch(env -> env.payload() instanceof NetPayload.GameAborted));
        NetEnvelope lastSent = codec.decode(ws.sentFrames.get(ws.sentFrames.size() - 1));
        assertEquals(2L, lastSent.seq());
        assertInstanceOf(NetPayload.GameAborted.class, lastSent.payload());
        assertEquals(ConnectionState.DISCONNECTED, transport.getState());
    }

    @Test
    void gameAbortedInSessionResumedReplayPreventsPendingOutboundResend() throws Exception {
        BlockingQueue<FakeWebSocket> sockets = new LinkedBlockingQueue<>();
        BlockingQueue<WebSocket.Listener> listeners = new LinkedBlockingQueue<>();
        RelayWebSocketTransport transport = new RelayWebSocketTransport(
                fastConfig(ProtocolConstants.MAX_PAYLOAD_BYTES, Duration.ofSeconds(10), Duration.ofSeconds(30)),
                new ReconnectPolicy(Duration.ofMillis(20), Duration.ofMillis(100), Duration.ofSeconds(3), 0.0, () -> 0.5),
                (uri, l) -> {
                    FakeWebSocket ws = new FakeWebSocket(true);
                    sockets.add(ws);
                    listeners.add(l);
                    l.onOpen(ws);
                    return CompletableFuture.completedFuture(ws);
                }
        );
        transports.add(transport);

        List<NetPayload> received = new ArrayList<>();
        transport.setListener(new TransportListener() {
            @Override public void onGameMessage(NetEnvelope envelope) { received.add(envelope.payload()); }
        });

        transport.hostRoom();
        FakeWebSocket ws1 = sockets.poll(2, TimeUnit.SECONDS);
        WebSocket.Listener l1 = listeners.poll(2, TimeUnit.SECONDS);
        l1.onText(ws1, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomCreated("AB23CD", "tok-host", ProtocolConstants.CONTENT_VERSION, 600))), true);
        l1.onText(ws1, codec.encode(NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.RoomReady("HOST", "AB23CD"))), true);

        // HOST envia evento pendente (seq=1) e cai antes do ACK do servidor
        transport.sendGame(new NetPayload.AskQuestion(1, "Pergunta pendente"));
        l1.onClose(ws1, 1006, "network drop");

        FakeWebSocket ws2 = sockets.poll(2, TimeUnit.SECONDS);
        WebSocket.Listener l2 = listeners.poll(2, TimeUnit.SECONDS);
        assertNotNull(ws2);
        // Aguarda ResumeRoom em ws2
        assertInstanceOf(NetPayload.ResumeRoom.class, codec.decode(ws2.awaitFrame(2, TimeUnit.SECONDS)).payload());
        int sentBeforeResumed = ws2.sentFrames.size();

        // Servidor responde SessionResumed com GameAborted no replay e lastServerAckSeq=0
        NetEnvelope abortEvent = NetEnvelope.game("AB23CD", 1, 0, null, new NetPayload.GameAborted("Oponente saiu"));
        NetEnvelope resumedEnv = NetEnvelope.control("AB23CD", 0, null,
                new NetPayload.SessionResumed("AB23CD", "HOST", 0, List.of(abortEvent)));
        l2.onText(ws2, codec.encode(resumedEnv), true);

        // NÃO pode reenviar AskQuestion pendente após receber GameAborted no replay!
        assertEquals(sentBeforeResumed, ws2.sentFrames.size(),
                "Eventos pendentes não devem ser reenviados quando o replay contém GameAborted");
        assertEquals(ConnectionState.DISCONNECTED, transport.getState());
        assertEquals(1, received.size());
        assertInstanceOf(NetPayload.GameAborted.class, received.get(0));
    }

    private static final class FakeWebSocket implements WebSocket {
        private final boolean autoCompleteSends;
        private final AtomicBoolean inFlight = new AtomicBoolean(false);
        final AtomicBoolean overlapDetected = new AtomicBoolean(false);
        final AtomicBoolean aborted = new AtomicBoolean(false);
        final AtomicBoolean outputClosed = new AtomicBoolean(false);
        final List<String> sentFrames = java.util.Collections.synchronizedList(new ArrayList<>());
        private final BlockingQueue<String> frameQueue = new LinkedBlockingQueue<>();
        private final BlockingQueue<CompletableFuture<WebSocket>> pendingFutures = new LinkedBlockingQueue<>();

        FakeWebSocket(boolean autoCompleteSends) {
            this.autoCompleteSends = autoCompleteSends;
        }

        String awaitFrame(long timeout, TimeUnit unit) throws InterruptedException {
            String f = frameQueue.poll(timeout, unit);
            assertNotNull(f, "Timeout aguardando frame enviado");
            return f;
        }

        void completeNextSend() {
            CompletableFuture<WebSocket> cf = pendingFutures.poll();
            assertNotNull(cf, "Nenhum send pendente");
            inFlight.set(false);
            cf.complete(this);
        }

        @Override
        public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) {
            if (!autoCompleteSends && !inFlight.compareAndSet(false, true)) {
                overlapDetected.set(true);
            }
            String text = data.toString();
            sentFrames.add(text);
            frameQueue.add(text);
            if (autoCompleteSends) {
                return CompletableFuture.completedFuture(this);
            }
            CompletableFuture<WebSocket> cf = new CompletableFuture<>();
            pendingFutures.add(cf);
            return cf;
        }

        @Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
        @Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
        @Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
        @Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) {
            outputClosed.set(true);
            return CompletableFuture.completedFuture(this);
        }
        @Override public void request(long n) {}
        @Override public String getSubprotocol() { return ""; }
        @Override public boolean isOutputClosed() { return outputClosed.get(); }
        @Override public boolean isInputClosed() { return aborted.get(); }
        @Override public void abort() { aborted.set(true); outputClosed.set(true); }
    }
}
