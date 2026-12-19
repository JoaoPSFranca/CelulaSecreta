package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ChallengeService {

    private static final List<ChallengeItem> DESAFIOS = List.copyOf(criarDesafios());
    private static final Map<Integer, ChallengeItem> DESAFIOS_POR_ID = indexarPorId(DESAFIOS);

    private static Map<Integer, ChallengeItem> indexarPorId(List<ChallengeItem> itens) {
        Map<Integer, ChallengeItem> mapa = new LinkedHashMap<>();
        for (ChallengeItem item : itens) {
            if (mapa.put(item.id(), item) != null) {
                throw new IllegalStateException("ID de desafio duplicado: " + item.id());
            }
        }
        return Collections.unmodifiableMap(mapa);
    }

    private static List<ChallengeItem> criarDesafios() {
        List<ChallengeItem> desafios = new ArrayList<>();

        // ============ MEMBRANA PLASMÁTICA ============
        desafios.add(new ChallengeItem(1,
                "Qual estrutura é responsável pela delimitação e proteção celular?",
                List.of("Membrana Plasmática", "Parede Celular", "Citoesqueleto", "Cápsula"),
                "Membrana Plasmática",
                "A membrana plasmática é a bicamada lipídica com proteínas que delimita toda célula, controla o que entra e sai e protege o meio interno.",
                "Membrana Plasmática",
                1
        ));

        desafios.add(new ChallengeItem(2,
                "Qual função NÃO é realizada pela membrana plasmática?",
                List.of("Transporte seletivo", "Recepção de estímulos", "Síntese de proteínas", "Reconhecimento celular"),
                "Síntese de proteínas",
                "A membrana realiza transporte seletivo, recepção de sinais e reconhecimento celular; a síntese de proteínas ocorre nos ribossomos.",
                "Membrana Plasmática",
                1
        ));

        // ============ COMPLEXO DE GOLGI ============
        desafios.add(new ChallengeItem(3,
                "Qual organela modifica, empacota e endereça proteínas (incluindo etapas finais de glicosilação)?",
                List.of("Complexo de Golgi", "Mitocôndria", "Ribossomo", "Lisossomo"),
                "Complexo de Golgi",
                "O Complexo de Golgi processa, finaliza a glicosilação, empacota em vesículas e direciona proteínas e lipídeos para seus destinos.",
                "Complexo de Golgi",
                2
        ));

        desafios.add(new ChallengeItem(4,
                "Qual organela sintetiza lipídeos como glicolipídios e esfingomielina?",
                List.of("Mitocôndria", "Peroxissomo", "Complexo de Golgi", "Retículo Endoplasmático Liso"),
                "Complexo de Golgi",
                "Além do processamento de proteínas, o Complexo de Golgi sintetiza esfingomielina e glicolipídios usados na membrana plasmática.",
                "Complexo de Golgi",
                3
        ));

        // ============ RETÍCULO ENDOPLASMÁTICO ============
        desafios.add(new ChallengeItem(5,
                "Onde ocorre a síntese de fosfolipídeos, esteroides e gorduras?",
                List.of("Retículo Endoplasmático Rugoso", "Complexo de Golgi", "Retículo Endoplasmático Liso", "Peroxissomo"),
                "Retículo Endoplasmático Liso",
                "O retículo endoplasmático liso (sem ribossomos aderidos) abriga as enzimas responsáveis pela síntese de fosfolipídeos, esteroides e outros lipídeos.",
                "Retículo Endoplasmático",
                2
        ));

        desafios.add(new ChallengeItem(6,
                "Qual organela atua na detoxificação do organismo, convertendo substâncias tóxicas em produtos solúveis?",
                List.of("Lisossomo", "Peroxissomo", "Retículo Endoplasmático Liso", "Complexo de Golgi"),
                "Retículo Endoplasmático Liso",
                "Nas células do fígado, o retículo endoplasmático liso modifica medicamentos e compostos tóxicos, tornando-os mais solúveis para excreção.",
                "Retículo Endoplasmático",
                2
        ));

        desafios.add(new ChallengeItem(7,
                "Em células musculares, qual estrutura armazena cálcio para as contrações?",
                List.of("Mitocôndria", "Retículo Endoplasmático Liso", "Sarcômero", "Vacúolo"),
                "Retículo Endoplasmático Liso",
                "No músculo, o retículo endoplasmático liso especializado (retículo sarcoplasmático) armazena íons Ca²⁺ e os libera para disparar a contração.",
                "Retículo Endoplasmático",
                2
        ));

        // ============ RIBOSSOMO ============
        desafios.add(new ChallengeItem(8,
                "Qual organela funciona como 'fábrica' que lê o RNA mensageiro para formar proteínas?",
                List.of("Ribossomo", "Complexo de Golgi", "Núcleo", "Retículo Endoplasmático"),
                "Ribossomo",
                "O ribossomo está presente tanto em procariontes quanto em eucariontes e realiza a leitura do RNAm para unir aminoácidos em proteínas.",
                "Ribossomo",
                1
        ));

        desafios.add(new ChallengeItem(9,
                "O processo de união de aminoácidos para formar cadeias de proteínas é chamado de:",
                List.of("Transcrição", "Replicação", "Tradução", "Glicosilação"),
                "Tradução",
                "Na tradução, o ribossomo converte a sequência de códons do RNA mensageiro em uma cadeia de aminoácidos (proteína).",
                "Ribossomo",
                2
        ));

        // ============ LISOSSOMO ============
        desafios.add(new ChallengeItem(10,
                "Qual organela realiza a digestão intracelular de materiais externos e componentes envelhecidos?",
                List.of("Peroxissomo", "Lisossomo", "Vacúolo", "Complexo de Golgi"),
                "Lisossomo",
                "Os lisossomos contêm enzimas digestivas ácidas que degradam partículas internalizadas e estruturas celulares danificadas.",
                "Lisossomo",
                1
        ));

        desafios.add(new ChallengeItem(11,
                "A digestão de componentes celulares envelhecidos ou danificados é chamada de:",
                List.of("Heterofagia", "Autofagia", "Apoptose", "Fagocitose"),
                "Autofagia",
                "Na autofagia ('comer a si mesmo'), a célula recicla suas próprias organelas velhas ou danificadas por meio de lisossomos.",
                "Lisossomo",
                2
        ));

        // ============ PEROXISSOMO ============
        desafios.add(new ChallengeItem(12,
                "Qual organela é responsável pela degradação de peróxido de hidrogênio?",
                List.of("Lisossomo", "Mitocôndria", "Peroxissomo", "Vacúolo"),
                "Peroxissomo",
                "O peroxissomo contém a enzima catalase, que converte peróxido de hidrogênio (H₂O₂), uma substância tóxica, em água e oxigênio.",
                "Peroxissomo",
                1
        ));

        desafios.add(new ChallengeItem(13,
                "Além do retículo endoplasmático liso, qual organela participa da degradação do etanol (via catalase) no fígado?",
                List.of("Lisossomo", "Peroxissomo", "Mitocôndria", "Complexo de Golgi"),
                "Peroxissomo",
                "Nos hepatócitos, a catalase dos peroxissomos também oxida o etanol, complementando a atuação do retículo endoplasmático liso.",
                "Peroxissomo",
                2
        ));

        desafios.add(new ChallengeItem(14,
                "Além do retículo endoplasmático, qual organela possui enzimas para síntese de colesterol?",
                List.of("Complexo de Golgi", "Mitocôndria", "Peroxissomo", "Lisossomo"),
                "Peroxissomo",
                "Os peroxissomos participam de etapas iniciais da síntese de colesterol e de lipídeos essenciais para a bainha de mielina.",
                "Peroxissomo",
                3
        ));

        // ============ MITOCÔNDRIA ============
        desafios.add(new ChallengeItem(15,
                "Qual organela é conhecida como a 'usina de energia' da célula?",
                List.of("Cloroplasto", "Mitocôndria", "Núcleo", "Peroxissomo"),
                "Mitocôndria",
                "Por meio da respiração celular aeróbica, a mitocôndria gera a maior parte do ATP que abastece as atividades das células eucariontes.",
                "Mitocôndria",
                1
        ));

        desafios.add(new ChallengeItem(16,
                "Além da produção de ATP, qual função a mitocôndria NÃO realiza?",
                List.of("Homeostase do cálcio", "Apoptose", "Fotossíntese", "Geração de espécies reativas de oxigênio"),
                "Fotossíntese",
                "Mitocôndrias regulam cálcio, participam da apoptose e geram espécies reativas de oxigênio (além de sintetizar proteínas próprias); a fotossíntese ocorre nos cloroplastos.",
                "Mitocôndria",
                2
        ));

        // ============ CITOESQUELETO ============
        desafios.add(new ChallengeItem(17,
                "Quais são os três componentes principais do citoesqueleto?",
                List.of("Actina, miosina e tubulina", "Filamentos de actina, microtúbulos e filamentos intermediários", "Microfilamentos, macrofilamentos e nanofilamentos", "Actina, colágeno e elastina"),
                "Filamentos de actina, microtúbulos e filamentos intermediários",
                "O citoesqueleto é formado por três redes proteicas distintas: microfilamentos de actina, microtúbulos e filamentos intermediários.",
                "Citoesqueleto",
                2
        ));

        desafios.add(new ChallengeItem(18,
                "Qual componente do citoesqueleto é especializado em resistir a tensões mecânicas na célula?",
                List.of("Filamentos de actina (microfilamentos)", "Microtúbulos", "Filamentos intermediários", "Centríolos"),
                "Filamentos intermediários",
                "Os filamentos intermediários formam cabos proteicos muito resistentes (como queratina e lâminas nucleares) que absorvem tensões mecânicas.",
                "Citoesqueleto",
                3
        ));

        desafios.add(new ChallengeItem(19,
                "Qual componente do citoesqueleto constitui diretamente as fibras do fuso mitótico durante a divisão celular?",
                List.of("Filamentos de actina", "Filamentos intermediários", "Microtúbulos", "Lisossomos"),
                "Microtúbulos",
                "As fibras do fuso mitótico são formadas por microtúbulos, que se ligam aos cromossomos e os separam para as células-filhas.",
                "Citoesqueleto",
                2
        ));

        desafios.add(new ChallengeItem(20,
                "As proteínas motoras cinesinas e dineínas transportam vesículas através de qual estrutura?",
                List.of("Filamentos de actina", "Microtúbulos", "Filamentos intermediários", "Retículo Endoplasmático"),
                "Microtúbulos",
                "Cinesinas e dineínas funcionam como 'motores' que caminham ao longo dos trilhos de microtúbulos carregando vesículas e organelas.",
                "Citoesqueleto",
                3
        ));

        // ============ NÚCLEO ============
        desafios.add(new ChallengeItem(21,
                "Qual estrutura abriga a maior parte do DNA celular?",
                List.of("Mitocôndria", "Núcleo", "Ribossomo", "Cloroplasto"),
                "Núcleo",
                "Nas células eucariontes, o núcleo guarda e protege a maior parte do DNA na forma de cromatina, separado do citoplasma pelo envoltório nuclear.",
                "Núcleo",
                1
        ));

        desafios.add(new ChallengeItem(22,
                "Onde ocorre a transcrição do DNA em RNA nas células eucarióticas?",
                List.of("Ribossomo", "Citoplasma", "Núcleo", "Complexo de Golgi"),
                "Núcleo",
                "Em eucariontes, a transcrição (síntese de RNA a partir do DNA) acontece no núcleo; depois o RNAm segue para o citoplasma.",
                "Núcleo",
                2
        ));

        desafios.add(new ChallengeItem(23,
                "Qual estrutura é responsável pela formação dos ribossomos?",
                List.of("Nucléolo", "Núcleo", "Retículo Endoplasmático", "Complexo de Golgi"),
                "Nucléolo",
                "O nucléolo é uma região densa dentro do núcleo onde ocorre a transcrição de RNAr e a montagem inicial das subunidades ribossômicas.",
                "Núcleo",
                1
        ));

        // ============ JUNÇÕES CELULARES ============
        desafios.add(new ChallengeItem(24,
                "Qual tipo de junção funciona como barreira seletivamente permeável entre células epiteliais?",
                List.of("Desmossomos", "Tight junctions (Junções estreitas)", "Junções comunicantes", "Plasmodesmos"),
                "Tight junctions (Junções estreitas)",
                "As junções estreitas (ou de oclusão) vedam o espaço entre células vizinhas, impedindo a passagem livre de substâncias entre elas.",
                "Junções Celulares",
                3
        ));

        desafios.add(new ChallengeItem(25,
                "Qual estrutura permite a troca citoplasmática entre células vegetais vizinhas?",
                List.of("Junções comunicantes", "Desmossomos", "Tight junctions (Junções estreitas)", "Plasmodesmos"),
                "Plasmodesmos",
                "Os plasmodesmos são canais que atravessam a parede celular vegetal, conectando o citoplasma de células adjacentes.",
                "Junções Celulares",
                2
        ));

        desafios.add(new ChallengeItem(26,
                "Qual junção liga células adjacentes garantindo que órgãos como pele e coração permaneçam conectados?",
                List.of("Tight junctions (Junções estreitas)", "Junções comunicantes", "Desmossomos", "Plasmodesmos"),
                "Desmossomos",
                "Os desmossomos atuam como 'botões de pressão' ligados aos filamentos intermediários, dando forte adesão a tecidos sujeitos a estiramento.",
                "Junções Celulares",
                2
        ));

        desafios.add(new ChallengeItem(27,
                "Qual estrutura forma canais entre células animais permitindo transporte de íons e água?",
                List.of("Tight junctions (Junções estreitas)", "Desmossomos", "Junções comunicantes", "Plasmodesmos"),
                "Junções comunicantes",
                "As junções comunicantes (gap junctions) formam poros proteicos entre células animais vizinhas para troca rápida de íons e pequenas moléculas.",
                "Junções Celulares",
                2
        ));

        // ============ SINAPSE E JUNÇÃO NEUROMUSCULAR ============
        desafios.add(new ChallengeItem(28,
                "Qual estrutura permite a comunicação entre neurônios através de sinais químicos?",
                List.of("Axônio", "Dendrito", "Sinapse", "Junção neuromuscular"),
                "Sinapse",
                "Na sinapse química, o neurônio pré-sináptico libera neurotransmissores que se ligam a receptores na célula seguinte para transmitir o sinal.",
                "Sinapse e Junção Neuromuscular",
                1
        ));

        desafios.add(new ChallengeItem(29,
                "Qual junção transmite impulsos nervosos de um neurônio motor para uma fibra muscular?",
                List.of("Sinapse", "Junção Neuromuscular", "Desmossomo", "Junção comunicante"),
                "Junção Neuromuscular",
                "A junção neuromuscular (placa motora) é o contato especializado onde o neurônio motor libera acetilcolina para ativar a contração muscular.",
                "Sinapse e Junção Neuromuscular",
                2
        ));

        // ============ SARCÔMERO ============
        desafios.add(new ChallengeItem(30,
                "Qual é a unidade contrátil básica do tecido muscular?",
                List.of("Miofibrila", "Sarcômero", "Actina", "Miosina"),
                "Sarcômero",
                "O sarcômero é o segmento entre duas linhas Z dentro da miofibrila, onde os filamentos de actina e miosina deslizam para gerar contração.",
                "Sarcômero",
                1
        ));

        desafios.add(new ChallengeItem(31,
                "O sarcômero converte energia química em trabalho mecânico utilizando qual molécula?",
                List.of("ADP", "ATP", "GTP", "NADH"),
                "ATP",
                "A hidrólise de ATP pelas cabeças de miosina fornece energia para o deslizamento sobre os filamentos de actina durante a contração.",
                "Sarcômero",
                2
        ));

        // ============ CLOROPLASTO ============
        desafios.add(new ChallengeItem(32,
                "Qual organela realiza a fotossíntese em células vegetais e algas (eucariontes fotossintetizantes)?",
                List.of("Mitocôndria", "Cloroplasto", "Vacúolo", "Peroxissomo"),
                "Cloroplasto",
                "Os cloroplastos contêm clorofila e ocorrem em plantas e algas eucariontes (como Chlamydomonas sp), captando luz para realizar fotossíntese.",
                "Cloroplasto",
                1
        ));

        desafios.add(new ChallengeItem(33,
                "Na fotossíntese, a energia luminosa é usada para produzir qual açúcar simples como fonte principal de energia química?",
                List.of("Ácido lático", "Glicose", "Celulose", "Oxigênio"),
                "Glicose",
                "A fotossíntese utiliza luz, água e CO₂ para sintetizar açúcares simples como a glicose (além de liberar oxigênio como subproduto).",
                "Cloroplasto",
                1
        ));

        desafios.add(new ChallengeItem(34,
                "Além da fotossíntese, o cloroplasto também participa da biossíntese de:",
                List.of("Quitina e queratina", "Ácidos graxos e aminoácidos", "Insulina e glucagon", "Hemoglobina e anticorpos"),
                "Ácidos graxos e aminoácidos",
                "Em plantas e algas, o cloroplasto é também o principal local de síntese de ácidos graxos e de vários aminoácidos essenciais.",
                "Cloroplasto",
                3
        ));

        // ============ VACÚOLO ============
        desafios.add(new ChallengeItem(35,
                "Qual estrutura é responsável pela manutenção da pressão de turgor em células vegetais?",
                List.of("Cloroplasto", "Parede Celular", "Vacúolo", "Citoplasma"),
                "Vacúolo",
                "O vacúolo central armazena água e solutos; ao se encher, pressiona o conteúdo celular contra a parede celular, mantendo a planta túrgida.",
                "Vacúolo",
                1
        ));

        desafios.add(new ChallengeItem(36,
                "Qual função NÃO é realizada pelo vacúolo?",
                List.of("Armazenamento de água", "Regulação do pH", "Síntese de ATP", "Digestão de macromoléculas"),
                "Síntese de ATP",
                "Vacúolos armazenam água, regulam pH e degradam macromoléculas, mas a síntese de ATP em grande escala ocorre nas mitocôndrias e cloroplastos.",
                "Vacúolo",
                1
        ));

        // ============ CÉLULA GUARDA ============
        desafios.add(new ChallengeItem(37,
                "Qual tipo de célula controla a abertura e fechamento dos estômatos nas plantas?",
                List.of("Célula parenquimática", "Célula guarda", "Célula epidérmica", "Tricoma"),
                "Célula guarda",
                "As células-guarda cercam o ostíolo do estômato e mudam de formato conforme ganham ou perdem água, controlando trocas gasosas e transpiração.",
                "Célula-Guarda",
                1
        ));

        // ============ HEMIFUSOMA (DESCOBERTA RECENTE) ============
        desafios.add(new ChallengeItem(38,
                "Qual organela recém-descrita em 2025 foi associada à triagem e reciclagem de cargas e membranas celulares?",
                List.of("Autofagossomo", "Hemifusoma", "Endossomo", "Fagossomo"),
                "Hemifusoma",
                "O hemifusoma é um compartimento vesicular descrito em 2025 que foi associado à organização, triagem e reciclagem de cargas e membranas.",
                "Descobertas Recentes",
                3
        ));

        // ============ QUESTÃO GERAL ============
        desafios.add(new ChallengeItem(39,
                "Qual processo de autodigestão celular está diretamente relacionado à ação das enzimas dos lisossomos?",
                List.of("Mitose", "Meiose", "Autólise", "Citocinese"),
                "Autólise",
                "Na autólise, o rompimento dos lisossomos libera enzimas hidrolíticas que digerem a própria célula (diferente da mitose, meiose e citocinese, que são processos de divisão).",
                "Lisossomo",
                2
        ));

        return desafios;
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
