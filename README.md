<div align="center">
    <img src="src/CelulaSecretaV2/src/main/resources/images/icon.png" alt="Logo Célula Secreta" width="120" />
    <h1>Célula Secreta</h1>
    <p>
        <strong>Jogo educativo de biologia celular (v4.2.0) — Java 21 &amp; JavaFX 21</strong>
    </p>
    <p>
        <a href="PrivacyPolicy/privacy_policy.html">Política de Privacidade</a> •
        <a href="LICENSE">Licença MIT</a> •
        <a href="https://github.com/JoaoPSFranca/CelulaSecreta">Repositório</a>
    </p>
</div>

## Sumário

- [Resumo](#resumo)
- [Função Pedagógica](#função-pedagógica)
- [Funcionalidades Principais (v4.2.0)](#funcionalidades-principais-v420)
- [Como Jogar](#como-jogar)
- [Modos de Jogo e Rede](#modos-de-jogo-e-rede)
- [Pré-requisitos e Execução](#pré-requisitos-e-execução)
- [Como Gerar a Documentação](#como-gerar-a-documentação)
- [Estrutura do Projeto](#estrutura-do-projeto)
- [Privacidade e Licença](#privacidade-e-licença)

## Resumo

O **Célula Secreta** é um jogo educativo desktop inspirado na mecânica clássica de *"Cara a Cara"* para trabalhar, em sala de aula ou estudo individual, o conceito de célula, suas estruturas e organelas. O baralho reúne **20 cartas** distribuídas pelos cinco reinos: *Animalia*, *Plantae*, *Fungi*, *Protista* e *Monera*.

Entre os temas abordados estão:
- Células eucarióticas e procarióticas;
- Estruturas, organelas e funções celulares (incluindo critérios visuais do que está representado em cada carta);
- Diferenças morfológicas e fisiológicas entre os cinco reinos;
- Revisão comentada de questões de biologia celular na Fase 2 (Desafio).

## Função Pedagógica

O jogo coloca o estudante como agente ativo da aprendizagem: a cada rodada, é preciso formular perguntas estratégicas de resposta *"Sim"* ou *"Não"*, interpretar as características representadas nas cartas, eliminar hipóteses e justificar palpites. A **Fase 2 (Desafio)** amplia o repertório com questões de múltipla escolha sobre funções celulares e exibe revisão comentada ao término.

**Público-alvo:** estudantes a partir do Ensino Fundamental II (e revisão para Ensino Médio e Biologia).

## Funcionalidades Principais (v4.2.0)

- **Modo Solo (IA local):** partida offline contra uma IA determinística com algoritmo de divisão binária (escolhe perguntas que melhor dividem as cartas candidatas).
- **Modo Multiplayer Local (LAN/Wi-Fi):** conexão direta entre dois computadores na mesma rede usando código de sala de 6 caracteres.
- **Fase 1 (Tabuleiro — 20 cartas × 39 perguntas):**
  - Perguntas com **IDs fixos**, organizadas por **categoria** (`REINO_TIPO`, `ESTRUTURAS_GERAIS`, `ORGANELAS`, `ESPECIFICAS`), com busca textual e filtros na interface;
  - Enunciados explícitos com o critério ***"representado(a) na carta"***, incluindo `Ribossomo`, `Citoplasma` e `DNA`;
  - Ampliação (*zoom*) ao passar o mouse sobre a carta e virada animada para eliminação de opções.
- **Fase 2 (Desafio — 39 questões em banco, 10 por partida):**
  - Tela de preparação com opção **Com cronômetro** (modo desafio) ou **Sem cronômetro** (modo estudo);
  - Alternativas embaralhadas automaticamente a cada sorteio;
  - **Revisão pós-jogo** com placar numérico (`X / N` e `%`), alternativa marcada, resposta correta e **explicação biológica** para cada questão.
- **Tutorial `"Como Jogar"`** acessível diretamente pelo menu inicial.
- **Glossário integrado:** cobre **58 tokens distintos** de organelas, estruturas e moléculas (além da aba de cartas com descrição, funções, nível de dificuldade e descrição de cada reino), acessível tanto no menu quanto durante a partida.

## Como Jogar

1. No menu inicial, escolha **Jogar Sozinho**, **Criar Sala** ou **Entrar na Sala** (ou consulte **Como Jogar** e **Glossário**).
2. Cada lado recebe uma carta secreta sorteada pelo sistema. O desafio é descobrir qual carta está com o adversário.
3. Na sua vez, escolha entre:
   - **Fazer uma pergunta** (escolhida no banco de perguntas, com busca e filtros por categoria; a resposta é apenas *"Sim"* ou *"Não"*); ou
   - **Fazer um palpite** (selecionando uma carta no tabuleiro; **se errar, você perde a partida** e a carta do adversário é revelada).
4. Clique nas cartas para virá-las/eliminá-las conforme recebe as respostas. Passe o mouse para ampliar.
5. Ao fim da Fase 1, é possível avançar para a **Fase 2 (Desafio)** — com ou sem cronômetro — e consultar o gabarito comentado ao concluir.

> **Critério das perguntas da Fase 1:** responda sempre considerando o que está **representado/rotulado na carta** (e não apenas a biologia geral), garantindo consistência nas partidas.

## Modos de Jogo e Rede

- **Modo Solo:** funciona 100% offline, sem uso de rede.
- **Multiplayer atual (v4.2.0 — LAN/Wi-Fi):**
  - Descoberta por código de sala via broadcast **UDP na porta `54322`** (`SO_TIMEOUT` de 8s, espera total de até 10s via `CountDownLatch`);
  - Comunicação de jogo via **TCP na porta `54321`**;
  - Em redes escolares com firewall *inbound* restritivo, *client isolation*, VLANs separadas ou NAT, a conexão LAN direta pode ser bloqueada.
- **Evolução planejada (próxima etapa):** substituição do transporte P2P LAN por arquitetura **cliente-servidor outbound-only via WebSocket (`wss://` na porta `443`) + relay em Java 21 + JSON tipado**, eliminando a necessidade de abrir portas de entrada em laboratórios.

## Pré-requisitos e Execução

- **JDK 21** (ex.: Eclipse Temurin 21)
- **Apache Maven 3.9+** (recomendado usar `mvn` do sistema; o wrapper `./mvnw` em `src/CelulaSecretaV2/` ainda aponta para Maven `3.8.5`)

Executar a partir do módulo Maven `src/CelulaSecretaV2/`:

```bash
cd src/CelulaSecretaV2

# Compilar código e testes
mvn test-compile

# Executar o jogo
mvn javafx:run

# Empacotar Fat JAR (específico do sistema operacional em que foi compilado)
mvn package
```

> **Nota sobre o Fat JAR:** o `maven-shade-plugin` embute os binários nativos do JavaFX apenas da plataforma onde o build é executado (Windows, Linux ou macOS). Para distribuição final multiplataforma, recomenda-se gerar imagens nativas via `jlink`/`jpackage`.

## Como Gerar a Documentação

1. **Catálogos e Glossário em Markdown (`docs/`):** gerados diretamente a partir dos serviços (`CartaService`, `PerguntaService`, `ChallengeService` e `GlossarioService`) pela classe `br.edu.ifsp.pep.docs.GameDocsGenerator` em `src/test/`, mantendo fonte única de verdade:
   - `docs/CATALOGO_CARTAS.md`
   - `docs/CATALOGO_PERGUNTAS.md`
   - `docs/CATALOGO_DESAFIOS.md` *(contém gabarito — material para professores/desenvolvedores)*
   - `docs/GLOSSARIO.md`
2. **Javadoc (perfil Maven opcional `-Pdocs`):**

```bash
cd src/CelulaSecretaV2
mvn -Pdocs javadoc:javadoc
```

*(A saída é gerada em `src/CelulaSecretaV2/target/site/apidocs/`. O perfil é opcional para não interferir em builds offline padrão.)*

## Estrutura do Projeto

```text
CelulaSecreta/
├── src/CelulaSecretaV2/            # Módulo principal Maven (Java 21 + JavaFX 21)
│   ├── pom.xml
│   └── src/
│       ├── main/java/br/edu/ifsp/pep/
│       │   ├── App.java / Launcher.java
│       │   ├── controller/         # MainController, MenuInicialController
│       │   ├── logic/              # GameManager, Opponent, OpponentAI, AcaoOponente
│       │   ├── model/              # Carta, Pergunta, Reino, Equipe, ChallengeItem, OrganelaInfo...
│       │   ├── network/            # Rede LAN atual (TCP 54321 / UDP 54322)
│       │   ├── service/            # CartaService, PerguntaService, ChallengeService, GlossarioService
│       │   ├── ui/                 # UIManager, UIAlert, GlossarioModal, ClipboardUtils
│       │   └── utills/             # DTOs de partida, desafio e revisão
│       ├── main/resources/         # fxml/, css/, images/ (63 PNGs), META-INF/
│       └── test/java/              # Testes JUnit 5 e GameDocsGenerator
├── PrivacyPolicy/                  # Política de Privacidade (HTML)
├── img/                            # Arquivos-fonte de arte (PSD/SVG/JPG/PNG)
├── Perguntas.txt                   # Referência sincronizada das 39 perguntas (Fase 1)
├── Alteracoes_Bolsa.txt            # Pendências históricas (reconexão e portabilidade)
└── LICENSE                         # Licença MIT
```

## Privacidade e Licença

- Consulte a [Política de Privacidade](PrivacyPolicy/privacy_policy.html) (nenhum dado pessoal é coletado; dados de partida existem apenas em memória).
- Distribuído sob a licença **MIT** — veja [LICENSE](LICENSE).
