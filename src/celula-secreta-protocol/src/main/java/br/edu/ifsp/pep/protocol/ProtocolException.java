package br.edu.ifsp.pep.protocol;

/**
 * Exceção de domínio do protocolo carregando um {@link ErrorCode} explícito.
 */
public class ProtocolException extends RuntimeException {
    private final ErrorCode code;

    public ProtocolException(ErrorCode code, String message) {
        super(message);
        this.code = code == null ? ErrorCode.INTERNAL_ERROR : code;
    }

    public ProtocolException(ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code == null ? ErrorCode.INTERNAL_ERROR : code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
