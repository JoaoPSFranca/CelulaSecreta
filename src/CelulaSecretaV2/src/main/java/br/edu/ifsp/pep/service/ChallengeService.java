package br.edu.ifsp.pep.service;

import br.edu.ifsp.pep.model.ChallengeItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChallengeService {

    /**
     * Carrega todos os 39 desafios disponíveis no banco de questões.
     * @return Lista contendo todos os desafios disponíveis
     */
    public List<ChallengeItem> carregarDesafios() {
        List<ChallengeItem> desafios = new ArrayList<>();

        // ============ MEMBRANA PLASMÁTICA ============
        desafios.add(new ChallengeItem(1,
                "Qual estrutura é responsável pela delimitação e proteção celular?",
                "Membrana Plasmática",
                List.of("Membrana Plasmática", "Parede Celular", "Citoesqueleto", "Cápsula")
        ));

        desafios.add(new ChallengeItem(2,
                "Qual função NÃO é realizada pela membrana plasmática?",
                "Síntese de proteínas",
                List.of("Transporte seletivo", "Recepção de estímulos", "Síntese de proteínas", "Reconhecimento celular")
        ));

        // ============ COMPLEXO DE GOLGI ============
        desafios.add(new ChallengeItem(3,
                "Qual organela modifica, empacota e endereça proteínas (incluindo etapas finais de glicosilação)?",
                "Complexo de Golgi",
                List.of("Complexo de Golgi", "Mitocôndria", "Ribossomo", "Lisossomo")
        ));

        desafios.add(new ChallengeItem(4,
                "Qual organela sintetiza lipídeos como glicolipídios e esfingomielina?",
                "Complexo de Golgi",
                List.of("Mitocôndria", "Peroxissomo", "Complexo de Golgi", "Retículo Endoplasmático Liso")
        ));

        // ============ RETÍCULO ENDOPLASMÁTICO ============
        desafios.add(new ChallengeItem(5,
                "Onde ocorre a síntese de fosfolipídeos, esteroides e gorduras?",
                "Retículo Endoplasmático Liso",
                List.of("Retículo Endoplasmático Rugoso", "Complexo de Golgi", "Retículo Endoplasmático Liso", "Peroxissomo")
        ));

        desafios.add(new ChallengeItem(6,
                "Qual organela atua na detoxificação do organismo, convertendo substâncias tóxicas em produtos solúveis?",
                "Retículo Endoplasmático Liso",
                List.of("Lisossomo", "Peroxissomo", "Retículo Endoplasmático Liso", "Complexo de Golgi")
        ));

        desafios.add(new ChallengeItem(7,
                "Em células musculares, qual estrutura armazena cálcio para as contrações?",
                "Retículo Endoplasmático Liso",
                List.of("Mitocôndria", "Retículo Endoplasmático Liso", "Sarcômero", "Vacúolo")
        ));

        // ============ RIBOSSOMO ============
        desafios.add(new ChallengeItem(8,
                "Qual organela funciona como 'fábrica' que lê o RNA mensageiro para formar proteínas?",
                "Ribossomo",
                List.of("Ribossomo", "Complexo de Golgi", "Núcleo", "Retículo Endoplasmático")
        ));

        desafios.add(new ChallengeItem(9,
                "O processo de união de aminoácidos para formar cadeias de proteínas é chamado de:",
                "Tradução",
                List.of("Transcrição", "Replicação", "Tradução", "Glicosilação")
        ));

        // ============ LISOSSOMO ============
        desafios.add(new ChallengeItem(10,
                "Qual organela realiza a digestão intracelular de materiais externos e componentes envelhecidos?",
                "Lisossomo",
                List.of("Peroxissomo", "Lisossomo", "Vacúolo", "Complexo de Golgi")
        ));

        desafios.add(new ChallengeItem(11,
                "A digestão de componentes celulares envelhecidos ou danificados é chamada de:",
                "Autofagia",
                List.of("Heterofagia", "Autofagia", "Apoptose", "Fagocitose")
        ));

        // ============ PEROXISSOMO ============
        desafios.add(new ChallengeItem(12,
                "Qual organela é responsável pela degradação de peróxido de hidrogênio?",
                "Peroxissomo",
                List.of("Lisossomo", "Mitocôndria", "Peroxissomo", "Vacúolo")
        ));

        desafios.add(new ChallengeItem(13,
                "Além do retículo endoplasmático liso, qual organela participa da degradação do etanol (via catalase) no fígado?",
                "Peroxissomo",
                List.of("Lisossomo", "Peroxissomo", "Mitocôndria", "Complexo de Golgi")
        ));

        desafios.add(new ChallengeItem(14,
                "Além do retículo endoplasmático, qual organela possui enzimas para síntese de colesterol?",
                "Peroxissomo",
                List.of("Complexo de Golgi", "Mitocôndria", "Peroxissomo", "Lisossomo")
        ));

        // ============ MITOCÔNDRIA ============
        desafios.add(new ChallengeItem(15,
                "Qual organela é conhecida como a 'usina de energia' da célula?",
                "Mitocôndria",
                List.of("Cloroplasto", "Mitocôndria", "Núcleo", "Peroxissomo")
        ));

        desafios.add(new ChallengeItem(16,
                "Além da produção de ATP, qual função a mitocôndria NÃO realiza?",
                "Fotossíntese",
                List.of("Homeostase do cálcio", "Apoptose", "Fotossíntese", "Geração de espécies reativas de oxigênio")
        ));

        // ============ CITOESQUELETO ============
        desafios.add(new ChallengeItem(17,
                "Quais são os três componentes principais do citoesqueleto?",
                "Filamentos de actina, microtúbulos e filamentos intermediários",
                List.of("Actina, miosina e tubulina", "Filamentos de actina, microtúbulos e filamentos intermediários", "Microfilamentos, macrofilamentos e nanofilamentos", "Actina, colágeno e elastina")
        ));

        desafios.add(new ChallengeItem(18,
                "Qual componente do citoesqueleto é especializado em resistir a tensões mecânicas na célula?",
                "Filamentos intermediários",
                List.of("Filamentos de actina (microfilamentos)", "Microtúbulos", "Filamentos intermediários", "Centríolos")
        ));

        desafios.add(new ChallengeItem(19,
                "Qual componente do citoesqueleto constitui diretamente as fibras do fuso mitótico durante a divisão celular?",
                "Microtúbulos",
                List.of("Filamentos de actina", "Filamentos intermediários", "Microtúbulos", "Lisossomos")
        ));

        desafios.add(new ChallengeItem(20,
                "As proteínas motoras cinesinas e dineínas transportam vesículas através de qual estrutura?",
                "Microtúbulos",
                List.of("Filamentos de actina", "Microtúbulos", "Filamentos intermediários", "Retículo Endoplasmático")
        ));

        // ============ NÚCLEO ============
        desafios.add(new ChallengeItem(21,
                "Qual estrutura abriga a maior parte do DNA celular?",
                "Núcleo",
                List.of("Mitocôndria", "Núcleo", "Ribossomo", "Cloroplasto")
        ));

        desafios.add(new ChallengeItem(22,
                "Onde ocorre a transcrição do DNA em RNA nas células eucarióticas?",
                "Núcleo",
                List.of("Ribossomo", "Citoplasma", "Núcleo", "Complexo de Golgi")
        ));

        desafios.add(new ChallengeItem(23,
                "Qual estrutura é responsável pela formação dos ribossomos?",
                "Nucléolo",
                List.of("Nucléolo", "Núcleo", "Retículo Endoplasmático", "Complexo de Golgi")
        ));

        // ============ JUNÇÕES CELULARES ============
        desafios.add(new ChallengeItem(24,
                "Qual tipo de junção funciona como barreira seletivamente permeável entre células epiteliais?",
                "Tight junctions (Junções estreitas)",
                List.of("Desmossomos", "Tight junctions (Junções estreitas)", "Junções comunicantes", "Plasmodesmos")
        ));

        desafios.add(new ChallengeItem(25,
                "Qual estrutura permite a troca citoplasmática entre células vegetais vizinhas?",
                "Plasmodesmos",
                List.of("Junções comunicantes", "Desmossomos", "Tight junctions (Junções estreitas)", "Plasmodesmos")
        ));

        desafios.add(new ChallengeItem(26,
                "Qual junção liga células adjacentes garantindo que órgãos como pele e coração permaneçam conectados?",
                "Desmossomos",
                List.of("Tight junctions (Junções estreitas)", "Junções comunicantes", "Desmossomos", "Plasmodesmos")
        ));

        desafios.add(new ChallengeItem(27,
                "Qual estrutura forma canais entre células animais permitindo transporte de íons e água?",
                "Junções comunicantes",
                List.of("Tight junctions (Junções estreitas)", "Desmossomos", "Junções comunicantes", "Plasmodesmos")
        ));

        // ============ SINAPSE E JUNÇÃO NEUROMUSCULAR ============
        desafios.add(new ChallengeItem(28,
                "Qual estrutura permite a comunicação entre neurônios através de sinais químicos?",
                "Sinapse",
                List.of("Axônio", "Dendrito", "Sinapse", "Junção neuromuscular")
        ));

        desafios.add(new ChallengeItem(29,
                "Qual junção transmite impulsos nervosos de um neurônio motor para uma fibra muscular?",
                "Junção Neuromuscular",
                List.of("Sinapse", "Junção Neuromuscular", "Desmossomo", "Junção comunicante")
        ));

        // ============ SARCÔMERO ============
        desafios.add(new ChallengeItem(30,
                "Qual é a unidade contrátil básica do tecido muscular?",
                "Sarcômero",
                List.of("Miofibrila", "Sarcômero", "Actina", "Miosina")
        ));

        desafios.add(new ChallengeItem(31,
                "O sarcômero converte energia química em trabalho mecânico utilizando qual molécula?",
                "ATP",
                List.of("ADP", "ATP", "GTP", "NADH")
        ));

        // ============ CLOROPLASTO ============
        desafios.add(new ChallengeItem(32,
                "Qual organela realiza a fotossíntese em células vegetais e algas (eucariontes fotossintetizantes)?",
                "Cloroplasto",
                List.of("Mitocôndria", "Cloroplasto", "Vacúolo", "Peroxissomo")
        ));

        desafios.add(new ChallengeItem(33,
                "Na fotossíntese, a energia luminosa é usada para produzir qual açúcar simples como fonte principal de energia química?",
                "Glicose",
                List.of("Ácido lático", "Glicose", "Celulose", "Oxigênio")
        ));

        desafios.add(new ChallengeItem(34,
                "Além da fotossíntese, o cloroplasto também participa da biossíntese de:",
                "Ácidos graxos e aminoácidos",
                List.of("Quitina e queratina", "Ácidos graxos e aminoácidos", "Insulina e glucagon", "Hemoglobina e anticorpos")
        ));

        // ============ VACÚOLO ============
        desafios.add(new ChallengeItem(35,
                "Qual estrutura é responsável pela manutenção da pressão de turgor em células vegetais?",
                "Vacúolo",
                List.of("Cloroplasto", "Parede Celular", "Vacúolo", "Citoplasma")
        ));

        desafios.add(new ChallengeItem(36,
                "Qual função NÃO é realizada pelo vacúolo?",
                "Síntese de ATP",
                List.of("Armazenamento de água", "Regulação do pH", "Síntese de ATP", "Digestão de macromoléculas")
        ));

        // ============ CÉLULA GUARDA ============
        desafios.add(new ChallengeItem(37,
                "Qual tipo de célula controla a abertura e fechamento dos estômatos nas plantas?",
                "Célula guarda",
                List.of("Célula parenquimática", "Célula guarda", "Célula epidérmica", "Tricoma")
        ));

        // ============ HEMIFUSOMA (DESCOBERTA RECENTE) ============
        desafios.add(new ChallengeItem(38,
                "Qual organela recém-descrita em 2025 foi associada à triagem e reciclagem de cargas e membranas celulares?",
                "Hemifusoma",
                List.of("Autofagossomo", "Hemifusoma", "Endossomo", "Fagossomo")
        ));

        // ============ QUESTÃO GERAL ============
        desafios.add(new ChallengeItem(39,
                "Qual processo de autodigestão celular está diretamente relacionado à ação das enzimas dos lisossomos?",
                "Autólise",
                List.of("Mitose", "Meiose", "Autólise", "Citocinese")
        ));

        return desafios;
    }

    /**
     * Obtém um número específico de desafios aleatórios do banco de questões.
     * Embaralha a lista completa e retorna um subconjunto.
     *
     * @param quantidade Número de desafios a retornar (padrão: 10 para a Fase 2)
     * @return Lista contendo os desafios aleatórios selecionados
     */
    public List<ChallengeItem> obterDesafiosAleatorios(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade de desafios deve ser maior que zero.");
        }
        List<ChallengeItem> desafios = carregarDesafios();
        Collections.shuffle(desafios);
        int limite = Math.min(quantidade, desafios.size());
        List<ChallengeItem> selecionados = new ArrayList<>(limite);
        for (int i = 0; i < limite; i++) {
            ChallengeItem item = desafios.get(i);
            List<String> opcoesEmbaralhadas = new ArrayList<>(item.opcoes());
            Collections.shuffle(opcoesEmbaralhadas);
            selecionados.add(new ChallengeItem(
                    item.id(),
                    item.pergunta(),
                    item.respostaCorreta(),
                    List.copyOf(opcoesEmbaralhadas)
            ));
        }
        return selecionados;
    }

    /**
     * Obtém 10 desafios aleatórios para a Fase 2 do jogo.
     * Conveniência para iniciar a segunda fase com 10 questões embaralhadas.
     *
     * @return Lista contendo 10 desafios aleatórios
     */
    public List<ChallengeItem> obterDesafiosFase2() {
        return obterDesafiosAleatorios(10);
    }
}