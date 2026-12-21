package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.logic.GameManager;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Turno;
import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.ui.UIManager;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * Coordena o tabuleiro, interações de cartas, perguntas, palpites e turnos da Fase 1.
 */
final class Phase1BoardView {

    private static final int COLUNAS_GRID = 5;

    private final BorderPane fase1Pane;
    private final GridPane cardGrid;
    private final Button btnPerguntar;
    private final UIManager uiManager;
    private final GameMode gameMode;
    private final NetworkSessionHandler networkHandler;
    private final BiConsumer<Duration, Runnable> pauseScheduler;
    private final BooleanSupplier disposedSupplier;
    private final BooleanSupplier challengeActiveSupplier;
    private final Runnable onIniciarDesafio;
    private final Runnable onVoltarAoMenu;

    private GameManager gameManager;
    private final List<Button> cartaBotoes = new ArrayList<>();
    private boolean[] cartaAtiva = new boolean[0];
    private Button cartaSelecionada;
    private boolean aguardandoResultadoPalpite = false;
    private boolean fase1Encerrada = false;
    private boolean ultimoResultadoVitoria = false;
    private Equipe ultimoOponenteExibido;
    private Pergunta perguntaAtualDoOponente;
    private int perguntaAtualIdDoOponente = -1;

    Phase1BoardView(BorderPane fase1Pane,
                    GridPane cardGrid,
                    Button btnPerguntar,
                    UIManager uiManager,
                    GameMode gameMode,
                    NetworkSessionHandler networkHandler,
                    BiConsumer<Duration, Runnable> pauseScheduler,
                    BooleanSupplier disposedSupplier,
                    BooleanSupplier challengeActiveSupplier,
                    Runnable onIniciarDesafio,
                    Runnable onVoltarAoMenu) {
        this.fase1Pane = fase1Pane;
        this.cardGrid = cardGrid;
        this.btnPerguntar = btnPerguntar;
        this.uiManager = uiManager;
        this.gameMode = gameMode;
        this.networkHandler = networkHandler;
        this.pauseScheduler = pauseScheduler;
        this.disposedSupplier = disposedSupplier;
        this.challengeActiveSupplier = challengeActiveSupplier;
        this.onIniciarDesafio = onIniciarDesafio;
        this.onVoltarAoMenu = onVoltarAoMenu;
    }

    void bindGameManager(GameManager gameManager) {
        this.gameManager = gameManager;
        setupInitialBoard();
        uiManager.exibirCartaSecreta(gameManager.getSuaEquipe().cartaSecreta());
    }

    void iniciarTurnoSoloInicial() {
        uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
        if (gameManager.getTurnoAtual() == Turno.OPONENTE) {
            executarTurnoOponente();
        } else {
            anunciarTurnoNoChat();
        }
    }

    void iniciarTurnoMultiplayer(boolean euComeco) {
        gameManager.setMyTurn(euComeco);
        uiManager.addSystemMessage(euComeco ? "Você começa!" : "Vez do oponente.");
        uiManager.updateUIForTurnState(euComeco, false);
    }

    private void setupInitialBoard() {
        List<Carta> cartas = gameManager.getTodasAsCartas();
        cardGrid.getChildren().clear();
        cartaBotoes.clear();
        cartaAtiva = new boolean[cartas.size()];

        for (int i = 0; i < cartas.size(); i++) {
            int row = i / COLUNAS_GRID;
            int col = i % COLUNAS_GRID;
            Carta cartaAtual = cartas.get(i);

            Button cartaButton = new Button();
            cartaButton.getStyleClass().add("card-button");
            cartaButton.setUserData(cartaAtual);
            cartaButton.setGraphic(uiManager.criarCardImageView(cartaAtual));

            final int index = i;
            final int finalRow = row;
            cartaButton.setOnAction(e -> handleCardClick(cartaButton, index));
            cartaButton.setOnMouseEntered(event -> {
                if (!cartaAtiva[index]) {
                    uiManager.exibirZoom(cartaButton, finalRow);
                }
            });
            cartaButton.setOnMouseExited(event -> uiManager.esconderZoom());

            cartaBotoes.add(cartaButton);
            cardGrid.add(cartaButton, col, row);
        }
    }

