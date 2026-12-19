package br.edu.ifsp.pep.utills;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Respostas enviadas por um jogador ao concluir a Fase 2,
 * prontas para validação autoritativa pelo servidor/relay (ChallengeValidator).
 */
public record ChallengeAnswerSubmission(
        List<Integer> questionIds,
        List<String> respostasEscolhidas,
        boolean cronometrado,
        Double tempoTotalSegundos
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeAnswerSubmission {
        if (questionIds == null || respostasEscolhidas == null) {
            throw new IllegalArgumentException("Listas de questões e respostas não podem ser nulas.");
        }
        questionIds = List.copyOf(questionIds);
        respostasEscolhidas = Collections.unmodifiableList(new ArrayList<>(respostasEscolhidas));
        if (questionIds.size() != respostasEscolhidas.size()) {
            throw new IllegalArgumentException("questionIds e respostasEscolhidas devem ter o mesmo tamanho.");
        }
        if (cronometrado) {
            if (tempoTotalSegundos == null || Double.isNaN(tempoTotalSegundos)
                    || Double.isInfinite(tempoTotalSegundos) || tempoTotalSegundos < 0.0) {
                throw new IllegalArgumentException("tempoTotalSegundos deve ser finito e >= 0 quando cronometrado.");
            }
        } else if (tempoTotalSegundos != null && (Double.isNaN(tempoTotalSegundos)
                || Double.isInfinite(tempoTotalSegundos) || tempoTotalSegundos < 0.0)) {
            throw new IllegalArgumentException("tempoTotalSegundos inválido.");
        }
    }
}
