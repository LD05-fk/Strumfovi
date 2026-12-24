from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from page_objects.base_page import BasePage


class StatisticsPage(BasePage):
    path = "/organizer/statistics"

    HEADING = (By.XPATH, "//h1[normalize-space()='Statistika']")
    ACCEPTED_CARD = (
        By.XPATH,
        "//*[.//text()[normalize-space()='Prihvaćeni umjetnici']][self::*]",
    )
    ART_FIELD_TABLE = (
        By.XPATH,
        "//table[.//caption[normalize-space()='Prijave po području umjetnosti']]",
    )
    OPPORTUNITY_TABLE = (
        By.XPATH,
        "//table[.//caption[normalize-space()='Prijave po prilici']]",
    )
    FORBIDDEN = (
        By.XPATH,
        "//p[normalize-space()='403']",
    )

    def wait_for_heading(self):
        return self.wait_visible(self.HEADING)

    def table_text(self, table_locator):
        table = self.wait_visible(table_locator)
        return table.text

    def opportunity_links(self):
        table = self.wait_visible(self.OPPORTUNITY_TABLE)
        return table.find_elements(By.CSS_SELECTOR, "tbody a[href]")

    def accepted_artists(self):
        card = self.wait_visible(self.ACCEPTED_CARD)
        return card.text

    def tab_until_links_are_focused(self, links):
        self.driver.execute_script(
            "document.body.setAttribute('tabindex', '-1'); document.body.focus();"
        )

        focused = []
        for _ in range(30):
            self.driver.switch_to.active_element.send_keys(Keys.TAB)
            active = self.driver.switch_to.active_element
            href = active.get_attribute("href")
            if href:
                focused.append(href)
                if len(focused) == len(links):
                    break
        return focused