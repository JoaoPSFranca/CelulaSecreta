package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.Reino;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Carrega e valida o catálogo de reinos e cartas a partir de {@code /data/cartas.json}.
 */
public class CartaService {

    public static final String CATALOGO_RESOURCE = "/data/cartas.json";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final List<Carta> CATALOGO_PADRAO = carregarPadrao();

    private record CartaDto(
            int id,
            String nome,
            String nomeImagem,
            String descricao,
            boolean celula,
            int nivelDificuldade,
            int reinoId,
            List<String> propriedades,
            List<String> funcoes,
            List<EstruturaCelular> organelas
    ) {}

    private record CartasCatalogoDto(List<Reino> reinos, List<CartaDto> cartas) {}

    public List<Carta> carregarCartas() {
        return CATALOGO_PADRAO;
    }

    public static List<Carta> carregarDeStream(InputStream in) {
        if (in == null) {
            throw new IllegalArgumentException("Stream de cartas não pode ser nulo.");
        }
        final CartasCatalogoDto dto;
        try {
            dto = MAPPER.readValue(in, CartasCatalogoDto.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("Falha ao ler JSON de cartas: " + e.getMessage(), e);
        }
        if (dto == null || dto.reinos() == null || dto.reinos().isEmpty()) {
            throw new IllegalArgumentException("Catálogo de cartas deve conter ao menos um reino.");
        }
        if (dto.cartas() == null || dto.cartas().isEmpty()) {
            throw new IllegalArgumentException("Catálogo de cartas deve conter ao menos uma carta.");
        }

        Map<Integer, Reino> reinosPorId = new HashMap<>();
        for (Reino reino : dto.reinos()) {
            if (reino == null || reinosPorId.put(reino.id(), reino) != null) {
                throw new IllegalArgumentException("Reino nulo ou com ID duplicado no catálogo.");
            }
        }

        Set<Integer> idsCartas = new HashSet<>();
        List<Carta> resultado = new ArrayList<>(dto.cartas().size());
        for (CartaDto c : dto.cartas()) {
            if (c == null) {
                throw new IllegalArgumentException("Carta nula encontrada no catálogo.");
            }
            if (!idsCartas.add(c.id())) {
                throw new IllegalArgumentException("ID de carta duplicado no catálogo: " + c.id());
            }
            Reino reino = reinosPorId.get(c.reinoId());
            if (reino == null) {
                throw new IllegalArgumentException("reinoId inexistente (" + c.reinoId() + ") na carta " + c.id());
            }
            resultado.add(new Carta(
                    c.id(),
                    c.nome(),
                    c.nomeImagem(),
                    c.descricao(),
                    c.celula(),
                    c.nivelDificuldade(),
                    reino,
                    c.propriedades(),
                    c.funcoes(),
                    c.organelas()
            ));
        }
        return List.copyOf(resultado);
    }

    private static List<Carta> carregarPadrao() {
        try (InputStream in = CartaService.class.getResourceAsStream(CATALOGO_RESOURCE)) {
            return carregarDeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException("Erro fechando recurso " + CATALOGO_RESOURCE, e);
        }
    }
}
