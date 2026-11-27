package com.assessment.rebalancer.web;

import com.assessment.rebalancer.domain.RebalanceRequest;
import com.assessment.rebalancer.domain.RebalanceResult;
import com.assessment.rebalancer.service.InvalidAccountException;
import com.assessment.rebalancer.service.RebalancerService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.core.JsonGenerator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Minimal web front end for the rebalancer: a single page UI plus a JSON API.
 *
 * <p>Uses the JDK's built-in HTTP server so there is no web framework to set up.
 *
 * <pre>
 *   GET  /                 the rebalancer web page
 *   GET  /app.js, /styles.css
 *   GET  /api/health       {"status":"UP"}
 *   POST /api/rebalance    body: RebalanceRequest JSON, response: RebalanceResponse JSON
 * </pre>
 *
 * Errors are returned as {@code {"error": "<message>"}} with status 400 (invalid input),
 * 404 (unknown path), 405 (wrong method), 413 (body too large) or 415 (not JSON).
 *
 * <p>Run with: {@code java -cp target/rebalancer.jar com.assessment.rebalancer.web.WebServer [port]}
 */
public final class WebServer implements AutoCloseable {

    public static final int DEFAULT_PORT = 8080;
    private static final int MAX_BODY_BYTES = 64 * 1024;

    /** Static files served by the UI; nothing else on the classpath is exposed. */
    private static final Map<String, StaticFile> STATIC_FILES = Map.of(
            "/", new StaticFile("static/index.html", "text/html; charset=utf-8"),
            "/index.html", new StaticFile("static/index.html", "text/html; charset=utf-8"),
            "/app.js", new StaticFile("static/app.js", "text/javascript; charset=utf-8"),
            "/styles.css", new StaticFile("static/styles.css", "text/css; charset=utf-8"));

    private final HttpServer server;
    private final RebalancerService service = new RebalancerService();
    private final ObjectMapper json = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN)
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);

    private WebServer(HttpServer server) {
        this.server = server;
        server.createContext("/api/health", this::handleHealth);
        server.createContext("/api/rebalance", this::handleRebalance);
        server.createContext("/api/", exchange -> sendError(exchange, 404, "Not found: " + exchange.getRequestURI().getPath()));
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(4));
    }

    /**
     * Starts a server on localhost.
     *
     * @param port port to listen on; 0 picks a free port (used by the tests)
     */
    public static WebServer start(int port) throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        WebServer webServer = new WebServer(httpServer);
        httpServer.start();
        return webServer;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String baseUrl() {
        return "http://localhost:" + port();
    }

    @Override
    public void close() {
        server.stop(0);
        ((java.util.concurrent.ExecutorService) server.getExecutor()).shutdownNow();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        WebServer webServer = start(port);
        System.out.println("Rebalancer running at " + webServer.baseUrl() + "  (Ctrl+C to stop)");
    }

    // ------------------------------------------------------------------ handlers

    private void handleHealth(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "GET");
            return;
        }
        sendJson(exchange, 200, Map.of("status", "UP"));
    }

    private void handleRebalance(HttpExchange exchange) throws IOException {
        if (!"/api/rebalance".equals(exchange.getRequestURI().getPath())) {
            sendError(exchange, 404, "Not found: " + exchange.getRequestURI().getPath());
            return;
        }
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "POST");
            return;
        }
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            sendError(exchange, 415, "Content-Type must be application/json");
            return;
        }

        byte[] body;
        try (InputStream in = exchange.getRequestBody()) {
            body = in.readNBytes(MAX_BODY_BYTES + 1);
        }
        if (body.length > MAX_BODY_BYTES) {
            sendError(exchange, 413, "Request body must not exceed " + MAX_BODY_BYTES + " bytes");
            return;
        }

        RebalanceRequest request;
        try {
            request = json.readValue(body, RebalanceRequest.class);
        } catch (JsonProcessingException e) {
            sendError(exchange, 400, "Invalid JSON: " + e.getOriginalMessage());
            return;
        }

        try {
            RebalanceResult result = service.rebalance(request);
            sendJson(exchange, 200, RebalanceResponse.from(request, result));
        } catch (InvalidAccountException e) {
            sendError(exchange, 400, e.getMessage());
        }
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        StaticFile file = STATIC_FILES.get(exchange.getRequestURI().getPath());
        if (file == null) {
            sendError(exchange, 404, "Not found: " + exchange.getRequestURI().getPath());
            return;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange, "GET");
            return;
        }
        try (InputStream in = WebServer.class.getClassLoader().getResourceAsStream(file.resource())) {
            if (in == null) {
                sendError(exchange, 500, "Missing resource: " + file.resource());
                return;
            }
            send(exchange, 200, file.contentType(), in.readAllBytes());
        }
    }

    // ------------------------------------------------------------------ responses

    private void sendMethodNotAllowed(HttpExchange exchange, String allowed) throws IOException {
        exchange.getResponseHeaders().set("Allow", allowed);
        sendError(exchange, 405, "Method " + exchange.getRequestMethod() + " not allowed; use " + allowed);
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.writeValueAsBytes(body));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private record StaticFile(String resource, String contentType) {
    }
}
