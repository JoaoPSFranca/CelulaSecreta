package br.edu.ifsp.pep.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SeqReplayBufferTest {

    private static NetEnvelope gameEnv(long seq) {
        return NetEnvelope.game("ABC234", seq, 0L, null, new NetPayload.GuessCard(1, 2));
    }

    @Test
    void appendAckAndPartialReplay() {
        SeqReplayBuffer buf = new SeqReplayBuffer(4);
        assertEquals(1L, buf.peekNextOutboundSeq());

        for (int i = 0; i < 3; i++) {
            long seq = buf.nextOutboundSeq();
            buf.recordOutbound(gameEnv(seq));
        }
        assertEquals(4L, buf.peekNextOutboundSeq());
        assertEquals(3, buf.pendingOutbound().size());

        // Replay completo a partir de 0
        SeqReplayBuffer.ReplayResult all = buf.replayAfter(0L);
        assertFalse(all.resyncRequired());
        assertEquals(List.of(1L, 2L, 3L), all.events().stream().map(NetEnvelope::seq).toList());

        // Replay parcial a partir de 1 (também confirma 1)
        SeqReplayBuffer.ReplayResult partial = buf.replayAfter(1L);
        assertFalse(partial.resyncRequired());
        assertEquals(List.of(2L, 3L), partial.events().stream().map(NetEnvelope::seq).toList());
        assertEquals(2, buf.pendingOutbound().size());

        // Replay no limite exato (3) -> vazio e sem resync
        SeqReplayBuffer.ReplayResult upToDate = buf.replayAfter(3L);
        assertFalse(upToDate.resyncRequired());
        assertTrue(upToDate.events().isEmpty());
        assertTrue(buf.pendingOutbound().isEmpty());
    }

    @Test
    void overflowTriggersResyncRequiredUntilClearedOrFullyAcked() {
        SeqReplayBuffer buf = new SeqReplayBuffer(2);
        buf.recordOutbound(gameEnv(buf.nextOutboundSeq())); // 1
        buf.recordOutbound(gameEnv(buf.nextOutboundSeq())); // 2
        buf.recordOutbound(gameEnv(buf.nextOutboundSeq())); // 3 -> evicta 1, marca overflowed

        SeqReplayBuffer.ReplayResult res = buf.replayAfter(0L);
        assertTrue(res.resyncRequired());
        assertTrue(res.events().isEmpty());

        // clearOverflow ainda detecta gap porque oldest=2 e lastReceivedSeq=0 < 1
        buf.clearOverflow();
        assertTrue(buf.replayAfter(0L).resyncRequired());

        // Com lastReceivedSeq=1, oldest=2 (1 >= 2-1), agora consegue reenviar [2, 3]
        SeqReplayBuffer.ReplayResult recovered = buf.replayAfter(1L);
        assertFalse(recovered.resyncRequired());
        assertEquals(List.of(2L, 3L), recovered.events().stream().map(NetEnvelope::seq).toList());
    }

    @Test
    void gapDetectedWhenBufferEmptyButOlderSeqRequested() {
        SeqReplayBuffer buf = new SeqReplayBuffer();
        buf.recordOutbound(gameEnv(buf.nextOutboundSeq())); // 1
        buf.recordOutbound(gameEnv(buf.nextOutboundSeq())); // 2
        buf.ackOutbound(2L);
        assertTrue(buf.pendingOutbound().isEmpty());

        // Buffer está vazio, mas nextOutboundSeq=3 -> pedir replay a partir de 1 indica gap
        SeqReplayBuffer.ReplayResult gap = buf.replayAfter(1L);
        assertTrue(gap.resyncRequired());
        assertTrue(gap.events().isEmpty());

        // Pedir a partir de 2 é válido e retorna vazio sem resync
        SeqReplayBuffer.ReplayResult ok = buf.replayAfter(2L);
        assertFalse(ok.resyncRequired());
        assertTrue(ok.events().isEmpty());
    }

    @Test
    void inboundDeduplicationAndReset() {
        SeqReplayBuffer buf = new SeqReplayBuffer(8);
        assertEquals(0L, buf.getLastInboundSeq());
        assertFalse(buf.acceptInbound(0L));
        assertTrue(buf.acceptInbound(1L));
        assertEquals(1L, buf.getLastInboundSeq());
        assertFalse(buf.acceptInbound(1L));
        assertFalse(buf.acceptInbound(0L));
        assertTrue(buf.acceptInbound(3L));
        assertEquals(3L, buf.getLastInboundSeq());
        assertFalse(buf.acceptInbound(2L));

        buf.recordOutbound(gameEnv(buf.nextOutboundSeq()));
        buf.reset();
        assertEquals(1L, buf.peekNextOutboundSeq());
        assertEquals(0L, buf.getLastInboundSeq());
        assertTrue(buf.pendingOutbound().isEmpty());
        assertTrue(buf.acceptInbound(1L));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new SeqReplayBuffer(0));
        assertThrows(IllegalArgumentException.class, () -> new SeqReplayBuffer(-5));
        SeqReplayBuffer buf = new SeqReplayBuffer();
        assertThrows(NullPointerException.class, () -> buf.recordOutbound(null));
        assertThrows(IllegalArgumentException.class, () -> buf.replayAfter(-1L));
    }
}
