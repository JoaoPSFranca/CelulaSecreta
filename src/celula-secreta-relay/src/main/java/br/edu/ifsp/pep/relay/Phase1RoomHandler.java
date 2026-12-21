package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.ProtocolException;

/**
 * Máquina de estados e validação de turno da Fase 1 (Perguntas e Palpites) de uma sala.
 * Não possui lock próprio — deve ser invocada sob o monitor de {@link RoomSession}.
 */
final class Phase1RoomHandler {

    private enum PendingAction {
        NONE,
        ANSWER_QUESTION,
        GUESS_RESULT
    }

    private String currentTurnRole;
    private PendingAction pendingAction = PendingAction.NONE;

    void start(String startingRole) {
        this.currentTurnRole = startingRole;
        this.pendingAction = PendingAction.NONE;
    }

    void handleAskQuestion(RoomSession.Phase phase, String fromRole) {
        requireTurn(phase, fromRole, PendingAction.NONE, true, "Não é sua vez de perguntar.");
        this.pendingAction = PendingAction.ANSWER_QUESTION;
    }

    void handleAnswerQuestion(RoomSession.Phase phase, String fromRole) {
        requireTurn(phase, fromRole, PendingAction.ANSWER_QUESTION, false, "Nenhuma pergunta aguardando sua resposta.");
        this.pendingAction = PendingAction.NONE;
        this.currentTurnRole = otherRole(this.currentTurnRole);
    }

    void handleGuessCard(RoomSession.Phase phase, String fromRole) {
        requireTurn(phase, fromRole, PendingAction.NONE, true, "Não é sua vez de palpitar.");
        this.pendingAction = PendingAction.GUESS_RESULT;
    }

    void handleGuessResult(RoomSession.Phase phase, String fromRole) {
        requireTurn(phase, fromRole, PendingAction.GUESS_RESULT, false, "Nenhum palpite aguardando resultado.");
        this.pendingAction = PendingAction.NONE;
    }

    private void requireTurn(RoomSession.Phase phase, String fromRole, PendingAction expected, boolean mustBeCurrentTurn, String message) {
        if (phase != RoomSession.Phase.PHASE1_ACTIVE) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Ação inválida fora da Fase 1.");
        }
        boolean roleMatches = mustBeCurrentTurn ? fromRole.equals(currentTurnRole) : !fromRole.equals(currentTurnRole);
        if (pendingAction != expected || !roleMatches) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, message);
        }
    }

    private static String otherRole(String role) {
        return RoomSession.ROLE_HOST.equals(role) ? RoomSession.ROLE_GUEST : RoomSession.ROLE_HOST;
    }
}
