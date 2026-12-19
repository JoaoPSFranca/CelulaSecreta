package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.logic.GameManager;
import br.edu.ifsp.pep.logic.Opponent;
import br.edu.ifsp.pep.logic.OpponentAI;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Turno;
import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.network.NetworkManager;
import br.edu.ifsp.pep.network.RoomServer;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.ui.ClipboardUtils;
import br.edu.ifsp.pep.ui.GlossarioModal;
import br.edu.ifsp.pep.ui.UIManager;
import br.edu.ifsp.pep.utills.ChallengeCancel;
import br.edu.ifsp.pep.utills.ChallengeConfirm;
import br.edu.ifsp.pep.utills.ChallengeOver;
import br.edu.ifsp.pep.utills.ChallengeQuestion;
import br.edu.ifsp.pep.utills.ChallengeRequest;
import br.edu.ifsp.pep.utills.ChallengeResult;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;
import br.edu.ifsp.pep.utills.ChallengeSetup;
import br.edu.ifsp.pep.utills.GameAborted;
import br.edu.ifsp.pep.utills.GuessResult;
import br.edu.ifsp.pep.utills.GuessWithCard;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    private ExecutorService networkExecutor;
    private Task<Boolean> connectionTask;

    // --- Lifecycle ---
    private volatile boolean disposed = false;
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
    private ChallengeResult myChallengeResult;
    private ChallengeResult opponentChallengeResult;
    private boolean desafioFinalizado = false;
    private boolean desafioEmAndamento = false;
    private boolean desafioCronometrado = true;
    private boolean challengeRequestEnviado = false;
    private boolean desafioAceitoPendente = false;
    private boolean resultadosProcessados = false;
    private List<ChallengeQuestion> questoesDesafio = List.of();
    private List<ChallengeItem> itensOriginaisDesafio = List.of();
    private List<String> desafioRespostasEscolhidas = new ArrayList<>();
    private int desafioIndexAtual;
    private long desafioStartNanos;
    private long lastDisplayedSecond = -1;

    // --- Outras variáveis ---
    private Pergunta perguntaAtualDoOponente;
    private Runnable returnToMenuCallback;

    @FXML
    public void initialize() {
    }

    public void setReturnToMenuCallback(Runnable callback) {
        this.returnToMenuCallback = callback;
    }

    public void setupGame(GameSetup setup) {
        this.disposed = false;
        this.gameMode = setup.mode();
        this.challengeService = new ChallengeService();
        this.glossarioService = new GlossarioService();
        this.networkExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "celula-network-io");
            t.setDaemon(true);
            return t;
        });

        this.uiManager = new UIManager(
                rootPane, fase1Pane, cardGrid, chatBox, chatScroll, suaCartaImage,
                btnPerguntar, btnPalpitar, btnSim, btnNao, zoomContainer, zoomCartaImageView,
                painelDesafio, labelTimer, labelPerguntaDesafio, gridOpcoesDesafio, labelContador,
                btnCancelarDesafio, this::cancelarEspera
        );

        btnCancelarConexao.setOnAction(e -> cancelarConexao());
        btnCancelarDesafio.setOnAction(e -> cancelarDesafio());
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
        final NetworkManager nm = new NetworkManager();
        this.networkManager = nm;
        setLoadingOverlayVisible(true);

        if (setup.mode() == GameMode.MULTIPLAYER_HOST && setup.roomCode() != null) {
            labelCodigoSala.setText(setup.roomCode());
            codigoSalaContainer.setVisible(true);
            codigoSalaContainer.setManaged(true);
            btnCopiarCodigo.setOnAction(e -> copyRoomCodeToClipboard());
        } else {
            codigoSalaContainer.setVisible(false);
            codigoSalaContainer.setManaged(false);
        }

        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() {
                try {
                    if (setup.mode() == GameMode.MULTIPLAYER_HOST) {
                        updateMessage("Aguardando conexão na sala: " + setup.roomCode());
                        nm.hostGame();
                    } else {
                        updateMessage("Conectando à sala " + setup.roomCode() + "...");
                        nm.joinGame(setup.ipAddress());
                    }
                    return Boolean.TRUE;
                } catch (Exception e) {
                    updateMessage("Falha na conexão.");
                    if (!disposed && !isCancelled()) {
                        e.printStackTrace();
                    }
                    return Boolean.FALSE;
                }
            }
        };
        this.connectionTask = task;

        loadingLabel.textProperty().bind(task.messageProperty());

        task.setOnSucceeded(event -> {
            if (disposed || task.isCancelled()) {
                return;
            }
            loadingLabel.textProperty().unbind();
            setLoadingOverlayVisible(false);
            codigoSalaContainer.setVisible(false);
            codigoSalaContainer.setManaged(false);

            boolean success = Boolean.TRUE.equals(task.getValue());
            if (success) {
                networkManager.setOnMessageReceived(this::processReceivedMessage);
                networkManager.startListening();

                // Para o broadcast fora da FX Thread.
                if (setup.mode() == GameMode.MULTIPLAYER_HOST) {
                    networkExecutor.execute(RoomServer::stopBroadcastingRoom);
                }

                this.gameManager = new GameManager(null);
                initializeGameUI();

                if (setup.mode() == GameMode.MULTIPLAYER_HOST) {
                    gameManager.setMyTurn(true);
                    uiManager.addSystemMessage("Você começa.");
                } else {
                    gameManager.setMyTurn(false);
                    uiManager.addSystemMessage("Vez do oponente.");
                }
                uiManager.updateUIForTurnState(gameManager.isMyTurn(), false);
            } else {
                showAlertAndCallback(
                        "Erro de Conexão",
                        "Não foi possível conectar. Verifique o código da sala e se o host está aguardando.",
                        this::voltarAoMenu
                );
            }
        });

        task.setOnFailed(event -> {
            if (disposed || task.isCancelled()) {
                return;
            }
            loadingLabel.textProperty().unbind();
            setLoadingOverlayVisible(false);
            if (task.getException() != null) {
                task.getException().printStackTrace();
            }
            showAlertAndCallback(
                    "Erro Crítico de Rede",
                    "Ocorreu um erro inesperado durante a conexão.",
                    this::voltarAoMenu
            );
        });

        Thread connectionThread = new Thread(task, "main-network-connect");
        connectionThread.setDaemon(true);
        connectionThread.start();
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

    private void processReceivedMessage(Object message) {
        if (disposed) {
            return;
        }
        if (message instanceof Pergunta perguntaRecebida) {
            this.perguntaAtualDoOponente = perguntaRecebida;
            uiManager.addChatMessage(perguntaRecebida.getTexto(), false);
            uiManager.addSystemMessage("Sua vez de responder!");
            gameManager.setMyTurn(true);
            uiManager.updateUIForTurnState(true, true);
        } else if (message instanceof Boolean resposta) {
            uiManager.addChatMessage(resposta ? "Sim" : "Não", false);
            uiManager.addSystemMessage("Aguardando a jogada do oponente...");
            gameManager.setMyTurn(false);
            uiManager.updateUIForTurnState(false, false);
        } else if (message instanceof GuessWithCard guessWithCard) {
            processarPalpiteRecebido(guessWithCard.cartaPalpitada(), guessWithCard.cartaDoPalpitante());
        } else if (message instanceof Carta palpiteRecebido) {
            // Compatibilidade com clientes legados até R2.
            processarPalpiteRecebido(palpiteRecebido, palpiteRecebido);
        } else if (message instanceof GuessResult resultado) {
            aguardandoResultadoPalpite = false;
            gameManager.getEquipeOponente().setCartaSecreta(resultado.suaCartaSecreta());
            Equipe equipeParaExibir = new Equipe("Equipe Oponente");
            equipeParaExibir.setCartaSecreta(resultado.suaCartaSecreta());
            encerrarFase1(resultado.correto(), equipeParaExibir);
        } else if (message instanceof ChallengeRequest) {
            if (desafioEmAndamento) {
                return;
            }
            if (challengeRequestEnviado) {
                // Tie-break determinístico: host prevalece e mantém sua solicitação aguardando resposta.
                if (gameMode == GameMode.MULTIPLAYER_HOST) {
                    return;
                }
                challengeRequestEnviado = false;
                uiManager.fecharAguardando();
            } else {
                uiManager.fecharAguardando();
            }
            uiManager.exibirConviteDesafio(this::abrirPreparacaoParaAceitar, this::recusarDesafio);
        } else if (message instanceof ChallengeCancel) {
            uiManager.fecharConviteDesafio();
            uiManager.fecharPreparacaoDesafio();
            uiManager.fecharAguardando();
            challengeRequestEnviado = false;
            desafioAceitoPendente = false;
            if (desafioEmAndamento) {
                pararDesafioPorAbort();
                painelDesafio.setVisible(false);
                painelDesafio.setManaged(false);
            }
            showAlertAndCallback(
                    "Convite Cancelado",
                    "O oponente cancelou a solicitação de Desafio.",
                    this::reexibirFimDeJogo
            );
        } else if (message instanceof ChallengeSetup setup) {
            if (desafioEmAndamento || !challengeRequestEnviado || setup.perguntas() == null || setup.perguntas().isEmpty()) {
                return;
            }
            this.challengeRequestEnviado = false;
            uiManager.fecharAguardando();
            iniciarDesafioComPerguntas(setup.perguntas(), setup.cronometrado(), List.of());
        } else if (message instanceof ChallengeResult resultadoOponente) {
            this.opponentChallengeResult = resultadoOponente;
            if (this.myChallengeResult != null) {
                processarResultados(myChallengeResult, opponentChallengeResult);
            } else {
                uiManager.addSystemMessage("Oponente terminou. Continue jogando!");
            }
        } else if (message instanceof ChallengeOver(String mensagemResultado)) {
            uiManager.exibirResultadoFinal(mensagemResultado);
        } else if (message instanceof ChallengeConfirm(boolean aceito)) {
            uiManager.fecharAguardando();
            uiManager.fecharConviteDesafio();
            uiManager.fecharPreparacaoDesafio();
            this.challengeRequestEnviado = false;
            this.desafioAceitoPendente = false;
            if (!aceito && !desafioEmAndamento) {
                showAlertAndCallback("Desafio Recusado", "O oponente recusou o desafio.", this::voltarAoMenu);
            }
        } else if (message instanceof GameAborted(String reason)) {
            System.out.println("O oponente saiu da partida: " + reason);
            desafioAceitoPendente = false;
            pararDesafioPorAbort();
            uiManager.fecharAguardando();
            uiManager.fecharConviteDesafio();
            uiManager.fecharPreparacaoDesafio();
            showAlertAndCallback(
                    "Partida Cancelada",
                    "O oponente saiu da partida.\n\nVocê será redirecionado para o menu inicial.",
                    this::voltarAoMenu
            );
        }
    }

    private void processarPalpiteRecebido(Carta palpiteRecebido, Carta cartaDoOponente) {
        uiManager.addSystemMessage("Oponente palpitou: " + palpiteRecebido.getNome());
        boolean oponenteAcertou = gameManager.verificarPalpite(palpiteRecebido, false);

        Carta minhaCartaSecreta = gameManager.getSuaEquipe().getCartaSecreta();
        sendAsync(
                new GuessResult(oponenteAcertou, minhaCartaSecreta, palpiteRecebido, cartaDoOponente),
                null,
                "Não foi possível enviar o resultado do palpite."
        );

        if (oponenteAcertou) {
            // Oponente acertou = jogador perdeu: exibe a carta secreta do oponente.
            Equipe equipeParaExibir = new Equipe("Equipe Oponente");
            equipeParaExibir.setCartaSecreta(cartaDoOponente);
            encerrarFase1(false, equipeParaExibir);
        } else {
            encerrarFase1(true, null);
        }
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

    private void sendAsync(Object message, Runnable onSuccessFx, String errorMessage) {
        sendAsync(message, onSuccessFx, null, errorMessage);
    }

    private void sendAsync(Object message, Runnable onSuccessFx, Runnable onErrorFx, String errorMessage) {
        final NetworkManager nm = this.networkManager;
        if (disposed || nm == null || networkExecutor == null || networkExecutor.isShutdown()) {
            return;
        }
        networkExecutor.execute(() -> {
            try {
                nm.send(message);
                if (onSuccessFx != null) {
                    Platform.runLater(() -> {
                        if (!disposed) {
                            onSuccessFx.run();
                        }
                    });
                }
            } catch (Exception ex) {
                if (!disposed) {
                    ex.printStackTrace();
                    Platform.runLater(() -> {
                        if (!disposed) {
                            if (onErrorFx != null) {
                                onErrorFx.run();
                            }
                            showAlert("Erro de Rede", errorMessage);
                        }
                    });
                }
            }
        });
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
        sendAsync(
                new GuessWithCard(palpite, minhaCarta),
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
        if (fase1Encerrada || desafioEmAndamento || aguardandoResultadoPalpite) {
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
            uiManager.bloquearAcoesFase1();
            sendAsync(
                    Boolean.valueOf(resposta),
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
                        sendAsync(
                                perguntaSelecionada,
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
        if (gameMode == GameMode.SINGLE_PLAYER) {
            uiManager.exibirPreparacaoDesafio(
                    true,
                    true,
                    TOTAL_QUESTOES_DESAFIO,
                    cronometrado -> {
                        List<ChallengeItem> sorteados = challengeService.obterDesafiosAleatorios(TOTAL_QUESTOES_DESAFIO);
                        List<ChallengeQuestion> publicas = sorteados.stream().map(ChallengeQuestion::from).toList();
                        iniciarDesafioComPerguntas(publicas, cronometrado, sorteados);
                    },
                    this::reexibirFimDeJogo
            );
        } else {
            this.challengeRequestEnviado = true;
            sendAsync(
                    new ChallengeRequest(),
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
    }

    private void abrirPreparacaoParaAceitar() {
        uiManager.exibirPreparacaoDesafio(
                true,
                true,
                TOTAL_QUESTOES_DESAFIO,
                this::aceitarDesafio,
                this::recusarDesafio
        );
    }

    private void aceitarDesafio(boolean cronometrado) {
        List<ChallengeItem> sorteados = challengeService.obterDesafiosAleatorios(TOTAL_QUESTOES_DESAFIO);
        List<ChallengeQuestion> publicas = sorteados.stream().map(ChallengeQuestion::from).toList();
        this.desafioAceitoPendente = true;
        sendAsync(
                new ChallengeSetup(publicas, cronometrado),
                () -> {
                    if (!desafioAceitoPendente || desafioEmAndamento) {
                        return;
                    }
                    desafioAceitoPendente = false;
                    iniciarDesafioComPerguntas(publicas, cronometrado, sorteados);
                },
                () -> {
                    desafioAceitoPendente = false;
                    reexibirFimDeJogo();
                },
                "Não foi possível iniciar o desafio."
        );
    }

    private void recusarDesafio() {
        sendAsync(new ChallengeConfirm(false), null, "Falha ao recusar o desafio.");
        voltarAoMenu();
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
        this.resultadosProcessados = false;
        this.myChallengeResult = null;
        this.opponentChallengeResult = null;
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
        List<ChallengeItem> itensParaCorrecao = itensOriginaisDesafio.isEmpty()
                ? challengeService.obterItensPorIds(questionIds)
                : itensOriginaisDesafio;
        List<ChallengeReviewItem> revisao = challengeService.corrigirDesafios(itensParaCorrecao, desafioRespostasEscolhidas);

        List<Boolean> respostasBool = revisao.stream().map(ChallengeReviewItem::acertou).toList();
        int acertos = (int) respostasBool.stream().filter(Boolean::booleanValue).count();

        this.myChallengeResult = new ChallengeResult(
                acertos,
                tempoTotalSegundos,
                desafioCronometrado,
                questionIds,
                List.copyOf(desafioRespostasEscolhidas),
                respostasBool
        );

        String statusInicial = (gameMode == GameMode.SINGLE_PLAYER)
                ? "Bom trabalho! Revise suas respostas abaixo."
                : "Você terminou! Aguardando resultado do oponente...";

        uiManager.exibirFimDesafio(
                acertos,
                questoesDesafio.size(),
                desafioCronometrado,
                tempoTotalSegundos,
                revisao,
                statusInicial,
                this::voltarAoMenu
        );

        if (gameMode == GameMode.MULTIPLAYER_CLIENT) {
            sendAsync(myChallengeResult, null, "Não foi possível enviar seu resultado.");
        } else if (gameMode == GameMode.MULTIPLAYER_HOST && opponentChallengeResult != null) {
            processarResultados(myChallengeResult, opponentChallengeResult);
        }
    }

    private void processarResultados(ChallengeResult hostResult, ChallengeResult clientResult) {
        if (resultadosProcessados || disposed) {
            return;
        }
        this.resultadosProcessados = true;

        String msgVencedorHost;
        String msgVencedorClient;

        if (hostResult.acertos() > clientResult.acertos()) {
            msgVencedorHost = "Você Venceu! (" + hostResult.acertos() + " a " + clientResult.acertos() + ")";
            msgVencedorClient = "Você Perdeu! (" + clientResult.acertos() + " a " + hostResult.acertos() + ")";
        } else if (clientResult.acertos() > hostResult.acertos()) {
            msgVencedorHost = "Você Perdeu! (" + hostResult.acertos() + " a " + clientResult.acertos() + ")";
            msgVencedorClient = "Você Venceu! (" + clientResult.acertos() + " a " + hostResult.acertos() + ")";
        } else if (hostResult.cronometrado() && clientResult.cronometrado()
                && hostResult.tempoTotalSegundos() != null && clientResult.tempoTotalSegundos() != null) {
            if (hostResult.tempoTotalSegundos() < clientResult.tempoTotalSegundos()) {
                msgVencedorHost = "Você Venceu no tempo! (" + hostResult.acertos() + " a " + clientResult.acertos() + ")";
                msgVencedorClient = "Você Perdeu no tempo! (" + clientResult.acertos() + " a " + hostResult.acertos() + ")";
            } else if (clientResult.tempoTotalSegundos() < hostResult.tempoTotalSegundos()) {
                msgVencedorHost = "Você Perdeu no tempo! (" + hostResult.acertos() + " a " + clientResult.acertos() + ")";
                msgVencedorClient = "Você Venceu no tempo! (" + clientResult.acertos() + " a " + hostResult.acertos() + ")";
            } else {
                msgVencedorHost = "Empate notável!";
                msgVencedorClient = "Empate notável!";
            }
        } else {
            msgVencedorHost = "Empate! (" + hostResult.acertos() + " a " + clientResult.acertos() + ")";
            msgVencedorClient = "Empate! (" + clientResult.acertos() + " a " + hostResult.acertos() + ")";
        }

        uiManager.exibirResultadoFinal(msgVencedorHost);
        sendAsync(new ChallengeOver(msgVencedorClient), null, "Não foi possível enviar o resultado final.");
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
                && nm != null && networkExecutor != null && !networkExecutor.isShutdown()) {
            // Enfileira GameAborted antes do shutdown no mesmo executor FIFO (sem Thread.sleep na FX Thread).
            networkExecutor.execute(() -> {
                try {
                    nm.send(new GameAborted(reason));
                } catch (Exception e) {
                    System.err.println("Erro ao notificar abandono: " + e.getMessage());
                }
            });
        }
        voltarAoMenu();
    }

    private void cancelarEspera() {
        if (challengeRequestEnviado) {
            this.challengeRequestEnviado = false;
            sendAsync(
                    new ChallengeCancel("Cancelou solicitação de desafio"),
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
        if (connectionTask != null) {
            connectionTask.cancel(true);
        }
        setLoadingOverlayVisible(false);
        notificarEAbandonarPartida("Cancelou a conexão");
    }

    private void cancelarDesafio() {
        System.out.println("Cancelando desafio...");
        pararDesafioPorAbort();
        painelDesafio.setVisible(false);
        painelDesafio.setManaged(false);
        notificarEAbandonarPartida("Cancelou a Fase 2");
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

        if (connectionTask != null) {
            connectionTask.cancel(true);
            connectionTask = null;
        }

        final NetworkManager nm = this.networkManager;
        this.networkManager = null;

        Runnable closeNet = () -> {
            if (nm != null) {
                try {
                    nm.shutdown();
                } catch (Exception e) {
                    System.err.println("Erro ao encerrar NetworkManager: " + e.getMessage());
                }
            }
            try {
                RoomServer.shutdown();
            } catch (Exception e) {
                System.err.println("Erro ao encerrar RoomServer: " + e.getMessage());
            }
        };

        if (networkExecutor != null && !networkExecutor.isShutdown()) {
            networkExecutor.execute(closeNet);
            networkExecutor.shutdown();
        } else {
            Thread t = new Thread(closeNet, "main-cleanup-net");
            t.setDaemon(true);
            t.start();
        }

        System.out.println("MainController limpo com sucesso.");
    }
}
