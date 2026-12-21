package br.edu.ifsp.pep.protocol;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * DTO público de uma questão da Fase 2 (sem gabarito nem explicação),
 * utilizado de forma aninhada em {@link NetPayload.ChallengeSetup} e no cliente solo/multiplayer.
 */
public record ChallengeQuestion(
        int id,
        String pergunta,
        List<String> opcoes,
        String topico,
        int dificuldade
) {
    public ChallengeQuestion {
        if (id <= 0) {
            throw new IllegalArgumentException("id deve ser > 0.");
        }
        ProtocolValidation.requireNonBlank(pergunta, "pergunta");
        if (opcoes == null) {
            throw new IllegalArgumentException("opcoes não pode ser nula.");
        }
        opcoes = List.copyOf(opcoes);
        if (opcoes.size() != 4 || new HashSet<>(opcoes).size() != 4
                || opcoes.stream().anyMatch(o -> o == null || o.isBlank())) {
            throw new IllegalArgumentException("opcoes deve conter exatamente 4 strings distintas e não vazias.");
        }
        ProtocolValidation.requireNonBlank(topico, "topico");
        if (dificuldade < 1 || dificuldade > 3) {
            throw new IllegalArgumentException("dificuldade deve estar entre 1 e 3.");
        }
    }

    public static ChallengeQuestion fromItem(ChallengeItemData item) {
        Objects.requireNonNull(item, "item não pode ser nulo.");
        return new ChallengeQuestion(
                item.id(),
                item.pergunta(),
                item.opcoes(),
                item.topico(),
                item.dificuldade()
        );
    }
}
