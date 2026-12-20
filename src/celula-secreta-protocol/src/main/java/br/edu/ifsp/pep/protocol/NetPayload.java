package br.edu.ifsp.pep.protocol;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * Hierarquia fechada de payloads JSON do protocolo Célula Secreta.
 * Nunca usar {@code enableDefaultTyping()} — todos os tipos válidos são declarados explicitamente abaixo.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
@JsonSubTypes({
        // Controle
        @JsonSubTypes.Type(value = NetPayload.CreateRoom.class, name = "CREATE_ROOM"),
        @JsonSubTypes.Type(value = NetPayload.RoomCreated.class, name = "ROOM_CREATED"),
        @JsonSubTypes.Type(value = NetPayload.JoinRoom.class, name = "JOIN_ROOM"),
        @JsonSubTypes.Type(value = NetPayload.PeerJoined.class, name = "PEER_JOINED"),
        @JsonSubTypes.Type(value = NetPayload.RoomReady.class, name = "ROOM_READY"),
        @JsonSubTypes.Type(value = NetPayload.ResumeRoom.class, name = "RESUME_ROOM"),
        @JsonSubTypes.Type(value = NetPayload.SessionResumed.class, name = "SESSION_RESUMED"),
        @JsonSubTypes.Type(value = NetPayload.PeerReconnecting.class, name = "PEER_RECONNECTING"),
        @JsonSubTypes.Type(value = NetPayload.PeerReconnected.class, name = "PEER_RECONNECTED"),
        @JsonSubTypes.Type(value = NetPayload.PeerDisconnected.class, name = "PEER_DISCONNECTED"),
        @JsonSubTypes.Type(value = NetPayload.LeaveRoom.class, name = "LEAVE_ROOM"),
        @JsonSubTypes.Type(value = NetPayload.Ping.class, name = "PING"),
        @JsonSubTypes.Type(value = NetPayload.Pong.class, name = "PONG"),
        @JsonSubTypes.Type(value = NetPayload.StateResyncRequired.class, name = "STATE_RESYNC_REQUIRED"),
        @JsonSubTypes.Type(value = NetPayload.ErrorPayload.class, name = "ERROR"),

        // Jogo
        @JsonSubTypes.Type(value = NetPayload.AskQuestion.class, name = "ASK_QUESTION"),
        @JsonSubTypes.Type(value = NetPayload.AnswerQuestion.class, name = "ANSWER_QUESTION"),
        @JsonSubTypes.Type(value = NetPayload.GuessCard.class, name = "GUESS_CARD"),
        @JsonSubTypes.Type(value = NetPayload.GuessResult.class, name = "GUESS_RESULT"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeRequest.class, name = "CHALLENGE_REQUEST"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeAccept.class, name = "CHALLENGE_ACCEPT"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeDecline.class, name = "CHALLENGE_DECLINE"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeCancel.class, name = "CHALLENGE_CANCEL"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeQuestionDto.class, name = "CHALLENGE_QUESTION"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeSetup.class, name = "CHALLENGE_SETUP"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeSubmit.class, name = "CHALLENGE_SUBMIT"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeReviewItemDto.class, name = "CHALLENGE_REVIEW_ITEM"),
        @JsonSubTypes.Type(value = NetPayload.ChallengeOver.class, name = "CHALLENGE_OVER"),
        @JsonSubTypes.Type(value = NetPayload.GameAborted.class, name = "GAME_ABORTED")
})
public sealed interface NetPayload permits
        NetPayload.CreateRoom,
        NetPayload.RoomCreated,
        NetPayload.JoinRoom,
        NetPayload.PeerJoined,
        NetPayload.RoomReady,
        NetPayload.ResumeRoom,
        NetPayload.SessionResumed,
        NetPayload.PeerReconnecting,
        NetPayload.PeerReconnected,
        NetPayload.PeerDisconnected,
        NetPayload.LeaveRoom,
        NetPayload.Ping,
        NetPayload.Pong,
        NetPayload.StateResyncRequired,
        NetPayload.ErrorPayload,
        NetPayload.AskQuestion,
        NetPayload.AnswerQuestion,
        NetPayload.GuessCard,
        NetPayload.GuessResult,
        NetPayload.ChallengeRequest,
        NetPayload.ChallengeAccept,
        NetPayload.ChallengeDecline,
        NetPayload.ChallengeCancel,
        NetPayload.ChallengeQuestionDto,
        NetPayload.ChallengeSetup,
        NetPayload.ChallengeSubmit,
        NetPayload.ChallengeReviewItemDto,
        NetPayload.ChallengeOver,
        NetPayload.GameAborted {

    // ================= CONTROLE =================

    record CreateRoom() implements NetPayload {}

    record RoomCreated(String roomCode, String resumeToken, String contentVersion, int ttlSeconds) implements NetPayload {
        public RoomCreated {
            requireNonBlank(roomCode, "roomCode");
            requireNonBlank(resumeToken, "resumeToken");
            requireNonBlank(contentVersion, "contentVersion");
            if (ttlSeconds <= 0) {
                throw new IllegalArgumentException("ttlSeconds deve ser > 0.");
            }
        }
    }

    record JoinRoom(String roomCode) implements NetPayload {
        public JoinRoom {
            requireNonBlank(roomCode, "roomCode");
        }
    }

    record PeerJoined(String role, String roomCode, String resumeToken) implements NetPayload {
        public PeerJoined {
            requireNonBlank(role, "role");
            requireNonBlank(roomCode, "roomCode");
            requireNonBlank(resumeToken, "resumeToken");
        }
    }

    record RoomReady(String startingRole, String roomCode) implements NetPayload {
        public RoomReady {
            requireNonBlank(startingRole, "startingRole");
            requireNonBlank(roomCode, "roomCode");
        }
    }

    record ResumeRoom(String roomCode, String resumeToken, long lastReceivedSeq) implements NetPayload {
        public ResumeRoom {
            requireNonBlank(roomCode, "roomCode");
            requireNonBlank(resumeToken, "resumeToken");
            if (lastReceivedSeq < 0) {
                throw new IllegalArgumentException("lastReceivedSeq deve ser >= 0.");
            }
        }
    }

    record SessionResumed(String roomCode, String role, long lastServerAckSeq, List<NetEnvelope> replayedEvents) implements NetPayload {
        public SessionResumed {
            requireNonBlank(roomCode, "roomCode");
            requireNonBlank(role, "role");
            if (lastServerAckSeq < 0) {
                throw new IllegalArgumentException("lastServerAckSeq deve ser >= 0.");
            }
            replayedEvents = replayedEvents == null ? List.of() : List.copyOf(replayedEvents);
        }
    }

    record PeerReconnecting(String role, int graceSeconds) implements NetPayload {
        public PeerReconnecting {
            requireNonBlank(role, "role");
            if (graceSeconds < 0) {
                throw new IllegalArgumentException("graceSeconds deve ser >= 0.");
            }
        }
    }

    record PeerReconnected(String role) implements NetPayload {
        public PeerReconnected {
            requireNonBlank(role, "role");
        }
    }

    record PeerDisconnected(String role, String reason) implements NetPayload {
        public PeerDisconnected {
            requireNonBlank(role, "role");
            reason = reason == null ? "" : reason;
        }
    }

    record LeaveRoom(String reason) implements NetPayload {
        public LeaveRoom {
            reason = reason == null ? "" : reason;
        }
    }

    record Ping(long timestampMs) implements NetPayload {}

    record Pong(long timestampMs) implements NetPayload {}

    record StateResyncRequired(String reason) implements NetPayload {
        public StateResyncRequired {
            reason = reason == null ? "" : reason;
        }
    }

    record ErrorPayload(ErrorCode code, String message) implements NetPayload {
        public ErrorPayload {
            if (code == null) {
                throw new IllegalArgumentException("code não pode ser nulo.");
            }
            message = message == null ? "" : message;
        }
    }

    // ================= JOGO =================

    record AskQuestion(int perguntaId, String perguntaTexto) implements NetPayload {
        public AskQuestion {
            if (perguntaId <= 0) {
                throw new IllegalArgumentException("perguntaId deve ser > 0.");
            }
            requireNonBlank(perguntaTexto, "perguntaTexto");
        }
    }

    record AnswerQuestion(int perguntaId, boolean resposta) implements NetPayload {
        public AnswerQuestion {
            if (perguntaId <= 0) {
                throw new IllegalArgumentException("perguntaId deve ser > 0.");
            }
        }
    }

    record GuessCard(int guessedCartaId, int guesserSecretCartaId) implements NetPayload {
        public GuessCard {
            if (guessedCartaId <= 0 || guesserSecretCartaId <= 0) {
                throw new IllegalArgumentException("guessedCartaId e guesserSecretCartaId devem ser > 0.");
            }
        }
    }

    record GuessResult(boolean acertou, int guessedCartaId, int defenderSecretCartaId, int guesserSecretCartaId) implements NetPayload {
        public GuessResult {
            if (guessedCartaId <= 0 || defenderSecretCartaId <= 0 || guesserSecretCartaId <= 0) {
                throw new IllegalArgumentException("IDs de cartas em GuessResult devem ser > 0.");
            }
        }
    }

    record ChallengeRequest(boolean cronometrado) implements NetPayload {}

    record ChallengeAccept(boolean cronometrado) implements NetPayload {}

    record ChallengeDecline() implements NetPayload {}

    record ChallengeCancel(String motivo) implements NetPayload {
        public ChallengeCancel {
            motivo = motivo == null ? "" : motivo;
        }
    }

    record ChallengeQuestionDto(int id, String pergunta, List<String> opcoes, String topico, int dificuldade) implements NetPayload {
        public ChallengeQuestionDto {
            if (id <= 0) {
                throw new IllegalArgumentException("id deve ser > 0.");
            }
            requireNonBlank(pergunta, "pergunta");
            if (opcoes == null) {
                throw new IllegalArgumentException("opcoes não pode ser nula.");
            }
            opcoes = List.copyOf(opcoes);
            if (opcoes.size() != 4 || new HashSet<>(opcoes).size() != 4
                    || opcoes.stream().anyMatch(o -> o == null || o.isBlank())) {
                throw new IllegalArgumentException("opcoes deve conter exatamente 4 strings distintas e não vazias.");
            }
            requireNonBlank(topico, "topico");
            if (dificuldade < 1 || dificuldade > 3) {
                throw new IllegalArgumentException("dificuldade deve estar entre 1 e 3.");
            }
        }
    }

    record ChallengeSetup(List<ChallengeQuestionDto> questoes, boolean cronometrado) implements NetPayload {
        public ChallengeSetup {
            if (questoes == null || questoes.isEmpty()) {
                throw new IllegalArgumentException("questoes em ChallengeSetup não pode ser nula ou vazia.");
            }
            questoes = List.copyOf(questoes);
        }
    }

    record ChallengeSubmit(
            List<Integer> questionIds,
            List<String> respostasEscolhidas,
            boolean cronometrado,
            Double tempoTotalSegundos
    ) implements NetPayload {
        public ChallengeSubmit {
            if (questionIds == null || respostasEscolhidas == null) {
                throw new IllegalArgumentException("questionIds e respostasEscolhidas não podem ser nulas.");
            }
            questionIds = List.copyOf(questionIds);
            respostasEscolhidas = Collections.unmodifiableList(new ArrayList<>(respostasEscolhidas));
            if (questionIds.isEmpty() || questionIds.size() != respostasEscolhidas.size()) {
                throw new IllegalArgumentException("questionIds e respostasEscolhidas devem ser não vazias e de mesmo tamanho.");
            }
            validateTempo(cronometrado, tempoTotalSegundos, "tempoTotalSegundos");
        }
    }

    record ChallengeReviewItemDto(
            int questionId,
            String pergunta,
            String alternativaMarcada,
            String respostaCorreta,
            boolean acertou,
            String explicacao
    ) implements NetPayload {
        public ChallengeReviewItemDto {
            if (questionId <= 0) {
                throw new IllegalArgumentException("questionId deve ser > 0.");
            }
            requireNonBlank(pergunta, "pergunta");
            requireNonBlank(respostaCorreta, "respostaCorreta");
            requireNonBlank(explicacao, "explicacao");
        }
    }

    record ChallengeOver(
            String vencedorRole,
            int meuAcertos,
            int oponenteAcertos,
            Double meuTempoSegundos,
            Double oponenteTempoSegundos,
            boolean cronometrado,
            String mensagemResultado,
            List<ChallengeReviewItemDto> revisao
    ) implements NetPayload {
        public ChallengeOver {
            requireNonBlank(vencedorRole, "vencedorRole");
            if (meuAcertos < 0 || oponenteAcertos < 0) {
                throw new IllegalArgumentException("Acertos devem ser >= 0.");
            }
            validateTempo(cronometrado, meuTempoSegundos, "meuTempoSegundos");
            validateTempo(cronometrado, oponenteTempoSegundos, "oponenteTempoSegundos");
            requireNonBlank(mensagemResultado, "mensagemResultado");
            revisao = revisao == null ? List.of() : List.copyOf(revisao);
        }
    }

    record GameAborted(String motivo) implements NetPayload {
        public GameAborted {
            motivo = motivo == null ? "" : motivo;
        }
    }

    private static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " não pode ser nulo ou vazio.");
        }
    }

    private static void validateTempo(boolean cronometrado, Double tempo, String field) {
        if (cronometrado) {
            if (tempo == null || Double.isNaN(tempo) || Double.isInfinite(tempo) || tempo < 0.0) {
                throw new IllegalArgumentException(field + " deve ser finito e >= 0 quando cronometrado.");
            }
        } else if (tempo != null && (Double.isNaN(tempo) || Double.isInfinite(tempo) || tempo < 0.0)) {
            throw new IllegalArgumentException(field + " inválido.");
        }
    }
}
