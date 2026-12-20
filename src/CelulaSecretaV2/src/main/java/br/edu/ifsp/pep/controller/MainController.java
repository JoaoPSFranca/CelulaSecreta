package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.logic.GameManager;
import br.edu.ifsp.pep.logic.Opponent;
import br.edu.ifsp.pep.logic.OpponentAI;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Turno;
import br.edu.ifsp.pep.network.ConnectionState;
import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.network.NetworkManager;
import br.edu.ifsp.pep.network.TransportListener;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.ui.ClipboardUtils;
import br.edu.ifsp.pep.ui.GlossarioModal;
import br.edu.ifsp.pep.ui.UIManager;
import br.edu.ifsp.pep.utills.ChallengeQuestion;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

public class MainController {

    private static final int TOTAL_QUESTOES_DESAFIO = 10;
    private static final int COLUNAS_GRID = 5;

    // --- FXML Components ---
    @FXML private BorderPane fase1Pane;
    @FXML private VBox chatBox;
    @FXML private ImageView suaCartaImage;
    @FXML private GridPane cardGrid;
    @FXML private Button btnSim, btnNao, btnPerguntar, btnPalpitar, btnGlossario;
    @FXML private ScrollPane chatScroll;
    @FXML private StackPane rootPane;
    @FXML private VBox zoomContainer;
    @FXML private ImageView zoomCartaImageView;
    @FXML private VBox loadingOverlay;
    @FXML private Label loadingLabel;
    @FXML private Button btnCancelarConexao;
    @FXML private VBox painelDesafio;
    @FXML private Label labelTimer;
    @FXML private Label labelPerguntaDesafio;
    @FXML private Label labelContador;
    @FXML private GridPane gridOpcoesDesafio;
    @FXML private Button btnCancelarDesafio;
    @FXML private Button btnSairFase1;
    @FXML private HBox codigoSalaContainer;
    @FXML private TextField labelCodigoSala;
    @FXML private Button btnCopiarCodigo;

    // --- Módulos Principais ---
    private GameManager gameManager;
    private UIManager uiManager;
    private NetworkManager networkManager;
    private GameMode gameMode;
    private ChallengeService challengeService;
    private GlossarioService glossarioService;
    private AnimationTimer challengeTimer;

    // --- Lifecycle ---
    private volatile boolean disposed = false;
    private boolean exitAlertShown = false;
    private boolean matchStarted = false;
    private final List<PauseTransition> pendingTransitions = new ArrayList<>();

    // --- Estado da UI ---
    private final List<Button> cartaBotoes = new ArrayList<>();
    private boolean[] cartaAtiva = new boolean[0];
    private Button cartaSelecionada;
    private boolean aguardandoResultadoPalpite = false;
    private boolean fase1Encerrada = false;
    private boolean ultimoResultadoVitoria = false;
    private Equipe ultimoOponenteExibido;

    // --- Estado do Desafio (Fase 2) ---
    private boolean desafioFinalizado = false;
    private boolean desafioEmAndamento = false;
    private boolean desafioCronometrado = true;
    private boolean challengeRequestEnviado = false;
    private List<ChallengeQuestion> questoesDesafio = List.of();
    private List<ChallengeItem> itensOriginaisDesafio = List.of();
    private List<String> desafioRespostasEscolhidas = new ArrayList<>();
    private int desafioIndexAtual;
    private long desafioStartNanos;
    private long lastDisplayedSecond = -1;

    // --- Outras variáveis ---
    private Pergunta perguntaAtualDoOponente;
    private int perguntaAtualIdDoOponente = -1;
    private Runnable returnToMenuCallback;

    @FXML
    public void initialize() {
    }

    public void setReturnToMenuCallback(Runnable callback) {
        this.returnToMenuCallback = callback;
    }

    public void setupGame(GameSetup setup) {
        this.disposed = false;
        this.exitAlertShown = false;
        this.matchStarted = false;
        this.gameMode = setup.mode();
        this.challengeService = new ChallengeService();
        this.glossarioService = new GlossarioService();

        this.uiManager = new UIManager(
                rootPane, fase1Pane, cardGrid, chatBox, chatScroll, suaCartaImage,
                btnPerguntar, btnPalpitar, btnSim, btnNao, zoomContainer, zoomCartaImageView,
                painelDesafio, labelTimer, labelPerguntaDesafio, gridOpcoesDesafio, labelContador,
                btnCancelarDesafio, this::cancelarEspera
        );

        btnCancelarConexao.setOnAction(e -> cancelarConexao());
        btnCancelarDesafio.setOnAction(e -> cancelarDesafio());
        btnCopiarCodigo.setOnAction(e -> copyRoomCodeToClipboard());
        btnSim.setOnAction(this::onSim);
        btnNao.setOnAction(this::onNao);
        btnPerguntar.setOnAction(this::onPerguntar);
        btnPalpitar.setOnAction(this::onPalpitar);
        btnGlossario.setOnAction(e -> GlossarioModal.exibir(rootPane, glossarioService, gameManager.getTodasAsCartas()));
        btnGlossario.setDisable(true);
        btnSairFase1.setOnAction(e -> notificarEAbandonarPartida("Saiu da Fase 1"));

        switch (gameMode) {
            case SINGLE_PLAYER -> {
                setLoadingOverlayVisible(false);
                Opponent oponenteDoJogo = new OpponentAI();
                this.gameManager = new GameManager(oponenteDoJogo);
                this.matchStarted = true;
                initializeGameUI();
            }
            case MULTIPLAYER_HOST, MULTIPLAYER_CLIENT -> setupNetworkGame(setup);
        }
    }

