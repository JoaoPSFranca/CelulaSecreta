package br.edu.ifsp.pep.ui;

import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Componentes visuais da Fase 2 (preparação, convite, painel de perguntas/timer/contador,
 * espera de resultado e modal de revisão pós-desafio), estilizados exclusivamente via CSS.
 */
final class ChallengeModalView {

    private static final Logger LOG = Logger.getLogger(ChallengeModalView.class.getName());

    static final String MODAL_PREPARACAO_DESAFIO_ID = "preparacaoDesafioModal";
    static final String MODAL_CONVITE_DESAFIO_ID = "conviteDesafioModal";
    static final String MODAL_FIM_DESAFIO_ID = "fimDesafioModal";

    private static final List<Integer> DIFICULDADES = List.of(1, 2, 3);

    private final UiRefs refs;
    private Label resultadoFinalLabel;

    ChallengeModalView(UiRefs refs) {
        this.refs = refs;
    }

    void clearResultadoFinalLabel() {
        this.resultadoFinalLabel = null;
    }

    void exibirPreparacaoDesafio(boolean podeEscolherCronometro,
                                 boolean cronometroPadrao,
                                 boolean podeEscolherDificuldade,
                                 int dificuldadePadrao,
                                 int totalQuestoes,
                                 BiConsumer<Boolean, Integer> onComecar,
                                 Runnable onVoltar) {
        VBox card = new VBox(16);
        card.getStyleClass().add("modal-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(640, Region.USE_PREF_SIZE);

        Label titulo = new Label("Preparar para a Fase 2");
        titulo.getStyleClass().add("modal-title");

        Label info = new Label(
                "Você responderá a " + totalQuestoes + " questões de múltipla escolha.\n"
                + "O cronômetro só começa quando você clicar em \"Começar!\".\n"
                + "Ao final, você verá seu placar numérico, o gabarito e as explicações."
        );
        info.getStyleClass().add("modal-subtitle");
        info.setWrapText(true);
        info.setTextAlignment(TextAlignment.CENTER);
        info.setMaxWidth(540);

        int[] dificuldadeSelecionada = {Math.max(1, Math.min(3, dificuldadePadrao))};
        VBox dificuldadeBox = new VBox(8);
        dificuldadeBox.setAlignment(Pos.CENTER);
        dificuldadeBox.setVisible(podeEscolherDificuldade);
        dificuldadeBox.setManaged(podeEscolherDificuldade);
        if (podeEscolherDificuldade) {
            Label diffLabel = new Label("Dificuldade das questões:");
            diffLabel.getStyleClass().add("modal-subtitle");

            FilterChipBar<Integer> diffChips = new FilterChipBar<>(
                    null,
                    DIFICULDADES,
                    ChallengeModalView::rotuloDificuldade,
                    dificuldadeSelecionada[0],
                    nivel -> dificuldadeSelecionada[0] = nivel
            );
            diffChips.getNode().setAlignment(Pos.CENTER);
            dificuldadeBox.getChildren().addAll(diffLabel, diffChips.getNode());
        }

        CheckBox chkCronometro = new CheckBox("Ativar cronômetro (modo desafio)");
        chkCronometro.setSelected(cronometroPadrao);
        chkCronometro.getStyleClass().add("challenge-checkbox");
        chkCronometro.setVisible(podeEscolherCronometro);
        chkCronometro.setManaged(podeEscolherCronometro);

        Label modoNota = new Label(textoNotaModo(cronometroPadrao));
        modoNota.getStyleClass().add("board-hint");
        modoNota.setWrapText(true);
        modoNota.setTextAlignment(TextAlignment.CENTER);

        chkCronometro.selectedProperty().addListener((obs, oldV, selected) ->
                modoNota.setText(textoNotaModo(selected)));

        Button btnComecar = new Button("Começar!");
        btnComecar.getStyleClass().addAll("round-button", "btn-modal-wide");
        btnComecar.setDefaultButton(true);

        Button btnVoltar = new Button("Voltar");
        btnVoltar.getStyleClass().addAll("menu-button-secondary", "btn-modal");

        HBox botoes = new HBox(15, btnComecar, btnVoltar);
        botoes.setAlignment(Pos.CENTER);

        card.getChildren().addAll(titulo, info, dificuldadeBox, chkCronometro, modoNota, botoes);

        StackPane backdrop = UIAlert.mostrarModal(refs.rootPane(), MODAL_PREPARACAO_DESAFIO_ID, card, () -> {
            if (onVoltar != null) {
                onVoltar.run();
            }
        });

        btnComecar.setOnAction(e -> {
            UIAlert.fecharModal(refs.rootPane(), backdrop);
            onComecar.accept(chkCronometro.isSelected(), dificuldadeSelecionada[0]);
        });
        btnVoltar.setOnAction(e -> {
            UIAlert.fecharModal(refs.rootPane(), backdrop);
            if (onVoltar != null) {
                onVoltar.run();
            }
        });
        Platform.runLater(btnComecar::requestFocus);
    }

    void exibirConviteDesafio(boolean cronometrado, Runnable onAceitar, Runnable onRecusar) {
        UIAlert.fecharModal(refs.rootPane(), Phase1ModalView.MODAL_FIM_DE_JOGO_ID);

        VBox convitePane = new VBox(18);
        convitePane.getStyleClass().add("modal-card");
        convitePane.setAlignment(Pos.CENTER);
        convitePane.setMaxSize(480, Region.USE_PREF_SIZE);

        Label titulo = new Label("Convite para Desafio!");
        titulo.getStyleClass().add("modal-title");

        String modoTxt = cronometrado
                ? "Modo: Com cronômetro (empates decididos pelo menor tempo)."
                : "Modo: Estudo sem cronômetro.";
        Label sub = new Label("O oponente quer participar da Fase 2. Você aceita o desafio?\n\n" + modoTxt);
        sub.getStyleClass().add("modal-subtitle");
        sub.setWrapText(true);
        sub.setTextAlignment(TextAlignment.CENTER);
        sub.setMaxWidth(410);

        Button btnAceitar = new Button("Aceitar");
        btnAceitar.getStyleClass().addAll("round-button", "btn-modal");

        Button btnRecusar = new Button("Recusar");
        btnRecusar.getStyleClass().addAll("menu-button-secondary", "btn-modal");

        HBox botoes = new HBox(15, btnAceitar, btnRecusar);
        botoes.setAlignment(Pos.CENTER);

        convitePane.getChildren().addAll(titulo, sub, botoes);

        StackPane backdrop = UIAlert.mostrarModal(refs.rootPane(), MODAL_CONVITE_DESAFIO_ID, convitePane, null);
        btnAceitar.setOnAction(e -> {
            UIAlert.fecharModal(refs.rootPane(), backdrop);
            onAceitar.run();
        });
        btnRecusar.setOnAction(e -> {
            UIAlert.fecharModal(refs.rootPane(), backdrop);
            onRecusar.run();
        });
        Platform.runLater(btnAceitar::requestFocus);
    }

    void exibirPerguntaDesafio(ChallengeQuestion item,
                               int numero,
                               int total,
                               boolean cronometrado,
                               Consumer<String> onOpcaoSelecionada) {
        atualizarContadorDesafio(numero, total);
        refs.labelTimer().setVisible(true);
        refs.labelTimer().setManaged(true);
        if (!cronometrado) {
            refs.labelTimer().setText("Modo estudo (sem cronômetro)");
        }

        refs.labelPerguntaDesafio().setText(item.pergunta());
        refs.labelPerguntaDesafio().setWrapText(true);
        refs.gridOpcoesDesafio().getChildren().clear();

        if (item.opcoes() == null || item.opcoes().size() != 4) {
            refs.labelPerguntaDesafio().setText("Erro: O item do desafio está mal formatado.");
            return;
        }

        int index = 0;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                String opcaoTexto = item.opcoes().get(index++);
                Button opcaoBtn = new Button(opcaoTexto);
                opcaoBtn.getStyleClass().add("challenge-option-button");
                opcaoBtn.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                opcaoBtn.setWrapText(true);
                opcaoBtn.setTextAlignment(TextAlignment.CENTER);
                opcaoBtn.setOnAction(e -> onOpcaoSelecionada.accept(opcaoTexto));
                refs.gridOpcoesDesafio().add(opcaoBtn, col, row);
            }
        }
    }

    void atualizarTimer(String segundosFormatados) {
        refs.labelTimer().setText("Tempo: " + segundosFormatados);
    }

    void atualizarContadorDesafio(int perguntaAtual, int totalPerguntas) {
        refs.labelContador().setText(perguntaAtual + "/" + totalPerguntas);
    }

    void esconderBotaoCancelarDesafio() {
        refs.btnCancelarDesafio().setVisible(false);
        refs.btnCancelarDesafio().setManaged(false);
    }

    void exibirFimDesafio(int acertos,
                          int totalPerguntas,
                          boolean cronometrado,
                          Double tempoSegundos,
                          List<ChallengeReviewItem> revisao,
                          String statusInicial,
                          Runnable onVoltarAoMenu) {
        refs.painelDesafio().setDisable(true);
        esconderBotaoCancelarDesafio();

        VBox card = new VBox(14);
        card.getStyleClass().add("modal-card");
        card.setAlignment(Pos.TOP_CENTER);
        card.setMaxSize(960, 660);
        card.setPrefSize(920, 640);

        Label titulo = new Label("Desafio Concluído!");
        titulo.getStyleClass().add("modal-title");

        int percentual = totalPerguntas == 0 ? 0 : (int) Math.round((acertos * 100.0) / totalPerguntas);
        String placarTexto = (revisao == null || revisao.isEmpty())
                ? "Aguardando resultado..."
                : acertos + " / " + totalPerguntas + " (" + percentual + "%)";
        Label placarDestaque = new Label(placarTexto);
        placarDestaque.getStyleClass().add("score-highlight");

        String tempoTexto = (cronometrado && tempoSegundos != null)
                ? "Tempo: " + UIManager.formatarTempo(tempoSegundos)
                : "Modo estudo (sem cronômetro)";
        Label tempoLabel = new Label(tempoTexto);
        tempoLabel.getStyleClass().add("modal-subtitle");

        this.resultadoFinalLabel = new Label(statusInicial != null ? statusInicial : "");
        this.resultadoFinalLabel.getStyleClass().add("challenge-result-status");
        this.resultadoFinalLabel.setWrapText(true);
        this.resultadoFinalLabel.setTextAlignment(TextAlignment.CENTER);

        VBox reviewList = new VBox(10);
        reviewList.setFillWidth(true);
        if (revisao == null || revisao.isEmpty()) {
            Label aguardando = new Label("O placar, o gabarito e as explicações serão liberados assim que o oponente concluir as questões.");
            aguardando.getStyleClass().add("modal-subtitle");
            aguardando.setWrapText(true);
            aguardando.setTextAlignment(TextAlignment.CENTER);
            aguardando.setMaxWidth(640);
            VBox waitBox = new VBox(14, new ProgressIndicator(), aguardando);
            waitBox.setAlignment(Pos.CENTER);
            waitBox.getStyleClass().add("challenge-wait-box");
            reviewList.getChildren().add(waitBox);
        } else {
            for (int i = 0; i < revisao.size(); i++) {
                reviewList.getChildren().add(buildReviewCard(i + 1, revisao.get(i)));
            }
        }

        ScrollPane scroll = new ScrollPane(reviewList);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("modal-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button btnVoltar = new Button("Voltar ao Menu");
        btnVoltar.getStyleClass().addAll("round-button", "btn-modal-wide");
        btnVoltar.setOnAction(e -> {
            UIAlert.fecharModal(refs.rootPane(), MODAL_FIM_DESAFIO_ID);
            this.resultadoFinalLabel = null;
            onVoltarAoMenu.run();
        });

        card.getChildren().addAll(titulo, placarDestaque, tempoLabel, resultadoFinalLabel, scroll, btnVoltar);

        UIAlert.mostrarModal(refs.rootPane(), MODAL_FIM_DESAFIO_ID, card, null);
        Platform.runLater(btnVoltar::requestFocus);
    }

    void exibirResultadoFinal(String mensagemResultado) {
        if (this.resultadoFinalLabel == null) {
            LOG.warning("Painel de fim de desafio ainda não foi aberto para atualizar resultado final.");
            return;
        }
        this.resultadoFinalLabel.setText(mensagemResultado);
    }

    private VBox buildReviewCard(int numero, ChallengeReviewItem r) {
        Label badge = new Label(r.acertou() ? "ACERTOU" : "ERROU");
        badge.getStyleClass().add(r.acertou() ? "badge-acerto" : "badge-erro");

        Label perguntaLabel = new Label(numero + ". " + r.pergunta());
        perguntaLabel.getStyleClass().add("review-question");
        perguntaLabel.setWrapText(true);
        HBox.setHgrow(perguntaLabel, Priority.ALWAYS);

        HBox header = new HBox(10, badge, perguntaLabel);
        header.setAlignment(Pos.CENTER_LEFT);

        String marcadaTxt = (r.alternativaMarcada() == null || r.alternativaMarcada().isBlank())
                ? "Não respondida"
                : r.alternativaMarcada();
        Label marcadaLabel = new Label("Sua resposta: " + marcadaTxt);
        marcadaLabel.getStyleClass().add(r.acertou() ? "review-answer-correct" : "review-answer-wrong");
        marcadaLabel.setWrapText(true);

        Label corretaLabel = new Label("Resposta correta: " + r.respostaCorreta());
        corretaLabel.getStyleClass().add("review-correct-key");
        corretaLabel.setWrapText(true);

        Label explicacaoLabel = new Label("Explicação: " + r.explicacao());
        explicacaoLabel.getStyleClass().add("review-explanation");
        explicacaoLabel.setWrapText(true);

        VBox box = new VBox(5, header, marcadaLabel, corretaLabel, explicacaoLabel);
        box.getStyleClass().addAll("review-card", r.acertou() ? "acerto" : "erro");
        return box;
    }

    private static String rotuloDificuldade(int nivel) {
        return switch (nivel) {
            case 1 -> "Básico (Nível 1)";
            case 2 -> "Até Intermediário (Níveis 1–2)";
            default -> "Completo (Níveis 1–3)";
        };
    }

    private static String textoNotaModo(boolean cronometrado) {
        return cronometrado
                ? "Modo: Com cronômetro (empates nos acertos são decididos pelo menor tempo)."
                : "Modo: Estudo sem cronômetro (sem pressão de tempo).";
    }
}
