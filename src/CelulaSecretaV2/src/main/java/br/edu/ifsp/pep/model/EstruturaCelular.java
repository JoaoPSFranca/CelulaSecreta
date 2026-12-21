package br.edu.ifsp.pep.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Estruturas celulares e rótulos visuais das cartas da Fase 1 (58 tokens canônicos).
 */
public enum EstruturaCelular {
    CITOPLASMA("citoplasma"),
    MEMBRANA_PLASMATICA("membrana_plasmatica"),
    MEMBRANA_CELULAR("membrana_celular"),
    PAREDE_CELULAR("parede_celular"),
    GLICOCALICE("glicocalice"),
    MEMBRANA_ONDULATORIA("membrana_ondulatoria"),
    MITOCONDRIA("mitocondria"),
    COMPLEXO_GOLGIENSE("complexo_golgiense"),
    RETICULO_ENDOPLASMATICO("reticulo_endoplasmatico"),
    RIBOSSOMO("ribossomo"),
    LISOSSOMO("lisossomo"),
    VACUOLO("vacuolo"),
    VACUOLO_CONTRACTIL("vacuolo_contractil"),
    VACUOLO_DE_ALIMENTO("vacuolo_de_alimento"),
    CLOROPLASTO("cloroplasto"),
    CENTRIOLO("centriolo"),
    CITOESQUELETO("citoesqueleto"),
    APICOPLASTO("apicoplasto"),
    VESICULA_SECRETORA("vesicula_secretora"),
    NUCLEO("nucleo"),
    NUCLEO_FERRADURA("nucleo_ferradura"),
    NUCLEOLO("nucleolo"),
    MEMBRANA_NUCLEAR("membrana_nuclear"),
    DNA("dna"),
    PLASMIDIO("plasmidio"),
    MACRONUCLEO("macronucleo"),
    MICRONUCLEO("micronucleo"),
    MICROVILOSIDADES("microvilosidades"),
    PSEUDOPODE("pseudopode"),
    AXONIO("axonio"),
    DENDRITO("dendrito"),
    CILIOS("cilios"),
    FLAGELO("flagelo"),
    FLAGELO_AXIAL("flagelo_axial"),
    FIMBRIA("fimbria"),
    ROPTRIA("roptria"),
    GRANULO_DENSO("granulo_denso"),
    GRANULOS("granulos"),
    ABERTURA_BUCAL("abertura_bucal"),
    BOCA_CELULAR("boca_celular"),
    CANAL_RADIAL("canal_radial"),
    PORO_ANAL("poro_anal"),
    SULCO_ORAL("sulco_oral"),
    OSTIOLO("ostiolo"),
    EPIDERME("epiderme"),
    PIRENOIDE("pirenoide"),
    ATP("atp"),
    CA_PLUS_PLUS("ca++"),
    GLUCOSE("glucose"),
    GLUT2("glut2"),
    INSULINA("insulina"),
    K_PLUS("k+"),
    VDCC("vdcc"),
    RESERVA_DE_GORDURA("reserva_de_gordura"),
    GOTICULAS_LIPIDICAS("goticulas_lipidicas"),
    GRAO_DE_AMIDO("grao_de_amido"),
    BROTO("broto"),
    ESPOROS("esporos");

    private static final Map<String, EstruturaCelular> POR_TOKEN = construirIndice();

    private final String token;

    EstruturaCelular(String token) {
        this.token = token;
    }

    private static Map<String, EstruturaCelular> construirIndice() {
        Map<String, EstruturaCelular> mapa = new HashMap<>();
        for (EstruturaCelular e : values()) {
            mapa.put(e.token, e);
        }
        return Map.copyOf(mapa);
    }

    @JsonValue
    public String token() {
        return token;
    }

    @JsonCreator
    public static EstruturaCelular fromToken(String raw) {
        return fromTokenOptional(raw).orElseThrow(() ->
                new IllegalArgumentException("Estrutura celular inválida ou desconhecida: " + raw));
    }

    public static Optional<EstruturaCelular> fromTokenOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(POR_TOKEN.get(raw.trim().toLowerCase(Locale.ROOT)));
    }
}
