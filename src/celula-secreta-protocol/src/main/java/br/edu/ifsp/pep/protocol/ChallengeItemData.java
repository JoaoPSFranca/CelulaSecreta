package br.edu.ifsp.pep.protocol;

import java.util.HashSet;
import java.util.List;

/**
 * Definição autoritativa de uma questão da Fase 2 (inclui gabarito e explicação).
 * Deve ser mantida exclusivamente no banco compartilhado / servidor relay.
 */
public record ChallengeItemData(
        int id,
        String pergunta,
        List<String> opcoes,
        String respostaCorreta,
        String explicacao,
        String topico,
        int dificuldade
) {
    public ChallengeItemData {
        if (id <= 0) {
            throw new IllegalArgumentException("O id do desafio deve ser positivo.");
        }
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta do desafio não pode ser nula ou vazia.");
        }
        if (opcoes == null) {
            throw new IllegalArgumentException("As opções do desafio não podem ser nulas.");
        }
        opcoes = List.copyOf(opcoes);
        if (opcoes.size() != 4 || new HashSet<>(opcoes).size() != 4
                || opcoes.stream().anyMatch(o -> o == null || o.isBlank())) {
            throw new IllegalArgumentException("O desafio deve ter exatamente 4 opções distintas e não vazias.");
        }
        if (respostaCorreta == null || respostaCorreta.isBlank() || !opcoes.contains(respostaCorreta)) {
            throw new IllegalArgumentException("A resposta correta deve estar entre as opções do desafio.");
        }
        if (explicacao == null || explicacao.isBlank()) {
            throw new IllegalArgumentException("A explicação do desafio não pode ser nula ou vazia.");
        }
        if (topico == null || topico.isBlank()) {
            throw new IllegalArgumentException("O tópico do desafio não pode ser nulo ou vazio.");
        }
        if (dificuldade < 1 || dificuldade > 3) {
            throw new IllegalArgumentException("A dificuldade deve estar entre 1 e 3.");
        }
    }
}
