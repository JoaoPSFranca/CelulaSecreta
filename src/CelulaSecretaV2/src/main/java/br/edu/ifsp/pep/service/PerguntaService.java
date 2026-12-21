package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Pergunta.CategoriaPergunta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static br.edu.ifsp.pep.model.EstruturaCelular.*;

public class PerguntaService {

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean possui(Carta carta, EstruturaCelular estrutura) {
        return carta != null && carta.possuiEstrutura(estrutura);
    }

    private static boolean possuiAlguma(Carta carta, EstruturaCelular... estruturas) {
        if (carta == null) {
            return false;
        }
        for (EstruturaCelular estrutura : estruturas) {
            if (carta.possuiEstrutura(estrutura)) {
                return true;
            }
        }
        return false;
    }

    private static boolean possuiPropriedade(Carta carta, String propriedade) {
        if (carta == null || carta.propriedades() == null) {
            return false;
        }
        String alvo = normalizar(propriedade);
        return carta.propriedades().stream().anyMatch(p -> normalizar(p).equals(alvo));
    }

    private static boolean pertenceAoReino(Carta carta, String reino) {
        if (carta == null || carta.reino() == null) {
            return false;
        }
        return normalizar(carta.reino().nome()).equals(normalizar(reino));
    }

    public List<Pergunta> carregarPerguntas() {
        List<Pergunta> perguntas = new ArrayList<>();

        // --- Perguntas Gerais e de Reino (REINO_TIPO) ---
        perguntas.add(new Pergunta(1, "É um organismo Eucarionte?",
                carta -> possuiPropriedade(carta, "Eucarionte"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(2, "É um organismo Procarionte?",
                carta -> possuiPropriedade(carta, "Procarionte"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(3, "Pertence ao Reino Fungi?",
                carta -> pertenceAoReino(carta, "Fungi"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(4, "Pertence ao Reino Monera (Bactérias)?",
                carta -> pertenceAoReino(carta, "Monera"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(5, "Pertence ao Reino Plantae?",
                carta -> pertenceAoReino(carta, "Plantae"),
                CategoriaPergunta.REINO_TIPO));

        // --- Perguntas sobre Estruturas Gerais e Organelas ---
        perguntas.add(new Pergunta(6, "Possui Núcleo representado na carta? (rótulo Núcleo, Macronúcleo ou Micronúcleo)",
                carta -> possuiAlguma(carta, NUCLEO, NUCLEO_FERRADURA, MACRONUCLEO, MICRONUCLEO),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(7, "Possui Mitocôndria representada na carta?",
                carta -> possui(carta, MITOCONDRIA),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(8, "Possui Complexo Golgiense representado na carta?",
                carta -> possui(carta, COMPLEXO_GOLGIENSE),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(9, "Possui Membrana Plasmática representada na carta?",
                carta -> possui(carta, MEMBRANA_PLASMATICA),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(10, "Possui Membrana Celular representada na carta?",
                carta -> possui(carta, MEMBRANA_CELULAR),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(11, "Possui Parede Celular representada na carta?",
                carta -> possui(carta, PAREDE_CELULAR),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(12, "Possui Retículo Endoplasmático representado na carta?",
                carta -> possui(carta, RETICULO_ENDOPLASMATICO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(13, "Possui Vacúolo representado na carta?",
                carta -> possuiAlguma(carta, VACUOLO, VACUOLO_CONTRACTIL, VACUOLO_DE_ALIMENTO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(14, "Possui Cloroplasto representado na carta? (para fotossíntese)",
                carta -> possui(carta, CLOROPLASTO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(15, "Possui Lisossomos representados na carta? (para digestão celular)",
                carta -> possui(carta, LISOSSOMO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(16, "Possui Nucléolo representado na carta?",
                carta -> possui(carta, NUCLEOLO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(17, "Possui Microvilosidades representadas na carta?",
                carta -> possui(carta, MICROVILOSIDADES),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(18, "Possui Plasmídio representado na carta?",
                carta -> possui(carta, PLASMIDIO),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        // --- Perguntas específicas (ESPECIFICAS) ---
        perguntas.add(new Pergunta(19, "A célula possui Reserva de Gordura representada na carta?",
                carta -> possui(carta, RESERVA_DE_GORDURA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(20, "A célula possui Broto representado na carta?",
                carta -> possui(carta, BROTO),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(21, "A célula possui Centríolo e Citoesqueleto representados na carta?",
                carta -> possui(carta, CENTRIOLO) && possui(carta, CITOESQUELETO),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(22, "A célula produz Insulina (representada na carta)?",
                carta -> possui(carta, INSULINA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(23, "A célula possui Vesícula Secretora representada na carta?",
                carta -> possui(carta, VESICULA_SECRETORA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(24, "A célula possui Gotículas Lipídicas representadas na carta?",
                carta -> possui(carta, GOTICULAS_LIPIDICAS),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(25, "A célula possui Ostíolo e Epiderme representados na carta?",
                carta -> possui(carta, OSTIOLO) && possui(carta, EPIDERME),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(26, "A célula possui Pirenoide e Grão de Amido representados na carta?",
                carta -> possui(carta, PIRENOIDE) && possui(carta, GRAO_DE_AMIDO),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(27, "A célula possui Fímbria representada na carta?",
                carta -> possui(carta, FIMBRIA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(28, "A célula possui Pseudópode representado na carta?",
                carta -> possui(carta, PSEUDOPODE),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(29, "A célula possui Axônio e Dendrito representados na carta?",
                carta -> possui(carta, AXONIO) && possui(carta, DENDRITO),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(30, "A célula possui um núcleo em formato de ferradura representado na carta?",
                carta -> possui(carta, NUCLEO_FERRADURA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(31, "A célula possui Cílios representados na carta?",
                carta -> possui(carta, CILIOS),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(32, "A célula possui Roptria representada na carta?",
                carta -> possui(carta, ROPTRIA),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(33, "A célula possui Esporos representados na carta?",
                carta -> possui(carta, ESPOROS),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(34, "A célula possui Glicocálice representado na carta?",
                carta -> possui(carta, GLICOCALICE),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(35, "A célula possui Flagelo Axial representado na carta?",
                carta -> possui(carta, FLAGELO_AXIAL),
                CategoriaPergunta.ESPECIFICAS));
        perguntas.add(new Pergunta(36, "A célula possui Membrana Ondulatória representada na carta?",
                carta -> possui(carta, MEMBRANA_ONDULATORIA),
                CategoriaPergunta.ESPECIFICAS));

        // --- Estruturas básicas reincluídas (critério visual: representado na carta) ---
        perguntas.add(new Pergunta(37, "Possui Ribossomo representado na carta?",
                carta -> possui(carta, RIBOSSOMO),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(38, "Possui Citoplasma representado na carta?",
                carta -> possui(carta, CITOPLASMA),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(39, "Possui DNA representado na carta?",
                carta -> possui(carta, DNA),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(40, "Possui Membrana Nuclear representada na carta?",
                carta -> possui(carta, MEMBRANA_NUCLEAR),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        return perguntas;
    }
}
