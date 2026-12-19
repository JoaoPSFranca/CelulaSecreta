package br.edu.ifsp.pep.model;

import java.io.Serializable;
import java.util.HashSet;
import java.util.List;

public record ChallengeItem(
        int id,
        String pergunta,
        List<String> opcoes,
        String respostaCorreta,
        String explicacao,
        String topico,
        int dificuldade
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeItem {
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
        if (opcoes.size() != 4 || new HashSet<>(opcoes).size() != 4) {
            throw new IllegalArgumentException("O desafio deve ter exatamente 4 opções distintas.");
        }
        if (opcoes.stream().anyMatch(o -> o == null || o.isBlank())) {
            throw new IllegalArgumentException("As opções do desafio não podem ser nulas ou vazias.");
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
