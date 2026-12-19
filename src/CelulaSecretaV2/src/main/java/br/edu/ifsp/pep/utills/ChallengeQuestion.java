package br.edu.ifsp.pep.utills;

import br.edu.ifsp.pep.model.ChallengeItem;

import java.io.Serializable;
import java.util.HashSet;
import java.util.List;

/**
 * Representação pública de uma questão do Desafio (sem gabarito nem explicação),
 * segura para envio pela rede ao cliente antes do encerramento da Fase 2.
 */
public record ChallengeQuestion(
        int id,
        String pergunta,
        List<String> opcoes,
        String topico,
        int dificuldade
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeQuestion {
        if (id <= 0) {
            throw new IllegalArgumentException("O id da questão deve ser positivo.");
        }
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta não pode ser nula ou vazia.");
        }
        if (opcoes == null) {
            throw new IllegalArgumentException("As opções não podem ser nulas.");
        }
        opcoes = List.copyOf(opcoes);
        if (opcoes.size() != 4 || new HashSet<>(opcoes).size() != 4) {
            throw new IllegalArgumentException("A questão deve ter exatamente 4 opções distintas.");
        }
        if (opcoes.stream().anyMatch(o -> o == null || o.isBlank())) {
            throw new IllegalArgumentException("As opções da questão não podem ser nulas ou vazias.");
        }
        if (topico == null || topico.isBlank()) {
            throw new IllegalArgumentException("O tópico não pode ser nulo ou vazio.");
        }
        if (dificuldade < 1 || dificuldade > 3) {
            throw new IllegalArgumentException("A dificuldade deve estar entre 1 e 3.");
        }
    }

    public static ChallengeQuestion from(ChallengeItem item) {
        if (item == null) {
            throw new IllegalArgumentException("ChallengeItem não pode ser nulo.");
        }
        return new ChallengeQuestion(
                item.id(),
                item.pergunta(),
                item.opcoes(),
                item.topico(),
                item.dificuldade()
        );
    }
}
