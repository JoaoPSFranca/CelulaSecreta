package br.edu.ifsp.pep.ui;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Fachada de UI da tela principal, preservando a API pública consumida pelos controllers
 * enquanto delega modais da Fase 1 a {@link Phase1ModalView} e Fase 2 a {@link ChallengeModalView}.
 */
public class UIManager {

    private static final String FLIPPING_KEY = "card.flipping";
    private static final double CARD_FIT_WIDTH = 104;
    private static final double CARD_FIT_HEIGHT = 156;
    private static final double ZOOM_WIDTH = 220;
    private static final double ZOOM_HEIGHT = 330;

    private final UiRefs refs;
    private final GameAssetCache assetCache;
    private final Image imagemVerso;
    private final Phase1ModalView phase1Modals;
    private final ChallengeModalView challengeView;
    private final StatusModalView statusModals;

    public UIManager(UiRefs refs, GameAssetCache assetCache) {
        this.refs = Objects.requireNonNull(refs, "refs");
        this.assetCache = Objects.requireNonNull(assetCache, "assetCache");
        this.imagemVerso = assetCache.getVerso();
        this.phase1Modals = new Phase1ModalView(refs.rootPane(), assetCache, this::bloquearAcoesFase1, this::esconderZoom);
        this.challengeView = new ChallengeModalView(refs);
        this.statusModals = new StatusModalView(refs.rootPane());

        this.refs.chatBox().heightProperty().addListener((obs, oldHeight, newHeight) -> this.refs.chatScroll().setVvalue(1.0));
    }

    public Image loadImage(String path) {
        return assetCache.getImage(path);
    }

    public ImageView criarCardImageView(Carta carta) {
        return buildCardImageView(assetCache.getCartaMenor(carta.nomeImagem()));
    }

    public void exibirCartaSecreta(Carta carta) {
        refs.suaCartaImage().setImage(assetCache.getCartaSorteada(carta.nomeImagem()));
    }

    public void updateUIForTurnState(boolean isMyTurn, boolean isAwaitingPlayerResponse) {
        boolean disableGrid = isMyTurn && isAwaitingPlayerResponse;
        boolean enableAskGuess = isMyTurn && !isAwaitingPlayerResponse;
        boolean enableYesNo = isMyTurn && isAwaitingPlayerResponse;

        refs.cardGrid().setDisable(disableGrid);
        refs.btnPerguntar().setDisable(!enableAskGuess);
        refs.btnPalpitar().setDisable(!enableAskGuess);
        refs.btnSim().setDisable(!enableYesNo);
        refs.btnNao().setDisable(!enableYesNo);
    }

    public void bloquearAcoesFase1() {
        refs.cardGrid().setDisable(true);
        refs.btnPerguntar().setDisable(true);
        refs.btnPalpitar().setDisable(true);
        refs.btnSim().setDisable(true);
        refs.btnNao().setDisable(true);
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
            Image nextImage = paraVerso ? imagemVerso : assetCache.getCartaMenor(cartaInfo.nomeImagem());
            ImageView newGraphic = buildCardImageView(nextImage);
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
        phase1Modals.mostrarPainelDePerguntas(bancoDePerguntas, onConfirmAction, onCancelAction);
    }

    public void mostrarPainelConfirmacao(ImageView cartaSelecionadaView,
                                         Runnable onConfirmAction,
                                         Runnable onCancelAction) {
        phase1Modals.mostrarPainelConfirmacao(cartaSelecionadaView, onConfirmAction, onCancelAction);
    }

    public void exibirFimDeJogo(boolean vitoria, Equipe oponente, Runnable onChallengeAction, Runnable onExitAction) {
        phase1Modals.exibirFimDeJogo(vitoria, oponente, onChallengeAction, onExitAction);
    }

    public void exibirPreparacaoDesafio(boolean podeEscolherCronometro,
                                        boolean cronometroPadrao,
                                        boolean podeEscolherDificuldade,
                                        int dificuldadePadrao,
                                        int totalQuestoes,
                                        BiConsumer<Boolean, Integer> onComecar,
                                        Runnable onVoltar) {
        challengeView.exibirPreparacaoDesafio(
                podeEscolherCronometro, cronometroPadrao, podeEscolherDificuldade,
                dificuldadePadrao, totalQuestoes, onComecar, onVoltar
        );
    }

