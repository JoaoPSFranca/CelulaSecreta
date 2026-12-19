package br.edu.ifsp.pep.utills;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record ChallengeResult(
        int acertos,
        Double tempoTotalSegundos,
        boolean cronometrado,
        List<Integer> questionIds,
        List<String> respostasEscolhidas,
        List<Boolean> respostas
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeResult {
        if (questionIds == null || respostasEscolhidas == null || respostas == null) {
            throw new IllegalArgumentException("As listas de questões, respostas escolhidas e correções não podem ser nulas.");
        }
        questionIds = List.copyOf(questionIds);
        respostasEscolhidas = Collections.unmodifiableList(new ArrayList<>(respostasEscolhidas));
        respostas = List.copyOf(respostas);

        if (questionIds.size() != respostas.size() || respostasEscolhidas.size() != respostas.size()) {
            throw new IllegalArgumentException("questionIds, respostasEscolhidas e respostas devem ter o mesmo tamanho.");
        }
        long countTrue = respostas.stream().filter(Boolean::booleanValue).count();
        if (acertos < 0 || acertos != countTrue) {
            throw new IllegalArgumentException("acertos deve corresponder à quantidade de respostas verdadeiras.");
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
