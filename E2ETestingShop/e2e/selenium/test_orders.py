from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


def by_id(name):
    return (By.CSS_SELECTOR, f'[data-testid="{name}"]')


def test_a_student_pays_an_order(driver):
    wait = WebDriverWait(driver, 10)
    wait.until(EC.element_to_be_clickable(by_id("new-order-btn"))).click()
    wait.until(EC.text_to_be_present_in_element(by_id("order-list"), "OPEN"))

    driver.find_element(*by_id("add-item-input")).send_keys("Notebook")
    driver.find_element(*by_id("add-item-btn")).click()
    wait.until(EC.text_to_be_present_in_element(by_id("order-list"), "Notebook"))

    driver.find_element(*by_id("pay-btn")).click()
    wait.until(EC.text_to_be_present_in_element(by_id("order-list"), "PAID"))


def test_an_empty_order_cannot_be_paid(driver):
    wait = WebDriverWait(driver, 10)
    wait.until(EC.element_to_be_clickable(by_id("new-order-btn"))).click()
    wait.until(EC.text_to_be_present_in_element(by_id("order-list"), "OPEN"))

    driver.find_element(*by_id("pay-btn")).click()
    wait.until(EC.visibility_of_element_located(by_id("error-banner")))
