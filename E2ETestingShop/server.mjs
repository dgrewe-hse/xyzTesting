// The app under test: a tiny shop with a REST API and one HTML page.
// Node.js only, no dependencies, data in memory. Port: PORT=8081 npm run dev
import { createServer } from "node:http";
import { readFile } from "node:fs/promises";

const PORT = process.env.PORT ?? 5173;
const TEST_ENDPOINTS = process.env.NODE_ENV !== "production";
const PAGE = new URL("./public/index.html", import.meta.url);

let orders = [];
let nextId = 1;

function send(res, status, body) {
  res.writeHead(status, { "Content-Type": "application/json" });
  res.end(JSON.stringify(body));
}

async function readJson(req) {
  let raw = "";
  for await (const chunk of req) raw += chunk;
  try {
    return JSON.parse(raw || "{}");
  } catch {
    return {};
  }
}

// Stands in for a real payment provider: always succeeds, but takes a moment,
// so a test that does not wait for the result fails.
function mockPayment() {
  return new Promise((resolve) => setTimeout(resolve, 300));
}

async function handle(req, res) {
  // Tools that wait for the server, such as start-server-and-test, ask with HEAD.
  const method = req.method === "HEAD" ? "GET" : req.method;
  const route = `${method} ${new URL(req.url, "http://localhost").pathname}`;

  if (route === "GET /") {
    res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
    return res.end(await readFile(PAGE));
  }
  if (route === "GET /api/v1/health") return send(res, 200, { status: "UP" });
  if (route === "GET /api/v1/orders") return send(res, 200, orders);
  if (route === "POST /api/v1/orders") {
    const order = { id: nextId++, status: "OPEN", items: [] };
    orders.push(order);
    return send(res, 201, order);
  }
  // Lets every E2E test start without leftover orders. Never offer this in production.
  if (route === "POST /api/v1/test/reset" && TEST_ENDPOINTS) {
    orders = [];
    return send(res, 200, {});
  }

  const match = route.match(/^POST \/api\/v1\/orders\/(\d+)\/(items|pay)$/);
  const order = match && orders.find((o) => o.id === Number(match[1]));
  if (!order) return send(res, 404, { error: "Not found" });

  if (match[2] === "items") {
    const { name } = await readJson(req);
    if (typeof name !== "string" || !name.trim()) {
      return send(res, 422, { error: "Item name is required" });
    }
    order.items.push(name.trim());
    return send(res, 201, order);
  }

  if (order.items.length === 0) return send(res, 422, { error: "Order is empty" });
  await mockPayment();
  order.status = "PAID";
  return send(res, 200, order);
}

createServer((req, res) => {
  handle(req, res).catch(() => send(res, 500, { error: "Internal error" }));
}).listen(PORT, () => console.log(`Campus Shop on http://localhost:${PORT}`));
