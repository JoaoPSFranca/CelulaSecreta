package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.OrganelaInfo.CategoriaEstrutura;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Glossário centralizado carregado de {@code /data/glossario.json}, cobrindo 100%
 * de {@link EstruturaCelular#values()}.
 */
public class GlossarioService {

    public static final String GLOSSARIO_RESOURCE = "/data/glossario.json";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final TypeReference<List<GlossarioEntryDto>> LISTA_TYPE = new TypeReference<>() {};
    private static final List<OrganelaInfo> LISTA_ORDENADA = carregarPadrao();
    private static final Map<EstruturaCelular, OrganelaInfo> ENTRADAS = indexar(LISTA_ORDENADA);

    private record GlossarioEntryDto(
            EstruturaCelular token,
            String nome,
            String definicao,
            CategoriaEstrutura categoria
    ) {}

    public static List<OrganelaInfo> carregarDeStream(InputStream in) {
        if (in == null) {
            throw new IllegalArgumentException("Stream de glossário não pode ser nulo.");
        }
        final List<GlossarioEntryDto> dtos;
        try {
            dtos = MAPPER.readValue(in, LISTA_TYPE);
        } catch (IOException e) {
            throw new IllegalArgumentException("Falha ao ler JSON do glossário: " + e.getMessage(), e);
        }
        if (dtos == null || dtos.isEmpty()) {
            throw new IllegalArgumentException("Glossário JSON não pode ser vazio.");
        }

        EnumMap<EstruturaCelular, OrganelaInfo> mapa = new EnumMap<>(EstruturaCelular.class);
        List<OrganelaInfo> ordenadas = new ArrayList<>(dtos.size());
        for (GlossarioEntryDto dto : dtos) {
            if (dto == null) {
                throw new IllegalArgumentException("Entrada nula no glossário JSON.");
            }
            OrganelaInfo info = new OrganelaInfo(dto.token(), dto.nome(), dto.definicao(), dto.categoria());
            if (mapa.put(info.estrutura(), info) != null) {
                throw new IllegalArgumentException("Estrutura duplicada no glossário: " + info.token());
            }
            ordenadas.add(info);
        }

        for (EstruturaCelular estrutura : EstruturaCelular.values()) {
            if (!mapa.containsKey(estrutura)) {
                throw new IllegalArgumentException("Glossário incompleto: falta entrada para " + estrutura.token());
            }
        }
        return List.copyOf(ordenadas);
    }

    private static List<OrganelaInfo> carregarPadrao() {
        try (InputStream in = GlossarioService.class.getResourceAsStream(GLOSSARIO_RESOURCE)) {
            return carregarDeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException("Erro fechando recurso " + GLOSSARIO_RESOURCE, e);
        }
    }

    private static Map<EstruturaCelular, OrganelaInfo> indexar(List<OrganelaInfo> entradas) {
        EnumMap<EstruturaCelular, OrganelaInfo> mapa = new EnumMap<>(EstruturaCelular.class);
        for (OrganelaInfo info : entradas) {
            mapa.put(info.estrutura(), info);
        }
        return mapa;
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
    }

    public List<OrganelaInfo> listarTodos() {
        return LISTA_ORDENADA;
    }

    public Optional<OrganelaInfo> buscar(EstruturaCelular estrutura) {
        return estrutura == null ? Optional.empty() : Optional.ofNullable(ENTRADAS.get(estrutura));
    }

    public Optional<OrganelaInfo> buscarPorToken(String token) {
        return EstruturaCelular.fromTokenOptional(token).flatMap(this::buscar);
    }

    public List<OrganelaInfo> listarPorCategoria(CategoriaEstrutura categoria) {
        if (categoria == null) {
            return LISTA_ORDENADA;
        }
        return LISTA_ORDENADA.stream()
                .filter(info -> info.categoria() == categoria)
                .toList();
    }

    public List<OrganelaInfo> buscar(String termo) {
        String filtro = normalizar(termo);
        if (filtro.isEmpty()) {
            return LISTA_ORDENADA;
        }
        return LISTA_ORDENADA.stream()
                .filter(info -> normalizar(info.token()).contains(filtro)
                        || normalizar(info.nome()).contains(filtro)
                        || normalizar(info.definicao()).contains(filtro))
                .toList();
    }

    public List<OrganelaInfo> listarDaCarta(Carta carta) {
        if (carta == null) {
            return List.of();
        }
        List<OrganelaInfo> resultado = new ArrayList<>();
        for (EstruturaCelular estrutura : carta.organelas()) {
            buscar(estrutura).ifPresent(resultado::add);
        }
        return resultado;
    }
}