    public void exibirZoom(Button cartaButton, int row) {
        Carta cartaDoBotao = (Carta) cartaButton.getUserData();
        refs.zoomCartaImageView().setImage(assetCache.getCartaMaior(cartaDoBotao.nomeImagem()));

        VBox zoomContainer = refs.zoomContainer();
        zoomContainer.autosize();
        double zoomW = zoomContainer.getWidth() > 0 ? zoomContainer.getWidth() : ZOOM_WIDTH;
        double zoomH = zoomContainer.getHeight() > 0 ? zoomContainer.getHeight() : ZOOM_HEIGHT;

        Bounds boundsBotao = refs.rootPane().sceneToLocal(cartaButton.localToScene(cartaButton.getBoundsInLocal()));
        if (boundsBotao == null) {
            return;
        }

        double relX = boundsBotao.getMinX() + (boundsBotao.getWidth() - zoomW) / 2.0;
        double offset = 12.0;
        double relY = (row <= 1)
                ? (boundsBotao.getMaxY() + offset)
                : (boundsBotao.getMinY() - zoomH - offset);

        double maxX = Math.max(8.0, refs.rootPane().getWidth() - zoomW - 8.0);
        double maxY = Math.max(8.0, refs.rootPane().getHeight() - zoomH - 8.0);
        zoomContainer.setTranslateX(0);
        zoomContainer.setTranslateY(0);
        zoomContainer.resizeRelocate(Math.max(8.0, Math.min(relX, maxX)), Math.max(8.0, Math.min(relY, maxY)), zoomW, zoomH);
        zoomContainer.setVisible(true);
    }

    public void esconderZoom() {
        refs.zoomContainer().setVisible(false);
    }

    public void addChatMessage(String message, boolean fromPlayer) {
        appendChatLabel(message, fromPlayer ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT,
                fromPlayer ? "chat-msg-player" : "chat-msg-received", 210, false);
    }

    public void addSystemMessage(String message) {
        appendChatLabel(message, Pos.CENTER, "chat-msg-system", 240, true);
    }

    private void appendChatLabel(String message, Pos alignment, String styleClass, double maxWidth, boolean centered) {
        HBox container = new HBox();
        container.setAlignment(alignment);
        Label label = new Label(message);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        label.setMaxWidth(maxWidth);
        if (centered) {
            label.setTextAlignment(TextAlignment.CENTER);
        }
        container.getChildren().add(label);
        refs.chatBox().getChildren().add(container);
    }

    public void atualizarModoPalpite(boolean modoPalpite, List<Button> cartaBotoes, boolean[] cartaAtiva) {
        if (modoPalpite) {
            refs.btnPalpitar().setText("Cancelar Palpite");
            refs.btnPalpitar().getStyleClass().add("active");
            refs.btnPerguntar().setDisable(true);
            for (int i = 0; i < cartaBotoes.size(); i++) {
                Button btn = cartaBotoes.get(i);
                btn.getStyleClass().removeAll("guess-mode-card", "guess-mode-dimmed", "selecionada");
                btn.getStyleClass().add((i < cartaAtiva.length && !cartaAtiva[i]) ? "guess-mode-card" : "guess-mode-dimmed");
            }
        } else {
            refs.btnPalpitar().setText("Palpitar");
            refs.btnPalpitar().getStyleClass().remove("active");
            for (Button cartaBtn : cartaBotoes) {
                cartaBtn.getStyleClass().removeAll("guess-mode-card", "guess-mode-dimmed", "selecionada");
            }
        }
    }

    public void fecharTodosModaisDesafio() {
        UIAlert.fecharModal(refs.rootPane(), Phase1ModalView.MODAL_FIM_DE_JOGO_ID);
        UIAlert.fecharModal(refs.rootPane(), ChallengeModalView.MODAL_PREPARACAO_DESAFIO_ID);
        UIAlert.fecharModal(refs.rootPane(), ChallengeModalView.MODAL_CONVITE_DESAFIO_ID);
        statusModals.fecharAguardando();
        UIAlert.fecharModal(refs.rootPane(), ChallengeModalView.MODAL_FIM_DESAFIO_ID);
        statusModals.fecharStatusConexao();
        challengeView.clearResultadoFinalLabel();
    }

