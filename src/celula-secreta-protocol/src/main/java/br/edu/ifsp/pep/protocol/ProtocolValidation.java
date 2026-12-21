package br.edu.ifsp.pep.protocol;

/**
 * Helpers compartilhados de validação de campos e invariantes de protocolo.
 */
public final class ProtocolValidation {

    private ProtocolValidation() {
    }

    public static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " não pode ser nulo ou vazio.");
        }
    }

    public static void validateTempo(boolean cronometrado, Double tempo, String field) {
        if (cronometrado) {
            if (tempo == null || Double.isNaN(tempo) || Double.isInfinite(tempo) || tempo < 0.0) {
                throw new IllegalArgumentException(field + " deve ser finito e >= 0 quando cronometrado.");
            }
        } else if (tempo != null && (Double.isNaN(tempo) || Double.isInfinite(tempo) || tempo < 0.0)) {
            throw new IllegalArgumentException(field + " inválido.");
        }
    }
}
