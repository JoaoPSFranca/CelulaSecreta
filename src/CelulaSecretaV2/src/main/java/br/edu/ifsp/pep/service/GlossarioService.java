package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.OrganelaInfo.CategoriaEstrutura;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Glossário centralizado cobrindo 100% dos tokens de estruturas presentes em CartaService.
 */
public class GlossarioService {

    private static final Map<String, OrganelaInfo> ENTRADAS = construirEntradas();
    private static final List<OrganelaInfo> LISTA_ORDENADA = List.copyOf(ENTRADAS.values());

    private static Map<String, OrganelaInfo> construirEntradas() {
        List<OrganelaInfo> itens = List.of(
                // --- Envoltórios e Citoplasma ---
                new OrganelaInfo("citoplasma", "Citoplasma",
                        "Região interna da célula preenchida pelo citosol onde ocorrem reações metabólicas e ficam imersas as organelas e estruturas celulares. Presente em toda célula viva (nem sempre rotulado em todas as cartas).",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),
                new OrganelaInfo("membrana_plasmatica", "Membrana Plasmática",
                        "Bicamada lipídica com proteínas que envolve a célula e controla a entrada e saída de substâncias. Biologicamente é sinônimo de 'Membrana Celular' — nas cartas, ambos os rótulos aparecem conforme a ilustração original.",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),
                new OrganelaInfo("membrana_celular", "Membrana Celular",
                        "Outro nome para a membrana plasmática: barreira seletiva que separa o meio interno do externo. Biologicamente é sinônimo de 'Membrana Plasmática'; nas perguntas da Fase 1, verifique qual rótulo está representado na carta.",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),
                new OrganelaInfo("parede_celular", "Parede Celular",
                        "Camada rígida externa à membrana plasmática que dá sustentação e proteção (celulose em plantas, quitina em fungos e peptideoglicano em bactérias). Nas perguntas, vale quando está rotulada na carta.",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),
                new OrganelaInfo("glicocalice", "Glicocálice",
                        "Revestimento externo rico em carboidratos que protege bactérias e outras células, auxiliando na adesão a superfícies e na defesa contra o sistema imune.",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),
                new OrganelaInfo("membrana_ondulatoria", "Membrana Ondulatória",
                        "Prega flexível da membrana ligada ao flagelo em protozoários como o Trypanosoma cruzi, auxiliando na locomoção em meios líquidos viscosos (como o sangue).",
                        CategoriaEstrutura.ENVOLTORIO_CITOPLASMA),

                // --- Organelas ---
                new OrganelaInfo("mitocondria", "Mitocôndria",
                        "Organela de dupla membrana responsável pela respiração celular aeróbica e pela produção de grande parte do ATP (energia) em células eucariontes. Possui DNA e ribossomos próprios.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("complexo_golgiense", "Complexo Golgiense",
                        "Conjunto de bolsas membranosas empilhadas que modifica (como em etapas finais da glicosilação), empacota e endereça proteínas e lipídeos para secreção ou outras organelas.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("reticulo_endoplasmatico", "Retículo Endoplasmático",
                        "Rede de membranas ligada ao envoltório nuclear. A porção rugosa (com ribossomos) sintetiza proteínas; a porção lisa produz lipídeos, armazena cálcio e atua na detoxificação.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("ribossomo", "Ribossomo",
                        "Estrutura responsável pela síntese de proteínas (tradução do RNAm). Presente em TODAS as células — procariontes e eucariontes — sendo a única organela não membranosa comum a bactérias.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("lisossomo", "Lisossomo",
                        "Vesícula com enzimas digestivas ácidas que degradam partículas vindas de fora (heterofagia) e componentes internos envelhecidos (autofagia). Clássico em células animais; em vegetais, esse papel é desempenhado principalmente pelo vacúolo central.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("vacuolo", "Vacúolo",
                        "Compartimento membranoso que armazena água, nutrientes e pigmentos, regula o pH e ajuda no equilíbrio osmótico e digestão em plantas, fungos e protistas.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("vacuolo_contractil", "Vacúolo Contrátil",
                        "Vacúolo especializado em protozoários de água doce (como Paramecium sp) que bombeia o excesso de água para fora da célula, evitando seu rompimento.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("vacuolo_de_alimento", "Vacúolo de Alimento",
                        "Vesícula formada após a captura de partículas alimentares (fagocitose), onde enzimas digerem o alimento dentro do protozoário.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("cloroplasto", "Cloroplasto",
                        "Organela com clorofila onde ocorre a fotossíntese em células vegetais e algas eucariontes (como Chlamydomonas sp), convertendo energia luminosa em energia química.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("centriolo", "Centríolo",
                        "Estrutura cilíndrica formada por microtúbulos presente em células animais; organiza o centrossomo, importante na divisão celular e na formação de cílios e flagelos.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("citoesqueleto", "Citoesqueleto",
                        "Rede de filamentos de actina, microtúbulos e filamentos intermediários que sustenta a forma celular, dá resistência mecânica e permite movimento e transporte interno.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("apicoplasto", "Apicoplasto",
                        "Organela vestigial não fotossintética exclusiva de protozoários apicomplexos (como Plasmodium vivax), essencial para a síntese de lipídeos e sobrevivência do parasita.",
                        CategoriaEstrutura.ORGANELA),
                new OrganelaInfo("vesicula_secretora", "Vesícula Secretora",
                        "Pequena bolsa membranosa que transporta substâncias produzidas pela célula (como muco ou hormônios) até a membrana plasmática para serem liberadas.",
                        CategoriaEstrutura.ORGANELA),

                // --- Núcleo e Material Genético ---
                new OrganelaInfo("nucleo", "Núcleo",
                        "Compartimento delimitado por membrana presente em células eucariontes que abriga a maior parte do DNA e coordena a atividade celular.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("nucleo_ferradura", "Núcleo em Ferradura",
                        "Rótulo usado na carta do Neutrófilo para indicar o núcleo curvado representado na ilustração. Biologicamente, neutrófilos maduros costumam ter núcleo multilobulado (segmentado); o formato em bastonete/ferradura é típico de formas jovens.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("nucleolo", "Nucléolo",
                        "Região densa dentro do núcleo eucariótico especializada na síntese de RNA ribossômico e na montagem inicial das subunidades dos ribossomos.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("membrana_nuclear", "Membrana Nuclear",
                        "Também chamada de carioteca ou envoltório nuclear: dupla membrana com poros que separa o núcleo do citoplasma nas células eucariontes.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("dna", "DNA",
                        "Ácido desoxirribonucleico: molécula que carrega as instruções genéticas de todo ser vivo celular (no núcleo em eucariontes e disperso no nucleoide em procariontes).",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("plasmidio", "Plasmídeo",
                        "Pequena molécula circular de DNA extracromossômico comum em muitas bactérias, frequentemente associada à resistência a antibióticos.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("macronucleo", "Macronúcleo",
                        "Núcleo maior encontrado em ciliados como o Paramecium sp, responsável por controlar o metabolismo e o funcionamento cotidiano da célula.",
                        CategoriaEstrutura.NUCLEO_GENETICA),
                new OrganelaInfo("micronucleo", "Micronúcleo",
                        "Núcleo menor presente em ciliados como o Paramecium sp, responsável pela reprodução e preservação do material genético hereditário.",
                        CategoriaEstrutura.NUCLEO_GENETICA),

                // --- Estruturas Especializadas ---
                new OrganelaInfo("microvilosidades", "Microvilosidades",
                        "Dobras finas da membrana plasmática em forma de 'dedos' que aumentam drasticamente a área de superfície, facilitando absorção ou secreção em epitélios.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("pseudopode", "Pseudópode",
                        "Prolongamento temporário do citoplasma ('falso pé') usado por células como macrófagos para se locomover e englobar partículas (fagocitose).",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("axonio", "Axônio",
                        "Prolongamento longo e geralmente único do neurônio que conduz impulsos nervosos para longe do corpo celular em direção a outras células.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("dendrito", "Dendrito",
                        "Ramificação do neurônio especializada em receber sinais e estímulos químicos de outros neurônios e transmiti-los ao corpo celular.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("cilios", "Cílios",
                        "Filamentos curtos e numerosos na superfície celular que batem de forma coordenada para locomoção (como em Paramecium sp) ou movimentação de fluidos.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("flagelo", "Flagelo",
                        "Apêndice longo em forma de chicote usado para locomoção em meios líquidos por certas algas (como Chlamydomonas sp), protozoários e gametas.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("flagelo_axial", "Flagelo Axial",
                        "Filamento interno presente em bactérias espiraladas (espiroquetas, como Treponema pallidum) que gira ao redor da célula e permite seu deslocamento em 'saca-rolhas'.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("fimbria", "Fímbria",
                        "Filamentos curtos e numerosos na superfície de bactérias como Escherichia coli que permitem adesão a tecidos e superfícies.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("roptria", "Roptria",
                        "Organela secretora em forma de clava de protozoários apicomplexos (como Plasmodium vivax) usada para invadir a célula hospedeira.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("granulo_denso", "Grânulo Denso",
                        "Vesícula secretora encontrada em apicomplexos como Plasmodium vivax que libera proteínas após a invasão da célula hospedeira.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("granulos", "Grânulos",
                        "Vesículas citoplasmáticas cheias de enzimas e substâncias antimicrobianas presentes em leucócitos como o neutrófilo para combater invasores.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("abertura_bucal", "Abertura Bucal",
                        "Região de entrada do alimento em protozoários ciliados (como Paramecium sp), situada ao final do sulco oral.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("boca_celular", "Boca Celular (Citóstoma)",
                        "Ponto específico da superfície de certos protozoários onde o alimento entra na célula para formar vacúolos de alimento.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("canal_radial", "Canal Radial",
                        "Conduto que coleta água do citoplasma e a conduz até o vacúolo contrátil em protozoários ciliados como Paramecium sp.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("poro_anal", "Poro Anal (Citoprocto)",
                        "Região da membrana de protozoários ciliados por onde são eliminados os resíduos não digeridos dos vacúolos de alimento.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("sulco_oral", "Sulco Oral",
                        "Depressão revestida por cílios na superfície do Paramecium sp que direciona partículas de alimento até a abertura bucal.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("ostiolo", "Ostíolo",
                        "Abertura (poro) do estômato delimitada pelas células-guarda nas folhas, por onde ocorrem trocas gasosas (CO₂, O₂) e transpiração.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("epiderme", "Epiderme Vegetal",
                        "Camada externa de células que reveste folhas e caules jovens, onde ficam inseridos os estômatos e suas células-guarda.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),
                new OrganelaInfo("pirenoide", "Pirenoide",
                        "Região rica em enzimas dentro do cloroplasto de algas como Chlamydomonas sp que concentra CO₂ para a fotossíntese e acumula amido ao redor.",
                        CategoriaEstrutura.ESTRUTURA_ESPECIALIZADA),

                // --- Moléculas, Íons e Canais (Célula B Pancreática) ---
                new OrganelaInfo("atp", "ATP",
                        "Adenosina trifosfato: principal molécula transportadora de energia usada pela célula; na célula beta pancreática, o aumento de ATP dispara o fechamento dos canais de K⁺.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("ca++", "Íons Cálcio (Ca²⁺)",
                        "Mensageiros químicos essenciais; quando entram na célula beta pancreática pelos canais VDCC, estimulam a liberação das vesículas de insulina.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("glucose", "Glicose (Glucose)",
                        "Açúcar simples usado como principal fonte de energia celular; sua elevação no sangue sinaliza à célula beta pancreática a secreção de insulina.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("glut2", "GLUT2",
                        "Proteína transportadora de glicose presente na membrana da célula beta pancreática que permite a entrada da glicose do sangue para o citoplasma.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("insulina", "Insulina",
                        "Hormônio proteico produzido e secretado pelas células beta do pâncreas que reduz a glicose no sangue facilitando sua entrada em outros tecidos.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("k+", "Íons Potássio (K⁺)",
                        "Íons controlados por canais sensíveis a ATP na célula beta pancreática; quando esses canais se fecham, a membrana despolariza e aciona a entrada de Ca²⁺.",
                        CategoriaEstrutura.MOLECULA_CANAL),
                new OrganelaInfo("vdcc", "VDCC (Canal de Cálcio)",
                        "Canal de cálcio dependente de voltagem na membrana plasmática: abre-se após a despolarização da célula beta pancreática, permitindo o influxo de Ca²⁺.",
                        CategoriaEstrutura.MOLECULA_CANAL),

                // --- Morfologia e Outras Estruturas ---
                new OrganelaInfo("reserva_de_gordura", "Reserva de Gordura",
                        "Grande gota de lipídeos (triglicerídeos) que ocupa quase todo o interior do adipócito, armazenando energia e atuando como isolante térmico.",
                        CategoriaEstrutura.MORFOLOGIA_OUTROS),
                new OrganelaInfo("goticulas_lipidicas", "Gotículas Lipídicas",
                        "Pequenas reservas de lipídeos no citoplasma usadas como matéria-prima para síntese de hormônios esteroides, como a testosterona na célula de Leydig.",
                        CategoriaEstrutura.MORFOLOGIA_OUTROS),
                new OrganelaInfo("grao_de_amido", "Grão de Amido",
                        "Reserva energética de carboidratos (polissacarídeo) armazenada ao redor do pirenoide em algas verdes como Chlamydomonas sp.",
                        CategoriaEstrutura.MORFOLOGIA_OUTROS),
                new OrganelaInfo("broto", "Broto",
                        "Saliente reprodutivo formado por leveduras (como Candida albicans) durante o brotamento, um tipo de reprodução assexuada.",
                        CategoriaEstrutura.MORFOLOGIA_OUTROS),
                new OrganelaInfo("esporos", "Esporos",
                        "Estruturas de reprodução e resistência produzidas por fungos como Rhizopus sp que germinam dando origem a novos indivíduos.",
                        CategoriaEstrutura.MORFOLOGIA_OUTROS)
        );

        Map<String, OrganelaInfo> mapa = new LinkedHashMap<>();
        for (OrganelaInfo info : itens) {
            if (mapa.put(normalizar(info.token()), info) != null) {
                throw new IllegalStateException("Token duplicado no glossário: " + info.token());
            }
        }
        return Collections.unmodifiableMap(mapa);
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
    }

    public List<OrganelaInfo> listarTodos() {
        return LISTA_ORDENADA;
    }

    public Optional<OrganelaInfo> buscarPorToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(ENTRADAS.get(normalizar(token)));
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
        if (carta == null || carta.getOrganelas() == null) {
            return List.of();
        }
        List<OrganelaInfo> resultado = new ArrayList<>();
        for (String token : carta.getOrganelas()) {
            buscarPorToken(token).ifPresent(resultado::add);
        }
        return resultado;
    }
}
