package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Pergunta.CategoriaPergunta;
import java.util.ArrayList;
import java.util.List;

public class PerguntaService {
    public List<Pergunta> carregarPerguntas() {
        List<Pergunta> perguntas = new ArrayList<>();

        // --- Perguntas Gerais e de Reino (REINO_TIPO) ---
        perguntas.add(new Pergunta(1, "É um organismo Eucarionte?",
                carta -> carta.getPropriedades().stream().anyMatch(p -> p.equalsIgnoreCase("Eucarionte")),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(2, "É um organismo Procarionte?",
                carta -> carta.getPropriedades().stream().anyMatch(p -> p.equalsIgnoreCase("Procarionte")),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(3, "Pertence ao Reino Fungi?",
                carta -> carta.getReino().getNome().equalsIgnoreCase("Fungi"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(4, "Pertence ao Reino Monera (Bactérias)?",
                carta -> carta.getReino().getNome().equalsIgnoreCase("Monera"),
                CategoriaPergunta.REINO_TIPO));
        perguntas.add(new Pergunta(5, "Pertence ao Reino Plantae?",
                carta -> carta.getReino().getNome().equalsIgnoreCase("Plantae"),
                CategoriaPergunta.REINO_TIPO));

        // --- Perguntas sobre Estruturas Gerais e Organelas ---
        perguntas.add(new Pergunta(6, "Possui Núcleo definido representado na carta? (Núcleo e/ou Membrana Nuclear)",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("nucleo") || o.contains("membrana_nuclear")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(7, "Possui Mitocôndria representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("mitocondria")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(8, "Possui Complexo Golgiense representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("complexo_golgiense")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(9, "Possui Membrana Plasmática representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("membrana_plasmatica")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(10, "Possui Membrana Celular representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("membrana_celular")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(11, "Possui Parede Celular representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("parede_celular")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(12, "Possui Retículo Endoplasmático representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("reticulo")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(13, "Possui Vacúolo representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("vacuolo")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(14, "Possui Cloroplasto representado na carta? (para fotossíntese)",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("cloroplasto")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(15, "Possui Lisossomos representados na carta? (para digestão celular)",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("lisossomo")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(16, "Possui Nucléolo representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("nucleolo")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(17, "Possui Microvilosidades representadas na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("microvilosidades")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(18, "Possui Plasmídio representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("plasmidio")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        // --- Perguntas específicas (ESPECIFICAS) ---

        // Adipócito
        perguntas.add(new Pergunta(19, "A célula possui Reserva de Gordura representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("reserva_de_gordura")),
                CategoriaPergunta.ESPECIFICAS));

        // Candida albicans
        perguntas.add(new Pergunta(20, "A célula possui Broto representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("broto")),
                CategoriaPergunta.ESPECIFICAS));

        // Célula Animal
        perguntas.add(new Pergunta(21, "A célula possui Centríolo e Citoesqueleto representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("centriolo")) &&
                        carta.getOrganelas().stream().anyMatch(o -> o.contains("citoesqueleto")),
                CategoriaPergunta.ESPECIFICAS));

        // Célula B Pancreática
        perguntas.add(new Pergunta(22, "A célula produz Insulina (representada na carta)?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("insulina")),
                CategoriaPergunta.ESPECIFICAS));

        // Célula Caliciforme
        perguntas.add(new Pergunta(23, "A célula possui Vesícula Secretora representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("vesicula_secretora")),
                CategoriaPergunta.ESPECIFICAS));

        // Célula de Leydig
        perguntas.add(new Pergunta(24, "A célula possui Gotículas Lipídicas representadas na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("goticulas_lipidicas")),
                CategoriaPergunta.ESPECIFICAS));

        // Célula-Guarda
        perguntas.add(new Pergunta(25, "A célula possui Ostíolo e Epiderme representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("ostiolo")) &&
                        carta.getOrganelas().stream().anyMatch(o -> o.contains("epiderme")),
                CategoriaPergunta.ESPECIFICAS));

        // Chlamydomonas sp
        perguntas.add(new Pergunta(26, "A célula possui Pirenoide e Grão de Amido representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("pirenoide")) &&
                        carta.getOrganelas().stream().anyMatch(o -> o.contains("grao_de_amido")),
                CategoriaPergunta.ESPECIFICAS));

        // Escherichia coli
        perguntas.add(new Pergunta(27, "A célula possui Fímbria representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("fimbria")),
                CategoriaPergunta.ESPECIFICAS));

        // Macrófago
        perguntas.add(new Pergunta(28, "A célula possui Pseudópode representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("pseudopode")),
                CategoriaPergunta.ESPECIFICAS));

        // Neurônio
        perguntas.add(new Pergunta(29, "A célula possui Axônio e Dendrito representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("axonio")) &&
                        carta.getOrganelas().stream().anyMatch(o -> o.contains("dendrito")),
                CategoriaPergunta.ESPECIFICAS));

        // Neutrófilo
        perguntas.add(new Pergunta(30, "A célula possui um núcleo em formato de ferradura representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("nucleo_ferradura")),
                CategoriaPergunta.ESPECIFICAS));

        // Paramecium sp
        perguntas.add(new Pergunta(31, "A célula possui Cílios representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("cilios")),
                CategoriaPergunta.ESPECIFICAS));

        // Plasmodium vivax
        perguntas.add(new Pergunta(32, "A célula possui Roptria representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("roptria")),
                CategoriaPergunta.ESPECIFICAS));

        // Rhizopus sp
        perguntas.add(new Pergunta(33, "A célula possui Esporos representados na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("esporos")),
                CategoriaPergunta.ESPECIFICAS));

        // Streptococcus sp
        perguntas.add(new Pergunta(34, "A célula possui Glicocálice representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("glicocalice")),
                CategoriaPergunta.ESPECIFICAS));

        // Treponema pallidum
        perguntas.add(new Pergunta(35, "A célula possui Flagelo Axial representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("flagelo_axial")),
                CategoriaPergunta.ESPECIFICAS));

        // Trypanosoma cruzi
        perguntas.add(new Pergunta(36, "A célula possui Membrana Ondulatória representada na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("membrana_ondulatoria")),
                CategoriaPergunta.ESPECIFICAS));

        // --- Estruturas básicas reincluídas (critério visual: representado na carta) ---
        perguntas.add(new Pergunta(37, "Possui Ribossomo representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("ribossomo")),
                CategoriaPergunta.ORGANELAS));
        perguntas.add(new Pergunta(38, "Possui Citoplasma representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("citoplasma")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));
        perguntas.add(new Pergunta(39, "Possui DNA representado na carta?",
                carta -> carta.getOrganelas().stream().anyMatch(o -> o.contains("dna")),
                CategoriaPergunta.ESTRUTURAS_GERAIS));

        return perguntas;
    }
}