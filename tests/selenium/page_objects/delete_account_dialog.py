from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from page_objects.base_page import BasePage, DEFAULT_TIMEOUT
from page_objects.user_menu import UserMenu


class DeleteAccountDialog(BasePage):
    """Dijalog „Brisanje računa” iz korisničkog izbornika."""

    DIALOG = (
        By.XPATH,
        "//*[@role='dialog'][.//h2[normalize-space()='Brisanje računa']]",
    )
    CONFIRMATION = (By.CSS_SELECTOR, "[role='dialog'] input[name='confirmation']")
    SUBMIT = (By.CSS_SELECTOR, "[role='dialog'] button[type='submit']")
    CANCEL = (By.XPATH, "//*[@role='dialog']//button[normalize-space()='Odustani']")
    ERROR = (By.CSS_SELECTOR, "[role='dialog'] [role='alert']")
    SUCCESS = (
        By.XPATH,
        "//*[@role='status'][contains(., 'Vaš račun je obrisan.')]",
    )

    def open_from_menu(self):
        menu = UserMenu(self.driver, self.base_url)
        menu.open_menu()
        menu.click(menu.DELETE_ACCOUNT)
        self.wait_visible(self.DIALOG)
        return self

    def type_confirmation(self, text):
        self.wait_visible(self.CONFIRMATION).send_keys(text)
        return self

    def confirmation_value(self):
        return self.wait_visible(self.CONFIRMATION).get_attribute("value")

    def submit_is_enabled(self):
        return self.wait_visible(self.SUBMIT).is_enabled()

    def submit(self):
        self.click(self.SUBMIT)

    def cancel(self):
        self.click(self.CANCEL)
        WebDriverWait(self.driver, DEFAULT_TIMEOUT).until(
            EC.invisibility_of_element_located(self.DIALOG)
        )

    def error_message(self):
        return self.wait_visible(self.ERROR).text

    def wait_for_success(self):
        return self.wait_visible(self.SUCCESS)
