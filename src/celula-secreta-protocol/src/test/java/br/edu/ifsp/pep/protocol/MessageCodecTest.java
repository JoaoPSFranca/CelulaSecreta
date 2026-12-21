package br.edu.ifsp.pep.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageCodecTest {

    private final MessageCodec codec = new MessageCodec();

    @Test
    void roundTripDeTodosOs27TiposDePayload() {
        NetEnvelope replayed1 = NetEnvelope.game("ABC234", 1, 0, "tokA",
                new NetPayload.AskQuestion(37, "Possui Ribossomo representado na carta?"));
        NetEnvelope replayed2 = NetEnvelope.game("ABC234", 2, 1, "tokB",
                new NetPayload.AnswerQuestion(37, true));

        ChallengeQuestion qDto = new ChallengeQuestion(
                3,
                "Qual organela modifica proteínas?",
                List.of("Complexo de Golgi", "Mitocôndria", "Ribossomo", "Lisossomo"),
                "Complexo de Golgi",
                2
        );
        ChallengeReviewItem reviewDto = new ChallengeReviewItem(
                3,
                "Qual organela modifica proteínas?",
                "Complexo de Golgi",
                "Complexo de Golgi",
                true,
                "O Complexo de Golgi processa e empacota proteínas."
        );

        List<NetPayload> payloads = List.of(
                // 15 controle
                new NetPayload.CreateRoom(),
                new NetPayload.RoomCreated("ABC234", "tokHost", "4.2.0", 300),
                new NetPayload.JoinRoom("ABC234"),
                new NetPayload.PeerJoined("GUEST", "ABC234", "tokGuest"),
                new NetPayload.RoomReady("HOST", "ABC234"),
                new NetPayload.ResumeRoom("ABC234", "tokHost", 2),
                new NetPayload.SessionResumed("ABC234", "HOST", 2, List.of(replayed1, replayed2)),
                new NetPayload.PeerReconnecting("GUEST", 45),
                new NetPayload.PeerReconnected("GUEST"),
                new NetPayload.PeerDisconnected("GUEST", "timeout"),
                new NetPayload.LeaveRoom("sair"),
                new NetPayload.Ping(123456789L),
                new NetPayload.Pong(123456790L),
                new NetPayload.StateResyncRequired("buffer cheio"),
                new NetPayload.ErrorPayload(ErrorCode.ROOM_FULL, "Sala cheia"),

                // 12 jogo (ChallengeQuestion e ChallengeReviewItem são sub-DTOs aninhados)
                new NetPayload.AskQuestion(6, "Possui Núcleo definido representado na carta?"),
                new NetPayload.AnswerQuestion(6, false),
                new NetPayload.GuessCard(12, 4),
                new NetPayload.GuessResult(true, 12, 12, 4),
                new NetPayload.ChallengeRequest(true),
                new NetPayload.ChallengeAccept(false),
                new NetPayload.ChallengeDecline(),
                new NetPayload.ChallengeCancel("desistiu da espera"),
                new NetPayload.ChallengeSetup(List.of(qDto), true),
                new NetPayload.ChallengeSubmit(List.of(3), List.of("Complexo de Golgi"), true, 12.5),
                new NetPayload.ChallengeOver("HOST", 8, 7, 45.2, 50.1, true, "Você venceu!", List.of(reviewDto)),
                new NetPayload.GameAborted("saiu da partida")
        );

        assertEquals(27, payloads.size());
        assertEquals(27, NetPayload.class.getPermittedSubclasses().length);

        long seq = 1;
        for (NetPayload payload : payloads) {
            NetEnvelope env = new NetEnvelope(
                    ProtocolConstants.PROTOCOL_VERSION,
                    ProtocolConstants.CONTENT_VERSION,
                    "ABC234",
                    seq++,
                    0,
                    "tok",
                    payload
            );
            String json = codec.encode(env);
            NetEnvelope decoded = codec.decode(json);
            assertEquals(env, decoded, "Round-trip falhou para " + payload.getClass().getSimpleName());
        }
    }

    @Test
    void deveRejeitarTipoDesconhecidoCampoExtraVersaoInvalidaEJsonMalformado() {
        String unknownKind = """
                {"v":1,"contentVersion":"4.2.0","roomCode":"ABC234","seq":1,"lastAckSeq":0,"resumeToken":"t","payload":{"kind":"HACK_PAYLOAD"}}
                """;
        ProtocolException ex1 = assertThrows(ProtocolException.class, () -> codec.decode(unknownKind));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex1.getCode());

        String extraField = """
                {"v":1,"contentVersion":"4.2.0","roomCode":"ABC234","seq":0,"lastAckSeq":0,"resumeToken":null,"payload":{"kind":"CREATE_ROOM"},"extra":123}
                """;
        ProtocolException ex2 = assertThrows(ProtocolException.class, () -> codec.decode(extraField));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex2.getCode());

        String extraPayloadField = """
                {"v":1,"contentVersion":"4.2.0","roomCode":"ABC234","seq":0,"lastAckSeq":0,"resumeToken":null,"payload":{"kind":"JOIN_ROOM","roomCode":"ABC234","evil":"x"}}
                """;
        ProtocolException ex3 = assertThrows(ProtocolException.class, () -> codec.decode(extraPayloadField));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex3.getCode());

        String wrongVersion = """
                {"v":99,"contentVersion":"4.2.0","roomCode":"ABC234","seq":0,"lastAckSeq":0,"resumeToken":null,"payload":{"kind":"CREATE_ROOM"}}
                """;
        ProtocolException ex4 = assertThrows(ProtocolException.class, () -> codec.decode(wrongVersion));
        assertEquals(ErrorCode.VERSION_MISMATCH, ex4.getCode());

        assertThrows(ProtocolException.class, () -> codec.decode(""));
        assertThrows(ProtocolException.class, () -> codec.decode("{malformado"));
    }

    @Test
    void deveRejeitarSubDtosAninhadosComoPayloadRaiz() {
        String looseQuestion = """
                {"v":1,"contentVersion":"4.2.0","roomCode":"ABC234","seq":1,"lastAckSeq":0,"resumeToken":"t","payload":{"kind":"CHALLENGE_QUESTION","id":1,"pergunta":"P?","opcoes":["A","B","C","D"],"topico":"T","dificuldade":1}}
                """;
        ProtocolException exQ = assertThrows(ProtocolException.class, () -> codec.decode(looseQuestion));
        assertEquals(ErrorCode.INVALID_PAYLOAD, exQ.getCode());

        String looseReview = """
                {"v":1,"contentVersion":"4.2.0","roomCode":"ABC234","seq":1,"lastAckSeq":0,"resumeToken":"t","payload":{"kind":"CHALLENGE_REVIEW_ITEM","questionId":1,"pergunta":"P?","alternativaMarcada":"A","respostaCorreta":"A","acertou":true,"explicacao":"Exp"}}
                """;
        ProtocolException exR = assertThrows(ProtocolException.class, () -> codec.decode(looseReview));
        assertEquals(ErrorCode.INVALID_PAYLOAD, exR.getCode());
    }

    @Test
    void deveRejeitarPayloadAcimaDe64Kb() {
        String hugeReason = "x".repeat(ProtocolConstants.MAX_PAYLOAD_BYTES + 100);
        NetEnvelope env = NetEnvelope.control("ABC234", 0, "tok", new NetPayload.LeaveRoom(hugeReason));
        ProtocolException encEx = assertThrows(ProtocolException.class, () -> codec.encode(env));
        assertEquals(ErrorCode.PAYLOAD_TOO_LARGE, encEx.getCode());

        String hugeJson = "{\"v\":1,\"payload\":{\"kind\":\"LEAVE_ROOM\",\"reason\":\"" + hugeReason + "\"}}";
        ProtocolException decEx = assertThrows(ProtocolException.class, () -> codec.decode(hugeJson));
        assertEquals(ErrorCode.PAYLOAD_TOO_LARGE, decEx.getCode());
    }

    @Test
    void challengeSetupVazioOuSemRespostaCorretaEInvariantes() {
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.ChallengeSetup(List.of(), true));
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.ChallengeSetup(null, false));
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.ChallengeSubmit(List.of(), List.of(), false, null));
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.ChallengeSubmit(List.of(1), List.of("A"), true, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> NetEnvelope.game("ABC234", 0, 0, "t", new NetPayload.GuessCard(1, 2)));
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.GuessCard(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new NetPayload.GuessCard(0, 2));

        // Garante que JSON de ChallengeSetup NÃO contém respostaCorreta nem explicacao
        ChallengeValidator validator = new ChallengeValidator();
        NetPayload.ChallengeSetup setup = validator.gerarSetup(5, null, true);
        String json = codec.encode(NetEnvelope.game("ABC234", 1, 0, "t", setup));
        assertFalse(json.contains("respostaCorreta"));
        assertFalse(json.contains("explicacao"));
        assertTrue(json.contains("CHALLENGE_SETUP"));
    }
}
