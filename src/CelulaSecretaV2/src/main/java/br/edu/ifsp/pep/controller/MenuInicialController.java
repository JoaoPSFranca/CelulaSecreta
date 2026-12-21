package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import br.edu.ifsp.pep.ui.TutorialModal;
import br.edu.ifsp.pep.ui.UIAlert;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;

public class MenuInicialController {

    private static final Logger LOGGER = Logger.getLogger(MenuInicialController.class.getName());
    private static final int ROOM_CODE_LENGTH = ProtocolConstants.ROOM_CODE_LENGTH;
    private static final String ROOM_CODE_PATTERN = "[" + ProtocolConstants.ROOM_CODE_ALPHABET + "]{" + ROOM_CODE_LENGTH + "}";

    @FXML private StackPane rootPane;
    @FXML private VBox menuPrincipal;
    @FXML private VBox menuMultiplayer;
    @FXML private Button btnJogarSozinho;
    @FXML private Button btnMultiplayer;
    @FXML private Button btnComoJogar;
    @FXML private Button btnGlossarioMenu;
    @FXML private Button btnEntrarSala;
    @FXML private Button btnCriarSala;
    @FXML private Button btnVoltarMultiplayer;
    @FXML private Button btnSairAplicacao;
    @FXML private TextField roomCodeInput;
    @FXML private ImageView logoImage;

    private GameSetupListener setupListener;
    private Runnable glossarioAction;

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
        roomCodeInput.setTextFormatter(new TextFormatter<>(filter));
        roomCodeInput.setOnAction(e -> {
            if (!btnEntrarSala.isDisabled()) {
                joinGame();
            }
        });
        roomCodeInput.textProperty().addListener((obs, oldVal, newVal) -> {
            String trimmed = newVal == null ? "" : newVal.trim();
            btnEntrarSala.setDisable(trimmed.length() != ROOM_CODE_LENGTH);
        });
    }

    private void setupButtonActions() {
        btnJogarSozinho.setOnAction(e -> startSinglePlayer());
        btnMultiplayer.setOnAction(e -> showMultiplayerMenu());
        btnComoJogar.setOnAction(e -> TutorialModal.exibir(rootPane));
        btnGlossarioMenu.setOnAction(e -> openGlossario());
        btnSairAplicacao.setOnAction(e -> sairAplicacao());

        btnEntrarSala.setOnAction(e -> joinGame());
        btnCriarSala.setOnAction(e -> hostGame());
        btnVoltarMultiplayer.setOnAction(e -> showMainMenu());
    }

    private void showMainMenu() {
        logoImage.setVisible(true);
        logoImage.setManaged(true);
        menuPrincipal.setVisible(true);
        menuPrincipal.setManaged(true);
        menuMultiplayer.setVisible(false);
        menuMultiplayer.setManaged(false);
    }

    private void showMultiplayerMenu() {
        logoImage.setVisible(false);
        logoImage.setManaged(false);
        menuPrincipal.setVisible(false);
        menuPrincipal.setManaged(false);
        menuMultiplayer.setVisible(true);
        menuMultiplayer.setManaged(true);
        roomCodeInput.clear();
        btnEntrarSala.setDisable(true);
        Platform.runLater(roomCodeInput::requestFocus);
    }

    private void openGlossario() {
        if (glossarioAction != null) {
            glossarioAction.run();
        } else {
            UIAlert.mostrarAlerta(rootPane, "Glossário", "O painel de glossário não está disponível no momento.");
        }
    }

    private void startSinglePlayer() {
        if (setupListener != null) {
            setupListener.onGameSetupComplete(GameSetup.singlePlayer());
        }
    }

    private void joinGame() {
        String roomCode = roomCodeInput.getText().trim().toUpperCase(Locale.ROOT);
        if (roomCode.isEmpty()) {
            showError("Digite o código da sala para continuar.");
            return;
        }
        if (roomCode.length() != ROOM_CODE_LENGTH || !roomCode.matches(ROOM_CODE_PATTERN)) {
            showError("Código inválido!\nUse 6 caracteres (ex: AB3X7K, sem 0, O, 1 ou I).");
            return;
        }
        if (setupListener != null) {
            setupListener.onGameSetupComplete(GameSetup.join(roomCode));
        }
    }

    private void hostGame() {
        if (setupListener != null) {
            setupListener.onGameSetupComplete(GameSetup.host());
        }
    }

    private void showError(String message) {
        Platform.runLater(() -> UIAlert.mostrarAlerta(rootPane, "Erro", message));
    }

    private void sairAplicacao() {
        LOGGER.info("Saindo da aplicação...");
        Platform.exit();
    }
}
