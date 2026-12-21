package br.edu.ifsp.pep.model;

import java.util.Objects;
import java.util.function.Predicate;

public record Pergunta(
        int id,
        String texto,
        Predicate<Carta> condicao,
        CategoriaPergunta categoria
) {
    public enum CategoriaPergunta {
        REINO_TIPO,
        ESTRUTURAS_GERAIS,
        ORGANELAS,
        ESPECIFICAS
    }

    public Pergunta {
        if (id <= 0) {
            throw new IllegalArgumentException("O id da pergunta deve ser positivo.");
        }
        Objects.requireNonNull(texto, "texto não pode ser nulo.");
        Objects.requireNonNull(condicao, "condicao não pode ser nula.");
        Objects.requireNonNull(categoria, "categoria não pode ser nula.");
    }

    public Pergunta(int id, String texto, Predicate<Carta> condicao) {
        this(id, texto, condicao, CategoriaPergunta.ESTRUTURAS_GERAIS);
    }

    public boolean testar(Carta carta) {
        return condicao.test(carta);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Pergunta other)) return false;
        return this.id == other.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
