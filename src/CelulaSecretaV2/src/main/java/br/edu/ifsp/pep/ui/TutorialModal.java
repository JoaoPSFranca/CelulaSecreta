package br.edu.ifsp.pep.ui;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Modal reutilizável "Como Jogar" estilizado exclusivamente via CSS.
 */
public final class TutorialModal {

    private static final String MODAL_ID = "tutorialModal";

    private TutorialModal() {
    }

    public static void exibir(StackPane rootPane) {
        VBox card = new VBox(16);
        card.getStyleClass().add("modal-card");
        card.setMaxSize(760, 580);
        card.setAlignment(Pos.CENTER);

        Label titulo = new Label("Como Jogar — Célula Secreta");
        titulo.getStyleClass().add("modal-title");

        VBox sections = new VBox(14);
        sections.setFillWidth(true);
        sections.getChildren().addAll(
                buildSection("Objetivo",
                        "Descubra qual é a carta secreta do oponente fazendo perguntas de Sim ou Não antes que ele descubra a sua."),
                buildSection("Fase 1 — Tabuleiro de Cartas",
                        "• Clique em qualquer carta para virá-la e eliminar possibilidades (como em Cara a Cara).\n"
                        + "• Passe o mouse sobre uma carta para ampliar e ler todas as estruturas identificadas.\n"
                        + "• No seu turno, clique em \"Fazer Pergunta\" para escolher uma pergunta ou em \"Palpitar\" para arriscar a carta secreta."),
                buildSection("Critério importante: o que está representado na carta",
                        "Toda pergunta da Fase 1 avalia apenas as estruturas e rótulos efetivamente representados na ilustração da carta. "
                        + "Se uma estrutura existir na célula real mas não estiver rotulada na carta, responda \"Não\"."),
                buildSection("Fase 2 — Desafio de Quiz",
                        "Após o fim da Fase 1, você pode jogar o Desafio com 10 questões de múltipla escolha. "
                        + "Antes de iniciar, você verá um aviso e poderá escolher entre o modo com cronômetro ou o modo estudo (sem tempo). "
                        + "Ao final, será exibido o placar completo com gabarito e explicações."),
                buildSection("Glossário",
                        "Use o botão \"Glossário\" no menu ou durante a partida para consultar rapidamente a definição de organelas, estruturas e reinos.")
        );

        ScrollPane scroll = new ScrollPane(sections);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(380);
        scroll.getStyleClass().add("modal-scroll-compact");

        Button btnFechar = new Button("Entendi");
        btnFechar.getStyleClass().addAll("round-button", "btn-modal-wide");
        btnFechar.setDefaultButton(true);

        card.getChildren().addAll(titulo, scroll, btnFechar);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_ID, card, () -> {});
        btnFechar.setOnAction(e -> UIAlert.fecharModal(rootPane, backdrop));
        Platform.runLater(btnFechar::requestFocus);
    }

    private static VBox buildSection(String heading, String body) {
        Label h = new Label(heading);
        h.getStyleClass().add("tutorial-section-title");
        h.setWrapText(true);

        Label b = new Label(body);
        b.getStyleClass().add("modal-body-sm");
        b.setWrapText(true);
        b.setMaxWidth(Double.MAX_VALUE);

        VBox box = new VBox(4, h, b);
        box.getStyleClass().add("glossary-card");
        return box;
    }
}
