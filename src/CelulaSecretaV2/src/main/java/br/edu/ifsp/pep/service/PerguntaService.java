package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Pergunta.CategoriaPergunta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PerguntaService {

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean possuiToken(Carta carta, String tokenEsperado) {
        if (carta == null || carta.getOrganelas() == null) {
            return false;
        }
        String alvo = normalizar(tokenEsperado);
        return carta.getOrganelas().stream().anyMatch(o -> normalizar(o).equals(alvo));
    }

    private static boolean possuiAlgumToken(Carta carta, String... tokensEsperados) {
        if (carta == null || carta.getOrganelas() == null) {
            return false;
        }
        for (String token : tokensEsperados) {
            String alvo = normalizar(token);
            if (carta.getOrganelas().stream().anyMatch(o -> normalizar(o).equals(alvo))) {
                return true;
            }
        }
        return false;
    }

    private static boolean possuiPropriedade(Carta carta, String propriedade) {
        if (carta == null || carta.getPropriedades() == null) {
            return false;
        }
        String alvo = normalizar(propriedade);
        return carta.getPropriedades().stream().anyMatch(p -> normalizar(p).equals(alvo));
    }

    private static boolean pertenceAoReino(Carta carta, String reino) {
        if (carta == null || carta.getReino() == null) {
            return false;
        }
        return normalizar(carta.getReino().getNome()).equals(normalizar(reino));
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
        perguntas.add(new Pergunta(6, "Possui Núcleo definido representado na carta? (Núcleo e/ou Membrana Nuclear)",
                carta -> possuiAlgumToken(carta, "nucleo", "nucleo_ferradura", "membrana_nuclear", "macronucleo", "micronucleo"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(7, "Possui Mitocôndria representada na carta?",
                carta -> possuiToken(carta, "mitocondria"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(8, "Possui Complexo Golgiense representado na carta?",
                carta -> possuiToken(carta, "complexo_golgiense"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(9, "Possui Membrana Plasmática representada na carta?",
                carta -> possuiToken(carta, "membrana_plasmatica"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(10, "Possui Membrana Celular representada na carta?",
                carta -> possuiToken(carta, "membrana_celular"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(11, "Possui Parede Celular representada na carta?",
                carta -> possuiToken(carta, "parede_celular"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(12, "Possui Retículo Endoplasmático representado na carta?",
                carta -> possuiToken(carta, "reticulo_endoplasmatico"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(13, "Possui Vacúolo representado na carta?",
                carta -> possuiAlgumToken(carta, "vacuolo", "vacuolo_contractil", "vacuolo_de_alimento"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(14, "Possui Cloroplasto representado na carta? (para fotossíntese)",
                carta -> possuiToken(carta, "cloroplasto"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(15, "Possui Lisossomos representados na carta? (para digestão celular)",
                carta -> possuiToken(carta, "lisossomo"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(16, "Possui Nucléolo representado na carta?",
                carta -> possuiToken(carta, "nucleolo"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(17, "Possui Microvilosidades representadas na carta?",
                carta -> possuiToken(carta, "microvilosidades"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(18, "Possui Plasmídio representado na carta?",
                carta -> possuiToken(carta, "plasmidio"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        // --- Perguntas específicas (ESPECIFICAS) ---

        // Adipócito
        perguntas.add(new Pergunta(19, "A célula possui Reserva de Gordura representada na carta?",
                carta -> possuiToken(carta, "reserva_de_gordura"),
                CategoriaPergunta.ESPECIFICAS));

        // Candida albicans
        perguntas.add(new Pergunta(20, "A célula possui Broto representado na carta?",
                carta -> possuiToken(carta, "broto"),
                CategoriaPergunta.ESPECIFICAS));

        // Célula Animal
        perguntas.add(new Pergunta(21, "A célula possui Centríolo e Citoesqueleto representados na carta?",
                carta -> possuiToken(carta, "centriolo") && possuiToken(carta, "citoesqueleto"),
                CategoriaPergunta.ESPECIFICAS));

        // Célula B Pancreática
        perguntas.add(new Pergunta(22, "A célula produz Insulina (representada na carta)?",
                carta -> possuiToken(carta, "insulina"),
                CategoriaPergunta.ESPECIFICAS));

        // Célula Caliciforme
        perguntas.add(new Pergunta(23, "A célula possui Vesícula Secretora representada na carta?",
                carta -> possuiToken(carta, "vesicula_secretora"),
                CategoriaPergunta.ESPECIFICAS));

        // Célula de Leydig
        perguntas.add(new Pergunta(24, "A célula possui Gotículas Lipídicas representadas na carta?",
                carta -> possuiToken(carta, "goticulas_lipidicas"),
                CategoriaPergunta.ESPECIFICAS));

        // Célula-Guarda
        perguntas.add(new Pergunta(25, "A célula possui Ostíolo e Epiderme representados na carta?",
                carta -> possuiToken(carta, "ostiolo") && possuiToken(carta, "epiderme"),
                CategoriaPergunta.ESPECIFICAS));

        // Chlamydomonas sp
        perguntas.add(new Pergunta(26, "A célula possui Pirenoide e Grão de Amido representados na carta?",
                carta -> possuiToken(carta, "pirenoide") && possuiToken(carta, "grao_de_amido"),
                CategoriaPergunta.ESPECIFICAS));

        // Escherichia coli
        perguntas.add(new Pergunta(27, "A célula possui Fímbria representada na carta?",
                carta -> possuiToken(carta, "fimbria"),
                CategoriaPergunta.ESPECIFICAS));

        // Macrófago
        perguntas.add(new Pergunta(28, "A célula possui Pseudópode representado na carta?",
                carta -> possuiToken(carta, "pseudopode"),
                CategoriaPergunta.ESPECIFICAS));

        // Neurônio
        perguntas.add(new Pergunta(29, "A célula possui Axônio e Dendrito representados na carta?",
                carta -> possuiToken(carta, "axonio") && possuiToken(carta, "dendrito"),
                CategoriaPergunta.ESPECIFICAS));

        // Neutrófilo
        perguntas.add(new Pergunta(30, "A célula possui um núcleo em formato de ferradura representado na carta?",
                carta -> possuiToken(carta, "nucleo_ferradura"),
                CategoriaPergunta.ESPECIFICAS));

        // Paramecium sp
        perguntas.add(new Pergunta(31, "A célula possui Cílios representados na carta?",
                carta -> possuiToken(carta, "cilios"),
                CategoriaPergunta.ESPECIFICAS));

        // Plasmodium vivax
        perguntas.add(new Pergunta(32, "A célula possui Roptria representada na carta?",
                carta -> possuiToken(carta, "roptria"),
                CategoriaPergunta.ESPECIFICAS));

        // Rhizopus sp
        perguntas.add(new Pergunta(33, "A célula possui Esporos representados na carta?",
                carta -> possuiToken(carta, "esporos"),
                CategoriaPergunta.ESPECIFICAS));

        // Streptococcus sp
        perguntas.add(new Pergunta(34, "A célula possui Glicocálice representado na carta?",
                carta -> possuiToken(carta, "glicocalice"),
                CategoriaPergunta.ESPECIFICAS));

        // Treponema pallidum
        perguntas.add(new Pergunta(35, "A célula possui Flagelo Axial representado na carta?",
                carta -> possuiToken(carta, "flagelo_axial"),
                CategoriaPergunta.ESPECIFICAS));

        // Trypanosoma cruzi
        perguntas.add(new Pergunta(36, "A célula possui Membrana Ondulatória representada na carta?",
                carta -> possuiToken(carta, "membrana_ondulatoria"),
                CategoriaPergunta.ESPECIFICAS));

        // --- Estruturas básicas reincluídas (critério visual: representado na carta) ---
        perguntas.add(new Pergunta(37, "Possui Ribossomo representado na carta?",
                carta -> possuiToken(carta, "ribossomo"),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(38, "Possui Citoplasma representado na carta?",
                carta -> possuiToken(carta, "citoplasma"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(39, "Possui DNA representado na carta?",
                carta -> possuiToken(carta, "dna"),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        return perguntas;
    }
}
