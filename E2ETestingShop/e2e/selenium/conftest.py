import os
import urllib.request

import pytest
from selenium import webdriver

BASE_URL = os.environ.get("BASE_URL", "http://localhost:5173")


@pytest.fixture
def driver():
    urllib.request.urlopen(f"{BASE_URL}/api/v1/test/reset", data=b"")
    options = webdriver.ChromeOptions()
    if not os.environ.get("HEADED"):
        options.add_argument("--headless=new")
    options.add_argument("--window-size=1280,900")
    browser = webdriver.Chrome(options=options)
    browser.get(BASE_URL)
    yield browser
    browser.quit()