    private void handleCardClick(Button cartaButton, int index) {
        if (aguardandoResultadoPalpite || fase1Encerrada || gameManager == null) {
            return;
        }
        if (gameManager.isModoPalpite() && !cartaAtiva[index]) {
            if (cartaSelecionada != null) {
                cartaSelecionada.getStyleClass().remove("selecionada");
            }
            cartaSelecionada = cartaButton;
            for (Button btn : cartaBotoes) {
                if (btn == cartaSelecionada) {
                    btn.getStyleClass().remove("guess-mode-dimmed");
                    btn.getStyleClass().add("selecionada");
                } else {
                    btn.getStyleClass().remove("selecionada");
                    if (!btn.getStyleClass().contains("guess-mode-dimmed")) {
                        btn.getStyleClass().add("guess-mode-dimmed");
                    }
                }
            }

            uiManager.mostrarPainelConfirmacao(
                    (ImageView) cartaButton.getGraphic(),
                    () -> {
                        Carta palpite = (Carta) cartaSelecionada.getUserData();
                        limparSelecaoCarta();
                        confirmarPalpite(palpite);
                    },
                    () -> {
                        limparSelecaoCarta();
                        restaurarEstadoUIAposModalFase1();
                    }
            );
        } else if (!gameManager.isModoPalpite() && !uiManager.isCartaAnimando(cartaButton)) {
            cartaAtiva[index] = !cartaAtiva[index];
            uiManager.animarCarta(cartaButton, cartaAtiva[index], (Carta) cartaButton.getUserData());
        }
    }

    void limparSelecaoCarta() {
        if (cartaSelecionada != null) {
            cartaSelecionada.getStyleClass().remove("selecionada");
            cartaSelecionada = null;
        }
        for (int i = 0; i < cartaBotoes.size(); i++) {
            Button btn = cartaBotoes.get(i);
            btn.getStyleClass().remove("selecionada");
            if (gameManager != null && gameManager.isModoPalpite() && i < cartaAtiva.length && !cartaAtiva[i]) {
                btn.getStyleClass().remove("guess-mode-dimmed");
            }
        }
    }

    private void confirmarPalpite(Carta palpite) {
        if (gameMode == GameMode.SINGLE_PLAYER) {
            boolean acertou = gameManager.verificarPalpite(palpite, true);
            encerrarFase1(acertou, gameManager.getEquipeOponente());
            return;
        }
        aguardandoResultadoPalpite = true;
        uiManager.bloquearAcoesFase1();
        Carta minhaCarta = gameManager.getSuaEquipe().cartaSecreta();
        networkHandler.sendGameAsync(
                new NetPayload.GuessCard(palpite.id(), minhaCarta.id()),
                () -> {
                    uiManager.addSystemMessage("Palpite enviado! Aguardando resultado...");
                    uiManager.addSystemMessage("Você palpitou: " + palpite.nome());
                },
                () -> {
                    aguardandoResultadoPalpite = false;
                    restaurarEstadoUIAposModalFase1();
                },
                "Não foi possível enviar o palpite."
        );
    }

    void restaurarEstadoUIAposModalFase1() {
        if (fase1Encerrada || challengeActiveSupplier.getAsBoolean() || aguardandoResultadoPalpite || gameManager == null) {
            uiManager.bloquearAcoesFase1();
            return;
        }
        uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
        if (gameManager.isModoPalpite()) {
            btnPerguntar.setDisable(true);
        }
    }

    void responderPerguntaOponente(boolean resposta) {
        if (aguardandoResultadoPalpite || fase1Encerrada || gameManager == null) {
            return;
        }
        String textoResposta = resposta ? "Sim" : "Não";
        if (gameMode == GameMode.SINGLE_PLAYER) {
            if (!gameManager.isEsperandoRespostaDoJogador()) {
                return;
            }
            uiManager.addChatMessage(textoResposta, true);
            gameManager.processarRespostaDoJogador(perguntaAtualDoOponente, resposta);
            atualizarInterfaceEAnunciarTurno();
        } else {
            int perguntaId = perguntaAtualIdDoOponente > 0 ? perguntaAtualIdDoOponente : 1;
            uiManager.bloquearAcoesFase1();
            networkHandler.sendGameAsync(
                    new NetPayload.AnswerQuestion(perguntaId, resposta),
                    () -> {
                        uiManager.addChatMessage(textoResposta, true);
                        uiManager.addSystemMessage("Sua vez");
                        gameManager.setMyTurn(true);
                        uiManager.updateUIForTurnState(true, false);
                    },
                    this::restaurarEstadoUIAposModalFase1,
                    "Não foi possível enviar a resposta."
            );
        }
    }

