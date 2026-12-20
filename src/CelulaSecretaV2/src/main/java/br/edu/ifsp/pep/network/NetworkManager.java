package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import javafx.application.Platform;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Fachada de rede sobre {@link GameTransport} (por padrão {@link RelayWebSocketTransport}).
 * Encaminha todos os callbacks de {@link TransportListener} para a JavaFX Application Thread.
 */
public class NetworkManager {

    private final GameTransport transport;
    private final Consumer<Runnable> uiDispatcher;
    private volatile TransportListener listener;

    public NetworkManager() {
        this(new RelayWebSocketTransport(NetConfig.fromEnvironment()), Platform::runLater);
    }

    public NetworkManager(GameTransport transport) {
        this(transport, Platform::runLater);
    }

    public NetworkManager(GameTransport transport, Consumer<Runnable> uiDispatcher) {
        this.transport = Objects.requireNonNull(transport, "transport não pode ser nulo.");
        this.uiDispatcher = Objects.requireNonNull(uiDispatcher, "uiDispatcher não pode ser nulo.");
        this.transport.setListener(new UiBridgingListener());
    }

    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    public void hostRoom() {
        transport.hostRoom();
    }

    public void joinRoom(String roomCode) {
        transport.joinRoom(roomCode);
    }

    public void sendGame(NetPayload payload) {
        transport.sendGame(payload);
    }

    public void disconnect(String reason) {
        transport.disconnect(reason);
    }

    public void shutdown() {
        this.listener = null;
        transport.close();
    }

    public void close() {
        shutdown();
    }

    public ConnectionState getState() {
        return transport.getState();
    }

    public String getRole() {
        return transport.getRole();
    }

    public String getRoomCode() {
        return transport.getRoomCode();
    }

    public boolean isConnected() {
        return transport.getState() == ConnectionState.CONNECTED;
    }

    private void dispatch(Runnable action) {
        uiDispatcher.accept(action);
    }

    private final class UiBridgingListener implements TransportListener {
        @Override
        public void onStateChanged(ConnectionState state) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onStateChanged(state);
                }
            });
        }

        @Override
        public void onRoomCreated(String roomCode, String contentVersion, int ttlSeconds) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onRoomCreated(roomCode, contentVersion, ttlSeconds);
                }
            });
        }

        @Override
        public void onPeerJoined(String role, String roomCode) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerJoined(role, roomCode);
                }
            });
        }

        @Override
        public void onRoomReady(String startingRole, String roomCode) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onRoomReady(startingRole, roomCode);
                }
            });
        }

        @Override
        public void onGameMessage(NetEnvelope envelope) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onGameMessage(envelope);
                }
            });
        }

        @Override
        public void onReconnecting(int attempt, Duration nextDelay) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onReconnecting(attempt, nextDelay);
                }
            });
        }

        @Override
        public void onReconnected(String role) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onReconnected(role);
                }
            });
        }

        @Override
        public void onPeerReconnecting(String role, int graceSeconds) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerReconnecting(role, graceSeconds);
                }
            });
        }

        @Override
        public void onPeerReconnected(String role) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerReconnected(role);
                }
            });
        }

        @Override
        public void onPeerDisconnected(String role, String reason) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerDisconnected(role, reason);
                }
            });
        }

        @Override
        public void onResyncRequired(String reason) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onResyncRequired(reason);
                }
            });
        }

        @Override
        public void onDisconnected(String reason) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onDisconnected(reason);
                }
            });
        }

        @Override
        public void onError(ErrorCode code, String message) {
            dispatch(() -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onError(code, message);
                }
            });
        }
    }
}
