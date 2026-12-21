package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.logic.GameManager;
import br.edu.ifsp.pep.logic.OpponentAI;
import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.ui.ClipboardUtils;
import br.edu.ifsp.pep.ui.GameAssetCache;
import br.edu.ifsp.pep.ui.GlossarioModal;
import br.edu.ifsp.pep.ui.UIManager;
import br.edu.ifsp.pep.ui.UiRefs;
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
import java.util.logging.Logger;

/**
 * Orquestrador FXML fino da tela principal, delegando Fase 1, Fase 2 e sessão de rede
 * para {@link Phase1BoardView}, {@link ChallengeCoordinator} e {@link NetworkSessionHandler}.
 */
public class MainController {

    private static final Logger LOGGER = Logger.getLogger(MainController.class.getName());

    // --- FXML Components (26 fx:id de main.fxml) ---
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

    // --- Serviços injetados (com fallback seguro) ---
    private GameAssetCache assetCache;
    private ChallengeService challengeService;
    private GlossarioService glossarioService;

    // --- Colaboradores da partida ---
    private GameManager gameManager;
    private UIManager uiManager;
    private NetworkSessionHandler networkHandler;
    private Phase1BoardView phase1View;
    private ChallengeCoordinator challengeCoordinator;

    // --- Lifecycle ---
    private volatile boolean disposed = false;
    private final List<PauseTransition> pendingTransitions = new ArrayList<>();
    private Runnable returnToMenuCallback;

    @FXML
    public void initialize() {
    }

    public void setServices(GameAssetCache assetCache,
                            ChallengeService challengeService,
                            GlossarioService glossarioService) {
        this.assetCache = assetCache;
        this.challengeService = challengeService;
        this.glossarioService = glossarioService;
    }

    public void setReturnToMenuCallback(Runnable callback) {
        this.returnToMenuCallback = callback;
    }

    public void setupGame(GameSetup setup) {
        this.disposed = false;
        GameMode gameMode = setup.mode();

        if (this.assetCache == null) {
            this.assetCache = new GameAssetCache();
        }
        if (this.challengeService == null) {
            this.challengeService = new ChallengeService();
        }
        if (this.glossarioService == null) {
            this.glossarioService = new GlossarioService();
        }

        UiRefs refs = new UiRefs(
                rootPane, fase1Pane, cardGrid, chatBox, chatScroll, suaCartaImage,
                btnPerguntar, btnPalpitar, btnSim, btnNao, zoomContainer, zoomCartaImageView,
                painelDesafio, labelTimer, labelPerguntaDesafio, gridOpcoesDesafio, labelContador,
                btnCancelarDesafio, this::cancelarEspera
        );
        this.uiManager = new UIManager(refs, assetCache);
        this.networkHandler = new NetworkSessionHandler(
                loadingOverlay, loadingLabel, codigoSalaContainer, labelCodigoSala, uiManager, gameMode
        );
        this.phase1View = new Phase1BoardView(
                fase1Pane, cardGrid, btnPerguntar, uiManager, gameMode, networkHandler,
                this::schedulePause, () -> disposed,
                () -> challengeCoordinator != null && challengeCoordinator.isDesafioEmAndamento(),
                () -> challengeCoordinator.iniciarDesafio(),
                this::voltarAoMenu
        );
        this.challengeCoordinator = new ChallengeCoordinator(
                painelDesafio, gridOpcoesDesafio, uiManager, challengeService, gameMode, networkHandler,
                this::schedulePause, this::cancelarTransicoesPendentes, () -> disposed,
                phase1View::reexibirFimDeJogo,
                this::voltarAoMenu
        );

        wireButtons();

        switch (gameMode) {
            case SINGLE_PLAYER -> {
                networkHandler.setLoadingOverlayVisible(false);
                this.gameManager = new GameManager(new OpponentAI());
                phase1View.bindGameManager(gameManager);
                btnGlossario.setDisable(false);
                phase1View.iniciarTurnoSoloInicial();
            }
            case MULTIPLAYER_HOST, MULTIPLAYER_CLIENT -> networkHandler.connect(
                    setup,
                    this::onMultiplayerMatchReady,
                    this::processReceivedPayload,
                    challengeCoordinator::pararPorAbort,
                    phase1View::restaurarEstadoUIAposModalFase1,
                    this::voltarAoMenu
            );
        }
    }

