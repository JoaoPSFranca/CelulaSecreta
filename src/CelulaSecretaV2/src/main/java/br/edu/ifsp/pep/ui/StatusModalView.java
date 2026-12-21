package br.edu.ifsp.pep.ui;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

/**
 * Overlays modais de progresso (espera de resposta do oponente e status de conexão/reconexão),
 * compartilhando um único construtor visual estilizado via CSS.
 */
final class StatusModalView {

    static final String MODAL_AGUARDANDO_ID = "aguardandoModal";
    static final String MODAL_RECONEXAO_ID = "reconexaoModal";

    private final StackPane rootPane;

    StatusModalView(StackPane rootPane) {
        this.rootPane = rootPane;
    }

    void exibirAguardandoOponente(String mensagem, Runnable onCancelar) {
        showProgressModal(MODAL_AGUARDANDO_ID, null, mensagem, "Cancelar", 460, onCancelar);
    }

    void exibirStatusConexao(String titulo, String mensagem, Runnable onCancelar) {
        showProgressModal(MODAL_RECONEXAO_ID, titulo, mensagem, "Voltar ao Menu", 480, onCancelar);
    }

    void fecharAguardando() {
        UIAlert.fecharModal(rootPane, MODAL_AGUARDANDO_ID);
    }

    void fecharStatusConexao() {
        UIAlert.fecharModal(rootPane, MODAL_RECONEXAO_ID);
    }

    private void showProgressModal(String modalId,
                                   String titulo,
                                   String mensagem,
                                   String cancelLabel,
                                   double maxWidth,
                                   Runnable onCancelar) {
        VBox card = new VBox(titulo != null ? 16 : 18);
        card.getStyleClass().add("modal-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(maxWidth, Region.USE_PREF_SIZE);

        if (titulo != null) {
            Label tituloLabel = new Label(titulo);
            tituloLabel.getStyleClass().add("modal-title");
            tituloLabel.setWrapText(true);
            card.getChildren().add(tituloLabel);
        }

        Label msgLabel = new Label(mensagem);
        msgLabel.getStyleClass().add("modal-subtitle");
        msgLabel.setWrapText(true);
        msgLabel.setTextAlignment(TextAlignment.CENTER);
        if (titulo != null) {
            msgLabel.setMaxWidth(420);
        }

        Button btnCancelar = new Button(cancelLabel);
        btnCancelar.getStyleClass().addAll("menu-button-secondary", "btn-modal");

        if (titulo != null) {
            card.getChildren().addAll(new ProgressIndicator(), msgLabel, btnCancelar);
        } else {
            card.getChildren().addAll(msgLabel, new ProgressIndicator(), btnCancelar);
        }

        StackPane backdrop = UIAlert.mostrarModal(rootPane, modalId, card, onCancelar);
        btnCancelar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onCancelar != null) {
                onCancelar.run();
            }
        });
        Platform.runLater(btnCancelar::requestFocus);
    }
}
