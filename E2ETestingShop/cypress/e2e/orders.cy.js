const byId = (id) => cy.get(`[data-testid="${id}"]`);

describe("orders", () => {
  beforeEach(() => {
    cy.request("POST", "/api/v1/test/reset");
    cy.visit("/");
  });

  it("a student pays an order", () => {
    byId("new-order-btn").click();
    byId("order-list").should("contain", "OPEN");

    byId("add-item-input").type("Notebook");
    byId("add-item-btn").click();
    byId("order-list").should("contain", "Notebook");

    byId("pay-btn").click();
    byId("order-list").should("contain", "PAID");
  });

  it("an empty order cannot be paid", () => {
    byId("new-order-btn").click();
    byId("order-list").should("contain", "OPEN");

    byId("pay-btn").click();
    byId("error-banner").should("be.visible");
  });
});
