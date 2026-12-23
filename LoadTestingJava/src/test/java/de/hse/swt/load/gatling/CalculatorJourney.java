package de.hse.swt.load.gatling;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.http.HttpProtocolBuilder;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.feed;
import static io.gatling.javaapi.core.CoreDsl.jmesPath;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * What one virtual user does, shared by the smoke, load and stress simulations.
 * Only the load profile (how many users arrive, and when) differs between them.
 */
final class CalculatorJourney {

    private CalculatorJourney() {
    }

    /** Base URL from -DbaseUrl=..., so the same simulation can target a laptop or staging. */
    static HttpProtocolBuilder protocol() {
        return http
                .baseUrl(System.getProperty("baseUrl", "http://localhost:8080"))
                .acceptHeader("application/json")
                .contentTypeHeader("application/json");
    }

    /** Test data: two random operands per iteration instead of the same request 10,000 times. */
    private static final Iterator<Map<String, Object>> NUMBERS = Stream.generate(() -> Map.<String, Object>of(
            "a", ThreadLocalRandom.current().nextInt(1, 1000),
            "b", ThreadLocalRandom.current().nextInt(1, 1000))).iterator();

    /** health -> create -> read back -> list, with think time like a real client. */
    static final ChainBuilder ONE_ITERATION = feed(NUMBERS)
            .exec(http("health")
                    .get("/api/v1/health")
                    .check(status().is(200)))
            .exec(http("create calculation")
                    .post("/api/v1/calculations")
                    .body(StringBody("{\"operation\":\"add\",\"numbers\":[#{a},#{b}]}"))
                    .check(status().is(201))
                    .check(jmesPath("id").saveAs("id")))
            .exec(http("get calculation")
                    .get("/api/v1/calculations/#{id}")
                    .check(status().is(200))
                    .check(jmesPath("result").exists()))
            .exec(http("list calculations")
                    .get("/api/v1/calculations?limit=10")
                    .check(status().is(200)))
            .pause(1, 3); // think time in seconds

    static ScenarioBuilder scenarioRepeating(String name, int iterations) {
        return scenario(name).repeat(iterations).on(ONE_ITERATION);
    }

    static ScenarioBuilder scenarioOnce(String name) {
        return scenario(name).exec(ONE_ITERATION);
    }

    /** Durations can be shortened for a demo: -DrampSeconds=10 -DholdSeconds=30 */
    static long seconds(String property, long labDefault) {
        return Long.getLong(property, labDefault);
    }
}
