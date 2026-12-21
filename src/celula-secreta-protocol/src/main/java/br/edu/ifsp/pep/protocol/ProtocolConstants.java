package br.edu.ifsp.pep.protocol;

/**
 * Constantes compartilhadas entre cliente e servidor relay.
 */
public final class ProtocolConstants {
    public static final int PROTOCOL_VERSION = 1;
    public static final String CONTENT_VERSION = "4.2.0";
    public static final int MAX_PAYLOAD_BYTES = 64 * 1024;
    public static final int DEFAULT_RING_BUFFER_SIZE = 128;
    public static final int ROOM_CODE_LENGTH = 6;
    public static final String ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private ProtocolConstants() {
    }
}
