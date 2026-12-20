package br.edu.ifsp.pep.relay;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;

/**
 * Ponto de entrada executável do micro-servidor relay do Célula Secreta.
 */
public final class RelayMain {

    private static final Logger LOG = LoggerFactory.getLogger(RelayMain.class);

    private RelayMain() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        RelayConfig config = RelayConfig.fromEnvironment();
        RelayServer server = new RelayServer(config);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Recebido sinal de encerramento. Parando RelayServer...");
            server.stopRelay(3_000);
        }, "relay-shutdown-hook"));

        server.startAndAwait(Duration.ofSeconds(10));
    }
}
