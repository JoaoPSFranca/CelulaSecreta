package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.NetEnvelope;

import java.time.Duration;

/**
 * Listener de eventos do transporte de rede.
 * Quando registrado via {@link NetworkManager}, todos os callbacks são entregues na JavaFX Application Thread.
 */
public interface TransportListener {
    default void onStateChanged(ConnectionState state) {}

    default void onRoomCreated(String roomCode, String contentVersion, int ttlSeconds) {}

    default void onPeerJoined(String role, String roomCode) {}

    default void onRoomReady(String startingRole, String roomCode) {}

    default void onGameMessage(NetEnvelope envelope) {}

    default void onReconnecting(int attempt, Duration nextDelay) {}

    default void onReconnected(String role) {}

    default void onPeerReconnecting(String role, int graceSeconds) {}

    default void onPeerReconnected(String role) {}

    default void onPeerDisconnected(String role, String reason) {}

    default void onResyncRequired(String reason) {}

    default void onDisconnected(String reason) {}

    default void onError(ErrorCode code, String message) {}
}