    private void setLoadingOverlayVisible(boolean visible) {
        loadingOverlay.setVisible(visible);
        loadingOverlay.setManaged(visible);
    }

    private void setupNetworkGame(GameSetup setup) {
        setLoadingOverlayVisible(true);
        codigoSalaContainer.setVisible(false);
        codigoSalaContainer.setManaged(false);
        loadingLabel.setText(setup.mode() == GameMode.MULTIPLAYER_HOST
                ? "Conectando ao servidor para criar sala..."
                : "Conectando à sala " + setup.roomCode() + "...");

        final NetworkManager nm;
        try {
            nm = new NetworkManager();
        } catch (Exception ex) {
            setLoadingOverlayVisible(false);
            showFatalExitAlert("Configuração de Rede Inválida",
                    "Endereço do servidor relay inválido ou inseguro.\nVerifique CELULASECRETA_RELAY_URL e tente novamente.");
            return;
        }
        this.networkManager = nm;
        nm.setListener(createTransportListener(nm));

        try {
            if (setup.mode() == GameMode.MULTIPLAYER_HOST) {
                nm.hostRoom();
            } else {
                nm.joinRoom(setup.roomCode());
            }
        } catch (Exception ex) {
            setLoadingOverlayVisible(false);
            showFatalExitAlert("Erro de Conexão",
                    "Não foi possível iniciar a conexão com o servidor. Tente novamente.");
        }
    }

    private TransportListener createTransportListener(NetworkManager nm) {
        return new TransportListener() {
            @Override
            public void onStateChanged(ConnectionState state) {
                if (disposed || matchStarted) {
                    return;
                }
                if (state == ConnectionState.CONNECTING) {
                    loadingLabel.setText(gameMode == GameMode.MULTIPLAYER_HOST
                            ? "Conectando ao servidor..."
                            : "Entrando na sala...");
                }
            }

            @Override
            public void onRoomCreated(String roomCode, String contentVersion, int ttlSeconds) {
                if (disposed) {
                    return;
                }
                labelCodigoSala.setText(roomCode);
                codigoSalaContainer.setVisible(true);
                codigoSalaContainer.setManaged(true);
                loadingLabel.setText("Sala criada! Compartilhe o código e aguarde o oponente.");
            }

            @Override
            public void onPeerJoined(String role, String roomCode) {
                if (disposed) {
                    return;
                }
                loadingLabel.setText("Oponente entrou! Preparando partida...");
            }

            @Override
            public void onRoomReady(String startingRole, String roomCode) {
                if (disposed) {
                    return;
                }
                setLoadingOverlayVisible(false);
                codigoSalaContainer.setVisible(false);
                codigoSalaContainer.setManaged(false);
                uiManager.fecharStatusConexao();

                if (!matchStarted) {
                    matchStarted = true;
                    gameManager = new GameManager(null);
                    initializeGameUI();

                    boolean euComeco = startingRole.equals(nm.getRole());
                    gameManager.setMyTurn(euComeco);
                    uiManager.addSystemMessage(euComeco ? "Você começa!" : "Vez do oponente.");
                    uiManager.updateUIForTurnState(euComeco, false);
                }
            }

            @Override
            public void onGameMessage(NetEnvelope envelope) {
                if (disposed) {
                    return;
                }
                processReceivedPayload(envelope.payload());
            }

            @Override
            public void onReconnecting(int attempt, java.time.Duration nextDelay) {
                if (disposed) {
                    return;
                }
                uiManager.exibirStatusConexao(
                        "Reconectando...",
                        "Conexão instável. Tentativa " + attempt
                                + " em " + Math.max(1, nextDelay.toSeconds()) + "s...",
                        () -> notificarEAbandonarPartida("Cancelou durante reconexão")
                );
            }

            @Override
            public void onReconnected(String role) {
                if (disposed) {
                    return;
                }
                uiManager.fecharStatusConexao();
                uiManager.addSystemMessage("Conexão restabelecida!");
            }

            @Override
            public void onPeerReconnecting(String role, int graceSeconds) {
                if (disposed) {
                    return;
                }
                uiManager.exibirStatusConexao(
                        "Oponente Reconectando...",
                        "O oponente perdeu conexão temporariamente.\nAguardando retorno por até " + graceSeconds + "s.",
                        () -> notificarEAbandonarPartida("Saiu enquanto o oponente reconectava")
                );
            }

            @Override
            public void onPeerReconnected(String role) {
                if (disposed) {
                    return;
                }
                uiManager.fecharStatusConexao();
                uiManager.addSystemMessage("O oponente voltou à partida!");
            }

            @Override
            public void onPeerDisconnected(String role, String reason) {
                if (disposed) {
                    return;
                }
                pararDesafioPorAbort();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Oponente Desconectado",
                        "O oponente saiu ou perdeu conexão definitivamente.\nVocê será redirecionado ao menu inicial.");
            }

            @Override
            public void onResyncRequired(String reason) {
                if (disposed) {
                    return;
                }
                pararDesafioPorAbort();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Sincronização Perdida",
                        "Não foi possível sincronizar o estado da partida após a reconexão.\nVocê voltará ao menu inicial.");
            }

