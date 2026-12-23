package shop;

import static org.openqa.selenium.support.ui.ExpectedConditions.elementToBeClickable;
import static org.openqa.selenium.support.ui.ExpectedConditions.textToBePresentInElementLocated;
import static org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

class OrdersE2E {
    static final String BASE_URL = "http://localhost:5173";

    WebDriver driver;
    WebDriverWait wait;

    @BeforeEach
    void openShop() throws Exception {
        HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(BASE_URL + "/api/v1/test/reset"))
                        .POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.discarding());

        ChromeOptions options = new ChromeOptions();
        if (System.getenv("HEADED") == null) {
            options.addArguments("--headless=new");
        }
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        driver.get(BASE_URL);
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) driver.quit();
    }

    static By id(String name) {
        return By.cssSelector("[data-testid='" + name + "']");
    }

    @Test
    void aStudentPaysAnOrder() {
        wait.until(elementToBeClickable(id("new-order-btn"))).click();
        wait.until(textToBePresentInElementLocated(id("order-list"), "OPEN"));

        driver.findElement(id("add-item-input")).sendKeys("Notebook");
        driver.findElement(id("add-item-btn")).click();
        wait.until(textToBePresentInElementLocated(id("order-list"), "Notebook"));

        driver.findElement(id("pay-btn")).click();
        wait.until(textToBePresentInElementLocated(id("order-list"), "PAID"));
    }

    @Test
    void anEmptyOrderCannotBePaid() {
        wait.until(elementToBeClickable(id("new-order-btn"))).click();
        wait.until(textToBePresentInElementLocated(id("order-list"), "OPEN"));

        driver.findElement(id("pay-btn")).click();
        wait.until(visibilityOfElementLocated(id("error-banner")));
    }
}
