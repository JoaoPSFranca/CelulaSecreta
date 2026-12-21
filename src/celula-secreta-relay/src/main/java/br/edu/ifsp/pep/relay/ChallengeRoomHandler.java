package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ChallengeValidator;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Máquina de estados e validação autoritativa da Fase 2 (Desafio) de uma sala.
 * Não possui lock próprio — deve ser invocada sob o monitor de {@link RoomSession}.
 */
final class ChallengeRoomHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ChallengeRoomHandler.class);
    private static final ChallengeValidator VALIDATOR = new ChallengeValidator();
    private static final int DEFAULT_CHALLENGE_SIZE = 10;

    private final String roomCode;
    private String requester;
    private boolean cronometrado;
    private boolean tieBreakResolvedForHost;
    private NetPayload.ChallengeSetup currentSetup;
    private long startNanos;
    private ChallengeValidator.EvaluatedSubmission hostEval;
    private ChallengeValidator.EvaluatedSubmission guestEval;

    ChallengeRoomHandler(String roomCode) {
        this.roomCode = roomCode;
    }

    record RequestAction(boolean forwardToOther) {}

    RequestAction handleRequest(RoomSession.Phase phase, String fromRole, NetPayload.ChallengeRequest req) {
        if (phase == RoomSession.Phase.PHASE1_FINISHED || phase == RoomSession.Phase.CHALLENGE_FINISHED) {
            this.requester = fromRole;
            this.cronometrado = req.cronometrado();
            this.tieBreakResolvedForHost = false;
            resetProgress();
            return new RequestAction(true);
        }
        if (phase == RoomSession.Phase.CHALLENGE_PENDING) {
            if (fromRole.equals(requester)) {
                throw new ProtocolException(ErrorCode.INVALID_STATE, "Você já possui uma solicitação de desafio pendente.");
            }
            if (RoomSession.ROLE_HOST.equals(fromRole)) {
                // Tie-break determinístico: HOST prevalece em solicitação simultânea
                this.requester = RoomSession.ROLE_HOST;
                this.cronometrado = req.cronometrado();
                this.tieBreakResolvedForHost = true;
                LOG.info("Sala {}: tie-break de CHALLENGE_REQUEST resolvido a favor do HOST.", roomCode);
                return new RequestAction(true);
            }
            LOG.info("Sala {}: CHALLENGE_REQUEST simultâneo do GUEST ignorado (HOST prevalece).", roomCode);
            return new RequestAction(false);
        }
        throw new ProtocolException(ErrorCode.INVALID_STATE, "Desafio não pode ser solicitado na fase " + phase + ".");
    }

    /**
     * @return {@link NetPayload.ChallengeSetup} quando aceito, ou {@code null} se for um aceite tardio
     *         do HOST descartado após o tie-break de solicitação simultânea.
     */
    NetPayload.ChallengeSetup handleAccept(RoomSession.Phase phase, String fromRole, NetPayload.ChallengeAccept accept) {
        if (phase != RoomSession.Phase.CHALLENGE_PENDING) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Não há solicitação de desafio pendente.");
        }
        if (RoomSession.ROLE_HOST.equals(fromRole) && tieBreakResolvedForHost) {
            // Aceite tardio do HOST relativo ao pedido anterior do GUEST — descarta sem erro nem setup duplicado
            this.tieBreakResolvedForHost = false;
            LOG.info("Sala {}: ChallengeAccept tardio do HOST descartado após tie-break.", roomCode);
            return null;
        }
        if (fromRole.equals(requester)) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "O solicitante não pode aceitar o próprio desafio.");
        }
        if (accept.cronometrado() != this.cronometrado) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Modo de cronômetro do aceite diverge da solicitação pendente.");
        }

        this.tieBreakResolvedForHost = false;
        NetPayload.ChallengeSetup setup = VALIDATOR.gerarSetup(DEFAULT_CHALLENGE_SIZE, null, cronometrado);
        this.currentSetup = setup;
        this.startNanos = System.nanoTime();
        this.hostEval = null;
        this.guestEval = null;
        LOG.info("Sala {}: Fase 2 iniciada (cronometrado={}, questoes={}).", roomCode, cronometrado, setup.questoes().size());
        return setup;
    }

    void handleDecline(RoomSession.Phase phase, String fromRole) {
        if (phase != RoomSession.Phase.CHALLENGE_PENDING) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Não há solicitação de desafio pendente.");
        }
        if (fromRole.equals(requester)) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Use CHALLENGE_CANCEL para cancelar sua própria solicitação.");
        }
        clearAll();
    }

    void handleCancel(RoomSession.Phase phase) {
        if (phase != RoomSession.Phase.CHALLENGE_PENDING && phase != RoomSession.Phase.CHALLENGE_ACTIVE) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Nenhum desafio pendente ou ativo para cancelar.");
        }
        clearAll();
    }

    /**
     * Avalia a submissão com tempo medido pelo servidor (quando cronometrado).
     * Retorna {@link ChallengeValidator.ChallengeOutcome} somente quando ambos tiverem concluído; caso contrário {@code null}.
     */
    ChallengeValidator.ChallengeOutcome handleSubmit(RoomSession.Phase phase, String fromRole, NetPayload.ChallengeSubmit submit) {
        if (phase != RoomSession.Phase.CHALLENGE_ACTIVE) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Submissão de desafio só é permitida durante a Fase 2.");
        }
        boolean isHost = RoomSession.ROLE_HOST.equals(fromRole);
        if (isHost && hostEval != null) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "HOST já submeteu as respostas do desafio.");
        }
        if (!isHost && guestEval != null) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "GUEST já submeteu as respostas do desafio.");
        }

        Double serverElapsed = currentSetup.cronometrado()
                ? Math.max(0.0, (System.nanoTime() - startNanos) / 1_000_000_000.0)
                : null;
        ChallengeValidator.EvaluatedSubmission evaluated = VALIDATOR.avaliarSubmissao(currentSetup, submit, serverElapsed);
        if (isHost) {
            hostEval = evaluated;
        } else {
            guestEval = evaluated;
        }

        if (hostEval == null || guestEval == null) {
            return null;
        }

        ChallengeValidator.ChallengeOutcome outcome = VALIDATOR.compararEConstruirResultadoFinal(
                RoomSession.ROLE_HOST, hostEval,
                RoomSession.ROLE_GUEST, guestEval
        );
        clearAll();
        LOG.info("Sala {}: Fase 2 concluída (vencedor={}).", roomCode, outcome.vencedorRole());
        return outcome;
    }

    private void clearAll() {
        this.requester = null;
        this.tieBreakResolvedForHost = false;
        resetProgress();
    }

    private void resetProgress() {
        this.currentSetup = null;
        this.startNanos = 0L;
        this.hostEval = null;
        this.guestEval = null;
    }
}
