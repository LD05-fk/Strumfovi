from selenium.webdriver.common.by import By

from page_objects.base_page import BasePage


class OpportunityApplicationsPage(BasePage):
    """Organizatorov popis prijava na jednu priliku."""

    TABLE = (By.CSS_SELECTOR, "main table")

    def open_for(self, opportunity_id):
        return self.open_path(f"/organizer/opportunities/{opportunity_id}/applications")

    def artist_names(self):
        table = self.wait_visible(self.TABLE)
        return [
            cell.text
            for cell in table.find_elements(By.CSS_SELECTOR, "tbody th[scope='row']")
        ]
