package de.hse.swt.load.gatling;

import io.gatling.javaapi.core.Simulation;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.rampConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.slo;

/**
 * Stress test (Lab 10.4, breaking point): ramp from 50 to 200 concurrent users over 10 min.
 * There is no pass/fail here: you look for the knee in the HTML report, i.e. the number of
 * users at which p95 bends upward or the error rate crosses 5 %.
 *
 * The only SLO stops the run from reporting "green" when the API was down from the start.
 *
 * mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.StressSimulation
 * Make the knee visible on a laptop: start the API with -DdelayMs=50 -Dthreads=8
 */
public class StressSimulation extends Simulation {

    {
        setUp(CalculatorJourney.scenarioOnce("stress")
                .injectClosed(
                        rampConcurrentUsers(Integer.getInteger("fromUsers", 50))
                                .to(Integer.getInteger("toUsers", 200))
                                .during(Duration.ofSeconds(CalculatorJourney.seconds("rampSeconds", 600)))))
                .protocols(CalculatorJourney.protocol())
                .slos(slo.requests().successCount().gt(0));
    }
}
