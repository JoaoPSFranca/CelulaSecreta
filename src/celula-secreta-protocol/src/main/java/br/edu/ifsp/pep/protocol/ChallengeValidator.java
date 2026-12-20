package br.edu.ifsp.pep.protocol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Validador autoritativo da Fase 2 (usado pelo servidor relay em R3 e testável de forma isolada).
 * Garante que gabarito e explicações sejam emitidos somente em {@link NetPayload.ChallengeOver}.
 */
public final class ChallengeValidator {

    public static final String EMPATE = "EMPATE";
    private static final double TIME_EPSILON = 1e-9;

    /**
     * Resultado individual já corrigido no servidor.
     */
    public record EvaluatedSubmission(
            int acertos,
            Double tempoSegundos,
            boolean cronometrado,
            List<NetPayload.ChallengeReviewItemDto> revisao
    ) {
        public EvaluatedSubmission {
            if (acertos < 0) {
                throw new IllegalArgumentException("acertos deve ser >= 0.");
            }
            revisao = List.copyOf(revisao);
            long countTrue = revisao.stream().filter(NetPayload.ChallengeReviewItemDto::acertou).count();
            if (acertos != countTrue) {
                throw new IllegalArgumentException("acertos diverge da revisão.");
            }
        }
    }

    /**
     * Par de mensagens finais (uma personalizada para cada papel) após ambos os jogadores concluírem.
     */
    public record ChallengeOutcome(
            String vencedorRole,
            NetPayload.ChallengeOver resultForA,
            NetPayload.ChallengeOver resultForB
    ) {}

