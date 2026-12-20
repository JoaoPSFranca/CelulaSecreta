package br.edu.ifsp.pep.ui;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Pergunta.CategoriaPergunta;
import br.edu.ifsp.pep.utills.ChallengeQuestion;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class UIManager {

    private static final String MODAL_PERGUNTAS_ID = "perguntasModal";
    private static final String MODAL_CONFIRMACAO_ID = "confirmacaoModal";
    private static final String MODAL_FIM_DE_JOGO_ID = "fimDeJogoModal";
    private static final String MODAL_PREPARACAO_DESAFIO_ID = "preparacaoDesafioModal";
    private static final String MODAL_CONVITE_DESAFIO_ID = "conviteDesafioModal";
    private static final String MODAL_AGUARDANDO_ID = "aguardandoModal";
    private static final String MODAL_FIM_DESAFIO_ID = "fimDesafioModal";
    private static final String MODAL_RECONEXAO_ID = "reconexaoModal";

    private static final String FLIPPING_KEY = "card.flipping";
    private static final double CARD_FIT_WIDTH = 104;
    private static final double CARD_FIT_HEIGHT = 156;
    private static final double ZOOM_WIDTH = 220;
    private static final double ZOOM_HEIGHT = 330;

    private final StackPane rootPane;
    private final BorderPane fase1Pane;
    private final GridPane cardGrid;
    private final VBox chatBox;
    private final ScrollPane chatScroll;
    private final ImageView suaCartaImage;
    private final Button btnPerguntar, btnPalpitar, btnSim, btnNao;
    private final VBox zoomContainer;
    private final ImageView zoomCartaImageView;
    private final Image imagemVerso;

    private final VBox painelDesafio;
    private final Label labelTimer;
    private final Label labelPerguntaDesafio;
    private final Label labelContador;
    private final GridPane gridOpcoesDesafio;
    private final Button btnCancelarDesafio;
    private final Runnable onCancelarEspera;

    private final Map<String, Image> imageCache = new HashMap<>();
    private Label resultadoFinalLabel;

    public UIManager(StackPane rootPane, BorderPane fase1Pane, GridPane cardGrid, VBox chatBox, ScrollPane chatScroll,
                     ImageView suaCartaImage, Button btnPerguntar, Button btnPalpitar,
                     Button btnSim, Button btnNao, VBox zoomContainer, ImageView zoomCartaImageView,
                     VBox painelDesafio, Label labelTimer, Label labelPerguntaDesafio,
                     GridPane gridOpcoesDesafio, Label labelContador, Button btnCancelarDesafio,
                     Runnable onCancelarEspera) {
        this.rootPane = rootPane;
        this.fase1Pane = fase1Pane;
        this.cardGrid = cardGrid;
        this.chatBox = chatBox;
        this.chatScroll = chatScroll;
        this.suaCartaImage = suaCartaImage;
        this.btnPerguntar = btnPerguntar;
        this.btnPalpitar = btnPalpitar;
        this.btnSim = btnSim;
        this.btnNao = btnNao;
        this.zoomContainer = zoomContainer;
        this.zoomCartaImageView = zoomCartaImageView;
        this.painelDesafio = painelDesafio;
        this.labelTimer = labelTimer;
        this.labelPerguntaDesafio = labelPerguntaDesafio;
        this.gridOpcoesDesafio = gridOpcoesDesafio;
        this.labelContador = labelContador;
        this.btnCancelarDesafio = btnCancelarDesafio;
        this.onCancelarEspera = onCancelarEspera;
        this.imagemVerso = loadImage("/images/verso.png");

        this.chatBox.heightProperty().addListener((obs, oldHeight, newHeight) -> this.chatScroll.setVvalue(1.0));
    }

    public Image loadImage(String path) {
        return imageCache.computeIfAbsent(path, p -> {
            URL url = getClass().getResource(p);
            if (url == null) {
                System.err.println("Recurso de imagem não encontrado: " + p);
                return null;
            }
            return new Image(url.toExternalForm());
        });
    }

    public ImageView criarCardImageView(Carta carta) {
        ImageView view = new ImageView(loadImage("/images/carta_menor/" + carta.getNomeImagem() + ".png"));
        view.setFitWidth(CARD_FIT_WIDTH);
        view.setFitHeight(CARD_FIT_HEIGHT);
        view.setPreserveRatio(true);
        return view;
    }

    public void exibirCartaSecreta(Carta carta) {
        String path = "/images/carta_sorteada/" + carta.getNomeImagem() + ".png";
        suaCartaImage.setImage(loadImage(path));
    }

    public void updateUIForTurnState(boolean isMyTurn, boolean isAwaitingPlayerResponse) {
        if (!isMyTurn) {
            cardGrid.setDisable(false);
            btnPerguntar.setDisable(true);
            btnPalpitar.setDisable(true);
            btnSim.setDisable(true);
            btnNao.setDisable(true);
        } else if (isAwaitingPlayerResponse) {
            cardGrid.setDisable(true);
            btnPerguntar.setDisable(true);
            btnPalpitar.setDisable(true);
            btnSim.setDisable(false);
            btnNao.setDisable(false);
        } else {
            cardGrid.setDisable(false);
            btnPerguntar.setDisable(false);
            btnPalpitar.setDisable(false);
            btnSim.setDisable(true);
            btnNao.setDisable(true);
        }
    }

    public void bloquearAcoesFase1() {
        cardGrid.setDisable(true);
        btnPerguntar.setDisable(true);
        btnPalpitar.setDisable(true);
        btnSim.setDisable(true);
        btnNao.setDisable(true);
    }

    public boolean isCartaAnimando(Button carta) {
        return Boolean.TRUE.equals(carta.getProperties().get(FLIPPING_KEY));
    }

    public void animarCarta(Button carta, boolean paraVerso, Carta cartaInfo) {
        if (isCartaAnimando(carta)) {
            return;
        }
        Node graphicNode = carta.getGraphic();
        if (graphicNode == null) {
            return;
        }
        carta.getProperties().put(FLIPPING_KEY, Boolean.TRUE);

        RotateTransition rotateOut = new RotateTransition(Duration.millis(140), graphicNode);
        rotateOut.setAxis(Rotate.Y_AXIS);
        rotateOut.setFromAngle(0);
        rotateOut.setToAngle(90);
        rotateOut.setInterpolator(Interpolator.EASE_BOTH);

        rotateOut.setOnFinished(e -> {
            ImageView newGraphic;
            if (paraVerso) {
                newGraphic = new ImageView(imagemVerso);
            } else {
                String imagePath = "/images/carta_menor/" + cartaInfo.getNomeImagem() + ".png";
                newGraphic = new ImageView(loadImage(imagePath));
            }
            newGraphic.setFitWidth(CARD_FIT_WIDTH);
            newGraphic.setFitHeight(CARD_FIT_HEIGHT);
            newGraphic.setPreserveRatio(true);
            carta.setGraphic(newGraphic);

            RotateTransition rotateIn = new RotateTransition(Duration.millis(140), newGraphic);
            rotateIn.setAxis(Rotate.Y_AXIS);
            rotateIn.setFromAngle(270);
            rotateIn.setToAngle(360);
            rotateIn.setInterpolator(Interpolator.EASE_BOTH);
            rotateIn.setOnFinished(ev -> carta.getProperties().remove(FLIPPING_KEY));
            rotateIn.play();
        });

        rotateOut.play();
    }

    public void mostrarPainelDePerguntas(List<Pergunta> bancoDePerguntas,
                                         Consumer<Pergunta> onConfirmAction,
                                         Runnable onCancelAction) {
        bloquearAcoesFase1();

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

        FlowPane chips = new FlowPane(8, 8);
        chips.setAlignment(Pos.CENTER_LEFT);

        ObservableList<Pergunta> source = FXCollections.observableArrayList(bancoDePerguntas);
        FilteredList<Pergunta> filtered = new FilteredList<>(source, p -> true);
        CategoriaPergunta[] catSelecionada = {null};

        Runnable applyFilter = () -> {
            String termo = buscaInput.getText() == null ? "" : buscaInput.getText().trim().toLowerCase(Locale.ROOT);
            filtered.setPredicate(p -> {
                boolean matchCat = catSelecionada[0] == null || p.getCategoria() == catSelecionada[0];
                boolean matchTxt = termo.isEmpty() || p.getTexto().toLowerCase(Locale.ROOT).contains(termo);
                return matchCat && matchTxt;
            });
        };

        Button chipTodas = createFilterChip("Todas", true);
        chips.getChildren().add(chipTodas);
        chipTodas.setOnAction(e -> {
            catSelecionada[0] = null;
            updateChipSelection(chips, chipTodas);
            applyFilter.run();
        });

        for (CategoriaPergunta cat : CategoriaPergunta.values()) {
            Button chip = createFilterChip(rotuloCategoriaPergunta(cat), false);
            chip.setOnAction(e -> {
                catSelecionada[0] = cat;
                updateChipSelection(chips, chip);
                applyFilter.run();
            });
            chips.getChildren().add(chip);
        }
        buscaInput.textProperty().addListener((obs, o, n) -> applyFilter.run());

        ListView<Pergunta> listaDePerguntas = new ListView<>(filtered);
        listaDePerguntas.setPlaceholder(new Label("Nenhuma pergunta encontrada."));
        VBox.setVgrow(listaDePerguntas, Priority.ALWAYS);
        listaDePerguntas.setCellFactory(param -> {
            ListCell<Pergunta> cell = new ListCell<>() {
                @Override
                protected void updateItem(Pergunta item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(item.getTexto());
                    }
                }
            };
            cell.getStyleClass().add("perguntas-list-cell");
            cell.setWrapText(true);
            cell.prefWidthProperty().bind(listaDePerguntas.widthProperty().subtract(28));
            return cell;
        });

        Button btnConfirmar = new Button("Perguntar");
        Button btnCancelar = new Button("Cancelar");
        btnConfirmar.getStyleClass().add("round-button");
        btnCancelar.getStyleClass().add("round-button");
        btnConfirmar.setStyle("-fx-padding: 8 28 8 28;");
        btnCancelar.setStyle("-fx-padding: 8 28 8 28;");
        btnConfirmar.setDisable(true);

        listaDePerguntas.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, aNew) -> btnConfirmar.setDisable(aNew == null));

        HBox botoes = new HBox(15, btnConfirmar, btnCancelar);
        botoes.setAlignment(Pos.CENTER);

        painelPerguntas.getChildren().addAll(titulo, criterio, buscaInput, chips, listaDePerguntas, botoes);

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

    public void mostrarPainelConfirmacao(ImageView cartaSelecionadaView,
                                         Runnable onConfirmAction,
                                         Runnable onCancelAction) {
        bloquearAcoesFase1();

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
        confirmar.getStyleClass().add("round-button");
        voltar.getStyleClass().add("round-button");
        confirmar.setStyle("-fx-padding: 8 28 8 28;");
        voltar.setStyle("-fx-padding: 8 28 8 28;");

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

    public void exibirFimDeJogo(boolean vitoria, Equipe oponente, Runnable onChallengeAction, Runnable onExitAction) {
        bloquearAcoesFase1();
        esconderZoom();

        VBox fimDeJogoPane = new VBox(18);
        fimDeJogoPane.getStyleClass().add("modal-card");
        fimDeJogoPane.setAlignment(Pos.CENTER);
        fimDeJogoPane.setMaxSize(480, Region.USE_PREF_SIZE);

        Label titulo = new Label(vitoria ? "Você Venceu!" : "Você Perdeu!");
        titulo.setStyle("-fx-font-size: 32px; -fx-text-fill: " + (vitoria ? "#a0d4c8" : "#ff8a80") + "; -fx-font-weight: bold;");

        fimDeJogoPane.getChildren().add(titulo);

        if (!vitoria && oponente != null && oponente.getCartaSecreta() != null) {
            Label info = new Label("A carta secreta era:");
            info.getStyleClass().add("modal-subtitle");

            String path = "/images/carta_maior/" + oponente.getCartaSecreta().getNomeImagem() + ".png";
            ImageView cartaCorretaView = new ImageView(loadImage(path));
            cartaCorretaView.setFitHeight(200);
            cartaCorretaView.setPreserveRatio(true);
            fimDeJogoPane.getChildren().addAll(info, cartaCorretaView);
        }

        Button btnJogarDesafio = new Button("Jogar Desafio (Fase 2)");
        btnJogarDesafio.getStyleClass().add("round-button");
        btnJogarDesafio.setStyle("-fx-padding: 8 28 8 28;");

        Button btnSair = new Button("Voltar ao Menu");
        btnSair.getStyleClass().add("menu-button-secondary");
        btnSair.setStyle("-fx-padding: 8 28 8 28;");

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

    public void exibirPreparacaoDesafio(boolean podeEscolherCronometro,
                                        boolean cronometroPadrao,
                                        int totalQuestoes,
                                        Consumer<Boolean> onComecar,
                                        Runnable onVoltar) {
        exibirPreparacaoDesafio(
                podeEscolherCronometro,
                cronometroPadrao,
                false,
                3,
                totalQuestoes,
                (cronometrado, ignoredDiff) -> onComecar.accept(cronometrado),
                onVoltar
        );
    }

    public void exibirPreparacaoDesafio(boolean podeEscolherCronometro,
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

            FlowPane diffChips = new FlowPane(8, 8);
            diffChips.setAlignment(Pos.CENTER);
            Button chipBasico = createFilterChip("Básico (Nível 1)", dificuldadeSelecionada[0] == 1);
            Button chipInter = createFilterChip("Até Intermediário (Níveis 1–2)", dificuldadeSelecionada[0] == 2);
            Button chipCompleto = createFilterChip("Completo (Níveis 1–3)", dificuldadeSelecionada[0] == 3);

            chipBasico.setOnAction(e -> {
                dificuldadeSelecionada[0] = 1;
                updateChipSelection(diffChips, chipBasico);
            });
            chipInter.setOnAction(e -> {
                dificuldadeSelecionada[0] = 2;
                updateChipSelection(diffChips, chipInter);
            });
            chipCompleto.setOnAction(e -> {
                dificuldadeSelecionada[0] = 3;
                updateChipSelection(diffChips, chipCompleto);
            });
            diffChips.getChildren().addAll(chipBasico, chipInter, chipCompleto);
            dificuldadeBox.getChildren().addAll(diffLabel, diffChips);
        }

        CheckBox chkCronometro = new CheckBox("Ativar cronômetro (modo desafio)");
        chkCronometro.setSelected(cronometroPadrao);
        chkCronometro.setStyle("-fx-text-fill: #e0e5e4; -fx-font-size: 15px;");
        chkCronometro.setVisible(podeEscolherCronometro);
        chkCronometro.setManaged(podeEscolherCronometro);

        Label modoNota = new Label(cronometroPadrao
                ? "Modo: Com cronômetro (empates nos acertos são decididos pelo menor tempo)."
                : "Modo: Estudo sem cronômetro (sem pressão de tempo).");
        modoNota.getStyleClass().add("board-hint");
        modoNota.setWrapText(true);
        modoNota.setTextAlignment(TextAlignment.CENTER);

        chkCronometro.selectedProperty().addListener((obs, oldV, selected) ->
                modoNota.setText(selected
                        ? "Modo: Com cronômetro (empates nos acertos são decididos pelo menor tempo)."
                        : "Modo: Estudo sem cronômetro (sem pressão de tempo)."));

        Button btnComecar = new Button("Começar!");
        btnComecar.getStyleClass().add("round-button");
        btnComecar.setStyle("-fx-padding: 8 34 8 34;");
        btnComecar.setDefaultButton(true);

        Button btnVoltar = new Button("Voltar");
        btnVoltar.getStyleClass().add("menu-button-secondary");
        btnVoltar.setStyle("-fx-padding: 8 28 8 28;");

        HBox botoes = new HBox(15, btnComecar, btnVoltar);
        botoes.setAlignment(Pos.CENTER);

        card.getChildren().addAll(titulo, info, dificuldadeBox, chkCronometro, modoNota, botoes);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_PREPARACAO_DESAFIO_ID, card, () -> {
            if (onVoltar != null) {
                onVoltar.run();
            }
        });

        btnComecar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onComecar.accept(chkCronometro.isSelected(), dificuldadeSelecionada[0]);
        });
        btnVoltar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onVoltar != null) {
                onVoltar.run();
            }
        });
        Platform.runLater(btnComecar::requestFocus);
    }

    public void exibirZoom(Button cartaButton, int row) {
        Carta cartaDoBotao = (Carta) cartaButton.getUserData();
        String imagemMaiorPath = "/images/carta_maior/" + cartaDoBotao.getNomeImagem() + ".png";
        zoomCartaImageView.setImage(loadImage(imagemMaiorPath));

        zoomContainer.autosize();
        double zoomW = zoomContainer.getWidth() > 0 ? zoomContainer.getWidth() : ZOOM_WIDTH;
        double zoomH = zoomContainer.getHeight() > 0 ? zoomContainer.getHeight() : ZOOM_HEIGHT;

        Bounds boundsBotao = rootPane.sceneToLocal(cartaButton.localToScene(cartaButton.getBoundsInLocal()));
        if (boundsBotao == null) {
            return;
        }

        double relX = boundsBotao.getMinX() + (boundsBotao.getWidth() - zoomW) / 2.0;
        double offset = 12.0;
        double relY = (row <= 1)
                ? (boundsBotao.getMaxY() + offset)
                : (boundsBotao.getMinY() - zoomH - offset);

        double maxX = Math.max(8.0, rootPane.getWidth() - zoomW - 8.0);
        double maxY = Math.max(8.0, rootPane.getHeight() - zoomH - 8.0);
        relX = Math.max(8.0, Math.min(relX, maxX));
        relY = Math.max(8.0, Math.min(relY, maxY));

        zoomContainer.setTranslateX(0);
        zoomContainer.setTranslateY(0);
        zoomContainer.resizeRelocate(relX, relY, zoomW, zoomH);
        zoomContainer.setVisible(true);
    }

    public void esconderZoom() {
        zoomContainer.setVisible(false);
    }

    public void addChatMessage(String message, boolean fromPlayer) {
        HBox container = new HBox();
        Label label = new Label(message);
        label.setWrapText(true);
        label.setMaxWidth(210);

        if (fromPlayer) {
            container.setAlignment(Pos.CENTER_RIGHT);
            label.getStyleClass().add("chat-msg-player");
        } else {
            container.setAlignment(Pos.CENTER_LEFT);
            label.getStyleClass().add("chat-msg-received");
        }
        container.getChildren().add(label);
        chatBox.getChildren().add(container);
    }

    public void addSystemMessage(String message) {
        HBox container = new HBox();
        container.setAlignment(Pos.CENTER);
        Label label = new Label(message);
        label.getStyleClass().add("chat-msg-system");
        label.setWrapText(true);
        label.setMaxWidth(240);
        label.setTextAlignment(TextAlignment.CENTER);
        container.getChildren().add(label);
        chatBox.getChildren().add(container);
    }

    public void atualizarModoPalpite(boolean modoPalpite, List<Button> cartaBotoes, boolean[] cartaAtiva) {
        if (modoPalpite) {
            btnPalpitar.setText("Cancelar Palpite");
            btnPalpitar.getStyleClass().add("active");
            btnPerguntar.setDisable(true);

            for (int i = 0; i < cartaBotoes.size(); i++) {
                Button btn = cartaBotoes.get(i);
                btn.getStyleClass().removeAll("guess-mode-card", "guess-mode-dimmed", "selecionada");
                if (i < cartaAtiva.length && !cartaAtiva[i]) {
                    btn.getStyleClass().add("guess-mode-card");
                } else {
                    btn.getStyleClass().add("guess-mode-dimmed");
                }
            }
        } else {
            btnPalpitar.setText("Palpitar");
            btnPalpitar.getStyleClass().remove("active");
            for (Button cartaBtn : cartaBotoes) {
                cartaBtn.getStyleClass().removeAll("guess-mode-card", "guess-mode-dimmed", "selecionada");
            }
        }
    }

    public void fecharTodosModaisDesafio() {
        UIAlert.fecharModal(rootPane, MODAL_FIM_DE_JOGO_ID);
        UIAlert.fecharModal(rootPane, MODAL_PREPARACAO_DESAFIO_ID);
        UIAlert.fecharModal(rootPane, MODAL_CONVITE_DESAFIO_ID);
        UIAlert.fecharModal(rootPane, MODAL_AGUARDANDO_ID);
        UIAlert.fecharModal(rootPane, MODAL_FIM_DESAFIO_ID);
        UIAlert.fecharModal(rootPane, MODAL_RECONEXAO_ID);
        this.resultadoFinalLabel = null;
    }

    public void transicionarParaDesafio() {
        fecharTodosModaisDesafio();
        UIAlert.fecharModal(rootPane, MODAL_PERGUNTAS_ID);
        UIAlert.fecharModal(rootPane, MODAL_CONFIRMACAO_ID);
        esconderZoom();

        // Oculta a Fase 1 inteira explicitamente (sem depender de getParent()).
        fase1Pane.setVisible(false);
        fase1Pane.setManaged(false);

        painelDesafio.setDisable(false);
        painelDesafio.setVisible(true);
        painelDesafio.setManaged(true);

        btnCancelarDesafio.setVisible(true);
        btnCancelarDesafio.setManaged(true);
    }

    public void esconderBotaoCancelarDesafio() {
        btnCancelarDesafio.setVisible(false);
        btnCancelarDesafio.setManaged(false);
    }

    public void exibirPerguntaDesafio(ChallengeQuestion item,
                                      int numero,
                                      int total,
                                      boolean cronometrado,
                                      Consumer<String> onOpcaoSelecionada) {
        atualizarContadorDesafio(numero, total);
        labelTimer.setVisible(true);
        labelTimer.setManaged(true);
        if (!cronometrado) {
            labelTimer.setText("Modo estudo (sem cronômetro)");
        }

        labelPerguntaDesafio.setText(item.pergunta());
        labelPerguntaDesafio.setWrapText(true);
        gridOpcoesDesafio.getChildren().clear();

        if (item.opcoes() == null || item.opcoes().size() != 4) {
            labelPerguntaDesafio.setText("Erro: O item do desafio está mal formatado.");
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
                gridOpcoesDesafio.add(opcaoBtn, col, row);
            }
        }
    }

    public void atualizarTimer(String segundosFormatados) {
        labelTimer.setText("Tempo: " + segundosFormatados);
    }

    public void atualizarContadorDesafio(int perguntaAtual, int totalPerguntas) {
        labelContador.setText(perguntaAtual + "/" + totalPerguntas);
    }

    public void exibirFimDesafio(int acertos,
                                 int totalPerguntas,
                                 boolean cronometrado,
                                 Double tempoSegundos,
                                 List<ChallengeReviewItem> revisao,
                                 String statusInicial,
                                 Runnable onVoltarAoMenu) {
        painelDesafio.setDisable(true);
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
                ? "Tempo: " + formatarTempo(tempoSegundos)
                : "Modo estudo (sem cronômetro)";
        Label tempoLabel = new Label(tempoTexto);
        tempoLabel.getStyleClass().add("modal-subtitle");

        this.resultadoFinalLabel = new Label(statusInicial != null ? statusInicial : "");
        this.resultadoFinalLabel.setStyle("-fx-font-size: 18px; -fx-text-fill: #e0e5e4; -fx-font-weight: bold;");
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
            waitBox.setStyle("-fx-padding: 36;");
            reviewList.getChildren().add(waitBox);
        } else {
            for (int i = 0; i < revisao.size(); i++) {
                ChallengeReviewItem r = revisao.get(i);
                reviewList.getChildren().add(buildReviewCard(i + 1, r));
            }
        }

        ScrollPane scroll = new ScrollPane(reviewList);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-padding: 6;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button btnVoltar = new Button("Voltar ao Menu");
        btnVoltar.getStyleClass().add("round-button");
        btnVoltar.setStyle("-fx-padding: 8 34 8 34;");
        btnVoltar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, MODAL_FIM_DESAFIO_ID);
            this.resultadoFinalLabel = null;
            onVoltarAoMenu.run();
        });

        card.getChildren().addAll(titulo, placarDestaque, tempoLabel, resultadoFinalLabel, scroll, btnVoltar);

        UIAlert.mostrarModal(rootPane, MODAL_FIM_DESAFIO_ID, card, null);
        Platform.runLater(btnVoltar::requestFocus);
    }

    private VBox buildReviewCard(int numero, ChallengeReviewItem r) {
        Label badge = new Label(r.acertou() ? "ACERTOU" : "ERROU");
        badge.getStyleClass().add(r.acertou() ? "badge-acerto" : "badge-erro");

        Label perguntaLabel = new Label(numero + ". " + r.pergunta());
        perguntaLabel.setStyle("-fx-font-size: 15px; -fx-text-fill: #e0e5e4; -fx-font-weight: bold;");
        perguntaLabel.setWrapText(true);
        HBox.setHgrow(perguntaLabel, Priority.ALWAYS);

        HBox header = new HBox(10, badge, perguntaLabel);
        header.setAlignment(Pos.CENTER_LEFT);

        String marcadaTxt = (r.alternativaMarcada() == null || r.alternativaMarcada().isBlank())
                ? "Não respondida"
                : r.alternativaMarcada();
        Label marcadaLabel = new Label("Sua resposta: " + marcadaTxt);
        marcadaLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: " + (r.acertou() ? "#a7ebd0" : "#ffb0b0") + ";");
        marcadaLabel.setWrapText(true);

        Label corretaLabel = new Label("Resposta correta: " + r.respostaCorreta());
        corretaLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #a0d4c8; -fx-font-weight: bold;");
        corretaLabel.setWrapText(true);

        Label explicacaoLabel = new Label("Explicação: " + r.explicacao());
        explicacaoLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #d0dfdc;");
        explicacaoLabel.setWrapText(true);

        VBox box = new VBox(5, header, marcadaLabel, corretaLabel, explicacaoLabel);
        box.getStyleClass().addAll("review-card", r.acertou() ? "acerto" : "erro");
        return box;
    }

    public void exibirResultadoFinal(String mensagemResultado) {
        if (this.resultadoFinalLabel == null) {
            System.err.println("Aviso: painel de fim de desafio ainda não foi aberto para atualizar resultado final.");
            return;
        }
        this.resultadoFinalLabel.setText(mensagemResultado);
    }

    public void exibirAguardandoOponente(String mensagem) {
        VBox aguardandoCard = new VBox(18);
        aguardandoCard.getStyleClass().add("modal-card");
        aguardandoCard.setAlignment(Pos.CENTER);
        aguardandoCard.setMaxSize(460, Region.USE_PREF_SIZE);

        Label label = new Label(mensagem);
        label.getStyleClass().add("modal-subtitle");
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);

        ProgressIndicator pi = new ProgressIndicator();

        Button btnCancelar = new Button("Cancelar");
        btnCancelar.getStyleClass().add("menu-button-secondary");
        btnCancelar.setStyle("-fx-padding: 8 30 8 30;");

        aguardandoCard.getChildren().addAll(label, pi, btnCancelar);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_AGUARDANDO_ID, aguardandoCard, () -> {
            if (onCancelarEspera != null) {
                onCancelarEspera.run();
            }
        });
        btnCancelar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onCancelarEspera != null) {
                onCancelarEspera.run();
            }
        });
        Platform.runLater(btnCancelar::requestFocus);
    }

    public void fecharAguardando() {
        UIAlert.fecharModal(rootPane, MODAL_AGUARDANDO_ID);
    }

    public void fecharConviteDesafio() {
        UIAlert.fecharModal(rootPane, MODAL_CONVITE_DESAFIO_ID);
    }

    public void fecharPreparacaoDesafio() {
        UIAlert.fecharModal(rootPane, MODAL_PREPARACAO_DESAFIO_ID);
    }

    public void exibirStatusConexao(String titulo, String mensagem, Runnable onCancelar) {
        VBox card = new VBox(16);
        card.getStyleClass().add("modal-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(480, Region.USE_PREF_SIZE);

        Label tituloLabel = new Label(titulo);
        tituloLabel.getStyleClass().add("modal-title");
        tituloLabel.setWrapText(true);

        Label msgLabel = new Label(mensagem);
        msgLabel.getStyleClass().add("modal-subtitle");
        msgLabel.setWrapText(true);
        msgLabel.setTextAlignment(TextAlignment.CENTER);
        msgLabel.setMaxWidth(420);

        ProgressIndicator pi = new ProgressIndicator();

        Button btnCancelar = new Button("Voltar ao Menu");
        btnCancelar.getStyleClass().add("menu-button-secondary");
        btnCancelar.setStyle("-fx-padding: 8 28 8 28;");

        card.getChildren().addAll(tituloLabel, pi, msgLabel, btnCancelar);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_RECONEXAO_ID, card, onCancelar);
        btnCancelar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            if (onCancelar != null) {
                onCancelar.run();
            }
        });
        Platform.runLater(btnCancelar::requestFocus);
    }

    public void fecharStatusConexao() {
        UIAlert.fecharModal(rootPane, MODAL_RECONEXAO_ID);
    }

    public void exibirConviteDesafio(boolean cronometrado, Runnable onAceitar, Runnable onRecusar) {
        UIAlert.fecharModal(rootPane, MODAL_FIM_DE_JOGO_ID);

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
        btnAceitar.getStyleClass().add("round-button");
        btnAceitar.setStyle("-fx-padding: 8 28 8 28;");

        Button btnRecusar = new Button("Recusar");
        btnRecusar.getStyleClass().add("menu-button-secondary");
        btnRecusar.setStyle("-fx-padding: 8 28 8 28;");

        HBox botoes = new HBox(15, btnAceitar, btnRecusar);
        botoes.setAlignment(Pos.CENTER);

        convitePane.getChildren().addAll(titulo, sub, botoes);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_CONVITE_DESAFIO_ID, convitePane, null);
        btnAceitar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onAceitar.run();
        });
        btnRecusar.setOnAction(e -> {
            UIAlert.fecharModal(rootPane, backdrop);
            onRecusar.run();
        });
        Platform.runLater(btnAceitar::requestFocus);
    }

    public void exibirAlertaCustomizado(String titulo, String mensagem) {
        exibirAlertaCustomizado(titulo, mensagem, null);
    }

    public void exibirAlertaCustomizado(String titulo, String mensagem, Runnable onFechar) {
        UIAlert.mostrarAlerta(rootPane, titulo, mensagem, onFechar);
    }

    public static String formatarTempo(double tempoSegundos) {
        long total = Math.max(0, Math.round(tempoSegundos));
        long minutes = total / 60;
        long seconds = total % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private Button createFilterChip(String label, boolean selected) {
        Button chip = new Button(label);
        chip.getStyleClass().add("filter-chip");
        if (selected) {
            chip.getStyleClass().add("selected");
        }
        return chip;
    }

    private void updateChipSelection(FlowPane chips, Button active) {
        chips.getChildren().forEach(node -> node.getStyleClass().remove("selected"));
        active.getStyleClass().add("selected");
    }

    private String rotuloCategoriaPergunta(CategoriaPergunta cat) {
        return switch (cat) {
            case REINO_TIPO -> "Reino / Tipo";
            case ESTRUTURAS_GERAIS -> "Estruturas Gerais";
            case ORGANELAS -> "Organelas";
            case ESPECIFICAS -> "Específicas";
        };
    }
}
