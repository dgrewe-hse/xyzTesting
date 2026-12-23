# LoadTestingJava: performance, load and stress tests with Gatling and Apache JMeter

A template for **Lab 10.4** of the Software Testing module. It contains:

- a small **Calculator REST API** (the system under test; JDK HTTP server, no database),
- **unit and functional API tests** with JUnit 6 (`mvn test`),
- the three Lab 10.4 profiles as **Gatling** simulations (Java DSL): smoke, load, stress,
- the same three profiles as one **Apache JMeter** test plan (`.jmx`), runnable from the CLI
  or through Maven,
- a GitHub Actions workflow that runs the smoke profile on every change
  (`.github/workflows/load-java.yml`).

Copy what you need into your own project: the simulations and the `.jmx` plan only need the
base URL and the endpoint paths changed.

> Use one tool for Lab 10.4, not both. This template shows both so you can compare them.

## Prerequisites

| | Version | Check |
|---|---|---|
| Java (JDK) | 17 or newer | `java -version` |
| Maven | 3.9 or newer | `mvn -v` |
| Apache JMeter (only for the CLI route) | 5.6.3 | `jmeter -v` |

## 1. Start the API

```bash
cd LoadTestingJava
mvn compile exec:java              # http://localhost:8080/api/v1
```

| Method | Path | Answer |
|---|---|---|
| `GET` | `/api/v1/health` | `200 {"status":"UP"}` |
| `POST` | `/api/v1/calculations` with `{"operation":"add","numbers":[1,2,3]}` | `201` + calculation, `400` malformed JSON, `422` invalid input |
| `GET` | `/api/v1/calculations?limit=10` | `200`, newest first; `422` if `limit` is not a number |
| `GET` | `/api/v1/calculations/{id}` | `200`, or `404` for an unknown id |

Any other HTTP method on these paths returns `405`.

Options (system properties): `-Dport=8081`, `-Dthreads=8` (worker threads) and `-DdelayMs=50`
(artificial latency per request). Use the last two to make the **knee** visible in a stress
test on a fast laptop.

Try it by hand first (Lecture 11: send it by hand before you automate it):

```bash
curl -s -X POST localhost:8080/api/v1/calculations \
  -H 'Content-Type: application/json' -d '{"operation":"add","numbers":[1,2,3]}'
```

## 2. Functional API tests first

```bash
mvn test
```

Two suites run: `CalculatorTest` checks the calculation rules without HTTP (parameterised
equivalence classes, division by zero, empty input), and `CalculatorApiTest` checks status code and
body of each endpoint. A load test on a wrong API only measures how fast it is wrong. The API tests
start the API on a free port, so they do not need step 1.

## 3. Gatling (code-based)

Simulations: `src/test/java/de/hse/swt/load/gatling/`

| File | Profile | Pass criterion (SLO) |
|---|---|---|
| `CalculatorJourney.java` | what one virtual user does: health → create → read back → list, think time 1–3 s | – |
| `SmokeSimulation.java` | 2 users × 5 iterations | 0 errors, max < 1 s |
| `LoadSimulation.java` | ramp to 50 concurrent users in 60 s, hold 5 min | p95 ≤ 2 s, errors < 1 % |
| `StressSimulation.java` | ramp 50 → 200 concurrent users over 10 min | none: find the knee in the report |

With the API running (step 1), in a second terminal:

```bash
mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.SmokeSimulation
mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.LoadSimulation
mvn gatling:test -Dgatling.simulationClass=de.hse.swt.load.gatling.StressSimulation
```

- Shorter demo runs: `-DrampSeconds=10 -DholdSeconds=30` (load) or `-DrampSeconds=60 -DtoUsers=100` (stress).
- Other user counts: `-Dusers=20` (load), `-DfromUsers=20 -DtoUsers=300` (stress).
- Another target: `-DbaseUrl=http://localhost:8081`.
- The build **fails** when an SLO fails, so a red load test can stop a pipeline.
- Report: `target/gatling/<simulation name in lower case>-<timestamp>/index.html`, e.g. `target/gatling/loadsimulation-20270113120501234/index.html` (the timestamp is UTC) (response-time percentiles over time, active users, requests per second).

How the Gatling DSL reads:

```java
setUp(CalculatorJourney.scenarioOnce("load")
        .injectClosed(                                   // closed model: N users in the system
                rampConcurrentUsers(0).to(50).during(Duration.ofSeconds(60)),
                constantConcurrentUsers(50).during(Duration.ofSeconds(300))))
        .protocols(CalculatorJourney.protocol())
        .slos(
                slo.requests().responseTime().percentile(95).lte(2000), // p95 <= 2 s
                slo.requests().errorRatio().lt(1));                     // errors < 1 %
```

`injectClosed` keeps a number of **concurrent users** constant ("50 users at the same time").
`injectOpen` controls the **arrival rate** instead (e.g. `constantUsersPerSec(10)`): use it when
your NFR talks about requests or users per second. Since Gatling 3.17, pass criteria are written
as `slos(...)`; older tutorials use `assertions(...)`.

## 4. Apache JMeter (GUI to build, CLI to run)

Plan: `src/test/jmeter/calculator.jmx`. It contains:

