package br.edu.ifsp.pep.network;

import java.net.http.WebSocket;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/**
 * Fila FIFO serializada de envio de frames de texto sobre {@link WebSocket},
 * garantindo que chamadas a {@code sendText} nunca se sobreponham e descartando épocas obsoletas.
 */
final class SerializedFrameSender {

    private record PendingSend(String json, Runnable afterSent) {}

    private final Object sendLock = new Object();
    private final Deque<PendingSend> sendQueue = new ArrayDeque<>();
    private final LongSupplier currentEpochSupplier;
    private final BiConsumer<Long, String> onSendFailure;

    private boolean sendInFlight = false;
    private long activeEpoch = -1L;

    SerializedFrameSender(LongSupplier currentEpochSupplier, BiConsumer<Long, String> onSendFailure) {
        this.currentEpochSupplier = Objects.requireNonNull(currentEpochSupplier, "currentEpochSupplier");
        this.onSendFailure = Objects.requireNonNull(onSendFailure, "onSendFailure");
    }

    void reset(long newEpoch) {
        synchronized (sendLock) {
            sendQueue.clear();
            sendInFlight = false;
            activeEpoch = newEpoch;
        }
    }

    void enqueue(long epoch, WebSocket ws, String json, Runnable afterSent) {
        if (ws == null) {
            return;
        }
        PendingSend toStart = null;
        synchronized (sendLock) {
            if (epoch != currentEpochSupplier.getAsLong() || activeEpoch != epoch) {
                return;
            }
            sendQueue.addLast(new PendingSend(json, afterSent));
            if (!sendInFlight) {
                sendInFlight = true;
                toStart = sendQueue.pollFirst();
            }
        }
        if (toStart != null) {
            dispatch(epoch, ws, toStart);
        }
    }

    private void dispatch(long epoch, WebSocket ws, PendingSend item) {
        CompletableFuture<WebSocket> future;
        try {
            future = ws.sendText(item.json(), true);
        } catch (RuntimeException e) {
            onComplete(epoch, ws, item, e);
            return;
        }
        future.whenComplete((ignored, err) -> onComplete(epoch, ws, item, err));
    }

    private void onComplete(long epoch, WebSocket ws, PendingSend item, Throwable err) {
        if (err != null) {
            reset(-1L);
            if (item.afterSent() != null) {
                item.afterSent().run();
            } else {
                onSendFailure.accept(epoch, "Erro ao enviar mensagem: " + err.getMessage());
            }
            return;
        }

        if (item.afterSent() != null) {
            item.afterSent().run();
        }

        PendingSend next;
        synchronized (sendLock) {
            if (epoch != currentEpochSupplier.getAsLong() || activeEpoch != epoch) {
                sendQueue.clear();
                sendInFlight = false;
                return;
            }
            next = sendQueue.pollFirst();
            if (next == null) {
                sendInFlight = false;
            }
        }
        if (next != null) {
            dispatch(epoch, ws, next);
        }
    }

    static void closeGracefully(WebSocket ws) {
        if (ws == null) {
            return;
        }
        try {
            if (!ws.isOutputClosed()) {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "disconnect");
            }
        } catch (RuntimeException ignored) {
            try {
                ws.abort();
            } catch (RuntimeException ignoredAgain) {
                // Socket já encerrado
            }
        }
    }
}
