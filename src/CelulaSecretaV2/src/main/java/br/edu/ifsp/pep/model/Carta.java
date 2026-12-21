package br.edu.ifsp.pep.model;

import java.util.List;
import java.util.Objects;

public record Carta(
        int id,
        String nome,
        String nomeImagem,
        String descricao,
        boolean celula,
        int nivelDificuldade,
        Reino reino,
        List<String> propriedades,
        List<String> funcoes,
        List<EstruturaCelular> organelas
) {
    public Carta {
        if (id <= 0) {
            throw new IllegalArgumentException("O id da carta deve ser positivo.");
        }
        Objects.requireNonNull(nome, "nome não pode ser nulo.");
        Objects.requireNonNull(nomeImagem, "nomeImagem não pode ser nulo.");
        Objects.requireNonNull(descricao, "descricao não pode ser nula.");
        Objects.requireNonNull(reino, "reino não pode ser nulo.");
        propriedades = propriedades == null ? List.of() : List.copyOf(propriedades);
        funcoes = funcoes == null ? List.of() : List.copyOf(funcoes);
        organelas = organelas == null ? List.of() : List.copyOf(organelas);
    }

    public boolean possuiEstrutura(EstruturaCelular estrutura) {
        return estrutura != null && organelas.contains(estrutura);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Carta other)) return false;
        return this.id == other.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
