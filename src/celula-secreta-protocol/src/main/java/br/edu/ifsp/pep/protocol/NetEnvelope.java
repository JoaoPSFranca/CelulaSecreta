package br.edu.ifsp.pep.protocol;

import java.util.Objects;

/**
 * Envelope versionado que encapsula mensagens de controle e de jogo sobre WebSocket JSON.
 */
public record NetEnvelope(
        int v,
        String contentVersion,
        String roomCode,
        long seq,
        long lastAckSeq,
        String resumeToken,
        NetPayload payload
) {
    public NetEnvelope {
        if (seq < 0 || lastAckSeq < 0) {
            throw new IllegalArgumentException("seq e lastAckSeq devem ser >= 0.");
        }
        Objects.requireNonNull(payload, "payload não pode ser nulo.");
    }

    /**
     * Cria um envelope de controle (não incrementa {@code seq}).
     */
    public static NetEnvelope control(String roomCode, long lastAckSeq, String resumeToken, NetPayload payload) {
        return new NetEnvelope(
                ProtocolConstants.PROTOCOL_VERSION,
                ProtocolConstants.CONTENT_VERSION,
                roomCode,
                0L,
                lastAckSeq,
                resumeToken,
                payload
        );
    }

    /**
     * Cria um envelope de evento de jogo com {@code seq} positivo.
     */
    public static NetEnvelope game(String roomCode, long seq, long lastAckSeq, String resumeToken, NetPayload payload) {
        if (seq <= 0) {
            throw new IllegalArgumentException("Eventos de jogo devem ter seq > 0.");
        }
        return new NetEnvelope(
                ProtocolConstants.PROTOCOL_VERSION,
                ProtocolConstants.CONTENT_VERSION,
                roomCode,
                seq,
                lastAckSeq,
                resumeToken,
                payload
        );
    }
}