| Element | Purpose |
|---|---|
| HTTP Request Defaults | host, port and protocol from the properties `host`, `port`, `protocol` (defaults `localhost`, `8080`, `http`; e.g. `-Jport=8081`) |
| HTTP Header Manager | `Content-Type` and `Accept: application/json` |
| Thread Group | users = `${__P(users,2)}`, ramp-up = `${__P(rampup,1)}` s, duration = `${__P(duration,15)}` s |
| 4 HTTP samplers | health, create calculation (JSON body with random numbers), get calculation, list calculations |
| Response Assertions | expected status code per sampler; a wrong code counts as an error |
| JSON Extractor | stores `$.id` of the created calculation in `${id}` for the next request |
| Uniform Random Timer | think time 1–3 s once per iteration (child of the *health* sampler), like the `pause(1, 3)` in Gatling |
| View Results Tree (disabled) | for debugging in the GUI only |

### 4a. Build and debug in the GUI

```bash
jmeter                                 # bin/jmeter (macOS/Linux) or bin\jmeter.bat (Windows)
```

File → Open → `src/test/jmeter/calculator.jmx`. Enable the *View Results Tree* listener, run with
the green arrow and inspect requests and responses. Disable it again before a real run.
**Never measure in GUI mode**: the GUI itself eats CPU and distorts the numbers.

### 4b. Run headless from the CLI

```bash
# smoke
jmeter -n -t src/test/jmeter/calculator.jmx -Jusers=2 -Jrampup=1 -Jduration=15 \
       -l target/smoke.jtl -e -o target/smoke-report
# load (50 users, 60 s ramp-up, 5 min hold = 360 s)
jmeter -n -t src/test/jmeter/calculator.jmx -Jusers=50 -Jrampup=60 -Jduration=360 \
       -l target/load.jtl -e -o target/load-report
# stress (ramp to 200 users over 10 min)
jmeter -n -t src/test/jmeter/calculator.jmx -Jusers=200 -Jrampup=600 -Jduration=600 \
       -l target/stress.jtl -e -o target/stress-report
```

`-n` non-GUI, `-t` plan, `-J` property, `-l` raw results, `-e -o` HTML dashboard (the output
folder must be empty or not exist yet). Open `target/load-report/index.html`: *Statistics* has the 90th/95th/99th
percentiles, the error % and throughput per sampler.

JMeter's classic Thread Group ramps up and then holds; the *duration* includes the ramp-up.
The stress line above ramps from 0 to 200 users. The classic Thread Group cannot start at 50
like the Gatling `StressSimulation`; for a stepwise stress test (50 → 100 → 150 → 200) use several
runs or the *Concurrency Thread Group* from the JMeter Plugins Manager.

In the GUI, a time-based run needs two settings in the Thread Group: tick *Specify Thread lifetime*
(that is where *Duration* lives) and set *Loop Count* to *Infinite*. The template plan has both.

### 4c. Run through Maven (no JMeter installation needed)

```bash
mvn clean verify -Pjmeter                                        # smoke defaults
mvn clean verify -Pjmeter -Djmeter.users=50 -Djmeter.rampup=60 -Djmeter.duration=360
```

The `jmeter-maven-plugin` downloads JMeter 5.6.3, runs every `.jmx` in `src/test/jmeter/`, writes the
dashboard to `target/jmeter/reports/` and **fails the build when more than 1 % of the samples
failed**. Use `clean`, because JMeter refuses to write a report into a folder that already exists.

## 5. Gatling or JMeter?

| | Gatling | JMeter |
|---|---|---|
| Test is written as | code (Java/Kotlin/Scala DSL), versioned and reviewed like code | XML plan, built in a GUI |
| Load model | async, many virtual users per core | one thread per virtual user |
| Pass/fail | `slos(...)` in the simulation | assertions + error-rate threshold (Maven plugin) or a CI check on the `.jtl` |
| Report | HTML report per run | HTML dashboard (`-e -o`) |
| Fits | developers, CI pipelines | getting started, GUI users, many protocols and plugins |

Other tools for the same job: Locust (Python), k6 (JavaScript), Artillery, wrk. The exam asks for
the **condition** (performance, load, stress) and the **metrics** (p95, error rate), not the tool.

## 6. Make the numbers trustworthy

- **Smoke first.** If the smoke profile is red, do not start the load test.
- **Production-like environment.** Same database type, configuration and data volume as in production; not your IDE's debug mode.
- **Separate load generator and system under test** when you can. On one laptop both compete for the CPU. Write down that limitation in the report.
- **Realistic test data.** Varying input (the random operands here), enough distinct records, no single hot row.
- **No live external dependencies.** Load the mock or stub of your Lab 8 dependency, never a real payment, mail or LLM API.
- **Watch the server, not only the client.** CPU, memory, threads, DB connections (e.g. `jconsole`, or Prometheus + Grafana in a real setup) tell you *why* p95 went up.
- **Report percentiles, not averages**, and the error rate next to them.

## 7. CI

`.github/workflows/load-java.yml` runs on changes in this folder: JUnit API tests → start the
API → Gatling smoke → JMeter smoke → upload both HTML reports as an artifact. The full load
and stress runs are started by hand (*Actions → Load testing (Java) → Run workflow*), not on every
push.
