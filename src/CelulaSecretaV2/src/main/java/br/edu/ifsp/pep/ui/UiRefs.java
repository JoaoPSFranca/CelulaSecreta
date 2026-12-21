package br.edu.ifsp.pep.ui;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Objects;

/**
 * Agrupa as referências {@code @FXML} e o callback opcional de cancelamento
 * exigidos por {@link UIManager}, substituindo o construtor de 19 parâmetros.
 */
public record UiRefs(
        StackPane rootPane,
        BorderPane fase1Pane,
        GridPane cardGrid,
        VBox chatBox,
        ScrollPane chatScroll,
        ImageView suaCartaImage,
        Button btnPerguntar,
        Button btnPalpitar,
        Button btnSim,
        Button btnNao,
        VBox zoomContainer,
        ImageView zoomCartaImageView,
        VBox painelDesafio,
        Label labelTimer,
        Label labelPerguntaDesafio,
        GridPane gridOpcoesDesafio,
        Label labelContador,
        Button btnCancelarDesafio,
        Runnable onCancelarEspera
) {
    public UiRefs {
        Objects.requireNonNull(rootPane, "rootPane");
        Objects.requireNonNull(fase1Pane, "fase1Pane");
        Objects.requireNonNull(cardGrid, "cardGrid");
        Objects.requireNonNull(chatBox, "chatBox");
        Objects.requireNonNull(chatScroll, "chatScroll");
        Objects.requireNonNull(suaCartaImage, "suaCartaImage");
        Objects.requireNonNull(btnPerguntar, "btnPerguntar");
        Objects.requireNonNull(btnPalpitar, "btnPalpitar");
        Objects.requireNonNull(btnSim, "btnSim");
        Objects.requireNonNull(btnNao, "btnNao");
        Objects.requireNonNull(zoomContainer, "zoomContainer");
        Objects.requireNonNull(zoomCartaImageView, "zoomCartaImageView");
        Objects.requireNonNull(painelDesafio, "painelDesafio");
        Objects.requireNonNull(labelTimer, "labelTimer");
        Objects.requireNonNull(labelPerguntaDesafio, "labelPerguntaDesafio");
        Objects.requireNonNull(gridOpcoesDesafio, "gridOpcoesDesafio");
        Objects.requireNonNull(labelContador, "labelContador");
        Objects.requireNonNull(btnCancelarDesafio, "btnCancelarDesafio");
    }
}
