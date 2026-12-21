package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ChallengeBank;
import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class RelayIntegrationTest {

    private final List<RelayServer> serversToStop = new ArrayList<>();
    private final List<TestWsClient> clientsToClose = new ArrayList<>();
    private final MessageCodec codec = new MessageCodec();

    @AfterEach
    void tearDown() {
        for (TestWsClient client : clientsToClose) {
            client.closeQuietly();
        }
        clientsToClose.clear();
        for (RelayServer server : serversToStop) {
            server.stopRelay(1_000);
        }
        serversToStop.clear();
    }

    private RelayServer startServer(RelayConfig config, boolean ephemeralHealth) throws Exception {
        RelayServer server = new RelayServer(config, ephemeralHealth);
        server.startAndAwait(Duration.ofSeconds(5));
        serversToStop.add(server);
        return server;
    }

    private RelayConfig baseConfig() {
        return new RelayConfig(
                "127.0.0.1",
                0,
                0,
                "/ws",
                500,
                Duration.ofSeconds(60),
                Duration.ofMinutes(5),
                Duration.ofSeconds(5),
                ProtocolConstants.MAX_PAYLOAD_BYTES,
                20,
                50,
                128
        );
    }

    private TestWsClient connect(int port, String path) throws Exception {
        TestWsClient client = new TestWsClient(codec);
        client.connect("ws://127.0.0.1:" + port + path);
        clientsToClose.add(client);
        return client;
    }

    private RoomPair createAndJoin(RelayServer server) throws Exception {
        TestWsClient host = connect(server.getActualPort(), "/ws");
        host.send(NetEnvelope.control(null, 0, null, new NetPayload.CreateRoom()));
        NetEnvelope createdEnv = host.awaitNext();
        NetPayload.RoomCreated created = assertInstanceOf(NetPayload.RoomCreated.class, createdEnv.payload());
        assertEquals(ProtocolConstants.ROOM_CODE_LENGTH, created.roomCode().length());
        assertEquals(ProtocolConstants.CONTENT_VERSION, created.contentVersion());
        for (char c : created.roomCode().toCharArray()) {
            assertTrue(ProtocolConstants.ROOM_CODE_ALPHABET.indexOf(c) >= 0, "Caractere inválido no código: " + c);
        }

        TestWsClient guest = connect(server.getActualPort(), "/ws");
        guest.send(NetEnvelope.control(created.roomCode(), 0, null, new NetPayload.JoinRoom(created.roomCode())));

        NetPayload.PeerJoined joined = assertInstanceOf(NetPayload.PeerJoined.class, guest.awaitNext().payload());
        assertEquals("GUEST", joined.role());
        assertNotEquals(created.resumeToken(), joined.resumeToken());

        NetPayload.RoomReady hostReady = assertInstanceOf(NetPayload.RoomReady.class, host.awaitNext().payload());
        NetPayload.RoomReady guestReady = assertInstanceOf(NetPayload.RoomReady.class, guest.awaitNext().payload());
        assertEquals(hostReady.startingRole(), guestReady.startingRole());
        assertTrue(hostReady.startingRole().equals("HOST") || hostReady.startingRole().equals("GUEST"));

        return new RoomPair(created.roomCode(), host, created.resumeToken(), guest, joined.resumeToken());
    }

    @Test
    void createJoinAndFullPhase1Flow() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);

        // Pergunta -> Resposta -> Palpite -> Resultado
        pair.host.send(NetEnvelope.game(pair.roomCode, 1, 0, pair.hostToken,
                new NetPayload.AskQuestion(1, "É um organismo Eucarionte?")));
        NetEnvelope askReceived = pair.guest.awaitNext();
        assertNull(askReceived.resumeToken(), "Token do HOST nunca deve vazar para o GUEST");
        assertEquals(1L, askReceived.seq());
        NetPayload.AskQuestion ask = assertInstanceOf(NetPayload.AskQuestion.class, askReceived.payload());
        assertEquals(1, ask.perguntaId());

        pair.guest.send(NetEnvelope.game(pair.roomCode, 1, askReceived.seq(), pair.guestToken,
                new NetPayload.AnswerQuestion(1, true)));
        NetEnvelope answerReceived = pair.host.awaitNext();
        assertNull(answerReceived.resumeToken());
        assertTrue(assertInstanceOf(NetPayload.AnswerQuestion.class, answerReceived.payload()).resposta());

        pair.host.send(NetEnvelope.game(pair.roomCode, 2, answerReceived.seq(), pair.hostToken,
                new NetPayload.GuessCard(7, 2)));
        NetEnvelope guessReceived = pair.guest.awaitNext();
        NetPayload.GuessCard receivedGuess = assertInstanceOf(NetPayload.GuessCard.class, guessReceived.payload());
        assertEquals(7, receivedGuess.guessedCartaId());
        assertEquals(2, receivedGuess.guesserSecretCartaId());

        pair.guest.send(NetEnvelope.game(pair.roomCode, 2, guessReceived.seq(), pair.guestToken,
                new NetPayload.GuessResult(true, 7, 7, 2)));
        NetEnvelope resultReceived = pair.host.awaitNext();
        NetPayload.GuessResult result = assertInstanceOf(NetPayload.GuessResult.class, resultReceived.payload());
        assertTrue(result.acertou());
        assertEquals(7, result.defenderSecretCartaId());

        assertEquals(RoomSession.Phase.PHASE1_FINISHED, server.getRegistry().get(pair.roomCode).getPhase());
    }

    @Test
    void errorCodesRoomNotFoundRoomFullVersionMismatchAndInvalidPath() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);

        // ROOM_NOT_FOUND
        TestWsClient third = connect(server.getActualPort(), "/ws");
        third.send(NetEnvelope.control("ZZZZZZ", 0, null, new NetPayload.JoinRoom("ZZZZZZ")));
        NetPayload.ErrorPayload notFound = assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload());
        assertEquals(ErrorCode.ROOM_NOT_FOUND, notFound.code());

        // ROOM_FULL
        third.send(NetEnvelope.control(pair.roomCode, 0, null, new NetPayload.JoinRoom(pair.roomCode)));
        NetPayload.ErrorPayload full = assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload());
        assertEquals(ErrorCode.ROOM_FULL, full.code());

        // VERSION_MISMATCH (protocol version v)
        third.sendRaw("{\"v\":99,\"contentVersion\":\"4.2.0\",\"roomCode\":null,\"seq\":0,\"lastAckSeq\":0,\"resumeToken\":null,\"payload\":{\"kind\":\"PING\",\"timestampMs\":1}}");
        NetPayload.ErrorPayload badProto = assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload());
        assertEquals(ErrorCode.VERSION_MISMATCH, badProto.code());

        // VERSION_MISMATCH (contentVersion)
        third.sendRaw("{\"v\":1,\"contentVersion\":\"0.0.1\",\"roomCode\":null,\"seq\":0,\"lastAckSeq\":0,\"resumeToken\":null,\"payload\":{\"kind\":\"PING\",\"timestampMs\":1}}");
        NetPayload.ErrorPayload badContent = assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload());
        assertEquals(ErrorCode.VERSION_MISMATCH, badContent.code());

        // INVALID_TOKEN em sessão existente
        third.send(NetEnvelope.control(pair.roomCode, 0, "token-falso", new NetPayload.ResumeRoom(pair.roomCode, "token-falso", 0)));
        NetPayload.ErrorPayload badToken = assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload());
        assertEquals(ErrorCode.INVALID_TOKEN, badToken.code());

        // Path inválido deve ser fechado com 1008
        TestWsClient wrongPath = connect(server.getActualPort(), "/other");
        Integer closeCode = wrongPath.awaitCloseCode(3, TimeUnit.SECONDS);
        assertEquals(1008, closeCode);
    }

    @Test
    void challengeFlowSimultaneousTieBreakAndNoAnswerLeak() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);
        finishPhase1(pair);

        // GUEST pede primeiro (sem cronômetro), HOST pede simultaneamente (com cronômetro) -> HOST deve prevalecer!
        pair.guest.send(NetEnvelope.game(pair.roomCode, 2, 1, pair.guestToken, new NetPayload.ChallengeRequest(false)));
        NetPayload.ChallengeRequest hostGotGuestReq = assertInstanceOf(NetPayload.ChallengeRequest.class, pair.host.awaitNext().payload());
        assertFalse(hostGotGuestReq.cronometrado());

        pair.host.send(NetEnvelope.game(pair.roomCode, 2, 1, pair.hostToken, new NetPayload.ChallengeRequest(true)));
        NetPayload.ChallengeRequest guestGotHostReq = assertInstanceOf(NetPayload.ChallengeRequest.class, pair.guest.awaitNext().payload());
        assertTrue(guestGotHostReq.cronometrado(), "HOST deve prevalecer no tie-break com cronometrado=true");

        // GUEST aceita pedido do HOST
        pair.guest.send(NetEnvelope.game(pair.roomCode, 3, 2, pair.guestToken, new NetPayload.ChallengeAccept(true)));
        RawMessage hostSetupRaw = pair.host.awaitNextRaw();
        RawMessage guestSetupRaw = pair.guest.awaitNextRaw();

        assertFalse(hostSetupRaw.json().contains("respostaCorreta"), "ChallengeSetup NÃO pode vazar respostaCorreta");
        assertFalse(hostSetupRaw.json().contains("explicacao"), "ChallengeSetup NÃO pode vazar explicacao");
        assertFalse(guestSetupRaw.json().contains("respostaCorreta"));
        assertFalse(guestSetupRaw.json().contains("explicacao"));

        NetPayload.ChallengeSetup setup = assertInstanceOf(NetPayload.ChallengeSetup.class, hostSetupRaw.envelope().payload());
        assertTrue(setup.cronometrado(), "Setup deve seguir o modo do HOST (vencedor do tie-break)");
        assertEquals(10, setup.questoes().size());

        List<Integer> ids = setup.questoes().stream().map(ChallengeQuestion::id).toList();
        List<String> hostCorrect = ids.stream()
                .map(id -> ChallengeBank.buscarPorId(id).orElseThrow().respostaCorreta())
                .toList();
        List<String> guestWrong = setup.questoes().stream()
                .map(q -> {
                    ChallengeItemData item = ChallengeBank.buscarPorId(q.id()).orElseThrow();
                    return q.opcoes().stream().filter(o -> !o.equals(item.respostaCorreta())).findFirst().orElseThrow();
                })
                .toList();

        // Aguarda um pouco para provar que o servidor mede o tempo (ignora 0.001s forjado)
        Thread.sleep(60);

        // HOST submete primeiro: ChallengeOver NÃO deve chegar ainda para nenhum dos dois!
        pair.host.send(NetEnvelope.game(pair.roomCode, 3, hostSetupRaw.envelope().seq(), pair.hostToken,
                new NetPayload.ChallengeSubmit(ids, hostCorrect, true, 0.001)));
        assertNull(pair.host.poll(150, TimeUnit.MILLISECONDS), "ChallengeOver não deve ser enviado antes do segundo jogador terminar");
        assertNull(pair.guest.poll(50, TimeUnit.MILLISECONDS), "ChallengeOver não deve ser enviado antes do segundo jogador terminar");

        // GUEST submete depois (também tentando forjar 0.001s)
        pair.guest.send(NetEnvelope.game(pair.roomCode, 4, guestSetupRaw.envelope().seq(), pair.guestToken,
                new NetPayload.ChallengeSubmit(ids, guestWrong, true, 0.001)));

        NetPayload.ChallengeOver hostOver = assertInstanceOf(NetPayload.ChallengeOver.class, pair.host.awaitNext().payload());
        NetPayload.ChallengeOver guestOver = assertInstanceOf(NetPayload.ChallengeOver.class, pair.guest.awaitNext().payload());

        assertEquals("HOST", hostOver.vencedorRole());
        assertEquals("HOST", guestOver.vencedorRole());
        assertEquals(10, hostOver.meuAcertos());
        assertEquals(0, hostOver.oponenteAcertos());
        assertEquals(10, hostOver.revisao().size());
        assertEquals(10, guestOver.revisao().size());
        assertTrue(hostOver.meuTempoSegundos() >= 0.04, "Tempo medido no servidor deve ignorar 0.001s forjado");
        assertTrue(guestOver.meuTempoSegundos() >= hostOver.meuTempoSegundos());
        assertTrue(hostOver.revisao().stream().allMatch(r -> r.acertou() && !r.explicacao().isBlank() && !r.respostaCorreta().isBlank()));
        assertTrue(guestOver.revisao().stream().noneMatch(ChallengeReviewItem::acertou));
    }

    @Test
    void challengeCancelDoesNotAbortMatch() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);
        finishPhase1(pair);

        pair.host.send(NetEnvelope.game(pair.roomCode, 2, 1, pair.hostToken, new NetPayload.ChallengeRequest(true)));
        assertInstanceOf(NetPayload.ChallengeRequest.class, pair.guest.awaitNext().payload());

        pair.host.send(NetEnvelope.game(pair.roomCode, 3, 1, pair.hostToken, new NetPayload.ChallengeCancel("Mudou de ideia")));
        NetPayload.ChallengeCancel cancelled = assertInstanceOf(NetPayload.ChallengeCancel.class, pair.guest.awaitNext().payload());
        assertEquals("Mudou de ideia", cancelled.motivo());

        // Sala continua viva e permite novo pedido!
        assertEquals(RoomSession.Phase.PHASE1_FINISHED, server.getRegistry().get(pair.roomCode).getPhase());
        pair.guest.send(NetEnvelope.game(pair.roomCode, 2, 2, pair.guestToken, new NetPayload.ChallengeRequest(false)));
        assertInstanceOf(NetPayload.ChallengeRequest.class, pair.host.awaitNext().payload());
    }

    @Test
    void abruptDisconnectAndResumeWithoutDuplication() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);

        // GUEST envia seq=1 antes de cair
        pair.guest.send(NetEnvelope.game(pair.roomCode, 1, 0, pair.guestToken,
                new NetPayload.GuessCard(3, 8)));
        assertInstanceOf(NetPayload.GuessCard.class, pair.host.awaitNext().payload());

        // GUEST fecha abruptamente
        pair.guest.closeQuietly();
        NetPayload.PeerReconnecting reconnecting = assertInstanceOf(NetPayload.PeerReconnecting.class, pair.host.awaitNext().payload());
        assertEquals("GUEST", reconnecting.role());

        // Enquanto GUEST está offline, HOST envia pergunta (deve ficar bufferizada para replay)
        pair.host.send(NetEnvelope.game(pair.roomCode, 1, 1, pair.hostToken,
                new NetPayload.AskQuestion(2, "É um organismo Procarionte?")));

        // GUEST reconecta e pede replay desde lastReceivedSeq=0
        TestWsClient guest2 = connect(server.getActualPort(), "/ws");
        guest2.send(NetEnvelope.control(pair.roomCode, 0, pair.guestToken,
                new NetPayload.ResumeRoom(pair.roomCode, pair.guestToken, 0)));

        NetPayload.SessionResumed resumed = assertInstanceOf(NetPayload.SessionResumed.class, guest2.awaitNext().payload());
        assertEquals("GUEST", resumed.role());
        assertEquals(1L, resumed.lastServerAckSeq());
        assertEquals(1, resumed.replayedEvents().size());
        assertInstanceOf(NetPayload.AskQuestion.class, resumed.replayedEvents().get(0).payload());

        NetPayload.PeerReconnected reconnected = assertInstanceOf(NetPayload.PeerReconnected.class, pair.host.awaitNext().payload());
        assertEquals("GUEST", reconnected.role());

        // GUEST reenvia seq=1 duplicado -> servidor deve ignorar idempotentemente (HOST não recebe)
        guest2.send(NetEnvelope.game(pair.roomCode, 1, 1, pair.guestToken,
                new NetPayload.GuessCard(3, 8)));
        assertNull(pair.host.poll(150, TimeUnit.MILLISECONDS), "Evento duplicado (seq<=lastInboundSeq) não pode ser reencaminhado");

        // GUEST envia seq=2 -> deve ser entregue normalmente
        guest2.send(NetEnvelope.game(pair.roomCode, 2, 1, pair.guestToken,
                new NetPayload.AnswerQuestion(2, false)));
        assertInstanceOf(NetPayload.AnswerQuestion.class, pair.host.awaitNext().payload());
    }

    @Test
    void gracePeriodExpirationDisconnectsPeerAndRemovesRoom() throws Exception {
        RelayConfig shortGrace = new RelayConfig(
                "127.0.0.1", 0, 0, "/ws", 500,
                Duration.ofSeconds(30), Duration.ofMinutes(5), Duration.ofMillis(300),
                ProtocolConstants.MAX_PAYLOAD_BYTES, 20, 50, 128
        );
        RelayServer server = startServer(shortGrace, false);
        RoomPair pair = createAndJoin(server);

        pair.guest.closeQuietly();
        assertInstanceOf(NetPayload.PeerReconnecting.class, pair.host.awaitNext().payload());
        NetPayload.PeerDisconnected disconnected = assertInstanceOf(NetPayload.PeerDisconnected.class, pair.host.awaitNext(2, TimeUnit.SECONDS).payload());
        assertEquals("GUEST", disconnected.role());
        assertNull(server.getRegistry().get(pair.roomCode));

        // Tentativa tardia de retomada falha com ROOM_NOT_FOUND
        TestWsClient late = connect(server.getActualPort(), "/ws");
        late.send(NetEnvelope.control(pair.roomCode, 0, pair.guestToken,
                new NetPayload.ResumeRoom(pair.roomCode, pair.guestToken, 0)));
        NetPayload.ErrorPayload err = assertInstanceOf(NetPayload.ErrorPayload.class, late.awaitNext().payload());
        assertEquals(ErrorCode.ROOM_NOT_FOUND, err.code());
    }

    @Test
    void gameAbortedClosesRoomAndNotifiesPeer() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);

        pair.host.send(NetEnvelope.game(pair.roomCode, 1, 0, pair.hostToken, new NetPayload.GameAborted("Saiu")));
        NetPayload.GameAborted aborted = assertInstanceOf(NetPayload.GameAborted.class, pair.guest.awaitNext().payload());
        assertEquals("Saiu", aborted.motivo());
        assertNull(server.getRegistry().get(pair.roomCode));
    }

    @Test
    void payloadTooLargeAndRateLimit() throws Exception {
        RelayConfig limited = new RelayConfig(
                "127.0.0.1", 0, 0, "/ws", 500,
                Duration.ofSeconds(30), Duration.ofMinutes(5), Duration.ofSeconds(5),
                ProtocolConstants.MAX_PAYLOAD_BYTES, 5, 50, 128
        );
        RelayServer server = startServer(limited, false);
        TestWsClient client = connect(server.getActualPort(), "/ws");

        // Frame > 64 KB
        String oversized = "{\"x\":\"" + "A".repeat(ProtocolConstants.MAX_PAYLOAD_BYTES + 100) + "\"}";
        client.sendRaw(oversized);
        NetPayload.ErrorPayload tooLarge = assertInstanceOf(NetPayload.ErrorPayload.class, client.awaitNext().payload());
        assertEquals(ErrorCode.PAYLOAD_TOO_LARGE, tooLarge.code());

        // Rajada acima de 5 msgs/s -> deve receber RATE_LIMITED
        boolean sawRateLimited = false;
        for (int i = 0; i < 10; i++) {
            client.send(NetEnvelope.control(null, 0, null, new NetPayload.Ping(i)));
        }
        for (int i = 0; i < 10; i++) {
            NetEnvelope env = client.poll(1, TimeUnit.SECONDS);
            if (env == null) {
                break;
            }
            if (env.payload() instanceof NetPayload.ErrorPayload err && err.code() == ErrorCode.RATE_LIMITED) {
                sawRateLimited = true;
                break;
            }
        }
        assertTrue(sawRateLimited, "Rajada acima do limite deve retornar RATE_LIMITED");
    }

    @Test
    void healthzEndpointReturnsOkAndRoomCount() throws Exception {
        RelayServer server = startServer(baseConfig(), true);
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + server.getActualHealthPort() + "/healthz"))
                .GET()
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        assertEquals("{\"status\":\"ok\",\"rooms\":0}", resp.body());

        createAndJoin(server);
        HttpResponse<String> respWithRoom = http.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respWithRoom.statusCode());
        assertEquals("{\"status\":\"ok\",\"rooms\":1}", respWithRoom.body());
    }

    private void finishPhase1(RoomPair pair) throws Exception {
        pair.host.send(NetEnvelope.game(pair.roomCode, 1, 0, pair.hostToken, new NetPayload.GuessCard(5, 3)));
        assertInstanceOf(NetPayload.GuessCard.class, pair.guest.awaitNext().payload());
        pair.guest.send(NetEnvelope.game(pair.roomCode, 1, 1, pair.guestToken, new NetPayload.GuessResult(true, 5, 5, 3)));
        assertInstanceOf(NetPayload.GuessResult.class, pair.host.awaitNext().payload());
    }

    private record RoomPair(String roomCode, TestWsClient host, String hostToken, TestWsClient guest, String guestToken) {}
    private record RawMessage(String json, NetEnvelope envelope) {}

    private static final class TestWsClient implements WebSocket.Listener {
        private final MessageCodec codec;
        private final BlockingQueue<RawMessage> incoming = new LinkedBlockingQueue<>();
        private final BlockingQueue<Integer> closeCodes = new LinkedBlockingQueue<>();
        private final StringBuilder partial = new StringBuilder();
        private WebSocket webSocket;

        TestWsClient(MessageCodec codec) {
            this.codec = codec;
        }

        void connect(String uri) throws Exception {
            this.webSocket = HttpClient.newHttpClient()
                    .newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create(uri), this)
                    .get(5, TimeUnit.SECONDS);
        }

        void send(NetEnvelope envelope) {
            sendRaw(codec.encode(envelope));
        }

        void sendRaw(String text) {
            webSocket.sendText(text, true).join();
        }

        NetEnvelope awaitNext() throws InterruptedException {
            return awaitNextRaw().envelope();
        }

        NetEnvelope awaitNext(long timeout, TimeUnit unit) throws InterruptedException {
            RawMessage msg = incoming.poll(timeout, unit);
            assertNotNull(msg, "Timeout aguardando mensagem WebSocket");
            return msg.envelope();
        }

        RawMessage awaitNextRaw() throws InterruptedException {
            RawMessage msg = incoming.poll(3, TimeUnit.SECONDS);
            assertNotNull(msg, "Timeout aguardando mensagem WebSocket");
            return msg;
        }

        NetEnvelope poll(long timeout, TimeUnit unit) throws InterruptedException {
            RawMessage msg = incoming.poll(timeout, unit);
            return msg == null ? null : msg.envelope();
        }

        Integer awaitCloseCode(long timeout, TimeUnit unit) throws InterruptedException {
            return closeCodes.poll(timeout, unit);
        }

        void closeQuietly() {
            if (webSocket != null && !webSocket.isOutputClosed()) {
                try {
                    webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(2, TimeUnit.SECONDS);
                } catch (Exception ignored) {
                    webSocket.abort();
                }
            }
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                String json = partial.toString();
                partial.setLength(0);
                incoming.add(new RawMessage(json, codec.decode(json)));
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            closeCodes.add(statusCode);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            // Erros de handshake/fechamento em teste são observados via closeCodes/timeouts
        }
    }
}
