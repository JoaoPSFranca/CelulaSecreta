package br.edu.ifsp.pep;

import br.edu.ifsp.pep.controller.MainController;
import br.edu.ifsp.pep.controller.MenuInicialController;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.ui.GameAssetCache;
import br.edu.ifsp.pep.ui.GlossarioModal;
import br.edu.ifsp.pep.ui.UIAlert;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class App extends Application {

    private static final Logger LOGGER = Logger.getLogger(App.class.getName());

    private static final double LOGICAL_WIDTH = 1366;
    private static final double LOGICAL_HEIGHT = 768;
    private static final double MIN_WIDTH = 960;
    private static final double MIN_HEIGHT = 600;
    private static final List<String> STYLESHEET_PATHS = List.of(
            "/css/base.css",
            "/css/board.css",
            "/css/modals.css",
            "/css/challenge.css"
    );

    private Stage primaryStage;
    private MainController mainController;

    private final GameAssetCache assetCache = new GameAssetCache();
    private final CartaService cartaService = new CartaService();
    private final ChallengeService challengeService = new ChallengeService();
    private final GlossarioService glossarioService = new GlossarioService();
    private final List<Carta> cartasCatalogo = List.copyOf(cartaService.carregarCartas());

    @Override
    public void start(Stage stage) throws Exception {
        this.primaryStage = stage;

        Rectangle2D visual = Screen.getPrimary().getVisualBounds();
        double initialW = Math.min(LOGICAL_WIDTH, visual.getWidth());
        double initialH = Math.min(LOGICAL_HEIGHT, visual.getHeight());

        Scene menuScene = loadMenuScene(initialW, initialH);
        Image icone = assetCache.getIcon();
        if (icone != null) {
            stage.getIcons().add(icone);
        }

        stage.setTitle("Célula Secreta");
        stage.setScene(menuScene);
        stage.setWidth(initialW);
        stage.setHeight(initialH);
        stage.setMinWidth(Math.min(MIN_WIDTH, visual.getWidth()));
        stage.setMinHeight(Math.min(MIN_HEIGHT, visual.getHeight()));
        stage.setX(visual.getMinX() + (visual.getWidth() - initialW) / 2.0);
        stage.setY(visual.getMinY() + (visual.getHeight() - initialH) / 2.0);
        stage.setResizable(true);

        stage.setOnCloseRequest(event -> {
            LOGGER.info("Janela sendo fechada - limpando recursos...");
            shutdownApplication();
        });

        stage.show();
    }

    private Scene loadMenuScene(double width, double height) throws IOException {
        URL fxmlUrl = Objects.requireNonNull(getClass().getResource("/fxml/menu_inicial.fxml"),
                "Recurso /fxml/menu_inicial.fxml não encontrado");
        FXMLLoader menuLoader = new FXMLLoader(fxmlUrl);
        StackPane menuLogicalRoot = menuLoader.load();
        Scene menuScene = createResponsiveScene(menuLogicalRoot, "menu-root", width, height);

        MenuInicialController menuController = menuLoader.getController();
        menuController.setGameSetupListener(this::startMainGame);
        menuController.setGlossarioAction(
                () -> GlossarioModal.exibir(menuLogicalRoot, glossarioService, cartasCatalogo, assetCache)
        );
        return menuScene;
    }

    /**
     * Mantém o canvas lógico 1366×768 centrado e em escala 1:1 em telas >= 1366×768,
     * reduzindo proporcionalmente apenas quando a janela atual é menor.
     */
    private Scene createResponsiveScene(Region logicalRoot, String backdropStyleClass, double width, double height) {
        logicalRoot.setMinSize(LOGICAL_WIDTH, LOGICAL_HEIGHT);
        logicalRoot.setPrefSize(LOGICAL_WIDTH, LOGICAL_HEIGHT);
        logicalRoot.setMaxSize(LOGICAL_WIDTH, LOGICAL_HEIGHT);

        StackPane viewportRoot = new StackPane(logicalRoot);
        viewportRoot.setAlignment(Pos.CENTER);
        viewportRoot.getStyleClass().add(backdropStyleClass);

        Runnable updateScale = () -> {
            double vw = viewportRoot.getWidth();
            double vh = viewportRoot.getHeight();
            if (vw <= 0 || vh <= 0) {
                return;
            }
            double scale = Math.min(1.0, Math.min(vw / LOGICAL_WIDTH, vh / LOGICAL_HEIGHT));
            logicalRoot.setScaleX(scale);
            logicalRoot.setScaleY(scale);
        };
        viewportRoot.widthProperty().addListener((obs, o, n) -> updateScale.run());
        viewportRoot.heightProperty().addListener((obs, o, n) -> updateScale.run());

        Scene scene = new Scene(viewportRoot, Math.max(width, 1), Math.max(height, 1));
        applyStylesheets(scene);
        Platform.runLater(updateScale);
        return scene;
    }

    private double currentSceneWidth() {
        return (primaryStage != null && primaryStage.getScene() != null && primaryStage.getScene().getWidth() > 0)
                ? primaryStage.getScene().getWidth()
                : LOGICAL_WIDTH;
    }

    private double currentSceneHeight() {
        return (primaryStage != null && primaryStage.getScene() != null && primaryStage.getScene().getHeight() > 0)
                ? primaryStage.getScene().getHeight()
                : LOGICAL_HEIGHT;
    }

    private void applyStylesheets(Scene scene) {
        for (String path : STYLESHEET_PATHS) {
            URL cssUrl = getClass().getResource(path);
            if (cssUrl != null) {
                scene.getStylesheets().add(cssUrl.toExternalForm());
            } else {
                LOGGER.warning("Stylesheet não encontrada: " + path);
            }
        }
    }

    private void startMainGame(GameSetup setup) {
        try {
            URL fxmlUrl = Objects.requireNonNull(getClass().getResource("/fxml/main.fxml"),
                    "Recurso /fxml/main.fxml não encontrado");
            FXMLLoader fxmlLoader = new FXMLLoader(fxmlUrl);
            StackPane gameLogicalRoot = fxmlLoader.load();
            Scene scene = createResponsiveScene(gameLogicalRoot, "game-root", currentSceneWidth(), currentSceneHeight());

            mainController = fxmlLoader.getController();
            mainController.setServices(assetCache, challengeService, glossarioService);
            mainController.setReturnToMenuCallback(this::returnToMenu);
            mainController.setupGame(setup);

            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Falha ao abrir a tela da partida.", e);
            showLoadErrorOnCurrentScene("Não foi possível abrir a tela da partida. Tente novamente.");
        }
    }

    private void showLoadErrorOnCurrentScene(String mensagem) {
        if (primaryStage != null && primaryStage.getScene() != null
                && primaryStage.getScene().getRoot() instanceof StackPane root) {
            UIAlert.mostrarAlerta(root, "Erro ao Carregar Tela", mensagem);
        }
    }

    public void returnToMenu() {
        LOGGER.info("Voltando para o menu inicial...");
        try {
            if (mainController != null) {
                mainController.cleanup();
                mainController = null;
            }
            primaryStage.setScene(loadMenuScene(currentSceneWidth(), currentSceneHeight()));
            primaryStage.show();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erro ao voltar para o menu inicial.", e);
            showLoadErrorOnCurrentScene("Não foi possível retornar ao menu inicial.");
        }
    }

    private void shutdownApplication() {
        LOGGER.info("Iniciando encerramento seguro da aplicação...");
        try {
            if (mainController != null) {
                mainController.cleanup();
                mainController = null;
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Erro durante encerramento da aplicação.", e);
        }
        LOGGER.info("Encerramento completo. Saindo...");
        Platform.exit();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
