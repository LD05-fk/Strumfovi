from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from page_objects.base_page import BasePage


class OpportunityDetailPage(BasePage):
    """Detalj prilike i njezina lokacija."""

    REQUIREMENTS_HEADING = (
        By.XPATH,
        "//h2[normalize-space()='Što treba priložiti']",
    )

    def wait_for_detail(self, opportunity_id):
        self.wait_for_path(f"/opportunities/{opportunity_id}")
        return self

    def wait_for_title(self, title):
        return self.wait_visible((By.XPATH, f"//h1[normalize-space()='{title}']"))

    def requirement_labels(self):
        heading = self.wait_visible(self.REQUIREMENTS_HEADING)
        container = heading.find_element(By.XPATH, "..")
        return [
            element.text
            for element in container.find_elements(By.XPATH, ".//h4")
        ]

    def wait_for_requirement_labels(self, expected):
        WebDriverWait(self.driver, 10).until(
            lambda _: self.requirement_labels() == expected
        )
        return self

    def requirement_chip_count(self, label):
        heading = self.wait_visible(self.REQUIREMENTS_HEADING)
        container = heading.find_element(By.XPATH, "..")
        return len(
            container.find_elements(
                By.XPATH,
                f".//li[.//*[normalize-space()='{label}']]",
            )
        )

    def wait_for_empty_requirements(self):
        heading = self.wait_visible(self.REQUIREMENTS_HEADING)
        container = heading.find_element(By.XPATH, "..")
        return WebDriverWait(self.driver, 10).until(
            lambda _: any(
                element.text == "Prijava ne zahtijeva priloge."
                for element in container.find_elements(By.XPATH, ".//*")
            )
        )

    def has_preparation_private_status(self):
        return self.wait_visible(
            (By.XPATH, "//*[normalize-space()='U pripremi – vidljivo samo vama']")
        ).is_displayed()

    def wait_for_not_found(self):
        message = "Prilika ne postoji ili nije dostupna"
        return self.wait_visible(
            (
                By.XPATH,
                f"//*[contains(normalize-space(text()), '{message}')]",
            )
        )

    def wait_for_location_marker(self, title):
        WebDriverWait(self.driver, 10).until(
            EC.visibility_of_element_located(
                (By.CSS_SELECTOR, '[role="region"][aria-label="Karta lokacije prilike"]')
            )
        )
        return WebDriverWait(self.driver, 10).until(
            EC.presence_of_element_located(
                (By.CSS_SELECTOR, f".leaflet-marker-icon[title='{title}']")
            )
        )
