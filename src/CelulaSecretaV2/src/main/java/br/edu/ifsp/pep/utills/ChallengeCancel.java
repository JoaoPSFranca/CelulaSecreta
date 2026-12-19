package br.edu.ifsp.pep.utills;

import java.io.Serializable;

/**
 * Mensagem dedicada para cancelamento de convite/espera de Desafio (Fase 2),
 * separada de ChallengeConfirm(false) (recusa explícita do convidado).
 */
public record ChallengeCancel(String motivo) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeCancel {
        if (motivo == null) {
            motivo = "";
        }
    }
}