            @Override
            public void onDisconnected(String reason) {
                if (disposed) {
                    return;
                }
                pararDesafioPorAbort();
                setLoadingOverlayVisible(false);
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Conexão Encerrada",
                        "A conexão com o servidor foi encerrada.\nVocê será redirecionado ao menu inicial.");
            }

            @Override
            public void onError(ErrorCode code, String message) {
                if (disposed) {
                    return;
                }
                String amigavel = traduzirErro(code, message);
                boolean erroFatal = !matchStarted
                        || code == ErrorCode.ROOM_NOT_FOUND
                        || code == ErrorCode.ROOM_FULL
                        || code == ErrorCode.INVALID_TOKEN
                        || code == ErrorCode.VERSION_MISMATCH;
                if (erroFatal) {
                    setLoadingOverlayVisible(false);
                    uiManager.fecharStatusConexao();
                    showFatalExitAlert("Erro de Conexão", amigavel);
                } else {
                    restaurarEstadoUIAposModalFase1();
                    showAlert("Aviso", amigavel);
                }
            }
        };
    }

    private String traduzirErro(ErrorCode code, String fallback) {
        if (code == null) {
            return "Não foi possível completar a comunicação com o servidor.";
        }
        return switch (code) {
            case ROOM_NOT_FOUND -> "Sala não encontrada ou expirada. Confira o código e tente novamente.";
            case ROOM_FULL -> "Esta sala já está cheia.";
            case INVALID_TOKEN -> "Sessão expirada ou inválida. Crie ou entre em uma nova sala.";
            case VERSION_MISMATCH -> "Versão do jogo ou catálogo incompatível com o servidor relay.";
            case RATE_LIMITED -> "Muitas mensagens enviadas em sequência. Aguarde um instante.";
            case PAYLOAD_TOO_LARGE -> "Mensagem acima do limite permitido pelo servidor.";
            case INVALID_STATE -> "Ação indisponível no estado atual da partida.";
            case INVALID_PAYLOAD -> "Dados inválidos rejeitados pelo servidor.";
            case INTERNAL_ERROR -> (fallback != null && !fallback.isBlank())
                    ? "Erro no servidor: " + fallback
                    : "Erro interno no servidor relay.";
        };
    }

    private void showFatalExitAlert(String title, String message) {
        if (disposed || exitAlertShown) {
            return;
        }
        exitAlertShown = true;
        showAlertAndCallback(title, message, this::voltarAoMenu);
    }

    private void initializeGameUI() {
        setupInitialBoard();
        btnGlossario.setDisable(false);
        uiManager.exibirCartaSecreta(gameManager.getSuaEquipe().getCartaSecreta());

        if (gameMode == GameMode.SINGLE_PLAYER) {
            uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
            if (gameManager.getTurnoAtual() == Turno.OPONENTE) {
                executarTurnoOponente();
            } else {
                anunciarTurnoNoChat();
            }
        }
    }

    private void processReceivedPayload(NetPayload payload) {
        switch (payload) {
            case NetPayload.AskQuestion ask -> {
                this.perguntaAtualIdDoOponente = ask.perguntaId();
                this.perguntaAtualDoOponente = buscarPerguntaPorId(ask.perguntaId());
                uiManager.addChatMessage(ask.perguntaTexto(), false);
                uiManager.addSystemMessage("Sua vez de responder!");
                gameManager.setMyTurn(true);
                uiManager.updateUIForTurnState(true, true);
            }
            case NetPayload.AnswerQuestion answer -> {
                uiManager.addChatMessage(answer.resposta() ? "Sim" : "Não", false);
                uiManager.addSystemMessage("Aguardando a jogada do oponente...");
                gameManager.setMyTurn(false);
                uiManager.updateUIForTurnState(false, false);
            }
            case NetPayload.GuessCard guess ->
                    processarPalpiteRecebido(guess.guessedCartaId(), guess.guesserSecretCartaId());
            case NetPayload.GuessResult result -> {
                aguardandoResultadoPalpite = false;
                Carta cartaOponente = buscarCartaPorId(result.defenderSecretCartaId());
                if (cartaOponente != null) {
                    gameManager.getEquipeOponente().setCartaSecreta(cartaOponente);
                    Equipe equipeParaExibir = new Equipe("Equipe Oponente");
                    equipeParaExibir.setCartaSecreta(cartaOponente);
                    encerrarFase1(result.acertou(), equipeParaExibir);
                } else {
                    encerrarFase1(result.acertou(), null);
                }
            }
            case NetPayload.ChallengeRequest req -> {
                if (desafioEmAndamento) {
                    return;
                }
                challengeRequestEnviado = false;
                uiManager.fecharAguardando();
                uiManager.exibirConviteDesafio(
                        req.cronometrado(),
                        () -> aceitarDesafio(req.cronometrado()),
                        this::recusarDesafio
                );
            }
            case NetPayload.ChallengeDecline ignored -> {
                uiManager.fecharAguardando();
                uiManager.fecharConviteDesafio();
                uiManager.fecharPreparacaoDesafio();
                challengeRequestEnviado = false;
                showAlertAndCallback(
                        "Desafio Recusado",
                        "O oponente recusou o convite para a Fase 2.",
                        this::reexibirFimDeJogo
                );
            }
            case NetPayload.ChallengeCancel ignored -> {
                challengeRequestEnviado = false;
                pararDesafioPorAbort();
                painelDesafio.setVisible(false);
                painelDesafio.setManaged(false);
                uiManager.fecharTodosModaisDesafio();
                showAlertAndCallback(
                        "Desafio Cancelado",
                        "O oponente cancelou o Desafio.",
                        this::reexibirFimDeJogo
                );
            }
            case NetPayload.ChallengeSetup setup -> {
                if (desafioEmAndamento || setup.questoes() == null || setup.questoes().isEmpty()) {
                    return;
                }
                challengeRequestEnviado = false;
                uiManager.fecharAguardando();
                uiManager.fecharConviteDesafio();
                uiManager.fecharPreparacaoDesafio();
                List<ChallengeQuestion> publicas = setup.questoes().stream()
                        .map(q -> new ChallengeQuestion(q.id(), q.pergunta(), q.opcoes(), q.topico(), q.dificuldade()))
                        .toList();
                iniciarDesafioComPerguntas(publicas, setup.cronometrado(), List.of());
            }
            case NetPayload.ChallengeOver over -> {
                List<ChallengeReviewItem> revisao = over.revisao().stream()
                        .map(r -> new ChallengeReviewItem(
                                r.questionId(), r.pergunta(), r.alternativaMarcada(),
                                r.respostaCorreta(), r.acertou(), r.explicacao()))
                        .toList();
                uiManager.exibirFimDesafio(
                        over.meuAcertos(),
                        revisao.isEmpty() ? questoesDesafio.size() : revisao.size(),
                        over.cronometrado(),
                        over.meuTempoSegundos(),
                        revisao,
                        over.mensagemResultado(),
                        this::voltarAoMenu
                );
            }
            case NetPayload.GameAborted aborted -> {
                System.out.println("O oponente saiu da partida: " + aborted.motivo());
                pararDesafioPorAbort();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert(
                        "Partida Cancelada",
                        "O oponente saiu da partida.\n\nVocê será redirecionado para o menu inicial."
                );
            }
            default -> {
                // Mensagens de controle/validação exclusivas do servidor são ignoradas no cliente.
            }
        }
    }

    private void processarPalpiteRecebido(int guessedCartaId, int guesserSecretCartaId) {
        Carta palpiteRecebido = buscarCartaPorId(guessedCartaId);
        if (palpiteRecebido == null) {
            return;
        }
        uiManager.addSystemMessage("Oponente palpitou: " + palpiteRecebido.getNome());
        boolean oponenteAcertou = gameManager.verificarPalpite(palpiteRecebido, false);

        Carta minhaCartaSecreta = gameManager.getSuaEquipe().getCartaSecreta();
        sendGameSafely(
                new NetPayload.GuessResult(oponenteAcertou, guessedCartaId, minhaCartaSecreta.getId(), guesserSecretCartaId),
                null,
                null,
                "Não foi possível enviar o resultado do palpite."
        );

        if (oponenteAcertou) {
            Carta cartaAtacante = buscarCartaPorId(guesserSecretCartaId);
            Equipe equipeOponente = null;
            if (cartaAtacante != null) {
                gameManager.getEquipeOponente().setCartaSecreta(cartaAtacante);
                equipeOponente = new Equipe("Equipe Oponente");
                equipeOponente.setCartaSecreta(cartaAtacante);
            }
            encerrarFase1(false, equipeOponente);
        } else {
            encerrarFase1(true, null);
        }
    }

    private Carta buscarCartaPorId(int id) {
        return gameManager.getTodasAsCartas().stream()
                .filter(c -> c.getId() == id)
                .findFirst()
                .orElse(null);
    }

    private Pergunta buscarPerguntaPorId(int id) {
        return gameManager.getBancoDePerguntas().stream()
                .filter(p -> p.getId() == id)
                .findFirst()
                .orElse(null);
    }

    private void encerrarFase1(boolean vitoria, Equipe oponenteExibido) {
        this.fase1Encerrada = true;
        this.ultimoResultadoVitoria = vitoria;
        this.ultimoOponenteExibido = oponenteExibido;
        uiManager.exibirFimDeJogo(vitoria, oponenteExibido, this::iniciarDesafio, this::voltarAoMenu);
    }

    private void reexibirFimDeJogo() {
        if (fase1Encerrada && !disposed) {
            fase1Pane.setVisible(true);
            fase1Pane.setManaged(true);
            uiManager.exibirFimDeJogo(ultimoResultadoVitoria, ultimoOponenteExibido, this::iniciarDesafio, this::voltarAoMenu);
        }
    }

    private void sendGameSafely(NetPayload payload, Runnable onSuccess, Runnable onError, String errorMessage) {
        final NetworkManager nm = this.networkManager;
        if (disposed || nm == null) {
            return;
        }
        try {
            nm.sendGame(payload);
            if (onSuccess != null) {
                onSuccess.run();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            if (onError != null) {
                onError.run();
            }
            showAlert("Erro de Rede", errorMessage);
        }
    }

    private void schedulePause(Duration duration, Runnable action) {
        if (disposed) {
            return;
        }
        PauseTransition delay = new PauseTransition(duration);
        pendingTransitions.add(delay);
        delay.setOnFinished(e -> {
            pendingTransitions.remove(delay);
            if (!disposed) {
                action.run();
            }
        });
        delay.play();
    }

    private void showAlert(String title, String content) {
        uiManager.exibirAlertaCustomizado(title, content);
    }

    private void showAlertAndCallback(String title, String content, Runnable onFechar) {
        uiManager.exibirAlertaCustomizado(title, content, onFechar);
    }

    private void setupInitialBoard() {
        List<Carta> cartas = gameManager.getTodasAsCartas();
        cardGrid.getChildren().clear();
        cartaBotoes.clear();
        cartaAtiva = new boolean[cartas.size()];

        for (int i = 0; i < cartas.size(); i++) {
            int row = i / COLUNAS_GRID;
            int col = i % COLUNAS_GRID;
            Carta cartaAtual = cartas.get(i);

            Button cartaButton = new Button();
            cartaButton.getStyleClass().add("card-button");
            cartaButton.setUserData(cartaAtual);
            cartaButton.setGraphic(uiManager.criarCardImageView(cartaAtual));

            final int index = i;
            final int finalRow = row;
            cartaButton.setOnAction(e -> handleCardClick(cartaButton, index));
            cartaButton.setOnMouseEntered(event -> {
                if (!cartaAtiva[index]) {
                    uiManager.exibirZoom(cartaButton, finalRow);
                }
            });
            cartaButton.setOnMouseExited(event -> uiManager.esconderZoom());

            cartaBotoes.add(cartaButton);
            cardGrid.add(cartaButton, col, row);
        }
    }

    // --- Event Handlers ---

    private void handleCardClick(Button cartaButton, int index) {
        if (aguardandoResultadoPalpite || fase1Encerrada) {
            return;
        }
        if (gameManager.isModoPalpite() && !cartaAtiva[index]) {
            if (cartaSelecionada != null) {
                cartaSelecionada.getStyleClass().remove("selecionada");
            }
            cartaSelecionada = cartaButton;
            for (int i = 0; i < cartaBotoes.size(); i++) {
                Button btn = cartaBotoes.get(i);
                if (btn == cartaSelecionada) {
                    btn.getStyleClass().remove("guess-mode-dimmed");
                    btn.getStyleClass().add("selecionada");
                } else {
                    btn.getStyleClass().remove("selecionada");
                    if (!btn.getStyleClass().contains("guess-mode-dimmed")) {
                        btn.getStyleClass().add("guess-mode-dimmed");
                    }
                }
            }

            uiManager.mostrarPainelConfirmacao(
                    (ImageView) cartaButton.getGraphic(),
                    () -> {
                        Carta palpite = (Carta) cartaSelecionada.getUserData();
                        limparSelecaoCarta();
                        confirmarPalpite(palpite);
                    },
                    () -> {
                        limparSelecaoCarta();
                        restaurarEstadoUIAposModalFase1();
                    }
            );
        } else if (!gameManager.isModoPalpite() && !uiManager.isCartaAnimando(cartaButton)) {
            cartaAtiva[index] = !cartaAtiva[index];
            uiManager.animarCarta(cartaButton, cartaAtiva[index], (Carta) cartaButton.getUserData());
        }
    }

    private void limparSelecaoCarta() {
        if (cartaSelecionada != null) {
            cartaSelecionada.getStyleClass().remove("selecionada");
            cartaSelecionada = null;
        }
        for (int i = 0; i < cartaBotoes.size(); i++) {
            Button btn = cartaBotoes.get(i);
            btn.getStyleClass().remove("selecionada");
            if (gameManager != null && gameManager.isModoPalpite() && i < cartaAtiva.length && !cartaAtiva[i]) {
                btn.getStyleClass().remove("guess-mode-dimmed");
            }
        }
    }

    private void confirmarPalpite(Carta palpite) {
        if (gameMode == GameMode.SINGLE_PLAYER) {
            boolean acertou = gameManager.verificarPalpite(palpite, true);
            encerrarFase1(acertou, gameManager.getEquipeOponente());
            return;
        }
        aguardandoResultadoPalpite = true;
        uiManager.bloquearAcoesFase1();
        Carta minhaCarta = gameManager.getSuaEquipe().getCartaSecreta();
        sendGameSafely(
                new NetPayload.GuessCard(palpite.getId(), minhaCarta.getId()),
                () -> {
                    uiManager.addSystemMessage("Palpite enviado! Aguardando resultado...");
                    uiManager.addSystemMessage("Você palpitou: " + palpite.getNome());
                },
                () -> {
                    aguardandoResultadoPalpite = false;
                    restaurarEstadoUIAposModalFase1();
                },
                "Não foi possível enviar o palpite."
        );
    }

    private void restaurarEstadoUIAposModalFase1() {
        if (fase1Encerrada || desafioEmAndamento || aguardandoResultadoPalpite || gameManager == null) {
            uiManager.bloquearAcoesFase1();
            return;
        }
        uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
        if (gameManager.isModoPalpite()) {
            btnPerguntar.setDisable(true);
        }
    }

    public void onSim(ActionEvent e) {
        responderPerguntaOponente(true);
    }

    public void onNao(ActionEvent e) {
        responderPerguntaOponente(false);
    }

    private void responderPerguntaOponente(boolean resposta) {
        if (aguardandoResultadoPalpite || fase1Encerrada) {
            return;
        }
        String textoResposta = resposta ? "Sim" : "Não";
        if (gameMode == GameMode.SINGLE_PLAYER) {
            if (!gameManager.isEsperandoRespostaDoJogador()) {
                return;
            }
            uiManager.addChatMessage(textoResposta, true);
            gameManager.processarRespostaDoJogador(perguntaAtualDoOponente, resposta);
            atualizarInterfaceEAnunciarTurno();
        } else {
            int perguntaId = perguntaAtualIdDoOponente > 0 ? perguntaAtualIdDoOponente : 1;
            uiManager.bloquearAcoesFase1();
            sendGameSafely(
                    new NetPayload.AnswerQuestion(perguntaId, resposta),
                    () -> {
                        uiManager.addChatMessage(textoResposta, true);
                        uiManager.addSystemMessage("Sua vez");
                        gameManager.setMyTurn(true);
                        uiManager.updateUIForTurnState(true, false);
                    },
                    this::restaurarEstadoUIAposModalFase1,
                    "Não foi possível enviar a resposta."
            );
        }
    }

    public void onPerguntar(ActionEvent e) {
        if (aguardandoResultadoPalpite || fase1Encerrada) {
            return;
        }
        uiManager.mostrarPainelDePerguntas(
                gameManager.getBancoDePerguntas(),
                perguntaSelecionada -> {
                    if (gameMode == GameMode.SINGLE_PLAYER) {
                        uiManager.addChatMessage(perguntaSelecionada.getTexto(), true);
                        processarRespostaDoOponente(perguntaSelecionada);
                    } else {
                        uiManager.bloquearAcoesFase1();
                        sendGameSafely(
                                new NetPayload.AskQuestion(perguntaSelecionada.getId(), perguntaSelecionada.getTexto()),
                                () -> {
                                    uiManager.addChatMessage(perguntaSelecionada.getTexto(), true);
                                    uiManager.addSystemMessage("Aguardando a resposta do oponente...");
                                    gameManager.setMyTurn(false);
                                    uiManager.updateUIForTurnState(false, false);
                                },
                                this::restaurarEstadoUIAposModalFase1,
                                "Não foi possível enviar a pergunta."
                        );
                    }
                },
                this::restaurarEstadoUIAposModalFase1
        );
    }

    public void onPalpitar(ActionEvent e) {
        if (aguardandoResultadoPalpite || fase1Encerrada) {
            return;
        }
        gameManager.alternarModoPalpite();
        if (!gameManager.isModoPalpite()) {
            limparSelecaoCarta();
        }
        uiManager.atualizarModoPalpite(gameManager.isModoPalpite(), cartaBotoes, cartaAtiva);
        if (!gameManager.isModoPalpite()) {
            restaurarEstadoUIAposModalFase1();
        }
    }

    // --- Orquestração de Turnos (Solo) ---

    private void processarRespostaDoOponente(Pergunta pergunta) {
        gameManager.setMyTurn(false);
        uiManager.updateUIForTurnState(false, false);

        schedulePause(Duration.seconds(1.5), () -> {
            GameManager.RespostaOponente resp = gameManager.processarRespostaDoOponente(pergunta);
            uiManager.addChatMessage(resp.resposta() ? "Sim" : "Não", false);
            executarTurnoOponente();
        });
    }

    private void executarTurnoOponente() {
        anunciarTurnoNoChat();
        gameManager.setMyTurn(false);
        uiManager.updateUIForTurnState(false, false);

        schedulePause(Duration.seconds(1.5), () -> {
            if (gameManager.isJogoFinalizado()) {
                return;
            }
            GameManager.ResultadoTurnoOponente resultado = gameManager.executarTurnoOponente();

            if (resultado.pergunta() != null) {
                this.perguntaAtualDoOponente = resultado.pergunta();
                uiManager.addChatMessage(resultado.pergunta().getTexto(), false);
                uiManager.updateUIForTurnState(gameManager.isMyTurn(), true);
            } else if (resultado.palpite() != null) {
                GameManager.PalpiteOponente palpite = resultado.palpite();
                uiManager.addChatMessage("Meu palpite é... " + palpite.carta().getNome() + "!", false);
                schedulePause(Duration.seconds(1.8), () -> {
                    boolean jogadorVenceu = !palpite.acertou();
                    encerrarFase1(jogadorVenceu, gameManager.getEquipeOponente());
                });
            } else {
                gameManager.finalizarRespostaDoJogador();
                atualizarInterfaceEAnunciarTurno();
                showAlert("Sem Perguntas Disponíveis",
                        "O oponente não encontrou uma pergunta válida. É a sua vez de fazer uma pergunta ou palpitar!");
            }
        });
    }

    private void anunciarTurnoNoChat() {
        uiManager.addSystemMessage(gameManager.getTurnoAtual() == Turno.JOGADOR ? "Sua vez de jogar!" : "Vez do oponente...");
    }

    private void atualizarInterfaceEAnunciarTurno() {
        uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
        anunciarTurnoNoChat();
    }

    // --- Fase 2 (Desafio) ---

    private void iniciarDesafio() {
        boolean isSolo = gameMode == GameMode.SINGLE_PLAYER;
        uiManager.exibirPreparacaoDesafio(
                true,
                true,
                isSolo,
                3,
                TOTAL_QUESTOES_DESAFIO,
                (cronometrado, dificuldadeMax) -> {
                    if (isSolo) {
                        List<ChallengeItem> sorteados = challengeService.obterDesafiosAleatorios(
                                TOTAL_QUESTOES_DESAFIO, dificuldadeMax);
                        List<ChallengeQuestion> publicas = sorteados.stream().map(ChallengeQuestion::from).toList();
                        iniciarDesafioComPerguntas(publicas, cronometrado, sorteados);
                    } else {
                        this.challengeRequestEnviado = true;
                        sendGameSafely(
                                new NetPayload.ChallengeRequest(cronometrado),
                                () -> {
                                    uiManager.addSystemMessage("Solicitando Fase 2...");
                                    uiManager.exibirAguardandoOponente("Aguardando resposta do oponente...");
                                },
                                () -> {
                                    this.challengeRequestEnviado = false;
                                    reexibirFimDeJogo();
                                },
                                "Não foi possível enviar a solicitação de desafio."
                        );
                    }
                },
                this::reexibirFimDeJogo
        );
    }

    private void aceitarDesafio(boolean cronometrado) {
        sendGameSafely(
                new NetPayload.ChallengeAccept(cronometrado),
                () -> uiManager.exibirAguardandoOponente("Preparando questões do Desafio..."),
                this::reexibirFimDeJogo,
                "Não foi possível aceitar o desafio."
        );
    }

    private void recusarDesafio() {
        sendGameSafely(
                new NetPayload.ChallengeDecline(),
                this::reexibirFimDeJogo,
                this::reexibirFimDeJogo,
                "Falha ao recusar o desafio."
        );
    }

    private void iniciarDesafioComPerguntas(List<ChallengeQuestion> perguntas,
                                            boolean cronometrado,
                                            List<ChallengeItem> itensLocais) {
        this.questoesDesafio = List.copyOf(perguntas);
        this.itensOriginaisDesafio = itensLocais.isEmpty() ? List.of() : List.copyOf(itensLocais);
        this.desafioCronometrado = cronometrado;
        this.desafioIndexAtual = 0;
        this.desafioRespostasEscolhidas = new ArrayList<>();
        this.desafioFinalizado = false;
        this.desafioEmAndamento = true;
        this.lastDisplayedSecond = -1;
        this.desafioStartNanos = System.nanoTime();

        uiManager.transicionarParaDesafio();
        if (cronometrado) {
            iniciarCronometroDesafio();
        } else {
            pararCronometro();
        }
        exibirProximaPerguntaDesafio();
    }

    private void iniciarCronometroDesafio() {
        pararCronometro();
        uiManager.atualizarTimer("00:00");
        challengeTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (disposed || desafioFinalizado) {
                    stop();
                    return;
                }
                long elapsedSeconds = (now - desafioStartNanos) / 1_000_000_000L;
                if (elapsedSeconds != lastDisplayedSecond) {
                    lastDisplayedSecond = elapsedSeconds;
                    uiManager.atualizarTimer(UIManager.formatarTempo(elapsedSeconds));
                }
            }
        };
        challengeTimer.start();
    }

    private void pararCronometro() {
        if (challengeTimer != null) {
            challengeTimer.stop();
            challengeTimer = null;
        }
    }

    private void exibirProximaPerguntaDesafio() {
        if (disposed || desafioFinalizado) {
            return;
        }
        if (desafioIndexAtual < questoesDesafio.size()) {
            ChallengeQuestion itemAtual = questoesDesafio.get(desafioIndexAtual);
            uiManager.exibirPerguntaDesafio(
                    itemAtual,
                    desafioIndexAtual + 1,
                    questoesDesafio.size(),
                    desafioCronometrado,
                    this::onRespostaDesafio
            );
            gridOpcoesDesafio.setDisable(false);
        } else {
            finalizarDesafio();
        }
    }

    private void onRespostaDesafio(String respostaSelecionada) {
        if (disposed || desafioFinalizado) {
            return;
        }
        gridOpcoesDesafio.setDisable(true);
        desafioRespostasEscolhidas.add(respostaSelecionada);
        desafioIndexAtual++;

        schedulePause(Duration.millis(250), this::exibirProximaPerguntaDesafio);
    }

    private void finalizarDesafio() {
        if (desafioFinalizado || disposed) {
            return;
        }
        this.desafioFinalizado = true;
        this.desafioEmAndamento = false;
        pararCronometro();
        uiManager.esconderBotaoCancelarDesafio();

        Double tempoTotalSegundos = desafioCronometrado
                ? Math.max(0.0, (System.nanoTime() - desafioStartNanos) / 1_000_000_000.0)
                : null;
        List<Integer> questionIds = questoesDesafio.stream().map(ChallengeQuestion::id).toList();

        if (gameMode == GameMode.SINGLE_PLAYER) {
            List<ChallengeReviewItem> revisao = challengeService.corrigirDesafios(
                    itensOriginaisDesafio, desafioRespostasEscolhidas);
            int acertos = (int) revisao.stream().filter(ChallengeReviewItem::acertou).count();
            uiManager.exibirFimDesafio(
                    acertos,
                    questoesDesafio.size(),
                    desafioCronometrado,
                    tempoTotalSegundos,
                    revisao,
                    "Bom trabalho! Revise suas respostas abaixo.",
                    this::voltarAoMenu
            );
            return;
        }

        // No multiplayer, o gabarito e o tempo oficial vêm exclusivamente do servidor em CHALLENGE_OVER.
        uiManager.exibirFimDesafio(
                0,
                questoesDesafio.size(),
                desafioCronometrado,
                tempoTotalSegundos,
                List.of(),
                "Respostas enviadas! Aguardando o oponente concluir...",
                this::voltarAoMenu
        );
        sendGameSafely(
                new NetPayload.ChallengeSubmit(
                        questionIds,
                        List.copyOf(desafioRespostasEscolhidas),
                        desafioCronometrado,
                        tempoTotalSegundos
                ),
                null,
                null,
                "Não foi possível enviar suas respostas do desafio."
        );
    }

    private void pararDesafioPorAbort() {
        desafioFinalizado = true;
        desafioEmAndamento = false;
        pararCronometro();
        cancelarTransicoesPendentes();
        painelDesafio.setDisable(true);
        uiManager.esconderBotaoCancelarDesafio();
    }

    private void cancelarTransicoesPendentes() {
        for (PauseTransition pt : new ArrayList<>(pendingTransitions)) {
            pt.stop();
        }
        pendingTransitions.clear();
    }

    private void voltarAoMenu() {
        if (disposed) {
            return;
        }
        System.out.println("Voltando ao menu inicial...");
        if (returnToMenuCallback != null) {
            returnToMenuCallback.run();
        } else {
            cleanup();
            Platform.exit();
        }
    }

    private void notificarEAbandonarPartida(String reason) {
        System.out.println("Notificando abandono da partida: " + reason);
        final NetworkManager nm = this.networkManager;
        if ((gameMode == GameMode.MULTIPLAYER_HOST || gameMode == GameMode.MULTIPLAYER_CLIENT)
                && nm != null && nm.isConnected()) {
            try {
                nm.sendGame(new NetPayload.GameAborted(reason));
            } catch (Exception e) {
                System.err.println("Erro ao notificar abandono: " + e.getMessage());
            }
        }
        voltarAoMenu();
    }

    private void cancelarEspera() {
        if (challengeRequestEnviado) {
            this.challengeRequestEnviado = false;
            sendGameSafely(
                    new NetPayload.ChallengeCancel("Cancelou solicitação de desafio"),
                    null,
                    null,
                    "Não foi possível cancelar a solicitação de desafio."
            );
            uiManager.addSystemMessage("Solicitação de desafio cancelada.");
            reexibirFimDeJogo();
        } else {
            notificarEAbandonarPartida("Cancelou a espera");
        }
    }

    private void cancelarConexao() {
        System.out.println("Cancelando conexão...");
        setLoadingOverlayVisible(false);
        final NetworkManager nm = this.networkManager;
        if (nm != null) {
            nm.disconnect("Cancelou a conexão");
        }
        voltarAoMenu();
    }

    private void cancelarDesafio() {
        System.out.println("Cancelando desafio...");
        pararDesafioPorAbort();
        painelDesafio.setVisible(false);
        painelDesafio.setManaged(false);
        if (gameMode == GameMode.SINGLE_PLAYER) {
            reexibirFimDeJogo();
        } else {
            sendGameSafely(
                    new NetPayload.ChallengeCancel("Cancelou durante a Fase 2"),
                    this::reexibirFimDeJogo,
                    this::reexibirFimDeJogo,
                    "Não foi possível notificar o cancelamento do desafio."
            );
        }
    }

    private void copyRoomCodeToClipboard() {
        ClipboardUtils.copyWithFeedback(labelCodigoSala.getText(), btnCopiarCodigo);
    }

    public void cleanup() {
        if (disposed) {
            return;
        }
        disposed = true;
        System.out.println("Limpando recursos do MainController...");

        pararCronometro();
        cancelarTransicoesPendentes();

        final NetworkManager nm = this.networkManager;
        this.networkManager = null;
        if (nm != null) {
            nm.setListener(null);
            nm.shutdown();
        }

        System.out.println("MainController limpo com sucesso.");
    }
}
