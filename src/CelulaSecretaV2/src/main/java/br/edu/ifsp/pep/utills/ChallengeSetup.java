package br.edu.ifsp.pep.utills;

import java.io.Serializable;
import java.util.List;

/**
 * Configuração inicial da Fase 2 enviada sem gabarito nem explicações.
 */
public record ChallengeSetup(
        List<ChallengeQuestion> perguntas,
        boolean cronometrado
) implements Serializable {
    private static final long serialVersionUID = 1L;

    public ChallengeSetup {
        if (perguntas == null) {
            throw new IllegalArgumentException("A lista de perguntas não pode ser nula.");
        }
        perguntas = List.copyOf(perguntas);
    }
}
