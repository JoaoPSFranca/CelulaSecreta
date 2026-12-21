package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoomCodeGeneratorTest {

    @Test
    void generateCodeUsesOnlyUnambiguousAlphabetAndLength6() {
        for (int i = 0; i < 200; i++) {
            String code = RoomCodeGenerator.generateCode();
            assertEquals(ProtocolConstants.ROOM_CODE_LENGTH, code.length());
            assertTrue(RoomCodeGenerator.isValidRoomCode(code));
            assertFalse(code.contains("0"));
            assertFalse(code.contains("O"));
            assertFalse(code.contains("1"));
            assertFalse(code.contains("I"));
        }
    }

    @Test
    void isValidRoomCodeRejectsNullLengthAndAmbiguousChars() {
        assertFalse(RoomCodeGenerator.isValidRoomCode(null));
        assertFalse(RoomCodeGenerator.isValidRoomCode(""));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABC23"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABC2345"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABC023"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABCO23"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABC123"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("ABCI23"));
        assertFalse(RoomCodeGenerator.isValidRoomCode("abc234"));
    }

    @Test
    void generateUniqueCodeSkipsExistingAndFailsWhenExhausted() {
        Set<String> used = new HashSet<>();
        String first = RoomCodeGenerator.generateUniqueCode(used::contains);
        used.add(first);
        String second = RoomCodeGenerator.generateUniqueCode(used::contains);
        assertNotEquals(first, second);
        assertThrows(IllegalStateException.class, () -> RoomCodeGenerator.generateUniqueCode(ignored -> true));
    }

    @Test
    void generateResumeTokenIs32BytesBase64UrlAndUnique() {
        String t1 = RoomCodeGenerator.generateResumeToken();
        String t2 = RoomCodeGenerator.generateResumeToken();
        assertNotEquals(t1, t2);
        assertFalse(t1.contains("="));
        assertEquals(32, Base64.getUrlDecoder().decode(t1).length);
        assertEquals(32, Base64.getUrlDecoder().decode(t2).length);
    }

    @Test
    void pickStartingRoleReturnsHostOrGuest() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 64; i++) {
            String role = RoomCodeGenerator.pickStartingRole();
            assertTrue(RoomSession.ROLE_HOST.equals(role) || RoomSession.ROLE_GUEST.equals(role));
            seen.add(role);
        }
        assertEquals(2, seen.size());
    }
}