    private void wireButtons() {
        btnCancelarConexao.setOnAction(e -> networkHandler.cancelarConexao(this::voltarAoMenu));
        btnCancelarDesafio.setOnAction(e -> challengeCoordinator.cancelarDesafio());
        btnCopiarCodigo.setOnAction(e -> ClipboardUtils.copyWithFeedback(labelCodigoSala.getText(), btnCopiarCodigo));
        btnSim.setOnAction(this::onSim);
        btnNao.setOnAction(this::onNao);
        btnPerguntar.setOnAction(this::onPerguntar);
        btnPalpitar.setOnAction(this::onPalpitar);
        btnGlossario.setOnAction(e -> {
            if (gameManager != null) {
                GlossarioModal.exibir(rootPane, glossarioService, gameManager.getTodasAsCartas(), assetCache);
            }
        });
        btnGlossario.setDisable(true);
        btnSairFase1.setOnAction(e -> networkHandler.notificarEAbandonarPartida("Saiu da Fase 1", this::voltarAoMenu));
    }

    private void onMultiplayerMatchReady(boolean euComeco) {
        this.gameManager = new GameManager(null);
        phase1View.bindGameManager(gameManager);
        btnGlossario.setDisable(false);
        phase1View.iniciarTurnoMultiplayer(euComeco);
    }

    private void processReceivedPayload(NetPayload payload) {
        switch (payload) {
            case NetPayload.AskQuestion ask -> phase1View.onPerguntaRecebida(ask.perguntaId(), ask.perguntaTexto());
            case NetPayload.AnswerQuestion answer -> phase1View.onRespostaRecebida(answer.resposta());
            case NetPayload.GuessCard guess -> phase1View.onPalpiteRecebido(guess.guessedCartaId(), guess.guesserSecretCartaId());
            case NetPayload.GuessResult result -> phase1View.onResultadoPalpiteRecebido(result);
            case NetPayload.ChallengeRequest req -> challengeCoordinator.onChallengeRequest(req.cronometrado());
            case NetPayload.ChallengeDecline ignored -> challengeCoordinator.onChallengeDecline();
            case NetPayload.ChallengeCancel ignored -> challengeCoordinator.onChallengeCancel();
            case NetPayload.ChallengeSetup setup -> challengeCoordinator.onChallengeSetup(setup);
            case NetPayload.ChallengeOver over -> challengeCoordinator.onChallengeOver(over);
            case NetPayload.GameAborted aborted -> {
                LOGGER.info("O oponente saiu da partida: " + aborted.motivo());
                challengeCoordinator.pararPorAbort();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                networkHandler.showFatalExitAlert(
                        "Partida Cancelada",
                        "O oponente saiu da partida.\n\nVocê será redirecionado para o menu inicial."
                );
            }
            default -> {
                // Mensagens de controle/validação exclusivas do servidor são ignoradas no cliente.
            }
        }
    }

    public void onSim(ActionEvent e) {
        phase1View.responderPerguntaOponente(true);
    }

    public void onNao(ActionEvent e) {
        phase1View.responderPerguntaOponente(false);
    }

    public void onPerguntar(ActionEvent e) {
        phase1View.onPerguntar();
    }

    public void onPalpitar(ActionEvent e) {
        phase1View.onPalpitar();
    }

    private void cancelarEspera() {
        if (challengeCoordinator != null) {
            challengeCoordinator.cancelarEspera();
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
        LOGGER.info("Voltando ao menu inicial...");
        if (returnToMenuCallback != null) {
            returnToMenuCallback.run();
        } else {
            cleanup();
            Platform.exit();
        }
    }

    public void cleanup() {
        if (disposed) {
            return;
        }
        disposed = true;
        LOGGER.info("Limpando recursos do MainController...");

        if (challengeCoordinator != null) {
            challengeCoordinator.pararPorAbort();
        } else {
            cancelarTransicoesPendentes();
        }
        if (networkHandler != null) {
            networkHandler.dispose();
        }

        LOGGER.info("MainController limpo com sucesso.");
    }
}
