package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ProtocolConstants;

import java.nio.charset.StandardCharsets;

/**
 * Reconstroi frames WebSocket de texto fragmentados ({@code onText(data, last)})
 * impondo limite estrito de bytes UTF-8 sem acumular memória em mensagens acima do teto.
 */
final class FragmentedFrameAccumulator {

    record Result(boolean complete, boolean oversized, String frame) {
        static final Result INCOMPLETE = new Result(false, false, null);
        static final Result OVERSIZED = new Result(true, true, null);

        static Result complete(String frame) {
            return new Result(true, false, frame);
        }
    }

    private final int maxFrameBytes;
    private final StringBuilder partial = new StringBuilder();
    private int accumulatedUtf8Bytes = 0;
    private boolean droppingOversized = false;

    FragmentedFrameAccumulator() {
        this(ProtocolConstants.MAX_PAYLOAD_BYTES);
    }

    FragmentedFrameAccumulator(int maxFrameBytes) {
        if (maxFrameBytes <= 0) {
            throw new IllegalArgumentException("maxFrameBytes deve ser > 0.");
        }
        this.maxFrameBytes = maxFrameBytes;
    }

    Result append(CharSequence data, boolean last) {
        if (data != null && !droppingOversized) {
            String chunk = data.toString();
            int chunkBytes = chunk.getBytes(StandardCharsets.UTF_8).length;
            if (accumulatedUtf8Bytes + chunkBytes > maxFrameBytes) {
                partial.setLength(0);
                accumulatedUtf8Bytes = 0;
                droppingOversized = true;
            } else {
                accumulatedUtf8Bytes += chunkBytes;
                partial.append(chunk);
            }
        }

        if (!last) {
            return Result.INCOMPLETE;
        }
        if (droppingOversized) {
            droppingOversized = false;
            return Result.OVERSIZED;
        }
        String frame = partial.toString();
        partial.setLength(0);
        accumulatedUtf8Bytes = 0;
        return Result.complete(frame);
    }

    void reset() {
        partial.setLength(0);
        accumulatedUtf8Bytes = 0;
        droppingOversized = false;
    }

    int maxFrameBytes() {
        return maxFrameBytes;
    }
}
