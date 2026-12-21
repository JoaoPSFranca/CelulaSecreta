package br.edu.ifsp.pep.model;

import java.util.Objects;

public record Equipe(Carta cartaSecreta) {
    public Equipe {
        Objects.requireNonNull(cartaSecreta, "cartaSecreta não pode ser nula.");
    }
}