    public void transicionarParaDesafio() {
        fecharTodosModaisDesafio();
        UIAlert.fecharModal(refs.rootPane(), Phase1ModalView.MODAL_PERGUNTAS_ID);
        UIAlert.fecharModal(refs.rootPane(), Phase1ModalView.MODAL_CONFIRMACAO_ID);
        esconderZoom();

        refs.fase1Pane().setVisible(false);
        refs.fase1Pane().setManaged(false);
        refs.painelDesafio().setDisable(false);
        refs.painelDesafio().setVisible(true);
        refs.painelDesafio().setManaged(true);
        refs.btnCancelarDesafio().setVisible(true);
        refs.btnCancelarDesafio().setManaged(true);
    }

    public void esconderBotaoCancelarDesafio() {
        challengeView.esconderBotaoCancelarDesafio();
    }

    public void exibirPerguntaDesafio(ChallengeQuestion item, int numero, int total, boolean cronometrado, Consumer<String> onOpcaoSelecionada) {
        challengeView.exibirPerguntaDesafio(item, numero, total, cronometrado, onOpcaoSelecionada);
    }

    public void atualizarTimer(String segundosFormatados) {
        challengeView.atualizarTimer(segundosFormatados);
    }

    public void atualizarContadorDesafio(int perguntaAtual, int totalPerguntas) {
        challengeView.atualizarContadorDesafio(perguntaAtual, totalPerguntas);
    }

    public void exibirFimDesafio(int acertos, int totalPerguntas, boolean cronometrado, Double tempoSegundos,
                                 List<ChallengeReviewItem> revisao, String statusInicial, Runnable onVoltarAoMenu) {
        challengeView.exibirFimDesafio(acertos, totalPerguntas, cronometrado, tempoSegundos, revisao, statusInicial, onVoltarAoMenu);
    }

    public void exibirResultadoFinal(String mensagemResultado) {
        challengeView.exibirResultadoFinal(mensagemResultado);
    }

    public void exibirAguardandoOponente(String mensagem) {
        statusModals.exibirAguardandoOponente(mensagem, refs.onCancelarEspera());
    }

    public void fecharAguardando() {
        statusModals.fecharAguardando();
    }

    public void fecharConviteDesafio() {
        UIAlert.fecharModal(refs.rootPane(), ChallengeModalView.MODAL_CONVITE_DESAFIO_ID);
    }

    public void fecharPreparacaoDesafio() {
        UIAlert.fecharModal(refs.rootPane(), ChallengeModalView.MODAL_PREPARACAO_DESAFIO_ID);
    }

    public void exibirStatusConexao(String titulo, String mensagem, Runnable onCancelar) {
        statusModals.exibirStatusConexao(titulo, mensagem, onCancelar);
    }

    public void fecharStatusConexao() {
        statusModals.fecharStatusConexao();
    }

    public void exibirConviteDesafio(boolean cronometrado, Runnable onAceitar, Runnable onRecusar) {
        challengeView.exibirConviteDesafio(cronometrado, onAceitar, onRecusar);
    }

    public void exibirAlertaCustomizado(String titulo, String mensagem) {
        exibirAlertaCustomizado(titulo, mensagem, null);
    }

    public void exibirAlertaCustomizado(String titulo, String mensagem, Runnable onFechar) {
        UIAlert.mostrarAlerta(refs.rootPane(), titulo, mensagem, onFechar);
    }

    public static String formatarTempo(double tempoSegundos) {
        long total = Math.max(0, Math.round(tempoSegundos));
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    private ImageView buildCardImageView(Image image) {
        ImageView view = new ImageView(image);
        view.setFitWidth(CARD_FIT_WIDTH);
        view.setFitHeight(CARD_FIT_HEIGHT);
        view.setPreserveRatio(true);
        return view;
    }
}
