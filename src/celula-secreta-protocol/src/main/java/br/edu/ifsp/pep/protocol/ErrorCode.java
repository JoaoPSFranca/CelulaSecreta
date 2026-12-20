package br.edu.ifsp.pep.protocol;

/**
 * Códigos padronizados de erro trafegados em {@link NetPayload.ErrorPayload}.
 */
public enum ErrorCode {
    ROOM_NOT_FOUND,
    ROOM_FULL,
    INVALID_TOKEN,
    VERSION_MISMATCH,
    INVALID_STATE,
    INVALID_PAYLOAD,
    PAYLOAD_TOO_LARGE,
    RATE_LIMITED,
    INTERNAL_ERROR
}
