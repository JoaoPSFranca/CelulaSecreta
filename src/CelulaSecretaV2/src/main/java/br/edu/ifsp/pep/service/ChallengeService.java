package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.protocol.ChallengeBank;
import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Serviço de desafios da Fase 2. Delega a fonte única das 39 questões para {@link ChallengeBank}
 * do módulo compartilhado {@code celula-secreta-protocol}.
 */
public class ChallengeService {

    private static final List<ChallengeItem> DESAFIOS = ChallengeBank.carregarTodos().stream()
            .map(ChallengeService::converter)
            .toList();
    private static final Map<Integer, ChallengeItem> DESAFIOS_POR_ID = indexarPorId(DESAFIOS);

    private static ChallengeItem converter(ChallengeItemData data) {
        return new ChallengeItem(
                data.id(),
                data.pergunta(),
                data.opcoes(),
                data.respostaCorreta(),
                data.explicacao(),
                data.topico(),
                data.dificuldade()
        );
    }

    private static Map<Integer, ChallengeItem> indexarPorId(List<ChallengeItem> itens) {
        Map<Integer, ChallengeItem> mapa = new LinkedHashMap<>();
        for (ChallengeItem item : itens) {
            if (mapa.put(item.id(), item) != null) {
                throw new IllegalStateException("ID de desafio duplicado: " + item.id());
            }
        }
        return Collections.unmodifiableMap(mapa);
    }

    /**
     * Carrega todos os 39 desafios disponíveis no banco de questões.
     * @return Nova lista mutável contendo todos os desafios disponíveis
     */
    public List<ChallengeItem> carregarDesafios() {
        return new ArrayList<>(DESAFIOS);
    }

    /**
     * Obtém um número específico de desafios aleatórios do banco completo,
     * embaralhando também as opções de cada questão.
     */
    public List<ChallengeItem> obterDesafiosAleatorios(int quantidade) {
        return sortearComOpcoesEmbaralhadas(DESAFIOS, quantidade);
    }

    /**
     * Obtém desafios aleatórios filtrados por dificuldade máxima (1=básico, 2=intermediário, 3=avançado).
     */
    public List<ChallengeItem> obterDesafiosAleatorios(int quantidade, int dificuldadeMax) {
        if (dificuldadeMax < 1 || dificuldadeMax > 3) {
            throw new IllegalArgumentException("A dificuldade máxima deve estar entre 1 e 3.");
        }
        List<ChallengeItem> filtrados = DESAFIOS.stream()
                .filter(item -> item.dificuldade() <= dificuldadeMax)
                .toList();
        return sortearComOpcoesEmbaralhadas(filtrados, quantidade);
    }

    private List<ChallengeItem> sortearComOpcoesEmbaralhadas(List<ChallengeItem> base, int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade de desafios deve ser maior que zero.");
        }
        List<ChallengeItem> pool = new ArrayList<>(base);
        Collections.shuffle(pool);
        int limite = Math.min(quantidade, pool.size());
        List<ChallengeItem> selecionados = new ArrayList<>(limite);
        for (int i = 0; i < limite; i++) {
            ChallengeItem item = pool.get(i);
            List<String> opcoesEmbaralhadas = new ArrayList<>(item.opcoes());
            Collections.shuffle(opcoesEmbaralhadas);
            selecionados.add(new ChallengeItem(
                    item.id(),
                    item.pergunta(),
                    List.copyOf(opcoesEmbaralhadas),
                    item.respostaCorreta(),
                    item.explicacao(),
                    item.topico(),
                    item.dificuldade()
            ));
        }
        return selecionados;
    }

    public Optional<ChallengeItem> buscarPorId(int id) {
        return Optional.ofNullable(DESAFIOS_POR_ID.get(id));
    }

    public List<ChallengeItem> obterItensPorIds(List<Integer> ids) {
        if (ids == null) {
            throw new IllegalArgumentException("A lista de IDs não pode ser nula.");
        }
        List<ChallengeItem> resultado = new ArrayList<>(ids.size());
        for (Integer id : ids) {
            if (id == null) {
                throw new IllegalArgumentException("ID de desafio não pode ser nulo.");
            }
            ChallengeItem item = DESAFIOS_POR_ID.get(id);
            if (item == null) {
                throw new IllegalArgumentException("Desafio não encontrado para o ID: " + id);
            }
            resultado.add(item);
        }
        return resultado;
    }

    /**
     * Corrige uma sequência de questões do Desafio e devolve os itens de revisão com explicação.
     */
    public List<ChallengeReviewItem> corrigirDesafios(List<ChallengeItem> questoes, List<String> respostasEscolhidas) {
        if (questoes == null || respostasEscolhidas == null) {
            throw new IllegalArgumentException("Questões e respostas escolhidas não podem ser nulas.");
        }
        if (questoes.size() != respostasEscolhidas.size()) {
            throw new IllegalArgumentException("Questões e respostas escolhidas devem ter o mesmo tamanho.");
        }
        List<ChallengeReviewItem> revisao = new ArrayList<>(questoes.size());
        for (int i = 0; i < questoes.size(); i++) {
            ChallengeItem item = questoes.get(i);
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