    void onPerguntar() {
        if (aguardandoResultadoPalpite || fase1Encerrada || gameManager == null) {
            return;
        }
        uiManager.mostrarPainelDePerguntas(
                gameManager.getBancoDePerguntas(),
                perguntaSelecionada -> {
                    if (gameMode == GameMode.SINGLE_PLAYER) {
                        uiManager.addChatMessage(perguntaSelecionada.texto(), true);
                        processarRespostaDoOponente(perguntaSelecionada);
                    } else {
                        uiManager.bloquearAcoesFase1();
                        networkHandler.sendGameAsync(
                                new NetPayload.AskQuestion(perguntaSelecionada.id(), perguntaSelecionada.texto()),
                                () -> {
                                    uiManager.addChatMessage(perguntaSelecionada.texto(), true);
                                    uiManager.addSystemMessage("Aguardando a resposta do oponente...");
                                    gameManager.setMyTurn(false);
                                    uiManager.updateUIForTurnState(false, false);
                                },
                                this::restaurarEstadoUIAposModalFase1,
                                "Não foi possível enviar a pergunta."
                        );
                    }
                },
                this::restaurarEstadoUIAposModalFase1
        );
    }

    void onPalpitar() {
        if (aguardandoResultadoPalpite || fase1Encerrada || gameManager == null) {
            return;
        }
        gameManager.alternarModoPalpite();
        if (!gameManager.isModoPalpite()) {
            limparSelecaoCarta();
        }
        uiManager.atualizarModoPalpite(gameManager.isModoPalpite(), cartaBotoes, cartaAtiva);
        if (!gameManager.isModoPalpite()) {
            restaurarEstadoUIAposModalFase1();
        }
    }

    // --- Eventos de rede da Fase 1 ---

    void onPerguntaRecebida(int perguntaId, String perguntaTexto) {
        this.perguntaAtualIdDoOponente = perguntaId;
        this.perguntaAtualDoOponente = buscarPerguntaPorId(perguntaId);
        uiManager.addChatMessage(perguntaTexto, false);
        uiManager.addSystemMessage("Sua vez de responder!");
        gameManager.setMyTurn(true);
        uiManager.updateUIForTurnState(true, true);
    }

    void onRespostaRecebida(boolean resposta) {
        uiManager.addChatMessage(resposta ? "Sim" : "Não", false);
        uiManager.addSystemMessage("Aguardando a jogada do oponente...");
        gameManager.setMyTurn(false);
        uiManager.updateUIForTurnState(false, false);
    }

    void onPalpiteRecebido(int guessedCartaId, int guesserSecretCartaId) {
        Carta palpiteRecebido = buscarCartaPorId(guessedCartaId);
        if (palpiteRecebido == null) {
            return;
        }
        uiManager.addSystemMessage("Oponente palpitou: " + palpiteRecebido.nome());
        boolean oponenteAcertou = gameManager.verificarPalpite(palpiteRecebido, false);

        Carta minhaCartaSecreta = gameManager.getSuaEquipe().cartaSecreta();
        networkHandler.sendGameAsync(
                new NetPayload.GuessResult(oponenteAcertou, guessedCartaId, minhaCartaSecreta.id(), guesserSecretCartaId),
                null,
                null,
                "Não foi possível enviar o resultado do palpite."
        );

        if (oponenteAcertou) {
            Carta cartaAtacante = buscarCartaPorId(guesserSecretCartaId);
            Equipe equipeOponente = null;
            if (cartaAtacante != null) {
                gameManager.definirCartaSecretaOponente(cartaAtacante);
                equipeOponente = new Equipe(cartaAtacante);
            }
            encerrarFase1(false, equipeOponente);
        } else {
            encerrarFase1(true, null);
        }
    }

