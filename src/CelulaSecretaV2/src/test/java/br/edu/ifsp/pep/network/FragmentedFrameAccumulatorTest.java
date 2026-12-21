package br.edu.ifsp.pep.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FragmentedFrameAccumulatorTest {

    @Test
    void reassemblesNormalAndMultibyteFragments() {
        FragmentedFrameAccumulator acc = new FragmentedFrameAccumulator(64);
        assertFalse(acc.append("{\"msg\":\"", false).complete());
        assertFalse(acc.append("Célula ", false).complete());
        FragmentedFrameAccumulator.Result res = acc.append("Secreta\"}", true);

        assertTrue(res.complete());
        assertFalse(res.oversized());
        assertEquals("{\"msg\":\"Célula Secreta\"}", res.frame());

        // Próximo frame após reset automático
        FragmentedFrameAccumulator.Result next = acc.append("{\"ok\":true}", true);
        assertTrue(next.complete());
        assertFalse(next.oversized());
        assertEquals("{\"ok\":true}", next.frame());
    }

    @Test
    void enforcesUtf8ByteLimitForMultibyteCharacters() {
        // "é" ocupa 2 bytes em UTF-8 -> 5x "é" = 10 bytes > limite de 8 bytes
        FragmentedFrameAccumulator acc = new FragmentedFrameAccumulator(8);
        assertFalse(acc.append("ééé", false).complete()); // 6 bytes OK
        assertFalse(acc.append("éé", false).complete());  // +4 = 10 > 8 -> entra em droppingOversized
        FragmentedFrameAccumulator.Result res = acc.append("x", true);

        assertTrue(res.complete());
        assertTrue(res.oversized());
        assertNull(res.frame());

        // Após frame oversized, o acumulador aceita normalmente o próximo frame válido
        FragmentedFrameAccumulator.Result valid = acc.append("ok", true);
        assertTrue(valid.complete());
        assertFalse(valid.oversized());
        assertEquals("ok", valid.frame());
    }

    @Test
    void resetClearsPartialStateAndRejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException.class, () -> new FragmentedFrameAccumulator(0));
        FragmentedFrameAccumulator acc = new FragmentedFrameAccumulator(16);
        assertFalse(acc.append("parcial", false).complete());
        acc.reset();
        FragmentedFrameAccumulator.Result fresh = acc.append("novo", true);
        assertEquals("novo", fresh.frame());
    }
}
