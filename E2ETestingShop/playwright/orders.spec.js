import { test, expect } from "@playwright/test";

test.beforeEach(async ({ page, request }) => {
  await request.post("/api/v1/test/reset");
  await page.goto("/");
});

test("a student pays an order", async ({ page }) => {
  await page.getByTestId("new-order-btn").click();
  await expect(page.getByTestId("order-list")).toContainText("OPEN");

  await page.getByTestId("add-item-input").fill("Notebook");
  await page.getByTestId("add-item-btn").click();
  await expect(page.getByTestId("order-list")).toContainText("Notebook");

  await page.getByTestId("pay-btn").click();
  await expect(page.getByTestId("order-list")).toContainText("PAID");
});

test("an empty order cannot be paid", async ({ page }) => {
  await page.getByTestId("new-order-btn").click();
  await expect(page.getByTestId("order-list")).toContainText("OPEN");

  await page.getByTestId("pay-btn").click();
  await expect(page.getByTestId("error-banner")).toBeVisible();
});
