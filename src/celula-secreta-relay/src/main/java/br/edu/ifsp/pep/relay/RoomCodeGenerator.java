package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ProtocolConstants;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.function.Predicate;

/**
 * Gera códigos de sala únicos (sem caracteres ambíguos 0/O/1/I) e tokens de retomada criptográficos.
 */
public final class RoomCodeGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int MAX_GENERATION_ATTEMPTS = 64;

    private RoomCodeGenerator() {
    }

    public static String generateCode() {
        String alphabet = ProtocolConstants.ROOM_CODE_ALPHABET;
        char[] chars = new char[ProtocolConstants.ROOM_CODE_LENGTH];
        for (int i = 0; i < chars.length; i++) {
            chars[i] = alphabet.charAt(RANDOM.nextInt(alphabet.length()));
        }
        return new String(chars);
    }

    public static String generateUniqueCode(Predicate<String> alreadyExists) {
        for (int i = 0; i < MAX_GENERATION_ATTEMPTS; i++) {
            String candidate = generateCode();
            if (!alreadyExists.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Não foi possível gerar código de sala único após " + MAX_GENERATION_ATTEMPTS + " tentativas.");
    }

    public static String generateResumeToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String pickStartingRole() {
        return RANDOM.nextBoolean() ? RoomSession.ROLE_HOST : RoomSession.ROLE_GUEST;
    }

    public static boolean isValidRoomCode(String code) {
        if (code == null || code.length() != ProtocolConstants.ROOM_CODE_LENGTH) {
            return false;
        }
        String alphabet = ProtocolConstants.ROOM_CODE_ALPHABET;
        for (int i = 0; i < code.length(); i++) {
            if (alphabet.indexOf(code.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }
}
