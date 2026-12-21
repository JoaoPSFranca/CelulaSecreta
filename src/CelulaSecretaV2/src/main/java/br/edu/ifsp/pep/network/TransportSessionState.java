package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.SeqReplayBuffer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Mantém o estado da sessão ativa na sala (papel, código, token de retomada) e o {@link SeqReplayBuffer}.
 * Monitor folha: nunca invoca listeners externos nem callbacks de transporte enquanto sincronizado.
 */
final class TransportSessionState {

    record ResumedBatch(List<NetEnvelope> toResend, List<NetEnvelope> toDeliver, boolean replayContainsAbort, boolean roomReady) {}

    record RetryDecision(int attempt, Duration delay) {}

    private final SeqReplayBuffer seqBuffer;

    private String roomCode;
    private String role;
    private String resumeToken;
    private boolean wasInRoom;
    private boolean roomReadyReceived;
    private NetPayload pendingInitialRequest;
    private long reconnectStartedNanos;
    private int reconnectAttempt;

    TransportSessionState(int ringBufferSize) {
        this.seqBuffer = new SeqReplayBuffer(ringBufferSize);
    }

    synchronized String getRoomCode() { return roomCode; }
    synchronized String getRole() { return role; }
    synchronized boolean canResume() { return wasInRoom && roomCode != null && resumeToken != null; }
    synchronized boolean isRoomReady() { return roomReadyReceived; }
    synchronized long lastInboundSeq() { return seqBuffer.getLastInboundSeq(); }
    synchronized List<NetEnvelope> pendingOutboundSnapshot() { return seqBuffer.pendingOutbound(); }

    synchronized void beginSession(NetPayload initialRequest, String targetRoomCode) {
        reset();
        this.roomCode = targetRoomCode;
        this.pendingInitialRequest = initialRequest;
    }

    synchronized NetEnvelope buildOpenEnvelope(boolean isResuming) {
        if (isResuming && canResume()) {
            long lastRecv = seqBuffer.getLastInboundSeq();
            return NetEnvelope.control(
                    roomCode, lastRecv, resumeToken,
                    new NetPayload.ResumeRoom(roomCode, resumeToken, lastRecv)
            );
        }
        if (pendingInitialRequest != null) {
            NetEnvelope env = NetEnvelope.control(roomCode, 0L, null, pendingInitialRequest);
            pendingInitialRequest = null;
            return env;
        }
        return null;
    }

    synchronized NetEnvelope buildGameEnvelope(NetPayload payload) {
        if (roomCode == null || resumeToken == null) {
            return null;
        }
        boolean aborting = payload instanceof NetPayload.GameAborted;
        long seq = seqBuffer.nextOutboundSeq();
        NetEnvelope env = NetEnvelope.game(roomCode, seq, seqBuffer.getLastInboundSeq(), resumeToken, payload);
        if (!aborting) {
            seqBuffer.recordOutbound(env);
        }
        return env;
    }

    synchronized NetEnvelope buildLeaveEnvelope(String reason) {
        if (!canResume()) {
            return null;
        }
        return NetEnvelope.control(
                roomCode,
                seqBuffer.getLastInboundSeq(),
                resumeToken,
                new NetPayload.LeaveRoom(reason == null ? "Saída do jogador" : reason)
        );
    }

    synchronized NetEnvelope buildPingEnvelope(long timestampMs) {
        return NetEnvelope.control(roomCode, seqBuffer.getLastInboundSeq(), null, new NetPayload.Ping(timestampMs));
    }

    synchronized NetEnvelope buildPongEnvelope(long timestampMs) {
        return NetEnvelope.control(roomCode, seqBuffer.getLastInboundSeq(), null, new NetPayload.Pong(timestampMs));
    }

    synchronized void onRoomCreated(NetPayload.RoomCreated created) {
        this.roomCode = created.roomCode();
        this.resumeToken = created.resumeToken();
        this.role = "HOST";
        this.wasInRoom = true;
        this.roomReadyReceived = false;
    }

    synchronized void onPeerJoined(NetPayload.PeerJoined joined) {
        this.roomCode = joined.roomCode();
        this.resumeToken = joined.resumeToken();
        this.role = joined.role();
        this.wasInRoom = true;
    }

    synchronized void onRoomReady() {
        this.roomReadyReceived = true;
    }

    synchronized void ackOutbound(long ackSeq) {
        if (ackSeq > 0) {
            seqBuffer.ackOutbound(ackSeq);
        }
    }

    synchronized boolean acceptInboundGame(long seq) {
        return seq <= 0 || seqBuffer.acceptInbound(seq);
    }

    synchronized ResumedBatch applySessionResumed(NetPayload.SessionResumed resumed) {
        this.role = resumed.role();
        seqBuffer.ackOutbound(resumed.lastServerAckSeq());

        List<NetEnvelope> toDeliver = new ArrayList<>();
        for (NetEnvelope replay : resumed.replayedEvents()) {
            if (replay.seq() <= 0 || seqBuffer.acceptInbound(replay.seq())) {
                toDeliver.add(replay);
            }
        }

        boolean replayContainsAbort = toDeliver.stream()
                .anyMatch(env -> env.payload() instanceof NetPayload.GameAborted);

        List<NetEnvelope> toResend = new ArrayList<>();
        if (replayContainsAbort) {
            clearResumeCredentials();
        } else {
            long ack = seqBuffer.getLastInboundSeq();
            for (NetEnvelope pending : seqBuffer.pendingOutbound()) {
                toResend.add(NetEnvelope.game(pending.roomCode(), pending.seq(), ack, resumeToken, pending.payload()));
            }
        }
        return new ResumedBatch(toResend, toDeliver, replayContainsAbort, roomReadyReceived);
    }

    synchronized RetryDecision nextRetry(ReconnectPolicy policy, Duration graceWindow) {
        if (!canResume()) {
            reset();
            return null;
        }
        long now = System.nanoTime();
        if (reconnectStartedNanos == 0L) {
            reconnectStartedNanos = now;
            reconnectAttempt = 0;
        }
        Duration elapsed = Duration.ofNanos(now - reconnectStartedNanos);
        if (!policy.shouldRetry(elapsed) || elapsed.compareTo(graceWindow) >= 0) {
            reset();
            return null;
        }
        Duration delay = policy.nextDelay(reconnectAttempt++);
        return new RetryDecision(reconnectAttempt, delay);
    }

    synchronized void resetRetry() {
        this.reconnectStartedNanos = 0L;
        this.reconnectAttempt = 0;
    }

    synchronized void clearResumeCredentials() {
        this.wasInRoom = false;
        this.resumeToken = null;
    }

    synchronized void reset() {
        this.roomCode = null;
        this.role = null;
        this.resumeToken = null;
        this.wasInRoom = false;
        this.roomReadyReceived = false;
        this.pendingInitialRequest = null;
        this.reconnectStartedNanos = 0L;
        this.reconnectAttempt = 0;
        this.seqBuffer.reset();
    }
}
