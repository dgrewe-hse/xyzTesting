# E2ETestingShop: the same E2E tests in Playwright, Cypress and Selenium

A template for **Lab 11** (UI and end-to-end testing). It contains a tiny web shop and the same
two tests in four variants:

1. A student creates an order, adds an item, and pays: the list shows `PAID`.
2. An empty order cannot be paid: the error banner appears.

| Variant | Files |
|---|---|
| Playwright | `playwright.config.js`, `playwright/` (plus an accessibility check with axe-core) |
| Cypress | `cypress.config.js`, `cypress/e2e/` |
| Selenium with Python | `e2e/selenium/` |
| Selenium with Java | `selenium-java/` |

> Lab 11 asks for **one** tool. All four are here so you can compare them.

## 1. Start the shop

You need Node.js 22 or 24.

```bash
cd E2ETestingShop
npm install
npm run dev        # http://localhost:5173
```

Try it by hand first: *New order*, enter an item, *Add item*, *Pay*. `server.mjs` holds the REST
API, `public/index.html` the page. Payment is a mock, and the orders are kept in memory.

## 2. Run the tests

### Playwright

Starts the shop itself, or reuses the one that is already running.

```bash
npx playwright install chromium      # once
npm run test:e2e:playwright          # headless
npx playwright test --headed         # visible browser
npx playwright test --ui             # step through each action
```

### Cypress

Needs Google Chrome.

```bash
npm run test:e2e:cypress:ci          # starts the shop, runs headless, stops the shop
npm run test:e2e:cypress             # headless, shop already running
npm run test:e2e:cypress:open        # interactive, shop already running
```

If the Cypress app is missing after `npm install`, run `npx cypress install`.

### Selenium with Python

Needs Python 3.10+ and Google Chrome. Keep the shop running in another terminal.

```bash
python3 -m venv .venv
source .venv/bin/activate            # Windows: .venv\Scripts\activate
pip install -r e2e/selenium/requirements.txt
pytest e2e/selenium/ -v              # headless
HEADED=1 pytest e2e/selenium/ -v     # visible browser (PowerShell: $env:HEADED=1)
```

### Selenium with Java

Needs Java 17+, Maven, and Google Chrome. Keep the shop running in another terminal.

```bash
cd selenium-java
mvn test -Dtest=OrdersE2E            # headless
HEADED=1 mvn test -Dtest=OrdersE2E   # visible browser (PowerShell: $env:HEADED=1)
```

The class name does not end in `Test` on purpose: a plain `mvn test` skips it.

## 3. What to look at

- **`data-testid`** is the contract between page and test. No CSS classes, no XPath.
- **Waiting:** Playwright and Cypress wait by themselves. Selenium needs a `WebDriverWait` for
  every step that depends on a response.
- **Reset before every test:** each variant calls `POST /api/v1/test/reset`. Without it, an open
  order from the previous test satisfies "wait until the list shows OPEN" too early. The endpoint
  is switched off when `NODE_ENV=production`.

**Try it:** remove `order.status = "PAID";` from `server.mjs`, restart the shop, and run the tests.
Exactly the payment test must turn red.

## 4. CI

`.github/workflows/e2e-shop.yml` runs all four variants headless when something in this folder
changes. After a failure, the Playwright traces and Cypress screenshots are attached to the run.
Open a trace with `npx playwright show-trace <path to trace.zip>`.
