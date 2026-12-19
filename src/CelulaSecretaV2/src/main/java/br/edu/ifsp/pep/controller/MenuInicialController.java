package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.network.NetworkUtils;
import br.edu.ifsp.pep.network.RoomCodeGenerator;
import br.edu.ifsp.pep.network.RoomServer;
import br.edu.ifsp.pep.ui.ClipboardUtils;
import br.edu.ifsp.pep.ui.UIAlert;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.function.UnaryOperator;

public class MenuInicialController {

    private static final String TUTORIAL_MODAL_ID = "tutorialModal";
    private static final int ROOM_CODE_LENGTH = 6;

    @FXML private StackPane rootPane;
    @FXML private VBox menuPrincipal;
    @FXML private VBox menuMultiplayer;
    @FXML private VBox menuCarregando;
    @FXML private Button btnJogarSozinho;
    @FXML private Button btnMultiplayer;
    @FXML private Button btnComoJogar;
    @FXML private Button btnGlossarioMenu;
    @FXML private Button btnEntrarSala;
    @FXML private Button btnCriarSala;
    @FXML private Button btnVoltarMultiplayer;
    @FXML private Button btnCancelarCarregamento;
    @FXML private Button btnSairAplicacao;
    @FXML private TextField ipInput;
    @FXML private Label labelCarregando;
    @FXML private ImageView logoImage;
    @FXML private TextField labelCodigoSala;
    @FXML private Button btnCopiarCodigo;
    @FXML private HBox codigoSalaContainer;

    private GameSetupListener setupListener;
    private Runnable glossarioAction;
    private Task<?> connectionTask;

    public interface GameSetupListener {
        void onGameSetupComplete(GameSetup setup);
    }

    public void initialize() {
        setupRoomCodeInput();
        setupButtonActions();
    }

    public void setGameSetupListener(GameSetupListener listener) {
        this.setupListener = listener;
    }

    /**
     * Hook limpo para ligar o painel de glossário (GlossarioService) na Wave 1B.
     */
    public void setGlossarioAction(Runnable glossarioAction) {
        this.glossarioAction = glossarioAction;
    }

