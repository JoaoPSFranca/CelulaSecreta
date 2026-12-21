package br.edu.ifsp.pep.controller;

import br.edu.ifsp.pep.network.ConnectionState;
import br.edu.ifsp.pep.network.GameMode;
import br.edu.ifsp.pep.network.GameSetup;
import br.edu.ifsp.pep.network.NetworkManager;
import br.edu.ifsp.pep.network.TransportListener;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.ui.UIManager;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gerencia a sessão WebSocket/Relay, callbacks do {@link TransportListener},
 * envio FIFO assíncrono e ciclo de vida/descarte seguro sem bloqueios na FX Thread.
 */
final class NetworkSessionHandler {

    private static final Logger LOGGER = Logger.getLogger(NetworkSessionHandler.class.getName());

    private final VBox loadingOverlay;
    private final Label loadingLabel;
    private final HBox codigoSalaContainer;
    private final TextField labelCodigoSala;
    private final UIManager uiManager;
    private final GameMode gameMode;
    private final ExecutorService sendExecutor;

    private NetworkManager networkManager;
    private volatile boolean disposed = false;
    private boolean exitAlertShown = false;
    private boolean matchStarted = false;
    private Runnable onVoltarAoMenu;

    NetworkSessionHandler(VBox loadingOverlay,
                          Label loadingLabel,
                          HBox codigoSalaContainer,
                          TextField labelCodigoSala,
                          UIManager uiManager,
                          GameMode gameMode) {
        this.loadingOverlay = loadingOverlay;
        this.loadingLabel = loadingLabel;
        this.codigoSalaContainer = codigoSalaContainer;
        this.labelCodigoSala = labelCodigoSala;
        this.uiManager = uiManager;
        this.gameMode = gameMode;
        this.sendExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "celula-ui-net-fifo");
            t.setDaemon(true);
            return t;
        });
    }

    boolean isDisposed() {
        return disposed;
    }

    void setLoadingOverlayVisible(boolean visible) {
        loadingOverlay.setVisible(visible);
        loadingOverlay.setManaged(visible);
    }

    void connect(GameSetup setup,
                 Consumer<Boolean> onMatchReady,
                 Consumer<NetPayload> onGamePayload,
                 Runnable onAbortCleanup,
                 Runnable onRestaurarFase1,
                 Runnable onVoltarAoMenu) {
        this.onVoltarAoMenu = onVoltarAoMenu;
        setLoadingOverlayVisible(true);
        codigoSalaContainer.setVisible(false);
        codigoSalaContainer.setManaged(false);
        loadingLabel.setText(setup.mode() == GameMode.MULTIPLAYER_HOST
                ? "Conectando ao servidor para criar sala..."
                : "Conectando à sala " + setup.roomCode() + "...");

        final NetworkManager nm;
        try {
            nm = new NetworkManager();
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Configuração de relay inválida.", ex);
            setLoadingOverlayVisible(false);
            showFatalExitAlert("Configuração de Rede Inválida",
                    "Endereço do servidor relay inválido ou inseguro.\nVerifique CELULASECRETA_RELAY_URL e tente novamente.");
            return;
        }
        this.networkManager = nm;
        nm.setListener(createTransportListener(nm, onMatchReady, onGamePayload, onAbortCleanup, onRestaurarFase1));

        try {
            if (setup.mode() == GameMode.MULTIPLAYER_HOST) {
                nm.hostRoom();
            } else {
                nm.joinRoom(setup.roomCode());
            }
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Falha ao iniciar conexão com o relay.", ex);
            setLoadingOverlayVisible(false);
            showFatalExitAlert("Erro de Conexão",
                    "Não foi possível iniciar a conexão com o servidor. Tente novamente.");
        }
    }

    void sendGameAsync(NetPayload payload, Runnable onSuccessFx, Runnable onErrorFx, String errorMessage) {
        final NetworkManager nm = this.networkManager;
        if (disposed || nm == null || sendExecutor.isShutdown()) {
            return;
        }
        sendExecutor.execute(() -> {
            try {
                nm.sendGame(payload);
                if (onSuccessFx != null) {
                    Platform.runLater(() -> {
                        if (!disposed) {
                            onSuccessFx.run();
                        }
                    });
                }
            } catch (Exception ex) {
                if (!disposed) {
                    LOGGER.log(Level.WARNING, "Falha ao enviar payload de jogo: " + payload.getClass().getSimpleName(), ex);
                    Platform.runLater(() -> {
                        if (!disposed) {
                            if (onErrorFx != null) {
                                onErrorFx.run();
                            }
                            uiManager.exibirAlertaCustomizado("Erro de Rede", errorMessage);
                        }
                    });
                }
            }
        });
    }

    void notificarEAbandonarPartida(String reason, Runnable onVoltarCallback) {
        LOGGER.info("Notificando abandono da partida: " + reason);
        final NetworkManager nm = this.networkManager;
        if ((gameMode == GameMode.MULTIPLAYER_HOST || gameMode == GameMode.MULTIPLAYER_CLIENT)
                && nm != null && !sendExecutor.isShutdown()) {
            // Captura local nm antes de enfileirar GameAborted na fila FIFO (antes de dispose()/shutdown).
            sendExecutor.execute(() -> {
                if (nm.isConnected()) {
                    try {
                        nm.sendGame(new NetPayload.GameAborted(reason));
                    } catch (Exception e) {
                        LOGGER.log(Level.WARNING, "Erro ao notificar abandono da partida.", e);
                    }
                }
            });
        }
        if (onVoltarCallback != null) {
            onVoltarCallback.run();
        }
    }

    void cancelarConexao(Runnable onVoltarCallback) {
        LOGGER.info("Cancelando conexão...");
        setLoadingOverlayVisible(false);
        final NetworkManager nm = this.networkManager;
        if (nm != null && !sendExecutor.isShutdown()) {
            sendExecutor.execute(() -> {
                try {
                    nm.disconnect("Cancelou a conexão");
                } catch (Exception e) {
                    LOGGER.log(Level.FINE, "Erro ao desconectar durante cancelamento.", e);
                }
            });
        }
        if (onVoltarCallback != null) {
            onVoltarCallback.run();
        }
    }

    void showFatalExitAlert(String title, String message) {
        if (disposed || exitAlertShown) {
            return;
        }
        exitAlertShown = true;
        uiManager.exibirAlertaCustomizado(title, message, onVoltarAoMenu);
    }

    void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;

        final NetworkManager nm = this.networkManager;
        this.networkManager = null;
        if (nm != null) {
            nm.setListener(null);
        }

        if (!sendExecutor.isShutdown()) {
            if (nm != null) {
                sendExecutor.execute(() -> {
                    try {
                        nm.shutdown();
                    } catch (Exception e) {
                        LOGGER.log(Level.FINE, "Erro ao encerrar NetworkManager.", e);
                    }
                });
            }
            sendExecutor.shutdown();
        } else if (nm != null) {
            nm.shutdown();
        }
    }

    private TransportListener createTransportListener(NetworkManager nm,
                                                      Consumer<Boolean> onMatchReady,
                                                      Consumer<NetPayload> onGamePayload,
                                                      Runnable onAbortCleanup,
                                                      Runnable onRestaurarFase1) {
        return new TransportListener() {
            @Override
            public void onStateChanged(ConnectionState state) {
                if (disposed || matchStarted) {
                    return;
                }
                if (state == ConnectionState.CONNECTING) {
                    loadingLabel.setText(gameMode == GameMode.MULTIPLAYER_HOST
                            ? "Conectando ao servidor..."
                            : "Entrando na sala...");
                }
            }

            @Override
            public void onRoomCreated(String roomCode, String contentVersion, int ttlSeconds) {
                if (disposed) {
                    return;
                }
                labelCodigoSala.setText(roomCode);
                codigoSalaContainer.setVisible(true);
                codigoSalaContainer.setManaged(true);
                loadingLabel.setText("Sala criada! Compartilhe o código e aguarde o oponente.");
            }

            @Override
            public void onPeerJoined(String role, String roomCode) {
                if (disposed) {
                    return;
                }
                loadingLabel.setText("Oponente entrou! Preparando partida...");
            }

            @Override
            public void onRoomReady(String startingRole, String roomCode) {
                if (disposed) {
                    return;
                }
                setLoadingOverlayVisible(false);
                codigoSalaContainer.setVisible(false);
                codigoSalaContainer.setManaged(false);
                uiManager.fecharStatusConexao();

                if (!matchStarted) {
                    matchStarted = true;
                    boolean euComeco = startingRole.equals(nm.getRole());
                    onMatchReady.accept(euComeco);
                }
            }

            @Override
            public void onGameMessage(NetEnvelope envelope) {
                if (disposed) {
                    return;
                }
                onGamePayload.accept(envelope.payload());
            }

            @Override
            public void onReconnecting(int attempt, Duration nextDelay) {
                if (disposed) {
                    return;
                }
                uiManager.exibirStatusConexao(
                        "Reconectando...",
                        "Conexão instável. Tentativa " + attempt
                                + " em " + Math.max(1, nextDelay.toSeconds()) + "s...",
                        () -> notificarEAbandonarPartida("Cancelou durante reconexão", onVoltarAoMenu)
                );
            }

            @Override
            public void onReconnected(String role) {
                if (disposed) {
                    return;
                }
                uiManager.fecharStatusConexao();
                uiManager.addSystemMessage("Conexão restabelecida!");
            }

            @Override
            public void onPeerReconnecting(String role, int graceSeconds) {
                if (disposed) {
                    return;
                }
                uiManager.exibirStatusConexao(
                        "Oponente Reconectando...",
                        "O oponente perdeu conexão temporariamente.\nAguardando retorno por até " + graceSeconds + "s.",
                        () -> notificarEAbandonarPartida("Saiu enquanto o oponente reconectava", onVoltarAoMenu)
                );
            }

            @Override
            public void onPeerReconnected(String role) {
                if (disposed) {
                    return;
                }
                uiManager.fecharStatusConexao();
                uiManager.addSystemMessage("O oponente voltou à partida!");
            }

            @Override
            public void onPeerDisconnected(String role, String reason) {
                if (disposed) {
                    return;
                }
                onAbortCleanup.run();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Oponente Desconectado",
                        "O oponente saiu ou perdeu conexão definitivamente.\nVocê será redirecionado ao menu inicial.");
            }

            @Override
            public void onResyncRequired(String reason) {
                if (disposed) {
                    return;
                }
                onAbortCleanup.run();
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Sincronização Perdida",
                        "Não foi possível sincronizar o estado da partida após a reconexão.\nVocê voltará ao menu inicial.");
            }

            @Override
            public void onDisconnected(String reason) {
                if (disposed) {
                    return;
                }
                onAbortCleanup.run();
                setLoadingOverlayVisible(false);
                uiManager.fecharStatusConexao();
                uiManager.fecharTodosModaisDesafio();
                showFatalExitAlert("Conexão Encerrada",
                        "A conexão com o servidor foi encerrada.\nVocê será redirecionado ao menu inicial.");
            }

            @Override
            public void onError(ErrorCode code, String message) {
                if (disposed) {
                    return;
                }
                String amigavel = traduzirErro(code, message);
                boolean erroFatal = !matchStarted
                        || code == ErrorCode.ROOM_NOT_FOUND
                        || code == ErrorCode.ROOM_FULL
                        || code == ErrorCode.INVALID_TOKEN
                        || code == ErrorCode.VERSION_MISMATCH;
                if (erroFatal) {
                    setLoadingOverlayVisible(false);
                    uiManager.fecharStatusConexao();
                    showFatalExitAlert("Erro de Conexão", amigavel);
                } else {
                    onRestaurarFase1.run();
                    uiManager.exibirAlertaCustomizado("Aviso", amigavel);
                }
            }
        };
    }

    private String traduzirErro(ErrorCode code, String fallback) {
        if (code == null) {
            return "Não foi possível completar a comunicação com o servidor.";
        }
        return switch (code) {
            case ROOM_NOT_FOUND -> "Sala não encontrada ou expirada. Confira o código e tente novamente.";
            case ROOM_FULL -> "Esta sala já está cheia.";
            case INVALID_TOKEN -> "Sessão expirada ou inválida. Crie ou entre em uma nova sala.";
            case VERSION_MISMATCH -> "Versão do jogo ou catálogo incompatível com o servidor relay.";
            case RATE_LIMITED -> "Muitas mensagens enviadas em sequência. Aguarde um instante.";
            case PAYLOAD_TOO_LARGE -> "Mensagem acima do limite permitido pelo servidor.";
            case INVALID_STATE -> "Ação indisponível no estado atual da partida.";
            case INVALID_PAYLOAD -> "Dados inválidos rejeitados pelo servidor.";
            case INTERNAL_ERROR -> (fallback != null && !fallback.isBlank())
                    ? "Erro no servidor: " + fallback
                    : "Erro interno no servidor relay.";
        };
    }
}
