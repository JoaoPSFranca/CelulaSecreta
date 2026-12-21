package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.SeqReplayBuffer;
import org.java_websocket.WebSocket;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ScheduledFuture;

/**
 * Estado e operações de um assento (HOST ou GUEST) dentro de uma {@link RoomSession}.
 * Não possui lock próprio — deve ser acessada sob o monitor de {@link RoomSession}.
 */
final class RoomSeat {

    final String roomCode;
    final String role;
    final String resumeToken;
    final SeqReplayBuffer seqBuffer;
    WebSocket socket;
    boolean connected;
    ScheduledFuture<?> graceTask;

    RoomSeat(String roomCode, String role, String resumeToken, WebSocket socket, int ringBufferSize) {
        this.roomCode = roomCode;
        this.role = role;
        this.resumeToken = resumeToken;
        this.seqBuffer = new SeqReplayBuffer(ringBufferSize);
        this.socket = socket;
        this.connected = socket != null;
    }

    boolean matchesToken(String provided) {
        if (provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                resumeToken.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    boolean ownsSession(WebSocket conn, String token) {
        return socket == conn && matchesToken(token);
    }

    void reattach(WebSocket newSocket) {
        cancelGraceTask();
        WebSocket previous = this.socket;
        this.socket = newSocket;
        this.connected = true;
        if (previous != null && previous != newSocket && previous.isOpen()) {
            try {
                previous.close(1000, "Session resumed");
            } catch (RuntimeException ignored) {
                // Socket antigo já em encerramento
            }
        }
    }

    void detach() {
        this.socket = null;
        this.connected = false;
    }

    void cancelGraceTask() {
        if (graceTask != null) {
            graceTask.cancel(false);
            graceTask = null;
        }
    }

    void sendControl(RoomSession.EnvelopeSender sender, NetPayload payload) {
        if (!connected || socket == null) {
            return;
        }
        sender.send(socket, NetEnvelope.control(roomCode, seqBuffer.getLastInboundSeq(), null, payload));
    }

    void sendGameEvent(RoomSession.EnvelopeSender sender, NetPayload payload) {
        long seq = seqBuffer.nextOutboundSeq();
        NetEnvelope envelope = NetEnvelope.game(roomCode, seq, seqBuffer.getLastInboundSeq(), null, payload);
        seqBuffer.recordOutbound(envelope);
        if (connected && socket != null) {
            sender.send(socket, envelope);
        }
    }
}
