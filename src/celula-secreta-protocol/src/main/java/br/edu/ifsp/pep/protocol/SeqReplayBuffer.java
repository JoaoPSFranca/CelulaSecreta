package br.edu.ifsp.pep.protocol;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Buffer circular de sequenciamento, confirmação (ACK), replay e deduplicação inbound por assento/peer.
 * <p>
 * Não é thread-safe por si só — quem o utiliza deve sincronizar o acesso com seu próprio lock.
 */
public final class SeqReplayBuffer {

    /**
     * Resultado de uma tentativa de replay a partir de {@code lastReceivedSeq}.
     */
    public record ReplayResult(boolean resyncRequired, List<NetEnvelope> events) {
        public ReplayResult {
            events = events == null ? List.of() : List.copyOf(events);
        }
    }

    private final int maxSize;
    private final Deque<NetEnvelope> buffer = new ArrayDeque<>();

    private long nextOutboundSeq = 1L;
    private long lastInboundSeq = 0L;
    private long peerAckedOutboundSeq = 0L;
    private boolean overflowed = false;

    public SeqReplayBuffer() {
        this(ProtocolConstants.DEFAULT_RING_BUFFER_SIZE);
    }

    public SeqReplayBuffer(int maxSize) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize deve ser > 0.");
        }
        this.maxSize = maxSize;
    }

    public long nextOutboundSeq() {
        return nextOutboundSeq++;
    }

    public long peekNextOutboundSeq() {
        return nextOutboundSeq;
    }

    public void recordOutbound(NetEnvelope envelope) {
        Objects.requireNonNull(envelope, "envelope não pode ser nulo.");
        while (buffer.size() >= maxSize) {
            buffer.pollFirst();
            overflowed = true;
        }
        buffer.addLast(envelope);
    }

    public void ackOutbound(long ackSeq) {
        if (ackSeq <= peerAckedOutboundSeq) {
            return;
        }
        peerAckedOutboundSeq = ackSeq;
        while (!buffer.isEmpty() && buffer.peekFirst().seq() <= ackSeq) {
            buffer.pollFirst();
        }
        if (buffer.isEmpty() && peerAckedOutboundSeq >= nextOutboundSeq - 1L) {
            overflowed = false;
        }
    }

    public List<NetEnvelope> pendingOutbound() {
        return List.copyOf(buffer);
    }

    public ReplayResult replayAfter(long lastReceivedSeq) {
        if (lastReceivedSeq < 0L) {
            throw new IllegalArgumentException("lastReceivedSeq deve ser >= 0.");
        }
        ackOutbound(lastReceivedSeq);

        boolean gap = overflowed
                || (!buffer.isEmpty() && lastReceivedSeq < buffer.peekFirst().seq() - 1L)
                || (buffer.isEmpty() && lastReceivedSeq < nextOutboundSeq - 1L);
        if (gap) {
            return new ReplayResult(true, List.of());
        }

        List<NetEnvelope> events = new ArrayList<>();
        for (NetEnvelope env : buffer) {
            if (env.seq() > lastReceivedSeq) {
                events.add(env);
            }
        }
        return new ReplayResult(false, events);
    }

    public void clearOverflow() {
        this.overflowed = false;
    }

    public boolean acceptInbound(long seq) {
        if (seq > lastInboundSeq) {
            lastInboundSeq = seq;
            return true;
        }
        return false;
    }

    public long getLastInboundSeq() {
        return lastInboundSeq;
    }

    public void reset() {
        buffer.clear();
        overflowed = false;
        nextOutboundSeq = 1L;
        lastInboundSeq = 0L;
        peerAckedOutboundSeq = 0L;
    }
}
