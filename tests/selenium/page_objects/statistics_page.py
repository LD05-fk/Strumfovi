from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys

from page_objects.base_page import BasePage


class StatisticsPage(BasePage):
    path = "/organizer/statistics"

    HEADING = (By.XPATH, "//h1[normalize-space()='Statistika']")
    ACCEPTED_CARD = (
        By.XPATH,
        "//*[@role='group' and @aria-label='Prihvaćeni umjetnici']",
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

    def table_counts(self, table_locator):
        """Vraća prikazane retke tablice kao {naziv: broj prijava}."""
        table = self.wait_visible(table_locator)
        return {
            row.find_element(By.CSS_SELECTOR, "th[scope='row']").text:
                int(row.find_element(By.TAG_NAME, "td").text)
            for row in table.find_elements(By.CSS_SELECTOR, "tbody tr")
        }

    def opportunity_links(self):
        table = self.wait_visible(self.OPPORTUNITY_TABLE)
        return table.find_elements(By.CSS_SELECTOR, "tbody a[href]")

    def open_opportunity(self, title):
        table = self.wait_visible(self.OPPORTUNITY_TABLE)
        table.find_element(By.LINK_TEXT, title).click()

    def accepted_artists(self):
        card = self.wait_visible(self.ACCEPTED_CARD)
        # Kartica redom prikazuje oznaku, vrijednost i pojašnjenje.
        return int(card.find_elements(By.TAG_NAME, "p")[1].text)

    def tab_through_opportunity_links(self):
        """Tabom prolazi stranicu i vraća naslove poveznica tablice redom kojim su fokusirane."""
        links = self.opportunity_links()
        self.driver.execute_script(
            "document.body.setAttribute('tabindex', '-1'); document.body.focus();"
        )

        focused = []
        # Prije tablice fokus prolazi zaglavlje; te se poveznice ne bilježe.
        for _ in range(len(links) + 30):
            self.driver.switch_to.active_element.send_keys(Keys.TAB)
            active = self.driver.switch_to.active_element
            if active in links:
                focused.append(active.text)
                if len(focused) == len(links):
                    break
        return focused
