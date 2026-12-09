package io.github.cheddarbiscuit.speedtest;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public final class Exporter {
    private static final Logger LOG = Logger.getLogger(Exporter.class.getName());

    static final int BACKLOG = 16;
    static final int STATUS_OK = 200;
    static final int STATUS_NOT_FOUND = 404;
    static final int STATUS_METHOD_NOT_ALLOWED = 405;

    static final String ROOT_PATH = "/";
    static final String METRICS_PATH = "/metrics";
    static final String METHOD_GET = "GET";
    static final String HEADER_ALLOW = "Allow";
    static final String HEADER_CONTENT_TYPE = "Content-Type";

    static final String CONTENT_TYPE_TEXT = "text/plain";
    static final String CONTENT_TYPE_METRICS = "text/plain; version=0.0.4; charset=utf-8";
    static final String CONTENT_TYPE_HTML = "text/html; charset=utf-8";

    static final String BODY_METHOD_NOT_ALLOWED = "Method not allowed\n";
    static final String BODY_NOT_FOUND = "Not found\n";
    static final String BODY_INDEX =
            "<h1>Speedtest Exporter</h1><a href='/metrics'>Metrics</a>\n";

    static final String LOG_SPEEDTEST_FAILED = "Speedtest failed: ";
    static final String LOG_LISTENING = "Speedtest exporter listening on port ";

    private final Config config;
    private final Measurement measurement;
    private Metrics cached;
    private long cachedAt;

    @FunctionalInterface
    interface Measurement {
        Metrics run() throws IOException, InterruptedException;
    }

    Exporter(Config config, Measurement measurement) {
        this.config = config;
        this.measurement = measurement;
    }

    synchronized Metrics metrics() {
        if (cached != null && System.nanoTime() - cachedAt
                < TimeUnit.SECONDS.toNanos(config.cacheSeconds())) {
            return cached;
        }
        try {
            cached = measurement.run();
        } catch (IOException | IllegalArgumentException e) {
            LOG.warning(LOG_SPEEDTEST_FAILED + e.getMessage());
            cached = Metrics.FAILED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cached = Metrics.FAILED;
        }
        cachedAt = System.nanoTime();
        return cached;
    }

    HttpServer createServer(InetSocketAddress address) throws IOException {
        HttpServer server = HttpServer.create(address, BACKLOG);
        server.createContext(ROOT_PATH, this::handle);
        return server;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            if (!METHOD_GET.equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set(HEADER_ALLOW, METHOD_GET);
                respond(exchange, STATUS_METHOD_NOT_ALLOWED, CONTENT_TYPE_TEXT, BODY_METHOD_NOT_ALLOWED);
            } else if (METRICS_PATH.equals(path)) {
                respond(exchange, STATUS_OK, CONTENT_TYPE_METRICS, metrics().prometheus());
            } else if (ROOT_PATH.equals(path)) {
                respond(exchange, STATUS_OK, CONTENT_TYPE_HTML, BODY_INDEX);
            } else {
                respond(exchange, STATUS_NOT_FOUND, CONTENT_TYPE_TEXT, BODY_NOT_FOUND);
            }
        }
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String text)
            throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(HEADER_CONTENT_TYPE, contentType);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Config config = Config.fromEnvironment(System.getenv());
        Speedtest speedtest = new Speedtest(config);
        speedtest.checkBinary();
        HttpServer server = new Exporter(config, speedtest::run)
                .createServer(new InetSocketAddress(config.port()));
        var executor = Executors.newFixedThreadPool(4);
        server.setExecutor(executor);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(1);
            executor.shutdownNow();
        }));
        server.start();
        LOG.info(LOG_LISTENING + config.port());
    }
}
