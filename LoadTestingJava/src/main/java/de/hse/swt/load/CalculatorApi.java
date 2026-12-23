package de.hse.swt.load;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A tiny REST API around the calculator: the system under test for the load-test examples.
 *
 * <pre>
 * GET  /api/v1/health                   200 {"status":"UP"}
 * POST /api/v1/calculations             201 created calculation, 400 malformed JSON, 422 invalid input
 * GET  /api/v1/calculations?limit=20    200 newest calculations first
 * GET  /api/v1/calculations/{id}        200 calculation, 404 unknown id
 * </pre>
 *
 * It uses only the JDK HTTP server and an in-memory map, so it starts in a second and needs no
 * database. System properties: {@code port} (default 8080), {@code threads} (worker threads,
 * default 16) and {@code delayMs} (artificial latency per request, default 0; raise it to watch
 * the "knee" move in a stress test).
 */
public final class CalculatorApi {

    private static final String BASE = "/api/v1";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<Long, ObjectNode> calculations = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);
    private final long delayMs;
    private HttpServer server;
    private ExecutorService workers;

    public CalculatorApi(long delayMs) {
        this.delayMs = delayMs;
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.getInteger("port", 8080);
        int threads = Integer.getInteger("threads", 16);
        long delayMs = Long.getLong("delayMs", 0L);
        CalculatorApi api = new CalculatorApi(delayMs);
        api.start(port, threads);
        System.out.printf("Calculator API on http://localhost:%d%s (threads=%d, delayMs=%d)%n",
                api.port(), BASE, threads, delayMs);
    }

    /** Starts the server; port 0 picks a free port (used by the JUnit tests). */
    public void start(int port, int threads) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        workers = Executors.newFixedThreadPool(threads);
        server.setExecutor(workers);
        server.createContext(BASE + "/health", this::health);
        server.createContext(BASE + "/calculations", this::calculations);
        server.start();
    }

    public void stop() {
        server.stop(0);
        workers.shutdownNow();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    // ---------------------------------------------------------------- handlers

    private void health(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) {
            send(ex, 405, error("method not allowed"));
            return;
        }
        send(ex, 200, JSON.createObjectNode().put("status", "UP"));
    }

    private void calculations(HttpExchange ex) throws IOException {
        simulateLatency();
        String path = ex.getRequestURI().getPath();
        String rest = path.substring((BASE + "/calculations").length());
        String method = ex.getRequestMethod();

        if (rest.isEmpty() || "/".equals(rest)) {
            switch (method) {
                case "POST" -> create(ex);
                case "GET" -> list(ex);
                default -> send(ex, 405, error("method not allowed"));
            }
        } else if ("GET".equals(method)) {
            get(ex, rest.substring(1));
        } else {
            send(ex, 405, error("method not allowed"));
        }
    }

    private void create(HttpExchange ex) throws IOException {
        JsonNode body;
        try {
            body = JSON.readTree(ex.getRequestBody());
        } catch (JsonProcessingException e) {
            send(ex, 400, error("malformed JSON"));
            return;
        }
        if (body == null || !body.isObject()) {
            send(ex, 400, error("request body must be a JSON object"));
            return;
        }

        Calculator.Operation operation;
        try {
            operation = Calculator.Operation.valueOf(body.path("operation").asText("").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            send(ex, 422, error("operation must be one of add, subtract, multiply, divide"));
            return;
        }
        JsonNode numbersNode = body.path("numbers");
        if (!numbersNode.isArray() || numbersNode.isEmpty()) {
            send(ex, 422, error("numbers must be a non-empty array"));
            return;
        }
        List<Double> numbers = new ArrayList<>();
        for (JsonNode n : numbersNode) {
            if (!n.isNumber()) {
                send(ex, 422, error("numbers must contain numbers only"));
                return;
            }
            numbers.add(n.asDouble());
        }

        double result;
        try {
            result = Calculator.calculate(operation, numbers);
        } catch (IllegalArgumentException e) {
            send(ex, 422, error(e.getMessage()));
            return;
        }

        long id = nextId.getAndIncrement();
        ObjectNode created = JSON.createObjectNode();
        created.put("id", id);
        created.put("operation", operation.name().toLowerCase(Locale.ROOT));
        created.set("numbers", numbersNode);
        created.put("result", result);
        calculations.put(id, created);

        ex.getResponseHeaders().add("Location", BASE + "/calculations/" + id);
        send(ex, 201, created);
    }

    private void get(HttpExchange ex, String rawId) throws IOException {
        long id;
        try {
            id = Long.parseLong(rawId);
        } catch (NumberFormatException e) {
            send(ex, 404, error("calculation not found"));
            return;
        }
        ObjectNode found = calculations.get(id);
        if (found == null) {
            send(ex, 404, error("calculation not found"));
        } else {
            send(ex, 200, found);
        }
    }

    private void list(HttpExchange ex) throws IOException {
        int limit = 20;
        String query = ex.getRequestURI().getQuery();
        if (query != null && query.startsWith("limit=")) {
            try {
                limit = Math.max(1, Math.min(100, Integer.parseInt(query.substring(6))));
            } catch (NumberFormatException e) {
                send(ex, 422, error("limit must be a number between 1 and 100"));
                return;
            }
        }
        List<ObjectNode> newest = calculations.values().stream()
                .sorted(Comparator.comparingLong((ObjectNode n) -> n.get("id").asLong()).reversed())
                .limit(limit)
                .toList();
        send(ex, 200, JSON.valueToTree(newest));
    }

    // ---------------------------------------------------------------- helpers

    private void simulateLatency() {
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static ObjectNode error(String message) {
        return JSON.createObjectNode().put("error", message);
    }

    private static void send(HttpExchange ex, int status, JsonNode body) throws IOException {
        byte[] bytes = JSON.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
