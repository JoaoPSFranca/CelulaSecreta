package br.edu.ifsp.pep.protocol;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Fonte única e autoritativa das questões da Fase 2 (carregada de {@code challenges.json}).
 */
public final class ChallengeBank {

    public static final String RESOURCE_PATH = "/br/edu/ifsp/pep/protocol/challenges.json";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true)
            .configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, true)
            .configure(DeserializationFeature.ACCEPT_FLOAT_AS_INT, false);

    private static final TypeReference<List<ChallengeItemData>> LIST_TYPE = new TypeReference<>() {};

    private static final List<ChallengeItemData> DESAFIOS = carregarRecursoPadrao();
    private static final Map<Integer, ChallengeItemData> DESAFIOS_POR_ID = indexarPorId(DESAFIOS);

    private ChallengeBank() {
    }

    private static List<ChallengeItemData> carregarRecursoPadrao() {
        try (InputStream in = ChallengeBank.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Recurso não encontrado no classpath: " + RESOURCE_PATH);
            }
            return carregarDeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao fechar stream de " + RESOURCE_PATH, e);
        }
    }

    public static List<ChallengeItemData> carregarDeStream(InputStream in) {
        if (in == null) {
            throw new IllegalArgumentException("Stream de desafios não pode ser nulo.");
        }
        final List<ChallengeItemData> lidos;
        try {
            lidos = MAPPER.readValue(in, LIST_TYPE);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalArgumentException("JSON de desafios inválido: " + e.getMessage(), e);
        }
        if (lidos == null || lidos.isEmpty()) {
            throw new IllegalArgumentException("O banco de desafios não pode ser nulo ou vazio.");
        }
        Set<Integer> vistos = new HashSet<>(lidos.size());
        for (ChallengeItemData item : lidos) {
            if (item == null) {
                throw new IllegalArgumentException("Item de desafio não pode ser nulo.");
            }
            if (!vistos.add(item.id())) {
                throw new IllegalArgumentException("ID de desafio duplicado: " + item.id());
            }
        }
        return List.copyOf(lidos);
    }

    private static Map<Integer, ChallengeItemData> indexarPorId(List<ChallengeItemData> itens) {
        Map<Integer, ChallengeItemData> mapa = new LinkedHashMap<>(itens.size());
        for (ChallengeItemData item : itens) {
            if (mapa.put(item.id(), item) != null) {
                throw new IllegalStateException("ID de desafio duplicado: " + item.id());
            }
        }
        return Collections.unmodifiableMap(mapa);
    }

    public static List<ChallengeItemData> carregarTodos() {
        return DESAFIOS;
    }

    public static Optional<ChallengeItemData> buscarPorId(int id) {
        return Optional.ofNullable(DESAFIOS_POR_ID.get(id));
    }

    public static List<ChallengeItemData> obterPorIds(List<Integer> ids) {
        if (ids == null) {
            throw new IllegalArgumentException("A lista de IDs não pode ser nula.");
        }
        List<ChallengeItemData> resultado = new ArrayList<>(ids.size());
        for (Integer id : ids) {
            if (id == null) {
                throw new IllegalArgumentException("ID de desafio não pode ser nulo.");
            }
            ChallengeItemData item = DESAFIOS_POR_ID.get(id);
            if (item == null) {
                throw new IllegalArgumentException("Desafio não encontrado para o ID: " + id);
            }
            resultado.add(item);
        }
        return resultado;
    }
}
