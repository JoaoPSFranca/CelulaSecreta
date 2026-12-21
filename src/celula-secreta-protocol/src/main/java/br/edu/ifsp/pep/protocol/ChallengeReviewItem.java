package br.edu.ifsp.pep.protocol;

/**
 * Item de gabarito comentado de uma questão da Fase 2,
 * emitido apenas após o encerramento do desafio em {@link NetPayload.ChallengeOver} ou no modo solo.
 */
public record ChallengeReviewItem(
        int questionId,
        String pergunta,
        String alternativaMarcada,
        String respostaCorreta,
        boolean acertou,
        String explicacao
) {
    public ChallengeReviewItem {
        if (questionId <= 0) {
            throw new IllegalArgumentException("questionId deve ser > 0.");
        }
        ProtocolValidation.requireNonBlank(pergunta, "pergunta");
        ProtocolValidation.requireNonBlank(respostaCorreta, "respostaCorreta");
        ProtocolValidation.requireNonBlank(explicacao, "explicacao");
    }
}