    private void setupRoomCodeInput() {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            String newText = change.getControlNewText().toUpperCase(Locale.ROOT);
            if (newText.length() > ROOM_CODE_LENGTH || !newText.matches("[A-Z0-9]*")) {
                return null;
            }
            if (!change.getText().isEmpty()) {
                change.setText(change.getText().toUpperCase(Locale.ROOT));
            }
            return change;
        };
        ipInput.setTextFormatter(new TextFormatter<>(filter));
        ipInput.setOnAction(e -> {
            if (!btnEntrarSala.isDisabled()) {
                joinGame();
            }
        });
        ipInput.textProperty().addListener((obs, oldVal, newVal) -> {
            String trimmed = newVal == null ? "" : newVal.trim();
            btnEntrarSala.setDisable(trimmed.length() != ROOM_CODE_LENGTH);
        });
    }

    private void setupButtonActions() {
        // Menu Principal
        btnJogarSozinho.setOnAction(e -> startSinglePlayer());
        btnMultiplayer.setOnAction(e -> showMultiplayerMenu());
        btnComoJogar.setOnAction(e -> showTutorialModal());
        btnGlossarioMenu.setOnAction(e -> openGlossario());
        btnSairAplicacao.setOnAction(e -> sairAplicacao());

        // Menu Multiplayer
        btnEntrarSala.setOnAction(e -> joinGame());
        btnCriarSala.setOnAction(e -> hostGame());
        btnVoltarMultiplayer.setOnAction(e -> showMainMenu());

        // Cancelar carregamento
        btnCancelarCarregamento.setOnAction(e -> cancelConnection());

        // Copiar código de sala
        btnCopiarCodigo.setOnAction(e -> copyRoomCodeToClipboard());
    }

    private void showMainMenu() {
        logoImage.setVisible(true);
        logoImage.setManaged(true);
        menuPrincipal.setVisible(true);
        menuPrincipal.setManaged(true);
        menuMultiplayer.setVisible(false);
        menuMultiplayer.setManaged(false);
        menuCarregando.setVisible(false);
        menuCarregando.setManaged(false);
        if (codigoSalaContainer != null) {
            codigoSalaContainer.setVisible(false);
            codigoSalaContainer.setManaged(false);
        }
    }

    private void showMultiplayerMenu() {
        logoImage.setVisible(false);
        logoImage.setManaged(false);
        menuPrincipal.setVisible(false);
        menuPrincipal.setManaged(false);
        menuMultiplayer.setVisible(true);
        menuMultiplayer.setManaged(true);
        menuCarregando.setVisible(false);
        menuCarregando.setManaged(false);
        ipInput.clear();
        btnEntrarSala.setDisable(true);
        if (codigoSalaContainer != null) {
            codigoSalaContainer.setVisible(false);
            codigoSalaContainer.setManaged(false);
        }
        Platform.runLater(ipInput::requestFocus);
    }

    private void showLoadingMenu(String message) {
        logoImage.setVisible(false);
        logoImage.setManaged(false);
        menuPrincipal.setVisible(false);
        menuPrincipal.setManaged(false);
        menuMultiplayer.setVisible(false);
        menuMultiplayer.setManaged(false);
        menuCarregando.setVisible(true);
        menuCarregando.setManaged(true);
        labelCarregando.setText(message);
    }

    private void showLoadingMenuWithCode(String message, String roomCode) {
        showLoadingMenu(message);
        if (labelCodigoSala != null && codigoSalaContainer != null) {
            labelCodigoSala.setText(roomCode);
            codigoSalaContainer.setVisible(true);
            codigoSalaContainer.setManaged(true);
        }
    }

    private void showTutorialModal() {
        VBox card = new VBox(16);
        card.getStyleClass().add("modal-card");
        card.setMaxSize(760, 580);
        card.setAlignment(Pos.CENTER);

        Label titulo = new Label("Como Jogar — Célula Secreta");
        titulo.getStyleClass().add("modal-title");

        VBox sections = new VBox(14);
        sections.setFillWidth(true);
        sections.getChildren().addAll(
                buildTutorialSection("Objetivo",
                        "Descubra qual é a carta secreta do oponente fazendo perguntas de Sim ou Não antes que ele descubra a sua."),
                buildTutorialSection("Fase 1 — Tabuleiro de Cartas",
                        "• Clique em qualquer carta para virá-la e eliminar possibilidades (como em Cara a Cara).\n"
                        + "• Passe o mouse sobre uma carta para ampliar e ler todas as estruturas identificadas.\n"
                        + "• No seu turno, clique em \"Fazer Pergunta\" para escolher uma pergunta ou em \"Palpitar\" para arriscar a carta secreta."),
                buildTutorialSection("Critério importante: o que está representado na carta",
                        "Toda pergunta da Fase 1 avalia apenas as estruturas e rótulos efetivamente representados na ilustração da carta. "
                        + "Se uma estrutura existir na célula real mas não estiver rotulada na carta, responda \"Não\"."),
                buildTutorialSection("Fase 2 — Desafio de Quiz",
                        "Após o fim da Fase 1, você pode jogar o Desafio com 10 questões de múltipla escolha. "
                        + "Antes de iniciar, você verá um aviso e poderá escolher entre o modo com cronômetro ou o modo estudo (sem tempo). "
                        + "Ao final, será exibido o placar completo com gabarito e explicações."),
                buildTutorialSection("Glossário",
                        "Use o botão \"Glossário\" no menu ou durante a partida para consultar rapidamente a definição de organelas, estruturas e reinos.")
        );

        ScrollPane scroll = new ScrollPane(sections);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(380);
        scroll.setStyle("-fx-background-color: transparent; -fx-padding: 4;");

        Button btnFechar = new Button("Entendi");
        btnFechar.getStyleClass().add("round-button");
        btnFechar.setDefaultButton(true);
        btnFechar.setStyle("-fx-padding: 8 36 8 36;");

        card.getChildren().addAll(titulo, scroll, btnFechar);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, TUTORIAL_MODAL_ID, card, () -> {});
        btnFechar.setOnAction(e -> UIAlert.fecharModal(rootPane, backdrop));
        Platform.runLater(btnFechar::requestFocus);
    }

    private VBox buildTutorialSection(String heading, String body) {
        Label h = new Label(heading);
        h.getStyleClass().add("tutorial-section-title");
        h.setWrapText(true);

        Label b = new Label(body);
        b.getStyleClass().add("modal-subtitle");
        b.setStyle("-fx-font-size: 14px;");
        b.setWrapText(true);
        b.setMaxWidth(Double.MAX_VALUE);

        VBox box = new VBox(4, h, b);
        box.getStyleClass().add("glossary-card");
        return box;
    }

    private void openGlossario() {
        if (glossarioAction != null) {
            glossarioAction.run();
        } else {
            UIAlert.mostrarAlerta(rootPane, "Glossário",
                    "O painel de glossário será conectado na próxima etapa.");
        }
    }

    private void startSinglePlayer() {
        GameSetup setup = new GameSetup(GameMode.SINGLE_PLAYER, null, null);
        if (setupListener != null) {
            setupListener.onGameSetupComplete(setup);
        }
    }

    private void joinGame() {
        String roomCode = ipInput.getText().trim().toUpperCase(Locale.ROOT);
        if (roomCode.isEmpty()) {
            showError("Digite o código da sala para continuar.");
            return;
        }

        if (roomCode.length() != ROOM_CODE_LENGTH || !roomCode.matches("[A-Z0-9]{6}")) {
            showError("Código inválido!\nDeve ter 6 caracteres com letras ou números (ex: AB3X7K).");
            return;
        }

        showLoadingMenu("Procurando pela sala " + roomCode + "...");

        Task<GameSetup> task = new Task<>() {
            @Override
            protected GameSetup call() throws Exception {
                String hostIp = RoomServer.discoverHostByCode(roomCode);
                if (hostIp == null) {
                    throw new IllegalStateException("Sala não encontrada");
                }
                return new GameSetup(GameMode.MULTIPLAYER_CLIENT, hostIp, roomCode);
            }
        };
        this.connectionTask = task;

        task.setOnSucceeded(e -> {
            if (!task.isCancelled() && setupListener != null) {
                setupListener.onGameSetupComplete(task.getValue());
            }
        });

        task.setOnFailed(e -> {
            if (!task.isCancelled()) {
                showError("Não foi possível encontrar a sala.\nVerifique o código digitado e se ambos estão na mesma rede.");
                showMultiplayerMenu();
            }
        });

        Thread t = new Thread(task, "menu-join-task");
        t.setDaemon(true);
        t.start();
    }

    private void hostGame() {
        showLoadingMenu("Criando sala de jogo...");

        Task<GameSetup> task = new Task<>() {
            @Override
            protected GameSetup call() {
                String localIp = NetworkUtils.detectLocalIPv4();
                String roomCode = RoomCodeGenerator.generateRoomCode();

                Platform.runLater(() -> showLoadingMenuWithCode("Aguardando jogador...", roomCode));
                RoomServer.startBroadcastingRoom(roomCode, localIp);

                return new GameSetup(GameMode.MULTIPLAYER_HOST, localIp, roomCode);
            }
        };
        this.connectionTask = task;

        task.setOnSucceeded(e -> {
            if (!task.isCancelled() && setupListener != null) {
                setupListener.onGameSetupComplete(task.getValue());
            }
        });

        task.setOnFailed(e -> {
            if (!task.isCancelled()) {
                showError("Não foi possível criar a sala. Verifique sua conexão de rede e tente novamente.");
                showMultiplayerMenu();
            }
        });

        Thread t = new Thread(task, "menu-host-task");
        t.setDaemon(true);
        t.start();
    }

    private void cancelConnection() {
        if (connectionTask != null && connectionTask.isRunning()) {
            connectionTask.cancel();
        }
        connectionTask = null;

        // Encerra anúncio/descoberta em background para não travar a FX Thread.
        Thread cleanupThread = new Thread(() -> {
            RoomServer.stopBroadcastingRoom();
            RoomServer.stopDiscovery();
        }, "menu-cancel-cleanup");
        cleanupThread.setDaemon(true);
        cleanupThread.start();

        showMainMenu();
    }

    private void showError(String message) {
        Platform.runLater(() -> UIAlert.mostrarAlerta(rootPane, "Erro", message));
    }

    private void copyRoomCodeToClipboard() {
        ClipboardUtils.copyWithFeedback(labelCodigoSala.getText(), btnCopiarCodigo);
    }

    private void sairAplicacao() {
        System.out.println("Saindo da aplicação...");
        try {
            RoomServer.shutdown();
        } catch (Exception e) {
            System.err.println("Erro ao encerrar RoomServer: " + e.getMessage());
        }
        Platform.exit();
    }
}
