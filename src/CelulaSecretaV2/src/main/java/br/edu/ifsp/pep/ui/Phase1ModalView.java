package br.edu.ifsp.pep.ui;

import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Pergunta.CategoriaPergunta;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Modais da Fase 1 (escolha de pergunta, confirmação de palpite e fim de jogo),
 * estilizados exclusivamente via CSS e compartilhando {@link FilterChipBar} e {@link GameAssetCache}.
 */
final class Phase1ModalView {

    static final String MODAL_PERGUNTAS_ID = "perguntasModal";
    static final String MODAL_CONFIRMACAO_ID = "confirmacaoModal";
    static final String MODAL_FIM_DE_JOGO_ID = "fimDeJogoModal";

    private final StackPane rootPane;
    private final GameAssetCache assetCache;
    private final Runnable bloquearAcoesFase1;
    private final Runnable esconderZoom;

    Phase1ModalView(StackPane rootPane,
                    GameAssetCache assetCache,
                    Runnable bloquearAcoesFase1,
                    Runnable esconderZoom) {
        this.rootPane = rootPane;
        this.assetCache = assetCache;
        this.bloquearAcoesFase1 = bloquearAcoesFase1;
        this.esconderZoom = esconderZoom;
    }

    void mostrarPainelDePerguntas(List<Pergunta> bancoDePerguntas,
                                  Consumer<Pergunta> onConfirmAction,
                                  Runnable onCancelAction) {
        bloquearAcoesFase1.run();

        VBox painelPerguntas = new VBox(14);
        painelPerguntas.getStyleClass().add("modal-card");
        painelPerguntas.setAlignment(Pos.CENTER);
        painelPerguntas.setMaxSize(760, 580);
        painelPerguntas.setPrefSize(720, 560);

        Label titulo = new Label("Escolha sua Pergunta");
        titulo.getStyleClass().add("modal-title");

        Label criterio = new Label("Todas as perguntas avaliam apenas o que está representado/rotulado na carta.");
        criterio.getStyleClass().add("board-hint");
        criterio.setWrapText(true);
        criterio.setTextAlignment(TextAlignment.CENTER);

        TextField buscaInput = new TextField();
        buscaInput.setPromptText("Buscar pergunta (ex: ribossomo, DNA, mitocôndria)...");

        ObservableList<Pergunta> source = FXCollections.observableArrayList(bancoDePerguntas);
        FilteredList<Pergunta> filtered = new FilteredList<>(source, p -> true);
        AtomicReference<FilterChipBar<CategoriaPergunta>> chipBarRef = new AtomicReference<>();

        Runnable applyFilter = () -> {
            String termo = buscaInput.getText() == null ? "" : buscaInput.getText().trim().toLowerCase(Locale.ROOT);
            CategoriaPergunta catSelecionada = chipBarRef.get().getSelected();
            filtered.setPredicate(p -> {
                boolean matchCat = catSelecionada == null || p.categoria() == catSelecionada;
                boolean matchTxt = termo.isEmpty() || p.texto().toLowerCase(Locale.ROOT).contains(termo);
                return matchCat && matchTxt;
            });
        };

        chipBarRef.set(new FilterChipBar<>(
                "Todas",
                Arrays.asList(CategoriaPergunta.values()),
                Phase1ModalView::rotuloCategoriaPergunta,
                null,
                cat -> applyFilter.run()
        ));
        buscaInput.textProperty().addListener((obs, o, n) -> applyFilter.run());

        ListView<Pergunta> listaDePerguntas = new ListView<>(filtered);
        listaDePerguntas.setPlaceholder(new Label("Nenhuma pergunta encontrada."));
        VBox.setVgrow(listaDePerguntas, Priority.ALWAYS);
        listaDePerguntas.setCellFactory(param -> {
            ListCell<Pergunta> cell = new ListCell<>() {
                @Override
                protected void updateItem(Pergunta item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : item.texto());
                }
            };
            cell.getStyleClass().add("perguntas-list-cell");
            cell.setWrapText(true);
            cell.prefWidthProperty().bind(listaDePerguntas.widthProperty().subtract(28));
            return cell;
        });

        Button btnConfirmar = new Button("Perguntar");
        Button btnCancelar = new Button("Cancelar");
        btnConfirmar.getStyleClass().addAll("round-button", "btn-modal");
        btnCancelar.getStyleClass().addAll("round-button", "btn-modal");
        btnConfirmar.setDisable(true);