    void onResultadoPalpiteRecebido(NetPayload.GuessResult result) {
        aguardandoResultadoPalpite = false;
        Carta cartaOponente = buscarCartaPorId(result.defenderSecretCartaId());
        if (cartaOponente != null) {
            gameManager.definirCartaSecretaOponente(cartaOponente);
            encerrarFase1(result.acertou(), new Equipe(cartaOponente));
        } else {
            encerrarFase1(result.acertou(), null);
        }
    }

    // --- Orquestração de turnos (Solo) ---

    private void processarRespostaDoOponente(Pergunta pergunta) {
        gameManager.setMyTurn(false);
        uiManager.updateUIForTurnState(false, false);

        pauseScheduler.accept(Duration.seconds(1.5), () -> {
            GameManager.RespostaOponente resp = gameManager.processarRespostaDoOponente(pergunta);
            uiManager.addChatMessage(resp.resposta() ? "Sim" : "Não", false);
            executarTurnoOponente();
        });
    }

    private void executarTurnoOponente() {
        anunciarTurnoNoChat();
        gameManager.setMyTurn(false);
        uiManager.updateUIForTurnState(false, false);

        pauseScheduler.accept(Duration.seconds(1.5), () -> {
            if (gameManager.isJogoFinalizado()) {
                return;
            }
            GameManager.ResultadoTurnoOponente resultado = gameManager.executarTurnoOponente();

            if (resultado.pergunta() != null) {
                this.perguntaAtualDoOponente = resultado.pergunta();
                uiManager.addChatMessage(resultado.pergunta().texto(), false);
                uiManager.updateUIForTurnState(gameManager.isMyTurn(), true);
            } else if (resultado.palpite() != null) {
                GameManager.PalpiteOponente palpite = resultado.palpite();
                uiManager.addChatMessage("Meu palpite é... " + palpite.carta().nome() + "!", false);
                pauseScheduler.accept(Duration.seconds(1.8), () -> {
                    boolean jogadorVenceu = !palpite.acertou();
                    encerrarFase1(jogadorVenceu, gameManager.getEquipeOponente());
                });
            } else {
                gameManager.finalizarRespostaDoJogador();
                atualizarInterfaceEAnunciarTurno();
                uiManager.exibirAlertaCustomizado(
                        "Sem Perguntas Disponíveis",
                        "O oponente não encontrou uma pergunta válida. É a sua vez de fazer uma pergunta ou palpitar!"
                );
            }
        });
    }

    private void anunciarTurnoNoChat() {
        uiManager.addSystemMessage(gameManager.getTurnoAtual() == Turno.JOGADOR ? "Sua vez de jogar!" : "Vez do oponente...");
    }

    private void atualizarInterfaceEAnunciarTurno() {
        uiManager.updateUIForTurnState(gameManager.isMyTurn(), gameManager.isEsperandoRespostaDoJogador());
        anunciarTurnoNoChat();
    }

    private void encerrarFase1(boolean vitoria, Equipe oponenteExibido) {
        this.fase1Encerrada = true;
        this.ultimoResultadoVitoria = vitoria;
        this.ultimoOponenteExibido = oponenteExibido;
        uiManager.exibirFimDeJogo(vitoria, oponenteExibido, onIniciarDesafio, onVoltarAoMenu);
    }

    void reexibirFimDeJogo() {
        if (fase1Encerrada && !disposedSupplier.getAsBoolean()) {
            fase1Pane.setVisible(true);
            fase1Pane.setManaged(true);
            uiManager.exibirFimDeJogo(ultimoResultadoVitoria, ultimoOponenteExibido, onIniciarDesafio, onVoltarAoMenu);
        }
    }

    private Carta buscarCartaPorId(int id) {
        return gameManager.getTodasAsCartas().stream()
                .filter(c -> c.id() == id)
                .findFirst()
                .orElse(null);
    }

    private Pergunta buscarPerguntaPorId(int id) {
        return gameManager.getBancoDePerguntas().stream()
                .filter(p -> p.id() == id)
                .findFirst()
                .orElse(null);
    }
}
