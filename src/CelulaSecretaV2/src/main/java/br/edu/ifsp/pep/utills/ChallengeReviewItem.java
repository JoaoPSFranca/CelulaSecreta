package br.edu.ifsp.pep.utills;

import java.io.Serializable;

/**
 * Item de revisão pós-Fase 2 com alternativa marcada, resposta correta e explicação.
 */
public record ChallengeReviewItem(
        int questionId,
        String pergunta,
        String alternativaMarcada,
        String respostaCorreta,
        boolean acertou,
        String explicacao
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeReviewItem {
        if (questionId <= 0) {
            throw new IllegalArgumentException("questionId deve ser positivo.");
        }
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("pergunta não pode ser nula ou vazia.");
        }
        if (respostaCorreta == null || respostaCorreta.isBlank()) {
            throw new IllegalArgumentException("respostaCorreta não pode ser nula ou vazia.");
        }
        if (explicacao == null || explicacao.isBlank()) {
            throw new IllegalArgumentException("explicacao não pode ser nula ou vazia.");
        }
    }
}
