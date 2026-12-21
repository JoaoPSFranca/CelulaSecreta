package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.ui.UIManager;
import javafx.animation.AnimationTimer;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

/**
 * Máquina de estados e cronômetro da Fase 2 (Desafio) nos modos Solo e Multiplayer.
 */
final class ChallengeCoordinator {

    private static final Logger LOGGER = Logger.getLogger(ChallengeCoordinator.class.getName());
    private static final int TOTAL_QUESTOES_DESAFIO = 10;

    private final VBox painelDesafio;
    private final GridPane gridOpcoesDesafio;
    private final UIManager uiManager;
    private final ChallengeService challengeService;
    private final GameMode gameMode;
    private final NetworkSessionHandler networkHandler;
    private final BiConsumer<Duration, Runnable> pauseScheduler;
    private final Runnable cancelarTransicoesPendentes;
    private final BooleanSupplier disposedSupplier;
    private final Runnable onReexibirFimDeJogo;
    private final Runnable onVoltarAoMenu;

    private AnimationTimer challengeTimer;
    private boolean desafioFinalizado = false;
    private boolean desafioEmAndamento = false;
    private boolean desafioCronometrado = true;
    private boolean challengeRequestEnviado = false;
    private boolean desafioAceitoPendente = false;
    private List<ChallengeQuestion> questoesDesafio = List.of();
    private List<ChallengeItemData> itensOriginaisDesafio = List.of();
    private List<String> desafioRespostasEscolhidas = new ArrayList<>();
    private int desafioIndexAtual;
    private long desafioStartNanos;
    private long lastDisplayedSecond = -1;

    ChallengeCoordinator(VBox painelDesafio,
                         GridPane gridOpcoesDesafio,
                         UIManager uiManager,
                         ChallengeService challengeService,
                         GameMode gameMode,
                         NetworkSessionHandler networkHandler,
                         BiConsumer<Duration, Runnable> pauseScheduler,
                         Runnable cancelarTransicoesPendentes,
                         BooleanSupplier disposedSupplier,
                         Runnable onReexibirFimDeJogo,
                         Runnable onVoltarAoMenu) {
        this.painelDesafio = painelDesafio;
        this.gridOpcoesDesafio = gridOpcoesDesafio;
        this.uiManager = uiManager;
        this.challengeService = challengeService;
        this.gameMode = gameMode;
        this.networkHandler = networkHandler;
        this.pauseScheduler = pauseScheduler;
        this.cancelarTransicoesPendentes = cancelarTransicoesPendentes;
        this.disposedSupplier = disposedSupplier;
        this.onReexibirFimDeJogo = onReexibirFimDeJogo;
        this.onVoltarAoMenu = onVoltarAoMenu;
    }

    boolean isDesafioEmAndamento() {
        return desafioEmAndamento;
    }

    void iniciarDesafio() {
        boolean isSolo = gameMode == GameMode.SINGLE_PLAYER;
        uiManager.exibirPreparacaoDesafio(
                true,
                true,
                isSolo,
                3,
                TOTAL_QUESTOES_DESAFIO,
                (cronometrado, dificuldadeMax) -> {
                    if (isSolo) {
                        List<ChallengeItemData> sorteados = challengeService.obterDesafiosAleatorios(
                                TOTAL_QUESTOES_DESAFIO, dificuldadeMax);
                        List<ChallengeQuestion> publicas = sorteados.stream()
                                .map(ChallengeQuestion::fromItem)
                                .toList();
                        iniciarDesafioComPerguntas(publicas, cronometrado, sorteados);
                    } else {
                        this.challengeRequestEnviado = true;
                        networkHandler.sendGameAsync(
                                new NetPayload.ChallengeRequest(cronometrado),
                                () -> {
                                    if (challengeRequestEnviado && !desafioEmAndamento) {
                                        uiManager.addSystemMessage("Solicitando Fase 2...");
                                        uiManager.exibirAguardandoOponente("Aguardando resposta do oponente...");
                                    }
                                },
                                () -> {
                                    this.challengeRequestEnviado = false;
                                    onReexibirFimDeJogo.run();
                                },
                                "Não foi possível enviar a solicitação de desafio."
                        );
                    }
                },
                onReexibirFimDeJogo
        );
    }

    void onChallengeRequest(boolean cronometrado) {
        if (desafioEmAndamento) {
            return;
        }
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        uiManager.fecharAguardando();
        uiManager.exibirConviteDesafio(
                cronometrado,
                () -> aceitarDesafio(cronometrado),
                this::recusarDesafio
        );
    }

