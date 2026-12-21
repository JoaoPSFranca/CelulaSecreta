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
public class NetworkManager implements AutoCloseable {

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

    @Override
    public void close() {
        disconnect("Encerrado");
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

    private void notifyListener(Consumer<TransportListener> callback) {
        uiDispatcher.accept(() -> {
            TransportListener l = listener;
            if (l != null) {
                callback.accept(l);
            }
        });
    }

    private final class UiBridgingListener implements TransportListener {
        @Override public void onStateChanged(ConnectionState state) { notifyListener(l -> l.onStateChanged(state)); }
        @Override public void onRoomCreated(String code, String v, int ttl) { notifyListener(l -> l.onRoomCreated(code, v, ttl)); }
        @Override public void onPeerJoined(String role, String code) { notifyListener(l -> l.onPeerJoined(role, code)); }
        @Override public void onRoomReady(String startRole, String code) { notifyListener(l -> l.onRoomReady(startRole, code)); }
        @Override public void onGameMessage(NetEnvelope env) { notifyListener(l -> l.onGameMessage(env)); }
        @Override public void onReconnecting(int attempt, Duration delay) { notifyListener(l -> l.onReconnecting(attempt, delay)); }
        @Override public void onReconnected(String role) { notifyListener(l -> l.onReconnected(role)); }
        @Override public void onPeerReconnecting(String role, int grace) { notifyListener(l -> l.onPeerReconnecting(role, grace)); }
        @Override public void onPeerReconnected(String role) { notifyListener(l -> l.onPeerReconnected(role)); }
        @Override public void onPeerDisconnected(String role, String reason) { notifyListener(l -> l.onPeerDisconnected(role, reason)); }
        @Override public void onResyncRequired(String reason) { notifyListener(l -> l.onResyncRequired(reason)); }
        @Override public void onDisconnected(String reason) { notifyListener(l -> l.onDisconnected(reason)); }
        @Override public void onError(ErrorCode code, String msg) { notifyListener(l -> l.onError(code, msg)); }
    }
}
