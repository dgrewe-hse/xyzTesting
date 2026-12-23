package de.hse.swt.load.gatling;

import io.gatling.javaapi.core.Simulation;

import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;
import static io.gatling.javaapi.core.CoreDsl.slo;

/**
 * Smoke test (Lab 10.4): 2 virtual users, 5 iterations each.
 * Pass: no failed request and every response faster than 1 s.
 * Run this first. If smoke is red, do not start the load test.
 *
 * mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.SmokeSimulation
 */
public class SmokeSimulation extends Simulation {

    {
        setUp(CalculatorJourney.scenarioRepeating("smoke", 5)
                .injectOpen(atOnceUsers(2)))
                .protocols(CalculatorJourney.protocol())
                .slos(
                        slo.requests().errorCount().is(0),
                        slo.requests().responseTime().max().lt(1000));
    }
}