        listaDePerguntas.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, aNew) -> btnConfirmar.setDisable(aNew == null));

        HBox botoes = new HBox(15, btnConfirmar, btnCancelar);
        botoes.setAlignment(Pos.CENTER);

        painelPerguntas.getChildren().addAll(titulo, criterio, buscaInput, chipBarRef.get().getNode(), listaDePerguntas, botoes);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_PERGUNTAS_ID, painelPerguntas, () -> {
            if (onCancelAction != null) {
                onCancelAction.run();
            }
        });

        Runnable confirmSelected = () -> {
            Pergunta pergunta = listaDePerguntas.getSelectionModel().getSelectedItem();
            if (pergunta != null) {
                UIAlert.fecharModal(rootPane, backdrop);
                onConfirmAction.accept(pergunta);
            }
        };

        btnCancelar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onCancelAction != null) {
                onCancelAction.run();
            }
        });
        btnConfirmar.setOnAction(e -> confirmSelected.run());
        listaDePerguntas.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && listaDePerguntas.getSelectionModel().getSelectedItem() != null) {
                confirmSelected.run();
            }
        });
        backdrop.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && listaDePerguntas.getSelectionModel().getSelectedItem() != null) {
                e.consume();
                confirmSelected.run();
            }
        });
        Platform.runLater(buscaInput::requestFocus);
    }

    void mostrarPainelConfirmacao(ImageView cartaSelecionadaView,
                                  Runnable onConfirmAction,
                                  Runnable onCancelAction) {
        bloquearAcoesFase1.run();

        VBox confirmacaoPane = new VBox(18);
        confirmacaoPane.getStyleClass().add("modal-card");
        confirmacaoPane.setAlignment(Pos.CENTER);
        confirmacaoPane.setMaxSize(460, Region.USE_PREF_SIZE);

        Label msg = new Label("Confirmar este palpite?");
        msg.getStyleClass().add("modal-title");

        ImageView palpiteView = new ImageView(cartaSelecionadaView.getImage());
        palpiteView.setFitHeight(195);
        palpiteView.setPreserveRatio(true);

        Button confirmar = new Button("Confirmar");
        Button voltar = new Button("Voltar");
        confirmar.getStyleClass().addAll("round-button", "btn-modal");
        voltar.getStyleClass().addAll("round-button", "btn-modal");

        HBox botoes = new HBox(15, confirmar, voltar);
        botoes.setAlignment(Pos.CENTER);

        confirmacaoPane.getChildren().addAll(msg, palpiteView, botoes);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_CONFIRMACAO_ID, confirmacaoPane, () -> {
            if (onCancelAction != null) {
                onCancelAction.run();
            }
        });

        confirmar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onConfirmAction.run();
        });
        voltar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onCancelAction != null) {
                onCancelAction.run();
            }
        });
        Platform.runLater(confirmar::requestFocus);
    }

    void exibirFimDeJogo(boolean vitoria, Equipe oponente, Runnable onChallengeAction, Runnable onExitAction) {
        bloquearAcoesFase1.run();
        esconderZoom.run();

        VBox fimDeJogoPane = new VBox(18);
        fimDeJogoPane.getStyleClass().add("modal-card");
        fimDeJogoPane.setAlignment(Pos.CENTER);
        fimDeJogoPane.setMaxSize(480, Region.USE_PREF_SIZE);

        Label titulo = new Label(vitoria ? "Você Venceu!" : "Você Perdeu!");
        titulo.getStyleClass().add(vitoria ? "result-title-victory" : "result-title-defeat");

        fimDeJogoPane.getChildren().add(titulo);

        if (!vitoria && oponente != null && oponente.cartaSecreta() != null) {
            Label info = new Label("A carta secreta era:");
            info.getStyleClass().add("modal-subtitle");

            ImageView cartaCorretaView = new ImageView(assetCache.getCartaMaior(oponente.cartaSecreta().nomeImagem()));
            cartaCorretaView.setFitHeight(200);
            cartaCorretaView.setPreserveRatio(true);
            fimDeJogoPane.getChildren().addAll(info, cartaCorretaView);
        }

        Button btnJogarDesafio = new Button("Jogar Desafio (Fase 2)");
        btnJogarDesafio.getStyleClass().addAll("round-button", "btn-modal");

        Button btnSair = new Button("Voltar ao Menu");
        btnSair.getStyleClass().addAll("menu-button-secondary", "btn-modal");

        VBox.setMargin(btnJogarDesafio, new Insets(10, 0, 0, 0));
        fimDeJogoPane.getChildren().addAll(btnJogarDesafio, btnSair);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_FIM_DE_JOGO_ID, fimDeJogoPane, null);

        btnJogarDesafio.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onChallengeAction.run();
        });
        btnSair.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onExitAction.run();
        });
        Platform.runLater(btnJogarDesafio::requestFocus);
    }

    private static String rotuloCategoriaPergunta(CategoriaPergunta cat) {
        return switch (cat) {
            case REINO_TIPO -> "Reino / Tipo";
            case ESTRUTURAS_GERAIS -> "Estruturas Gerais";
            case ORGANELAS -> "Organelas";
            case ESPECIFICAS -> "Específicas";
        };
    }
}
