package br.edu.ifsp.pep.model;

import java.util.Objects;

public record Reino(int id, String nome, String descricao) {
    public Reino {
        if (id <= 0) {
            throw new IllegalArgumentException("O id do reino deve ser positivo.");
        }
        Objects.requireNonNull(nome, "nome não pode ser nulo.");
        Objects.requireNonNull(descricao, "descricao não pode ser nula.");
    }
}
