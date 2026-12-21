package br.edu.ifsp.pep.relay;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * Servidor HTTP mínimo embutido para o endpoint de verificação de saúde {@code GET /healthz}.
 */
public final class HealthHttpServer {

    private static final String HEALTH_PATH = "/healthz";
    private final IntSupplier activeRoomsSupplier;
    private final HttpServer server;

    public HealthHttpServer(String host, int port, IntSupplier activeRoomsSupplier) {
        this.activeRoomsSupplier = Objects.requireNonNull(activeRoomsSupplier, "activeRoomsSupplier");
        try {
            HttpServer httpServer = HttpServer.create(new InetSocketAddress(host, port), 0);
            httpServer.createContext(HEALTH_PATH, this::handleHealthz);
            httpServer.setExecutor(null);
            this.server = httpServer;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível iniciar endpoint /healthz na porta " + port, e);
        }
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getActualPort() {
        return server.getAddress().getPort();
    }

    private void handleHealthz(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 405, "{\"error\":\"method_not_allowed\"}");
                return;
            }
            if (!HEALTH_PATH.equals(exchange.getRequestURI().getPath())) {
                writeJson(exchange, 404, "{\"error\":\"not_found\"}");
                return;
            }
            writeJson(exchange, 200, "{\"status\":\"ok\",\"rooms\":" + activeRoomsSupplier.getAsInt() + "}");
        } finally {
            exchange.close();
        }
    }

    private static void writeJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
    }
}
