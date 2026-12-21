package br.edu.ifsp.pep.ui;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Helper centralizado para exibição de alertas e overlays modais com backdrop
 * semitransparente que bloqueia cliques e foco no conteúdo subjacente.
 */
public class UIAlert {

    public static final String ALERT_OVERLAY_ID = "alertOverlay";

    private static final double MODAL_VIEWPORT_MARGIN = 40.0;
    private static final double MIN_CLAMP_DIMENSION = 120.0;
    private static final double ALERT_MAX_WIDTH = 520.0;
    private static final double ALERT_CONTENT_MAX_WIDTH = 450.0;
    private static final double ALERT_CARD_SPACING = 20.0;
    private static final double ALERT_CONTENT_SPACING = 12.0;

    public static StackPane mostrarModal(StackPane rootPane, String modalId, Region card, Runnable onEsc) {
        if (modalId != null) {
            fecharModal(rootPane, modalId);
        }

        StackPane backdrop = new StackPane(card);
        backdrop.setId(modalId);
        backdrop.getStyleClass().add("modal-backdrop");
        backdrop.setPickOnBounds(true);
        backdrop.setAlignment(Pos.CENTER);

        // Garante que nenhum modal ultrapasse os limites visuais atuais da cena (sem vazar listeners).
        double initialMaxW = card.getMaxWidth();
        double initialMaxH = card.getMaxHeight();
        Runnable clamp = () -> {
            double availW = rootPane.getWidth() - MODAL_VIEWPORT_MARGIN;
            double availH = rootPane.getHeight() - MODAL_VIEWPORT_MARGIN;
            if (availW > MIN_CLAMP_DIMENSION) {
                card.setMaxWidth(initialMaxW > 0 ? Math.min(initialMaxW, availW) : availW);
            }
            if (availH > MIN_CLAMP_DIMENSION) {
                card.setMaxHeight(initialMaxH > 0 ? Math.min(initialMaxH, availH) : availH);
            }
        };
        clamp.run();
        ChangeListener<Number> sizeListener = (obs, o, n) -> clamp.run();
        rootPane.widthProperty().addListener(sizeListener);
        rootPane.heightProperty().addListener(sizeListener);
        backdrop.parentProperty().addListener((obs, oldParent, newParent) -> {
            if (newParent == null) {
                rootPane.widthProperty().removeListener(sizeListener);
                rootPane.heightProperty().removeListener(sizeListener);
            }
        });

        // Consome cliques de mouse para não atingir elementos subjacentes.
        backdrop.addEventHandler(MouseEvent.ANY, MouseEvent::consume);
        backdrop.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE && onEsc != null) {
                event.consume();
                fecharModal(rootPane, modalId);
                onEsc.run();
            }
        });

        rootPane.getChildren().add(backdrop);
        Platform.runLater(backdrop::requestFocus);
        return backdrop;
    }

    public static void fecharModal(StackPane rootPane, String modalId) {
        if (rootPane == null || modalId == null) {
            return;
        }
        rootPane.getChildren().removeIf(node -> modalId.equals(node.getId()));
    }

    public static void fecharModal(StackPane rootPane, Node modalNode) {
        if (rootPane == null || modalNode == null) {
            return;
        }
        rootPane.getChildren().remove(modalNode);
    }

    public static void mostrarAlerta(StackPane rootPane, String titulo, String mensagem) {
        mostrarAlerta(rootPane, titulo, mensagem, null);
    }

    public static void mostrarAlerta(StackPane rootPane, String titulo, String mensagem, Runnable onFechar) {
        VBox alertCard = new VBox(ALERT_CARD_SPACING);
        alertCard.getStyleClass().add("modal-card");
        alertCard.setAlignment(Pos.CENTER);
        alertCard.setMaxSize(ALERT_MAX_WIDTH, Region.USE_PREF_SIZE);

        Label tituloLabel = new Label(titulo);
        tituloLabel.getStyleClass().add("modal-title");
        tituloLabel.setWrapText(true);

        Label conteudoLabel = new Label(mensagem);
        conteudoLabel.getStyleClass().add("modal-subtitle");
        conteudoLabel.setWrapText(true);
        conteudoLabel.setMaxWidth(ALERT_CONTENT_MAX_WIDTH);

        Button btnFechar = new Button("OK");
        btnFechar.getStyleClass().addAll("round-button", "btn-modal-wide");
        btnFechar.setDefaultButton(true);

        VBox conteudoBox = new VBox(ALERT_CONTENT_SPACING, tituloLabel, conteudoLabel);
        conteudoBox.setAlignment(Pos.CENTER);
        alertCard.getChildren().addAll(conteudoBox, btnFechar);

        Runnable closeAction = () -> {
            if (onFechar != null) {
                onFechar.run();
            }
        };

        StackPane backdrop = mostrarModal(rootPane, ALERT_OVERLAY_ID, alertCard, closeAction);
        btnFechar.setOnAction(e -> {
            fecharModal(rootPane, backdrop);
            closeAction.run();
        });
        backdrop.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                event.consume();
                fecharModal(rootPane, backdrop);
                closeAction.run();
            }
        });
        Platform.runLater(btnFechar::requestFocus);
    }
}
