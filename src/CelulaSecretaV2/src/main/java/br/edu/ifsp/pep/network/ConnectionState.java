package br.edu.ifsp.pep.network;

/**
 * Estados explícitos do ciclo de vida da conexão do transporte de rede.
 */
public enum ConnectionState {
    DISCONNECTED,
    CONNECTING,
    WAITING_PEER,
    CONNECTED,
    RECONNECTING,
    CLOSED
}
