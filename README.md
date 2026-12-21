<div align="center">
    <img src="src/CelulaSecretaV2/src/main/resources/images/icon.png" alt="Logo Célula Secreta" width="120" />
    <h1>Célula Secreta</h1>
    <p>
        <strong>Jogo educativo de biologia celular (v4.2.0) — Java 21 &amp; JavaFX 21</strong>
    </p>
    <p>
        <a href="PrivacyPolicy/privacy_policy.html">Política de Privacidade</a> •
        <a href="LICENSE">Licença MIT</a> •
        <a href="docs/PROTOCOLO_JSON.md">Protocolo JSON</a> •
        <a href="docs/GUIA_TI_ESCOLAS.md">Guia TI Escolas</a> •
        <a href="https://github.com/JoaoPSFranca/CelulaSecreta">Repositório</a>
    </p>
</div>

## Sumário

- [Resumo](#resumo)
- [Função Pedagógica](#função-pedagógica)
- [Funcionalidades Principais (v4.2.0)](#funcionalidades-principais-v420)
- [Como Jogar](#como-jogar)
- [Multiplayer (Relay WebSocket + Modo Local)](#multiplayer-relay-websocket--modo-local)
- [Pré-requisitos e Execução](#pré-requisitos-e-execução)
- [Como Gerar a Documentação](#como-gerar-a-documentação)
- [Estrutura do Projeto](#estrutura-do-projeto)
- [Privacidade e Licença](#privacidade-e-licença)

## Resumo

O **Célula Secreta** é um jogo educativo desktop inspirado na mecânica clássica de *"Cara a Cara"* para trabalhar, em sala de aula ou estudo individual, o conceito de célula, suas estruturas e organelas. O baralho reúne **20 cartas** distribuídas pelos cinco reinos: *Animalia*, *Plantae*, *Fungi*, *Protista* e *Monera*.

Entre os temas abordados estão:
- Células eucarióticas e procarióticas;
- Estruturas, organelas e funções celulares (com critério explícito do que está representado em cada carta);
- Diferenças morfológicas e fisiológicas entre os cinco reinos;
- Revisão comentada de questões de biologia celular na Fase 2 (Desafio).

## Função Pedagógica

O jogo coloca o estudante como agente ativo da aprendizagem: a cada rodada, é preciso formular perguntas estratégicas de resposta *"Sim"* ou *"Não"*, interpretar as características representadas nas cartas, eliminar hipóteses e justificar palpites. A **Fase 2 (Desafio)** amplia o repertório com questões de múltipla escolha sobre funções celulares e exibe revisão comentada ao término.

**Público-alvo:** estudantes a partir do Ensino Fundamental II (e revisão para Ensino Médio e Biologia).

## Funcionalidades Principais (v4.2.0)

- **Modo Solo (IA local):** partida 100% offline contra uma IA determinística com algoritmo de divisão binária.
- **Modo Multiplayer (WebSocket + Relay Java 21):** conexão apenas de saída (*outbound-only*) por código de sala de 6 caracteres (sem `0/O/1/I`), JSON tipado fechado (`jackson-databind`), reconexão automática em quedas transitórias e validação autoritativa da Fase 2 no servidor. *(Hospedagem pública `wss://` :443 prevista para `R6`; validação atual em ambiente local via `ws://127.0.0.1:8080/ws`.)*
- **Fase 1 (Tabuleiro — 20 cartas × 40 perguntas):**
  - Perguntas com **IDs fixos**, organizadas por **categoria** (`REINO_TIPO`, `ESTRUTURAS_GERAIS`, `ORGANELAS`, `ESPECIFICAS`), com busca textual e filtros na interface;
  - Enunciados explícitos com o critério ***"representado(a) na carta"***, incluindo `Ribossomo`, `Citoplasma` e `DNA`;
  - Ampliação (*zoom*) ao passar o mouse sobre a carta e virada animada para eliminação de opções.
- **Fase 2 (Desafio — 39 questões em banco único, 10 por partida):**
  - Tela de preparação com opção **Com cronômetro** (modo desafio) ou **Sem cronômetro** (modo estudo);
  - Alternativas embaralhadas automaticamente a cada sorteio;
  - **Revisão pós-jogo** com placar numérico (`X / N` e `%`), alternativa marcada, resposta correta e **explicação biológica** para cada questão.
- **Tutorial `"Como Jogar"`** acessível diretamente pelo menu inicial.
- **Glossário integrado (tema escuro):** cobre **58 tokens distintos** de organelas, estruturas e moléculas (além da aba de cartas com descrição, funções, nível de dificuldade e descrição de cada reino), acessível tanto no menu quanto durante a partida.
- **Layout responsivo:** canvas lógico `1366×768` centrado em telas maiores e adaptado proporcionalmente para telas menores.

## Como Jogar

1. No menu inicial, escolha **Jogar Sozinho**, **Criar Sala** ou **Entrar na Sala** (ou consulte **Como Jogar** e **Glossário**).
2. Cada lado recebe uma carta secreta sorteada pelo sistema. O desafio é descobrir qual carta está com o adversário.
3. Na sua vez, escolha entre:
   - **Fazer uma pergunta** (escolhida no banco de perguntas, com busca e filtros por categoria; a resposta é apenas *"Sim"* ou *"Não"*); ou
   - **Fazer um palpite** (selecionando uma carta no tabuleiro; **se errar, você perde a partida** e a carta do adversário é revelada).
4. Clique nas cartas para virá-las/eliminá-las conforme recebe as respostas. Passe o mouse para ampliar.
5. Ao fim da Fase 1, é possível avançar para a **Fase 2 (Desafio)** — com ou sem cronômetro — e consultar o gabarito comentado ao concluir.

> **Critério das perguntas da Fase 1:** responda sempre considerando o que está **representado/rotulado na carta** (e não apenas a biologia geral), garantindo consistência nas partidas.

## Multiplayer (Relay WebSocket + Modo Local)

O projeto adota arquitetura **cliente-servidor outbound-only** via WebSocket e JSON tipado (documentação completa em [docs/PROTOCOLO_JSON.md](docs/PROTOCOLO_JSON.md) e requisitos para escolas em [docs/GUIA_TI_ESCOLAS.md](docs/GUIA_TI_ESCOLAS.md)):

- **Em implementação/validação (`R1–R4`):** protocolo JSON fechado (`celula-secreta-protocol`), micro-servidor relay leve em Java 21 (`celula-secreta-relay` sobre `Java-WebSocket`) e cliente `java.net.http.WebSocket`.
- **Produção (`R6`, próxima etapa):** publicação do relay atrás de proxy TLS em **`wss://` (porta `443`)**, dispensando qualquer porta de entrada (*inbound*) nos computadores dos alunos.
- **Modo Solo:** permanece 100% offline.

### Como testar o multiplayer localmente com 2 instâncias

1. Empacote o servidor relay (Fat JAR executável, sem `dependency-reduced-pom.xml`) a partir da raiz do repositório:
   ```bash
   mvn -f src/pom.xml -pl celula-secreta-protocol,celula-secreta-relay package -DskipTests
   ```
2. Suba o servidor relay local (`127.0.0.1:8080/ws`, com healthcheck opcional na porta `8081`):
   ```bash
   RELAY_HOST=127.0.0.1 RELAY_PORT=8080 RELAY_HEALTH_PORT=8081 \
     java -jar src/celula-secreta-relay/target/celula-secreta-relay-4.2.0.jar
   ```
   - **Precedência de porta (compatível com PaaS):** `RELAY_PORT` > `PORT` > `8080`.
   - **Healthcheck HTTP (`RELAY_HEALTH_PORT`):** no `java -jar` o padrão já é `0` (desabilitado — por isso o comando local acima passa `8081` explicitamente); no `Dockerfile` o padrão é `8081`, bastando sobrescrever com `RELAY_HEALTH_PORT=0` em PaaS de porta única.
   - **Build via Docker (a partir da raiz do repositório):**
     ```bash
     docker build -f src/celula-secreta-relay/Dockerfile -t celula-secreta-relay .
     ```
     *(A publicação oficial em produção `wss://` :443 permanece prevista para a etapa `R6`.)*
3. Em dois terminais separados, inicie duas instâncias do cliente JavaFX apontando para o relay local (o padrão de desenvolvimento já é `ws://127.0.0.1:8080/ws`):
   ```bash
   cd src/CelulaSecretaV2
   CELULASECRETA_RELAY_URL=ws://127.0.0.1:8080/ws mvn javafx:run
   ```
4. Em uma instância, clique em **Criar Sala** e copie o código de 6 caracteres; na outra, clique em **Entrar na Sala** e informe o código.

> Para apontar o cliente a um relay interno sem TLS em outro computador da rede local (laboratório offline), configure `CELULASECRETA_RELAY_URL=ws://<ip-local>:8080/ws` e `CELULASECRETA_ALLOW_INSECURE_WS=true` (ou as propriedades JVM `-Dcelulasecreta.relay.url` / `-Dcelulasecreta.relay.allowInsecureWs=true`).

## Pré-requisitos e Execução

- **JDK 21** (ex.: Eclipse Temurin 21)
- **Apache Maven 3.9+** (recomendado usar `mvn` do sistema; o wrapper `./mvnw` em `src/CelulaSecretaV2/` ainda aponta para Maven `3.8.5`)

```bash
# Compilar todos os módulos (protocol, relay e cliente JavaFX)
cd src
mvn test-compile

# Executar testes (requer maven-surefire-plugin/surefire-junit-platform no cache Maven)
mvn test

# Executar o cliente desktop
cd CelulaSecretaV2
mvn javafx:run

# Empacotar Fat JAR do cliente (específico do SO em que foi compilado)
mvn package
```

> **Nota sobre o Fat JAR / `jlink`:** o `maven-shade-plugin` embute os binários nativos do JavaFX apenas da plataforma onde o build é executado. Para distribuição final multiplataforma, recomenda-se gerar imagens nativas via `jlink`/`jpackage` (incluindo `jdk.crypto.ec` em `<jlinkModules>` para TLS 1.3).

## Como Gerar a Documentação

1. **Catálogos e Glossário em Markdown (`docs/`):** gerados diretamente a partir dos serviços (`CartaService`, `PerguntaService`, `ChallengeService` e `GlossarioService`) pela classe `br.edu.ifsp.pep.docs.GameDocsGenerator` em `src/CelulaSecretaV2/src/test/`:
   - [docs/CATALOGO_CARTAS.md](docs/CATALOGO_CARTAS.md)
   - [docs/CATALOGO_PERGUNTAS.md](docs/CATALOGO_PERGUNTAS.md)
   - [docs/CATALOGO_DESAFIOS.md](docs/CATALOGO_DESAFIOS.md) *(contém gabarito — material para professores/desenvolvedores)*
   - [docs/GLOSSARIO.md](docs/GLOSSARIO.md)

   Para regenerá-los via CLI a partir da raiz do repositório (após `mvn -f src/pom.xml test-compile`):

   ```bash
   # Linux / macOS (no Windows, troque ':' por ';' e '$HOME' por '%USERPROFILE%')
   java -cp "src/CelulaSecretaV2/target/classes:src/CelulaSecretaV2/target/test-classes:src/celula-secreta-protocol/target/classes:$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-databind/2.23.1/jackson-databind-2.23.1.jar:$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-core/2.23.1/jackson-core-2.23.1.jar:$HOME/.m2/repository/com/fasterxml/jackson/core/jackson-annotations/2.23/jackson-annotations-2.23.jar" \
     br.edu.ifsp.pep.docs.GameDocsGenerator
   ```

   *(Opcional: passe um diretório de saída como primeiro argumento `args[0]`.)*
2. **Documentação de Rede e TI:**
   - [docs/PROTOCOLO_JSON.md](docs/PROTOCOLO_JSON.md) — especificação completa do envelope, payloads, `ErrorCode`, reconexão e validação autoritativa.
   - [docs/GUIA_TI_ESCOLAS.md](docs/GUIA_TI_ESCOLAS.md) — guia rápido de 1 página para equipes de TI escolares.
3. **Javadoc (perfil Maven opcional `-Pdocs`):**

```bash
cd src/CelulaSecretaV2
mvn -Pdocs javadoc:javadoc
```

*(A saída é gerada em `src/CelulaSecretaV2/target/site/apidocs/`. O perfil é opcional para não interferir em builds offline padrão.)*

## Estrutura do Projeto

```text
CelulaSecreta/
├── src/
│   ├── pom.xml                     # POM agregador Maven (v4.2.0)
│   ├── celula-secreta-protocol/    # Protocolo JSON fechado (Jackson), SeqReplayBuffer, challenges.json e ChallengeValidator
│   ├── celula-secreta-relay/       # Micro-servidor WebSocket leve em Java 21 (Fat JAR + Dockerfile)
│   └── CelulaSecretaV2/            # Cliente desktop (Java 21 + JavaFX 21)
│       ├── pom.xml
│       └── src/
│           ├── main/java/br/edu/ifsp/pep/
│           │   ├── App.java / Launcher.java
│           │   ├── controller/     # MainController, MenuInicialController, Phase1BoardView, ChallengeCoordinator, NetworkSessionHandler
│           │   ├── logic/          # GameManager, Opponent, OpponentAI, AcaoOponente
│           │   ├── model/          # Carta, Pergunta, Reino, Equipe, EstruturaCelular, OrganelaInfo, Turno
│           │   ├── network/        # ConnectionState, NetConfig, ReconnectPolicy, transporte WS
│           │   ├── service/        # CartaService, PerguntaService, ChallengeService, GlossarioService
│           │   └── ui/             # UIManager, UIAlert, GlossarioModal, TutorialModal, GameAssetCache, FilterChipBar, UiRefs
│           ├── main/resources/     # fxml/, css/ (base/board/modals/challenge), data/ (cartas/glossario JSON), images/ (63 PNGs), META-INF/
│           └── test/java/          # Testes JUnit 5, ProjectPaths e GameDocsGenerator
├── docs/                           # Catálogos gerados, protocolo JSON e guia para TI escolar
├── PrivacyPolicy/                  # Política de Privacidade (HTML — atualização pós-relay prevista para R5/R6)
├── assets-design/                  # Arquivos-fonte de arte (PSD/SVG/JPG/ícones — ver assets-design/README.md)
├── Perguntas.txt                   # Referência sincronizada das 40 perguntas (Fase 1)
├── Alteracoes_Bolsa.txt            # Pendências históricas (reconexão e portabilidade)
└── LICENSE                         # Licença MIT
```

## Privacidade e Licença

- Consulte a [Política de Privacidade](PrivacyPolicy/privacy_policy.html) *(a revisão referente à arquitetura de relay `wss://` será publicada na etapa `R5/R6`)*.
- Distribuído sob a licença **MIT** — veja [LICENSE](LICENSE).