    public NetPayload.ChallengeSetup gerarSetup(int quantidade, Integer dificuldadeMax, boolean cronometrado) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade de desafios deve ser maior que zero.");
        }
        List<ChallengeItemData> base;
        if (dificuldadeMax == null) {
            base = ChallengeBank.carregarTodos();
        } else {
            if (dificuldadeMax < 1 || dificuldadeMax > 3) {
                throw new IllegalArgumentException("A dificuldade máxima deve estar entre 1 e 3.");
            }
            base = ChallengeBank.carregarTodos().stream()
                    .filter(item -> item.dificuldade() <= dificuldadeMax)
                    .toList();
        }

        List<ChallengeItemData> pool = new ArrayList<>(base);
        Collections.shuffle(pool);
        int limite = Math.min(quantidade, pool.size());
        if (limite == 0) {
            throw new IllegalStateException("Nenhuma questão disponível para os critérios informados.");
        }

        List<NetPayload.ChallengeQuestionDto> questoes = new ArrayList<>(limite);
        for (int i = 0; i < limite; i++) {
            ChallengeItemData item = pool.get(i);
            List<String> opcoesEmbaralhadas = new ArrayList<>(item.opcoes());
            Collections.shuffle(opcoesEmbaralhadas);
            questoes.add(new NetPayload.ChallengeQuestionDto(
                    item.id(),
                    item.pergunta(),
                    List.copyOf(opcoesEmbaralhadas),
                    item.topico(),
                    item.dificuldade()
            ));
        }
        return new NetPayload.ChallengeSetup(questoes, cronometrado);
    }

    public EvaluatedSubmission avaliarSubmissao(NetPayload.ChallengeSetup setup, NetPayload.ChallengeSubmit submission) {
        return avaliarSubmissao(setup, submission, submission == null ? null : submission.tempoTotalSegundos());
    }

    public EvaluatedSubmission avaliarSubmissao(
            NetPayload.ChallengeSetup setup,
            NetPayload.ChallengeSubmit submission,
            Double tempoValidadoSegundos
    ) {
        if (setup == null || submission == null) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Setup e submissão são obrigatórios.");
        }
        if (setup.cronometrado() != submission.cronometrado()) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Modo de cronômetro diverge do ChallengeSetup.");
        }
        if (setup.cronometrado()) {
            if (tempoValidadoSegundos == null || Double.isNaN(tempoValidadoSegundos)
                    || Double.isInfinite(tempoValidadoSegundos) || tempoValidadoSegundos < 0.0) {
                throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Tempo total inválido para modo cronometrado.");
            }
        } else if (tempoValidadoSegundos != null && (Double.isNaN(tempoValidadoSegundos)
                || Double.isInfinite(tempoValidadoSegundos) || tempoValidadoSegundos < 0.0)) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Tempo total inválido.");
        }

        List<Integer> expectedIds = setup.questoes().stream().map(NetPayload.ChallengeQuestionDto::id).toList();
        if (!expectedIds.equals(submission.questionIds())) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "IDs ou ordem das questões não correspondem ao desafio sorteado.");
        }

        int acertos = 0;
        List<NetPayload.ChallengeReviewItemDto> revisao = new ArrayList<>(setup.questoes().size());
        for (int i = 0; i < setup.questoes().size(); i++) {
            NetPayload.ChallengeQuestionDto q = setup.questoes().get(i);
            ChallengeItemData gabarito = ChallengeBank.buscarPorId(q.id())
                    .orElseThrow(() -> new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Questão desconhecida: " + q.id()));
            String marcada = submission.respostasEscolhidas().get(i);
            if (marcada != null && !marcada.isBlank() && !q.opcoes().contains(marcada)) {
                throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Alternativa inválida para a questão " + q.id() + ".");
            }
            boolean acertou = marcada != null && gabarito.respostaCorreta().equals(marcada);
            if (acertou) {
                acertos++;
            }
            revisao.add(new NetPayload.ChallengeReviewItemDto(
                    gabarito.id(),
                    gabarito.pergunta(),
                    (marcada == null || marcada.isBlank()) ? null : marcada,
                    gabarito.respostaCorreta(),
                    acertou,
                    gabarito.explicacao()
            ));
        }
        return new EvaluatedSubmission(acertos, setup.cronometrado() ? tempoValidadoSegundos : null, setup.cronometrado(), revisao);
    }

    public ChallengeOutcome compararEConstruirResultadoFinal(
            String roleA,
            EvaluatedSubmission evalA,
            String roleB,
            EvaluatedSubmission evalB
    ) {
        if (roleA == null || roleA.isBlank() || roleB == null || roleB.isBlank() || roleA.equals(roleB)) {
            throw new IllegalArgumentException("Papéis dos jogadores devem ser distintos e não vazios.");
        }
        Objects.requireNonNull(evalA, "evalA não pode ser nulo.");
        Objects.requireNonNull(evalB, "evalB não pode ser nulo.");
        if (evalA.cronometrado() != evalB.cronometrado()) {
            throw new IllegalArgumentException("As avaliações devem usar o mesmo modo de cronômetro.");
        }

        boolean cronometrado = evalA.cronometrado();
        String vencedor = determinarVencedor(roleA, evalA, roleB, evalB, cronometrado);
        String msgA = montarMensagem(roleA, vencedor, evalA, evalB, cronometrado);
        String msgB = montarMensagem(roleB, vencedor, evalB, evalA, cronometrado);

        NetPayload.ChallengeOver overA = new NetPayload.ChallengeOver(
                vencedor,
                evalA.acertos(),
                evalB.acertos(),
                evalA.tempoSegundos(),
                evalB.tempoSegundos(),
                cronometrado,
                msgA,
                evalA.revisao()
        );
        NetPayload.ChallengeOver overB = new NetPayload.ChallengeOver(
                vencedor,
                evalB.acertos(),
                evalA.acertos(),
                evalB.tempoSegundos(),
                evalA.tempoSegundos(),
                cronometrado,
                msgB,
                evalB.revisao()
        );
        return new ChallengeOutcome(vencedor, overA, overB);
    }

    private String determinarVencedor(
            String roleA,
            EvaluatedSubmission evalA,
            String roleB,
            EvaluatedSubmission evalB,
            boolean cronometrado
    ) {
        if (evalA.acertos() > evalB.acertos()) {
            return roleA;
        }
        if (evalB.acertos() > evalA.acertos()) {
            return roleB;
        }
        if (cronometrado && evalA.tempoSegundos() != null && evalB.tempoSegundos() != null) {
            double diff = evalA.tempoSegundos() - evalB.tempoSegundos();
            if (diff < -TIME_EPSILON) {
                return roleA;
            }
            if (diff > TIME_EPSILON) {
                return roleB;
            }
        }
        return EMPATE;
    }

    private String montarMensagem(
            String meuRole,
            String vencedor,
            EvaluatedSubmission meu,
            EvaluatedSubmission oponente,
            boolean cronometrado
    ) {
        if (EMPATE.equals(vencedor)) {
            return cronometrado
                    ? "Empate! Mesma pontuação (" + meu.acertos() + ") e mesmo tempo."
                    : "Empate! Ambos acertaram " + meu.acertos() + " questões.";
        }
        boolean venci = meuRole.equals(vencedor);
        if (meu.acertos() != oponente.acertos()) {
            return venci
                    ? "Você venceu o Desafio (" + meu.acertos() + " vs " + oponente.acertos() + " acertos)!"
                    : "O oponente venceu o Desafio (" + oponente.acertos() + " vs " + meu.acertos() + " acertos).";
        }
        return venci
                ? "Empate em acertos (" + meu.acertos() + "), mas você venceu no tempo!"
                : "Empate em acertos (" + meu.acertos() + "), mas o oponente venceu no tempo.";
    }
}
