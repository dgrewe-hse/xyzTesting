package de.hse.swt.load.gatling;

import io.gatling.javaapi.core.Simulation;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.constantConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.rampConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.slo;

/**
 * Load test (Lab 10.4, NFR validation): ramp to 50 concurrent users in 60 s, hold for 5 min.
 * Pass: p95 response time <= 2 s and error rate < 1 %. Gatling fails the build otherwise.
 *
 * Closed model: Gatling keeps exactly N users in the system; when one finishes its journey,
 * the next one starts. That matches an NFR phrased as "50 concurrent users".
 *
 * mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.LoadSimulation
 * Short demo: add -DrampSeconds=10 -DholdSeconds=30
 */
public class LoadSimulation extends Simulation {

    private static final int USERS = Integer.getInteger("users", 50);

    {
        setUp(CalculatorJourney.scenarioOnce("load")
                .injectClosed(
                        rampConcurrentUsers(0).to(USERS)
                                .during(Duration.ofSeconds(CalculatorJourney.seconds("rampSeconds", 60))),
                        constantConcurrentUsers(USERS)
                                .during(Duration.ofSeconds(CalculatorJourney.seconds("holdSeconds", 300)))))
                .protocols(CalculatorJourney.protocol())
                .slos(
                        slo.requests().responseTime().percentile(95).lte(2000), // p95 <= 2 s
                        slo.requests().errorRatio().lt(1));                     // errors < 1 %
    }
}
