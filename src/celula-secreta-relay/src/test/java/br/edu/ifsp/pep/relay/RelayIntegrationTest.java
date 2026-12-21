package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ChallengeBank;
import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import br.edu.ifsp.pep.protocol.ChallengeValidator;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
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
    private HttpClient sharedHttpClient;

    @BeforeEach
    void setUp() {
        sharedHttpClient = HttpClient.newHttpClient();
    }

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
        if (sharedHttpClient != null) {
            sharedHttpClient.close();
            sharedHttpClient = null;
        }
    }

    private RelayServer startServer(RelayConfig config, boolean ephemeralHealth) throws Exception {
        RelayServer server = new RelayServer(config, ephemeralHealth);
        server.startAndAwait(Duration.ofSeconds(5));
        serversToStop.add(server);
        return server;
    }

    private RelayConfig baseConfig() {
        return configWith(500, Duration.ofSeconds(60), Duration.ofSeconds(5), 20, 50, 128);
    }

    private RelayConfig configWith(int maxRooms, Duration waitingTtl, Duration graceWindow,
                                   int maxMsgsPerSec, int maxCreatesPerMin, int ringBufferSize) {
        return new RelayConfig(
                "127.0.0.1", 0, 0, "/ws", maxRooms,
                waitingTtl, Duration.ofMinutes(5), graceWindow,
                ProtocolConstants.MAX_PAYLOAD_BYTES, maxMsgsPerSec, maxCreatesPerMin, ringBufferSize
        );
    }

    private TestWsClient connect(int port, String path) throws Exception {
        TestWsClient client = new TestWsClient(sharedHttpClient, codec);
        client.connect("ws://127.0.0.1:" + port + path);
        clientsToClose.add(client);
        return client;
    }

    private RoomPair createAndJoin(RelayServer server) throws Exception {
        TestWsClient host = connect(server.getActualPort(), "/ws");
        host.send(NetEnvelope.control(null, 0, null, new NetPayload.CreateRoom()));
        NetPayload.RoomCreated created = assertInstanceOf(NetPayload.RoomCreated.class, host.awaitNext().payload());
        assertEquals(ProtocolConstants.ROOM_CODE_LENGTH, created.roomCode().length());
        assertEquals(ProtocolConstants.CONTENT_VERSION, created.contentVersion());
        assertTrue(RoomCodeGenerator.isValidRoomCode(created.roomCode()));

        TestWsClient guest = connect(server.getActualPort(), "/ws");
        guest.send(NetEnvelope.control(created.roomCode(), 0, null, new NetPayload.JoinRoom(created.roomCode())));

        NetPayload.PeerJoined joined = assertInstanceOf(NetPayload.PeerJoined.class, guest.awaitNext().payload());
        assertEquals("GUEST", joined.role());
        assertNotEquals(created.resumeToken(), joined.resumeToken());

        NetPayload.RoomReady hostReady = assertInstanceOf(NetPayload.RoomReady.class, host.awaitNext().payload());
        NetPayload.RoomReady guestReady = assertInstanceOf(NetPayload.RoomReady.class, guest.awaitNext().payload());
        assertEquals(hostReady.startingRole(), guestReady.startingRole());

        return new RoomPair(created.roomCode(), host, created.resumeToken(), guest, joined.resumeToken(), hostReady.startingRole());
    }

    private void finishPhase1(RoomPair pair) throws Exception {
        PeerEndpoint first = pair.starter();
        PeerEndpoint second = pair.otherOf(first);

        first.sendGame(new NetPayload.GuessCard(5, 3));
        assertInstanceOf(NetPayload.GuessCard.class, second.client.awaitNext().payload());
        second.sendGame(new NetPayload.GuessResult(true, 5, 5, 3));
        assertInstanceOf(NetPayload.GuessResult.class, first.client.awaitNext().payload());
    }

    @Test
    void createJoinFullPhase1FlowAndTurnValidation() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);
        PeerEndpoint first = pair.starter();
        PeerEndpoint second = pair.otherOf(first);

        // Peer fora de turno não pode perguntar nem palpitar
        second.sendGame(new NetPayload.AskQuestion(1, "Fora da vez?"));
        assertEquals(ErrorCode.INVALID_STATE, assertInstanceOf(NetPayload.ErrorPayload.class, second.client.awaitNext().payload()).code());

        // Turno 1: first pergunta -> second tenta perguntar antes de responder -> erro -> second responde
        first.sendGame(new NetPayload.AskQuestion(1, "É um organismo Eucarionte?"));
        NetEnvelope askReceived = second.client.awaitNext();
        assertNull(askReceived.resumeToken(), "Token nunca deve vazar para o peer");
        assertEquals(1L, askReceived.seq());
        assertEquals(1, assertInstanceOf(NetPayload.AskQuestion.class, askReceived.payload()).perguntaId());

        first.sendGame(new NetPayload.GuessCard(7, 2));
        assertEquals(ErrorCode.INVALID_STATE, assertInstanceOf(NetPayload.ErrorPayload.class, first.client.awaitNext().payload()).code());

        second.sendGame(new NetPayload.AnswerQuestion(1, true));
        NetEnvelope answerReceived = first.client.awaitNext();
        assertNull(answerReceived.resumeToken());
        assertTrue(assertInstanceOf(NetPayload.AnswerQuestion.class, answerReceived.payload()).resposta());

        // Após resposta, turno passa para second; first fora de turno é rejeitado
        first.sendGame(new NetPayload.GuessCard(7, 2));
        assertEquals(ErrorCode.INVALID_STATE, assertInstanceOf(NetPayload.ErrorPayload.class, first.client.awaitNext().payload()).code());

        second.sendGame(new NetPayload.GuessCard(7, 2));
        NetEnvelope guessReceived = first.client.awaitNext();
        NetPayload.GuessCard receivedGuess = assertInstanceOf(NetPayload.GuessCard.class, guessReceived.payload());
        assertEquals(7, receivedGuess.guessedCartaId());
        assertEquals(2, receivedGuess.guesserSecretCartaId());

        first.sendGame(new NetPayload.GuessResult(true, 7, 7, 2));
        NetPayload.GuessResult result = assertInstanceOf(NetPayload.GuessResult.class, second.client.awaitNext().payload());
        assertTrue(result.acertou());
        assertEquals(7, result.defenderSecretCartaId());
        assertEquals(RoomSession.Phase.PHASE1_FINISHED, server.getRegistry().get(pair.roomCode).getPhase());
    }

    @Test
    void errorCodesRoomNotFoundRoomFullVersionMismatchBinaryAndInvalidPath() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);

        TestWsClient third = connect(server.getActualPort(), "/ws");
        third.send(NetEnvelope.control("ZZZZZZ", 0, null, new NetPayload.JoinRoom("ZZZZZZ")));
        assertEquals(ErrorCode.ROOM_NOT_FOUND, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        third.send(NetEnvelope.control(pair.roomCode, 0, null, new NetPayload.JoinRoom(pair.roomCode)));
        assertEquals(ErrorCode.ROOM_FULL, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        third.sendRaw("{\"v\":99,\"contentVersion\":\"4.2.0\",\"roomCode\":null,\"seq\":0,\"lastAckSeq\":0,\"resumeToken\":null,\"payload\":{\"kind\":\"PING\",\"timestampMs\":1}}");
        assertEquals(ErrorCode.VERSION_MISMATCH, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        third.sendRaw("{\"v\":1,\"contentVersion\":\"0.0.1\",\"roomCode\":null,\"seq\":0,\"lastAckSeq\":0,\"resumeToken\":null,\"payload\":{\"kind\":\"PING\",\"timestampMs\":1}}");
        assertEquals(ErrorCode.VERSION_MISMATCH, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        third.send(NetEnvelope.control(pair.roomCode, 0, "token-falso", new NetPayload.ResumeRoom(pair.roomCode, "token-falso", 0)));
        assertEquals(ErrorCode.INVALID_TOKEN, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        // Frame binário deve retornar INVALID_PAYLOAD
        third.sendBinary(new byte[]{1, 2, 3, 4});
        assertEquals(ErrorCode.INVALID_PAYLOAD, assertInstanceOf(NetPayload.ErrorPayload.class, third.awaitNext().payload()).code());

        TestWsClient wrongPath = connect(server.getActualPort(), "/other");
        assertEquals(1008, wrongPath.awaitCloseCode(3, TimeUnit.SECONDS));
    }

    @Test
    void challengeTieBreakDiscardsStaleHostAcceptAndEnforcesNoAnswerLeak() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);
        finishPhase1(pair);
        PeerEndpoint host = pair.hostEnd();
        PeerEndpoint guest = pair.guestEnd();

        // GUEST pede primeiro (false); HOST pede simultaneamente (true) -> HOST vence
        guest.sendGame(new NetPayload.ChallengeRequest(false));
        assertFalse(assertInstanceOf(NetPayload.ChallengeRequest.class, host.client.awaitNext().payload()).cronometrado());

        host.sendGame(new NetPayload.ChallengeRequest(true));
        assertTrue(assertInstanceOf(NetPayload.ChallengeRequest.class, guest.client.awaitNext().payload()).cronometrado());

        // Aceite tardio do HOST relativo ao pedido antigo do GUEST deve ser descartado silenciosamente
        host.sendGame(new NetPayload.ChallengeAccept(false));
        assertNull(host.client.poll(120, TimeUnit.MILLISECONDS), "Aceite tardio do HOST não deve gerar erro");
        assertNull(guest.client.poll(50, TimeUnit.MILLISECONDS), "Aceite tardio do HOST não deve iniciar setup");

        // GUEST tenta aceitar com modo divergente -> INVALID_STATE
        guest.sendGame(new NetPayload.ChallengeAccept(false));
        assertEquals(ErrorCode.INVALID_STATE, assertInstanceOf(NetPayload.ErrorPayload.class, guest.client.awaitNext().payload()).code());

        // GUEST aceita corretamente com true
        guest.sendGame(new NetPayload.ChallengeAccept(true));
        RawMessage hostSetupRaw = host.client.awaitNextRaw();
        RawMessage guestSetupRaw = guest.client.awaitNextRaw();
        assertFalse(hostSetupRaw.json().contains("respostaCorreta"));
        assertFalse(hostSetupRaw.json().contains("explicacao"));
        assertFalse(guestSetupRaw.json().contains("respostaCorreta"));
        assertFalse(guestSetupRaw.json().contains("explicacao"));

        NetPayload.ChallengeSetup setup = assertInstanceOf(NetPayload.ChallengeSetup.class, hostSetupRaw.envelope().payload());
        assertTrue(setup.cronometrado());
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

        // Submissão com opção forjada é rejeitada
        List<String> forged = new ArrayList<>(hostCorrect);
        forged.set(0, "OPCAO_FORJADA");
        host.sendGame(new NetPayload.ChallengeSubmit(ids, forged, true, 1.0));
        assertEquals(ErrorCode.INVALID_PAYLOAD, assertInstanceOf(NetPayload.ErrorPayload.class, host.client.awaitNext().payload()).code());

        Thread.sleep(60);
        host.sendGame(new NetPayload.ChallengeSubmit(ids, hostCorrect, true, 0.001));
        assertNull(host.client.poll(120, TimeUnit.MILLISECONDS));
        assertNull(guest.client.poll(50, TimeUnit.MILLISECONDS));

        // Submissão duplicada do HOST é rejeitada
        host.sendGame(new NetPayload.ChallengeSubmit(ids, hostCorrect, true, 0.001));
        assertEquals(ErrorCode.INVALID_STATE, assertInstanceOf(NetPayload.ErrorPayload.class, host.client.awaitNext().payload()).code());

        guest.sendGame(new NetPayload.ChallengeSubmit(ids, guestWrong, true, 0.001));
        NetPayload.ChallengeOver hostOver = assertInstanceOf(NetPayload.ChallengeOver.class, host.client.awaitNext().payload());
        NetPayload.ChallengeOver guestOver = assertInstanceOf(NetPayload.ChallengeOver.class, guest.client.awaitNext().payload());
        assertEquals("HOST", hostOver.vencedorRole());
        assertEquals("HOST", guestOver.vencedorRole());
        assertEquals(10, hostOver.meuAcertos());
        assertEquals(0, hostOver.oponenteAcertos());
        assertTrue(hostOver.meuTempoSegundos() >= 0.04);
        assertTrue(guestOver.meuTempoSegundos() >= hostOver.meuTempoSegundos());
        assertTrue(hostOver.revisao().stream().allMatch(r -> r.acertou() && !r.explicacao().isBlank()));
        assertTrue(guestOver.revisao().stream().noneMatch(ChallengeReviewItem::acertou));
    }

    @Test
    void challengeHostFirstTieBreakDeclineCancelActiveAndUntimedMode() throws Exception {
        RelayServer server = startServer(baseConfig(), false);
        RoomPair pair = createAndJoin(server);
        finishPhase1(pair);
        PeerEndpoint host = pair.hostEnd();
        PeerEndpoint guest = pair.guestEnd();

        // HOST pede primeiro, GUEST pede simultaneamente -> GUEST é ignorado
        host.sendGame(new NetPayload.ChallengeRequest(false));
        assertFalse(assertInstanceOf(NetPayload.ChallengeRequest.class, guest.client.awaitNext().payload()).cronometrado());
        guest.sendGame(new NetPayload.ChallengeRequest(true));
        assertNull(host.client.poll(100, TimeUnit.MILLISECONDS), "Pedido simultâneo do GUEST não deve sobrepor o HOST");

        // GUEST recusa -> volta a PHASE1_FINISHED
        guest.sendGame(new NetPayload.ChallengeDecline());
        assertInstanceOf(NetPayload.ChallengeDecline.class, host.client.awaitNext().payload());
        assertEquals(RoomSession.Phase.PHASE1_FINISHED, server.getRegistry().get(pair.roomCode).getPhase());

        // Inicia desafio sem cronômetro e cancela em CHALLENGE_ACTIVE
        host.sendGame(new NetPayload.ChallengeRequest(false));
        assertInstanceOf(NetPayload.ChallengeRequest.class, guest.client.awaitNext().payload());
        guest.sendGame(new NetPayload.ChallengeAccept(false));
        assertInstanceOf(NetPayload.ChallengeSetup.class, host.client.awaitNext().payload());
        assertInstanceOf(NetPayload.ChallengeSetup.class, guest.client.awaitNext().payload());
        assertEquals(RoomSession.Phase.CHALLENGE_ACTIVE, server.getRegistry().get(pair.roomCode).getPhase());

        guest.sendGame(new NetPayload.ChallengeCancel("Preciso pausar"));
        assertEquals("Preciso pausar", assertInstanceOf(NetPayload.ChallengeCancel.class, host.client.awaitNext().payload()).motivo());
        assertEquals(RoomSession.Phase.PHASE1_FINISHED, server.getRegistry().get(pair.roomCode).getPhase());

        // Reinicia sem cronômetro e conclui empatado (sem tempo)
        host.sendGame(new NetPayload.ChallengeRequest(false));
        assertInstanceOf(NetPayload.ChallengeRequest.class, guest.client.awaitNext().payload());
        guest.sendGame(new NetPayload.ChallengeAccept(false));
        NetPayload.ChallengeSetup setup = assertInstanceOf(NetPayload.ChallengeSetup.class, host.client.awaitNext().payload());
        assertInstanceOf(NetPayload.ChallengeSetup.class, guest.client.awaitNext().payload());
        assertFalse(setup.cronometrado());

        List<Integer> ids = setup.questoes().stream().map(ChallengeQuestion::id).toList();
        List<String> gabaritos = ids.stream().map(id -> ChallengeBank.buscarPorId(id).orElseThrow().respostaCorreta()).toList();
        host.sendGame(new NetPayload.ChallengeSubmit(ids, gabaritos, false, null));
        guest.sendGame(new NetPayload.ChallengeSubmit(ids, gabaritos, false, null));
        NetPayload.ChallengeOver hostOver = assertInstanceOf(NetPayload.ChallengeOver.class, host.client.awaitNext().payload());
        NetPayload.ChallengeOver guestOver = assertInstanceOf(NetPayload.ChallengeOver.class, guest.client.awaitNext().payload());
        assertEquals(ChallengeValidator.EMPATE, hostOver.vencedorRole());
        assertEquals(ChallengeValidator.EMPATE, guestOver.vencedorRole());
        assertFalse(hostOver.cronometrado());
        assertNull(hostOver.meuTempoSegundos());
        assertNull(hostOver.oponenteTempoSegundos());
    }

    @Test
    void abruptDisconnectResumeWithoutDuplicationAndResyncOnOverflow() throws Exception {
        RelayServer server = startServer(configWith(500, Duration.ofSeconds(60), Duration.ofSeconds(5), 20, 50, 2), false);
        RoomPair pair = createAndJoin(server);
        PeerEndpoint first = pair.starter();
        PeerEndpoint second = pair.otherOf(first);

        // first pergunta seq=1 -> second cai -> first envia nada extra; reconexão normal com replay
        first.sendGame(new NetPayload.AskQuestion(1, "É Eucarionte?"));
        NetEnvelope receivedAsk = second.client.awaitNext();
        second.client.closeQuietly();
        assertEquals(second.role, assertInstanceOf(NetPayload.PeerReconnecting.class, first.client.awaitNext().payload()).role());

        // first tenta enviar duplicata seq=1 (idempotente: não entrega nada nem incrementa seq)
        first.client.send(NetEnvelope.game(pair.roomCode, 1, 0, first.token,
                new NetPayload.AskQuestion(1, "Duplicata")));
        first.client.send(NetEnvelope.control(pair.roomCode, 0, first.token, new NetPayload.Ping(122L)));
        assertInstanceOf(NetPayload.Pong.class, first.client.awaitNext().payload());
        second.client = connect(server.getActualPort(), "/ws");
        second.client.send(NetEnvelope.control(pair.roomCode, 0, second.token,
                new NetPayload.ResumeRoom(pair.roomCode, second.token, receivedAsk.seq())));
        NetPayload.SessionResumed resumed = assertInstanceOf(NetPayload.SessionResumed.class, second.client.awaitNext().payload());
        assertEquals(second.role, resumed.role());
        assertEquals(0, resumed.replayedEvents().size());
        assertEquals(second.role, assertInstanceOf(NetPayload.PeerReconnected.class, first.client.awaitNext().payload()).role());

        // Causar overflow do ringBufferSize=2 enquanto second está offline
        second.sendGame(new NetPayload.AnswerQuestion(1, true));
        assertInstanceOf(NetPayload.AnswerQuestion.class, first.client.awaitNext().payload());
        // Agora é a vez de second: concluir Fase 1 para usar eventos de Fase 2 no overflow
        second.sendGame(new NetPayload.GuessCard(5, 3));
        assertInstanceOf(NetPayload.GuessCard.class, first.client.awaitNext().payload());
        first.sendGame(new NetPayload.GuessResult(true, 5, 5, 3));
        NetEnvelope receivedGuessResult = second.client.awaitNext();
        assertInstanceOf(NetPayload.GuessResult.class, receivedGuessResult.payload());

        // second desconecta; first gera 3 eventos para second (excede ringBufferSize=2)
        second.client.closeQuietly();
        assertEquals(second.role, assertInstanceOf(NetPayload.PeerReconnecting.class, first.client.awaitNext().payload()).role());
        first.sendGame(new NetPayload.ChallengeRequest(true));
        first.sendGame(new NetPayload.ChallengeCancel("1"));
        first.sendGame(new NetPayload.ChallengeRequest(false));
        // Ping/Pong garante que o servidor já processou os 3 eventos de first antes do ResumeRoom
        first.client.send(NetEnvelope.control(pair.roomCode, 0, first.token, new NetPayload.Ping(123L)));
        assertInstanceOf(NetPayload.Pong.class, first.client.awaitNext().payload());

        second.client = connect(server.getActualPort(), "/ws");
        second.client.send(NetEnvelope.control(pair.roomCode, 0, second.token,
                new NetPayload.ResumeRoom(pair.roomCode, second.token, receivedGuessResult.seq())));
        assertInstanceOf(NetPayload.StateResyncRequired.class, second.client.awaitNext().payload());
    }

    @Test
    void leaveRoomGraceExpirationAndGameAborted() throws Exception {
        RelayServer server = startServer(configWith(500, Duration.ofSeconds(30), Duration.ofMillis(300), 20, 50, 128), false);

        // LeaveRoom
        RoomPair leavePair = createAndJoin(server);
        leavePair.host.send(NetEnvelope.control(leavePair.roomCode, 0, leavePair.hostToken, new NetPayload.LeaveRoom("Saindo")));
        NetPayload.PeerDisconnected left = assertInstanceOf(NetPayload.PeerDisconnected.class, leavePair.guest.awaitNext().payload());
        assertEquals("HOST", left.role());
        assertNull(server.getRegistry().get(leavePair.roomCode));

        // GameAborted
        RoomPair abortPair = createAndJoin(server);
        abortPair.hostEnd().sendGame(new NetPayload.GameAborted("Saiu"));
        assertEquals("Saiu", assertInstanceOf(NetPayload.GameAborted.class, abortPair.guest.awaitNext().payload()).motivo());
        assertNull(server.getRegistry().get(abortPair.roomCode));

        // Grace expiration
        RoomPair gracePair = createAndJoin(server);
        gracePair.guest.closeQuietly();
        assertInstanceOf(NetPayload.PeerReconnecting.class, gracePair.host.awaitNext().payload());
        assertEquals("GUEST", assertInstanceOf(NetPayload.PeerDisconnected.class,
                gracePair.host.awaitNext(2, TimeUnit.SECONDS).payload()).role());
        assertNull(server.getRegistry().get(gracePair.roomCode));
    }

    @Test
    void evictExpiredRoomsMaxRoomsAndCreateRateLimit() throws Exception {
        RelayServer server = startServer(configWith(1, Duration.ofMillis(120), Duration.ofSeconds(5), 20, 2, 128), false);
        TestWsClient c1 = connect(server.getActualPort(), "/ws");
        c1.send(NetEnvelope.control(null, 0, null, new NetPayload.CreateRoom()));
        NetPayload.RoomCreated created = assertInstanceOf(NetPayload.RoomCreated.class, c1.awaitNext().payload());

        // maxRooms = 1 -> segunda criação falha com RATE_LIMITED
        TestWsClient c2 = connect(server.getActualPort(), "/ws");
        c2.send(NetEnvelope.control(null, 0, null, new NetPayload.CreateRoom()));
        assertEquals(ErrorCode.RATE_LIMITED, assertInstanceOf(NetPayload.ErrorPayload.class, c2.awaitNext().payload()).code());

        // Após waitingTtl, evictExpiredRooms fecha a sala e notifica o HOST
        Thread.sleep(160);
        server.getRegistry().evictExpiredRooms();
        assertEquals("SERVER", assertInstanceOf(NetPayload.PeerDisconnected.class, c1.awaitNext().payload()).role());
        assertNull(server.getRegistry().get(created.roomCode()));

        // Rate limit de criação por IP (maxCreatesPerMinutePerIp = 2; c1 e c2 já consumiram 2)
        TestWsClient c3 = connect(server.getActualPort(), "/ws");
        c3.send(NetEnvelope.control(null, 0, null, new NetPayload.CreateRoom()));
        assertEquals(ErrorCode.RATE_LIMITED, assertInstanceOf(NetPayload.ErrorPayload.class, c3.awaitNext().payload()).code());
    }

    @Test
    void payloadTooLargeAndMessageRateLimit() throws Exception {
        RelayServer server = startServer(configWith(500, Duration.ofSeconds(30), Duration.ofSeconds(5), 5, 50, 128), false);
        TestWsClient client = connect(server.getActualPort(), "/ws");

        String oversized = "{\"x\":\"" + "A".repeat(ProtocolConstants.MAX_PAYLOAD_BYTES + 100) + "\"}";
        client.sendRaw(oversized);
        assertEquals(ErrorCode.PAYLOAD_TOO_LARGE, assertInstanceOf(NetPayload.ErrorPayload.class, client.awaitNext().payload()).code());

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
        assertTrue(sawRateLimited);
    }

    @Test
    void healthzEndpointReturnsOkAndRoomCount() throws Exception {
        RelayServer server = startServer(baseConfig(), true);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + server.getActualHealthPort() + "/healthz"))
                .GET()
                .build();
        HttpResponse<String> resp = sharedHttpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        assertEquals("{\"status\":\"ok\",\"rooms\":0}", resp.body());

        createAndJoin(server);
        HttpResponse<String> respWithRoom = sharedHttpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respWithRoom.statusCode());
        assertEquals("{\"status\":\"ok\",\"rooms\":1}", respWithRoom.body());
    }

    private static final class PeerEndpoint {
        final String roomCode;
        final String role;
        final String token;
        TestWsClient client;
        long seq = 1L;

        PeerEndpoint(String roomCode, String role, String token, TestWsClient client) {
            this.roomCode = roomCode;
            this.role = role;
            this.token = token;
            this.client = client;
        }

        void sendGame(NetPayload payload) {
            client.send(NetEnvelope.game(roomCode, seq++, 0, token, payload));
        }
    }

    private static final class RoomPair {
        final String roomCode;
        final TestWsClient host;
        final String hostToken;
        final TestWsClient guest;
        final String guestToken;
        final String startingRole;
        private final PeerEndpoint hostEndpoint;
        private final PeerEndpoint guestEndpoint;

        RoomPair(String roomCode, TestWsClient host, String hostToken, TestWsClient guest, String guestToken, String startingRole) {
            this.roomCode = roomCode;
            this.host = host;
            this.hostToken = hostToken;
            this.guest = guest;
            this.guestToken = guestToken;
            this.startingRole = startingRole;
            this.hostEndpoint = new PeerEndpoint(roomCode, RoomSession.ROLE_HOST, hostToken, host);
            this.guestEndpoint = new PeerEndpoint(roomCode, RoomSession.ROLE_GUEST, guestToken, guest);
        }

        PeerEndpoint hostEnd() { return hostEndpoint; }
        PeerEndpoint guestEnd() { return guestEndpoint; }
        PeerEndpoint starter() { return RoomSession.ROLE_HOST.equals(startingRole) ? hostEndpoint : guestEndpoint; }
        PeerEndpoint otherOf(PeerEndpoint p) { return p == hostEndpoint ? guestEndpoint : hostEndpoint; }
    }

    private record RawMessage(String json, NetEnvelope envelope) {}

    private static final class TestWsClient implements WebSocket.Listener {
        private final HttpClient httpClient;
        private final MessageCodec codec;
        private final BlockingQueue<RawMessage> incoming = new LinkedBlockingQueue<>();
        private final BlockingQueue<Integer> closeCodes = new LinkedBlockingQueue<>();
        private final StringBuilder partial = new StringBuilder();
        private WebSocket webSocket;

        TestWsClient(HttpClient httpClient, MessageCodec codec) {
            this.httpClient = httpClient;
            this.codec = codec;
        }

        void connect(String uri) throws Exception {
            this.webSocket = httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create(uri), this)
                    .get(5, TimeUnit.SECONDS);
        }

        void send(NetEnvelope envelope) { sendRaw(codec.encode(envelope)); }
        void sendRaw(String text) { webSocket.sendText(text, true).join(); }
        void sendBinary(byte[] bytes) { webSocket.sendBinary(ByteBuffer.wrap(bytes), true).join(); }
        NetEnvelope awaitNext() throws InterruptedException { return awaitNextRaw().envelope(); }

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
        public void onOpen(WebSocket webSocket) { webSocket.request(1); }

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
        }
    }
}