    private void aceitarDesafio(boolean cronometrado) {
        this.desafioAceitoPendente = true;
        networkHandler.sendGameAsync(
                new NetPayload.ChallengeAccept(cronometrado),
                () -> {
                    if (desafioAceitoPendente && !desafioEmAndamento) {
                        uiManager.exibirAguardandoOponente("Preparando questões do Desafio...");
                    }
                },
                () -> {
                    this.desafioAceitoPendente = false;
                    onReexibirFimDeJogo.run();
                },
                "Não foi possível aceitar o desafio."
        );
    }

    private void recusarDesafio() {
        desafioAceitoPendente = false;
        networkHandler.sendGameAsync(
                new NetPayload.ChallengeDecline(),
                onReexibirFimDeJogo,
                onReexibirFimDeJogo,
                "Falha ao recusar o desafio."
        );
    }

    void onChallengeDecline() {
        uiManager.fecharAguardando();
        uiManager.fecharConviteDesafio();
        uiManager.fecharPreparacaoDesafio();
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        uiManager.exibirAlertaCustomizado(
                "Desafio Recusado",
                "O oponente recusou o convite para a Fase 2.",
                onReexibirFimDeJogo
        );
    }

    void onChallengeCancel() {
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        pararPorAbort();
        painelDesafio.setVisible(false);
        painelDesafio.setManaged(false);
        uiManager.fecharTodosModaisDesafio();
        uiManager.exibirAlertaCustomizado(
                "Desafio Cancelado",
                "O oponente cancelou o Desafio.",
                onReexibirFimDeJogo
        );
    }

    void onChallengeSetup(NetPayload.ChallengeSetup setup) {
        if (desafioEmAndamento || setup.questoes() == null || setup.questoes().isEmpty()) {
            return;
        }
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        uiManager.fecharAguardando();
        uiManager.fecharConviteDesafio();
        uiManager.fecharPreparacaoDesafio();
        iniciarDesafioComPerguntas(setup.questoes(), setup.cronometrado(), List.of());
    }

    void onChallengeOver(NetPayload.ChallengeOver over) {
        List<ChallengeReviewItem> revisao = over.revisao();
        uiManager.exibirFimDesafio(
                over.meuAcertos(),
                revisao.isEmpty() ? questoesDesafio.size() : revisao.size(),
                over.cronometrado(),
                over.meuTempoSegundos(),
                revisao,
                over.mensagemResultado(),
                onVoltarAoMenu
        );
    }

    void cancelarEspera() {
        if (challengeRequestEnviado || desafioAceitoPendente) {
            this.challengeRequestEnviado = false;
            this.desafioAceitoPendente = false;
            networkHandler.sendGameAsync(
                    new NetPayload.ChallengeCancel("Cancelou solicitação de desafio"),
                    null,
                    null,
                    "Não foi possível cancelar a solicitação de desafio."
            );
            uiManager.addSystemMessage("Solicitação de desafio cancelada.");
            onReexibirFimDeJogo.run();
        } else {
            networkHandler.notificarEAbandonarPartida("Cancelou a espera", onVoltarAoMenu);
        }
    }

    void cancelarDesafio() {
        LOGGER.info("Cancelando desafio...");
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        pararPorAbort();
        painelDesafio.setVisible(false);
        painelDesafio.setManaged(false);
        if (gameMode == GameMode.SINGLE_PLAYER) {
            onReexibirFimDeJogo.run();
        } else {
            networkHandler.sendGameAsync(
                    new NetPayload.ChallengeCancel("Cancelou durante a Fase 2"),
                    onReexibirFimDeJogo,
                    onReexibirFimDeJogo,
                    "Não foi possível notificar o cancelamento do desafio."
            );
        }
    }

    void pararPorAbort() {
        desafioFinalizado = true;
        desafioEmAndamento = false;
        challengeRequestEnviado = false;
        desafioAceitoPendente = false;
        pararCronometro();
        cancelarTransicoesPendentes.run();
        painelDesafio.setDisable(true);
        uiManager.esconderBotaoCancelarDesafio();
    }

