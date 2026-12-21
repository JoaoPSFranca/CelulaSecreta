package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.protocol.ChallengeBank;
import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import br.edu.ifsp.pep.protocol.ChallengeValidator;
import br.edu.ifsp.pep.protocol.NetPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Serviço fino de desafios da Fase 2 delegando diretamente a {@link ChallengeBank}
 * e {@link ChallengeValidator} do módulo {@code celula-secreta-protocol}.
 */
public class ChallengeService {

    private final ChallengeValidator validator = new ChallengeValidator();

    public List<ChallengeItemData> carregarDesafios() {
        return new ArrayList<>(ChallengeBank.carregarTodos());
    }

    public List<ChallengeItemData> obterDesafiosAleatorios(int quantidade) {
        return obterDesafiosAleatorios(quantidade, null);
    }

    public List<ChallengeItemData> obterDesafiosAleatorios(int quantidade, int dificuldadeMax) {
        return obterDesafiosAleatorios(quantidade, Integer.valueOf(dificuldadeMax));
    }

    private List<ChallengeItemData> obterDesafiosAleatorios(int quantidade, Integer dificuldadeMax) {
        NetPayload.ChallengeSetup setup = validator.gerarSetup(quantidade, dificuldadeMax, true);
        List<ChallengeItemData> itens = new ArrayList<>(setup.questoes().size());
        for (ChallengeQuestion q : setup.questoes()) {
            ChallengeItemData gabarito = ChallengeBank.buscarPorId(q.id())
                    .orElseThrow(() -> new IllegalStateException("Questão não encontrada: " + q.id()));
            itens.add(new ChallengeItemData(
                    gabarito.id(),
                    gabarito.pergunta(),
                    q.opcoes(),
                    gabarito.respostaCorreta(),
                    gabarito.explicacao(),
                    gabarito.topico(),
                    gabarito.dificuldade()
            ));
        }
        return itens;
    }

    public Optional<ChallengeItemData> buscarPorId(int id) {
        return ChallengeBank.buscarPorId(id);
    }

    public List<ChallengeItemData> obterItensPorIds(List<Integer> ids) {
        return ChallengeBank.obterPorIds(ids);
    }

    public List<ChallengeReviewItem> corrigirDesafios(List<ChallengeItemData> questoes, List<String> respostasEscolhidas) {
        if (questoes == null || respostasEscolhidas == null) {
            throw new IllegalArgumentException("Questões e respostas escolhidas não podem ser nulas.");
        }
        if (questoes.size() != respostasEscolhidas.size()) {
            throw new IllegalArgumentException("Questões e respostas escolhidas devem ter o mesmo tamanho.");
        }
        List<ChallengeReviewItem> revisao = new ArrayList<>(questoes.size());
        for (int i = 0; i < questoes.size(); i++) {
            ChallengeItemData item = questoes.get(i);
            String marcada = respostasEscolhidas.get(i);
            boolean acertou = marcada != null && item.respostaCorreta().equals(marcada);
            revisao.add(new ChallengeReviewItem(
                    item.id(),
                    item.pergunta(),
                    marcada,
                    item.respostaCorreta(),
                    acertou,
                    item.explicacao()
            ));
        }
        return revisao;
    }
}
