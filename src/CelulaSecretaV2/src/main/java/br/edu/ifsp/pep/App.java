package br.edu.ifsp.pep;

import br.edu.ifsp.pep.controller.MainController;
import br.edu.ifsp.pep.controller.MenuInicialController;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.network.RoomServer;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.ui.GlossarioModal;
import br.edu.ifsp.pep.ui.UIAlert;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Objects;

public class App extends Application {

    private static final double INITIAL_WIDTH = 1366;
    private static final double INITIAL_HEIGHT = 768;
    private static final double MIN_WIDTH = 1100;
    private static final double MIN_HEIGHT = 680;
    private static final String STYLESHEET_PATH = "/css/Style.css";

    private Stage primaryStage;
    private MainController mainController;
    private final GlossarioService glossarioService = new GlossarioService();
    private final List<Carta> cartasCatalogo = List.copyOf(new CartaService().carregarCartas());

    @Override
    public void start(Stage stage) throws Exception {
        this.primaryStage = stage;

        Scene menuScene = loadMenuScene();
        Image icone = new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/icon.png")));

        stage.getIcons().add(icone);
        stage.setTitle("Célula Secreta");
        stage.setScene(menuScene);
        stage.setWidth(INITIAL_WIDTH);
        stage.setHeight(INITIAL_HEIGHT);
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setResizable(true);

        stage.setOnCloseRequest(event -> {
            System.out.println("Janela sendo fechada - limpando recursos...");
            shutdownApplication();
        });

        stage.show();
    }

    private Scene loadMenuScene() throws IOException {
        URL fxmlUrl = Objects.requireNonNull(getClass().getResource("/fxml/menu_inicial.fxml"),
                "Recurso /fxml/menu_inicial.fxml não encontrado");
        FXMLLoader menuLoader = new FXMLLoader(fxmlUrl);
        Scene menuScene = new Scene(menuLoader.load(), INITIAL_WIDTH, INITIAL_HEIGHT);
        applyStylesheet(menuScene);

        MenuInicialController menuController = menuLoader.getController();
        menuController.setGameSetupListener(this::startMainGame);
        menuController.setGlossarioAction(() -> {
            if (menuScene.getRoot() instanceof StackPane menuRoot) {
                GlossarioModal.exibir(menuRoot, glossarioService, cartasCatalogo);
            }
        });
        return menuScene;
    }

    private void applyStylesheet(Scene scene) {
        URL cssUrl = getClass().getResource(STYLESHEET_PATH);
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        } else {
            System.err.println("Aviso: stylesheet não encontrada em " + STYLESHEET_PATH);
        }
    }

    private void startMainGame(GameSetup setup) {
        try {
            URL fxmlUrl = Objects.requireNonNull(getClass().getResource("/fxml/main.fxml"),
                    "Recurso /fxml/main.fxml não encontrado");
            FXMLLoader fxmlLoader = new FXMLLoader(fxmlUrl);
            Scene scene = new Scene(fxmlLoader.load(), INITIAL_WIDTH, INITIAL_HEIGHT);
            applyStylesheet(scene);

            mainController = fxmlLoader.getController();
            mainController.setReturnToMenuCallback(this::returnToMenu);
            mainController.setupGame(setup);

            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showLoadErrorOnCurrentScene("Não foi possível abrir a tela da partida. Tente novamente.");
        }
    }

    private void showLoadErrorOnCurrentScene(String mensagem) {
        if (primaryStage != null && primaryStage.getScene() != null
                && primaryStage.getScene().getRoot() instanceof StackPane root) {
            UIAlert.mostrarAlerta(root, "Erro ao Carregar Tela", mensagem);
        }
    }

    /**
     * Volta para o menu inicial, limpando os recursos da partida sem bloquear a UI com sleep.
     */
    public void returnToMenu() {
        System.out.println("Voltando para o menu inicial...");

        try {
            if (mainController != null) {
                mainController.cleanup();
                mainController = null;
            }

            primaryStage.setScene(loadMenuScene());
            primaryStage.show();
        } catch (Exception e) {
            System.err.println("Erro ao voltar para o menu: " + e.getMessage());
            e.printStackTrace();
            showLoadErrorOnCurrentScene("Não foi possível retornar ao menu inicial.");
        }
    }

    /**
     * Encerra a aplicação de forma segura, limpando recursos sem sleep/System.exit abrupto na FX Thread.
     * Threads auxiliares criadas em rede usam daemon (revisão completa na etapa R4).
     */
    private void shutdownApplication() {
        System.out.println("Iniciando encerramento seguro da aplicação...");

        try {
            if (mainController != null) {
                mainController.cleanup();
                mainController = null;
            } else {
                RoomServer.shutdown();
            }
        } catch (Exception e) {
            System.err.println("Erro durante encerramento: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("Encerramento completo. Saindo...");
        Platform.exit();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