    private void iniciarDesafioComPerguntas(List<ChallengeQuestion> perguntas,
                                            boolean cronometrado,
                                            List<ChallengeItemData> itensLocais) {
        this.questoesDesafio = List.copyOf(perguntas);
        this.itensOriginaisDesafio = itensLocais.isEmpty() ? List.of() : List.copyOf(itensLocais);
        this.desafioCronometrado = cronometrado;
        this.desafioIndexAtual = 0;
        this.desafioRespostasEscolhidas = new ArrayList<>();
        this.desafioFinalizado = false;
        this.desafioEmAndamento = true;
        this.lastDisplayedSecond = -1;
        this.desafioStartNanos = System.nanoTime();

        uiManager.transicionarParaDesafio();
        if (cronometrado) {
            iniciarCronometroDesafio();
        } else {
            pararCronometro();
        }
        exibirProximaPerguntaDesafio();
    }

    private void iniciarCronometroDesafio() {
        pararCronometro();
        uiManager.atualizarTimer("00:00");
        challengeTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (disposedSupplier.getAsBoolean() || desafioFinalizado) {
                    stop();
                    return;
                }
                long elapsedSeconds = (now - desafioStartNanos) / 1_000_000_000L;
                if (elapsedSeconds != lastDisplayedSecond) {
                    lastDisplayedSecond = elapsedSeconds;
                    uiManager.atualizarTimer(UIManager.formatarTempo(elapsedSeconds));
                }
            }
        };
        challengeTimer.start();
    }

    private void pararCronometro() {
        if (challengeTimer != null) {
            challengeTimer.stop();
            challengeTimer = null;
        }
    }

    private void exibirProximaPerguntaDesafio() {
        if (disposedSupplier.getAsBoolean() || desafioFinalizado) {
            return;
        }
        if (desafioIndexAtual < questoesDesafio.size()) {
            ChallengeQuestion itemAtual = questoesDesafio.get(desafioIndexAtual);
            uiManager.exibirPerguntaDesafio(
                    itemAtual,
                    desafioIndexAtual + 1,
                    questoesDesafio.size(),
                    desafioCronometrado,
                    this::onRespostaDesafio
            );
            gridOpcoesDesafio.setDisable(false);
        } else {
            finalizarDesafio();
        }
    }

    private void onRespostaDesafio(String respostaSelecionada) {
        if (disposedSupplier.getAsBoolean() || desafioFinalizado) {
            return;
        }
        gridOpcoesDesafio.setDisable(true);
        desafioRespostasEscolhidas.add(respostaSelecionada);
        desafioIndexAtual++;

        pauseScheduler.accept(Duration.millis(250), this::exibirProximaPerguntaDesafio);
    }

    private void finalizarDesafio() {
        if (desafioFinalizado || disposedSupplier.getAsBoolean()) {
            return;
        }
        this.desafioFinalizado = true;
        this.desafioEmAndamento = false;
        pararCronometro();
        uiManager.esconderBotaoCancelarDesafio();

        Double tempoTotalSegundos = desafioCronometrado
                ? Math.max(0.0, (System.nanoTime() - desafioStartNanos) / 1_000_000_000.0)
                : null;
        List<Integer> questionIds = questoesDesafio.stream().map(ChallengeQuestion::id).toList();

        if (gameMode == GameMode.SINGLE_PLAYER) {
            List<ChallengeReviewItem> revisao = challengeService.corrigirDesafios(
                    itensOriginaisDesafio, desafioRespostasEscolhidas);
            int acertos = (int) revisao.stream().filter(ChallengeReviewItem::acertou).count();
            uiManager.exibirFimDesafio(
                    acertos,
                    questoesDesafio.size(),
                    desafioCronometrado,
                    tempoTotalSegundos,
                    revisao,
                    "Bom trabalho! Revise suas respostas abaixo.",
                    onVoltarAoMenu
            );
            return;
        }

        // No multiplayer, o gabarito e o tempo oficial vêm exclusivamente do servidor em CHALLENGE_OVER.
        uiManager.exibirFimDesafio(
                0,
                questoesDesafio.size(),
                desafioCronometrado,
                tempoTotalSegundos,
                List.of(),
                "Respostas enviadas! Aguardando o oponente concluir...",
                onVoltarAoMenu
        );
        networkHandler.sendGameAsync(
                new NetPayload.ChallengeSubmit(
                        questionIds,
                        List.copyOf(desafioRespostasEscolhidas),
                        desafioCronometrado,
                        tempoTotalSegundos
                ),
                null,
                null,
                "Não foi possível enviar suas respostas do desafio."
        );
    }
}
