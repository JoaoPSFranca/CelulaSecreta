package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.ProtocolException;
import org.java_websocket.WebSocket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Registro concorrente de salas ativas com limite máximo e varredura periódica de TTL.
 */
public final class RoomRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(RoomRegistry.class);

    private final RelayConfig config;
    private final MessageCodec codec;
    private final RoomSession.EnvelopeSender sender;
    private final ConcurrentHashMap<String, RoomSession> rooms = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;
    private final Object createLock = new Object();
    private volatile Runnable housekeepHook;

    public RoomRegistry(RelayConfig config, MessageCodec codec, RoomSession.EnvelopeSender sender) {
        this.config = config;
        this.codec = codec;
        this.sender = sender;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "relay-housekeeper");
            t.setDaemon(true);
            return t;
        });

        long sweepMs = Math.max(1_000L, Math.min(30_000L, config.waitingTtl().toMillis() / 2L));
        this.scheduler.scheduleAtFixedRate(this::runHousekeep, sweepMs, sweepMs, TimeUnit.MILLISECONDS);
    }

    public void setHousekeepHook(Runnable housekeepHook) {
        this.housekeepHook = housekeepHook;
    }

    public RoomSession createRoom(WebSocket hostSocket) {
        synchronized (createLock) {
            if (rooms.size() >= config.maxRooms()) {
                throw new ProtocolException(ErrorCode.RATE_LIMITED, "Capacidade máxima de salas atingida.");
            }
            String code = RoomCodeGenerator.generateUniqueCode(rooms::containsKey);
            RoomSession session = new RoomSession(
                    code,
                    hostSocket,
                    config,
                    codec,
                    sender,
                    scheduler,
                    () -> remove(code)
            );
            RoomSession existing = rooms.putIfAbsent(code, session);
            if (existing != null) {
                throw new ProtocolException(ErrorCode.INTERNAL_ERROR, "Colisão inesperada ao registrar sala.");
            }
            LOG.info("Sala {} criada (ativas={}).", code, rooms.size());
            return session;
        }
    }

    public RoomSession get(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return null;
        }
        return rooms.get(roomCode);
    }

    public void remove(String roomCode) {
        if (roomCode != null) {
            RoomSession removed = rooms.remove(roomCode);
            if (removed != null) {
                LOG.debug("Sala {} removida (ativas={}).", roomCode, rooms.size());
            }
        }
    }

    public int size() {
        return rooms.size();
    }

    public void evictExpiredRooms() {
        long now = System.currentTimeMillis();
        for (RoomSession session : rooms.values()) {
            if (session.isExpired(now)) {
                session.closeExpired();
            }
        }
    }

    private void runHousekeep() {
        evictExpiredRooms();
        Runnable hook = this.housekeepHook;
        if (hook != null) {
            hook.run();
        }
    }

    public void shutdown() {
        for (RoomSession session : rooms.values()) {
            session.forceShutdown();
        }
        rooms.clear();
        scheduler.shutdownNow();
        try {
            scheduler.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
