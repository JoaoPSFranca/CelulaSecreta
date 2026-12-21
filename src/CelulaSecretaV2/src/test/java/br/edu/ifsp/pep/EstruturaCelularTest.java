package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.Reino;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstruturaCelularTest {

    @Test
    void snapshot58EstruturasETokensEspeciais() {
        assertEquals(58, EstruturaCelular.values().length);
        assertEquals("ca++", EstruturaCelular.CA_PLUS_PLUS.token());
        assertEquals("k+", EstruturaCelular.K_PLUS.token());
        assertEquals(EstruturaCelular.CA_PLUS_PLUS, EstruturaCelular.fromToken(" CA++ "));
        assertEquals(EstruturaCelular.K_PLUS, EstruturaCelular.fromToken("K+"));
    }

    @Test
    void roundTripNormalizationAndInvalidTokens() {
        for (EstruturaCelular e : EstruturaCelular.values()) {
            assertEquals(e, EstruturaCelular.fromToken(e.token()));
            assertTrue(EstruturaCelular.fromTokenOptional("  " + e.token().toUpperCase() + " ").isPresent());
        }
        assertTrue(EstruturaCelular.fromTokenOptional(null).isEmpty());
        assertTrue(EstruturaCelular.fromTokenOptional("   ").isEmpty());
        assertTrue(EstruturaCelular.fromTokenOptional("nucleo_falso").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> EstruturaCelular.fromToken(null));
        assertThrows(IllegalArgumentException.class, () -> EstruturaCelular.fromToken("  "));
        assertThrows(IllegalArgumentException.class, () -> EstruturaCelular.fromToken("desconhecida"));
    }

    @Test
    void cartaPossuiEstruturaRejeitaNulo() {
        Reino r = new Reino(1, "Animalia", "Desc");
        Carta c = new Carta(1, "Teste", "Img", "Desc", true, 1, r,
                List.of(), List.of(), List.of(EstruturaCelular.DNA, EstruturaCelular.RIBOSSOMO));
        assertTrue(c.possuiEstrutura(EstruturaCelular.DNA));
        assertFalse(c.possuiEstrutura(EstruturaCelular.CLOROPLASTO));
        assertFalse(c.possuiEstrutura(null));
    }
}
