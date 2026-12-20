package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.NetPayload;

/**
 * Contrato abstrato de transporte multiplayer (implementado hoje por {@link RelayWebSocketTransport}).
 */
public interface GameTransport extends AutoCloseable {
    void hostRoom();

    void joinRoom(String roomCode);

    void sendGame(NetPayload payload);

    void disconnect(String reason);

    @Override
    void close();

    ConnectionState getState();

    String getRole();

    String getRoomCode();

    void setListener(TransportListener listener);
}
