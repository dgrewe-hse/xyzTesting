package de.hse.swt.load;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functional API tests: one request, one assertion on status AND body.
 * They prove the API is correct before anyone measures how fast it is.
 * A load test on a wrong API only measures how fast it is wrong.
 */
class CalculatorApiTest {

    private static CalculatorApi api;
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static String base;

    @BeforeAll
    static void startApi() throws IOException {
        api = new CalculatorApi(0);
        api.start(0, 4); // port 0 = any free port
        base = "http://localhost:" + api.port() + "/api/v1";
    }

    @AfterAll
    static void stopApi() {
        api.stop();
    }

    @Test
    void healthIsUp() throws Exception {
        HttpResponse<String> res = get("/health");
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"status\":\"UP\""));
    }

    @Test
    void createReturns201WithResult() throws Exception {
        HttpResponse<String> res = post("{\"operation\":\"add\",\"numbers\":[1,2,3]}");
        assertEquals(201, res.statusCode());
        assertTrue(res.body().contains("\"result\":6.0"), res.body());
        assertTrue(res.headers().firstValue("Location").orElse("").startsWith("/api/v1/calculations/"));
    }

    @Test
    void createdCalculationCanBeReadBack() throws Exception {
        String body = post("{\"operation\":\"multiply\",\"numbers\":[2,5]}").body();
        String id = body.replaceAll(".*\"id\":(\\d+).*", "$1");
        HttpResponse<String> res = get("/calculations/" + id);
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"result\":10.0"), res.body());
    }

    @Test
    void unknownOperationIs422() throws Exception {
        assertEquals(422, post("{\"operation\":\"power\",\"numbers\":[2,3]}").statusCode());
    }

    @Test
    void divisionByZeroIs422() throws Exception {
        assertEquals(422, post("{\"operation\":\"divide\",\"numbers\":[1,0]}").statusCode());
    }

    @Test
    void malformedJsonIs400() throws Exception {
        assertEquals(400, post("{not json").statusCode());
    }

    @Test
    void unknownIdIs404() throws Exception {
        assertEquals(404, get("/calculations/999999").statusCode());
    }

    private static HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + path)).GET().build();
        return CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String json) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/calculations"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
