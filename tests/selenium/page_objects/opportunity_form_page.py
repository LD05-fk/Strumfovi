import json

from selenium.webdriver import ActionChains
from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from page_objects.base_page import BasePage


class OpportunityFormPage(BasePage):
    """Obrazac za stvaranje i uređivanje prilike."""

    path = "/organizer/opportunities/new"
    SAVE = (By.CSS_SELECTOR, 'form button[type="submit"]')
    REQUIREMENTS = (
        By.XPATH,
        "//section[@aria-labelledby='application-requirements-heading']",
    )
    ADD_REQUIREMENT = (By.XPATH, "//button[normalize-space()='Dodaj stavku']")
    MAP = (By.CSS_SELECTOR, '[role="region"][aria-label="Karta lokacije prilike"]')
    FIND_ON_MAP = (By.XPATH, "//button[normalize-space()='Pronađi na karti']")

    def open_edit(self, opportunity_id):
        return self.open_path(f"/organizer/opportunities/{opportunity_id}/edit")

    def field(self, label):
        label_element = self.wait_visible(
            (By.XPATH, f"//label[normalize-space()='{label}']")
        )
        field_id = label_element.get_attribute("for")
        if not field_id:
            raise AssertionError(f"Polje '{label}' nema povezanu oznaku.")
        return self.driver.find_element(By.ID, field_id)

    def fill(self, label, value):
        field = self.field(label)
        field.click()
        field.send_keys(Keys.CONTROL, "a")
        field.send_keys(value)

    def fill_required_opportunity_fields(self, title):
        self.fill("Naslov", title)
        self.fill("Opis", "Opis testne prilike za graditelj zahtjeva.")
        self.select_first_option("Vrsta prilike")
        self.select_first_option("Područja umjetnosti")
        self.set_deadline()
        self.select_location_type("Online")
        self.fill("Poveznica na online lokaciju", "https://example.org/e2e")

    def select_first_option(self, label):
        field = self.field(label)
        field.click()
        option = WebDriverWait(self.driver, 10).until(
            EC.visibility_of_element_located((By.CSS_SELECTOR, '[role="option"]'))
        )
        option.click()
        field.send_keys(Keys.ESCAPE)
        WebDriverWait(self.driver, 10).until(
            EC.invisibility_of_element_located((By.CSS_SELECTOR, '[role="option"]'))
        )

    def select_location_type(self, value):
        self.click(
            (
                By.XPATH,
                f"//label[normalize-space()='{value}']",
            )
        )

    def set_deadline(self):
        label = self.wait_visible(
            (By.XPATH, "//label[normalize-space()='Rok prijave']")
        )
        group = self.driver.find_element(
            By.CSS_SELECTOR,
            f'div[role="group"][aria-labelledby="{label.get_attribute("id")}"]',
        )
        for section_name, value in (
            ("Dan", "12"),
            ("Mjesec", "12"),
            ("Godina", "2099"),
            ("Sati", "10"),
            ("Minute", "30"),
        ):
            section = group.find_element(
                By.CSS_SELECTOR,
                f'[role="spinbutton"][aria-label="{section_name}"]',
            )
            section.click()
            section.send_keys(value)
        self.field("Opis").click()

    def click_map_to_set_marker(self):
        map_region = self.wait_visible(self.MAP)
        WebDriverWait(self.driver, 10).until(
            lambda driver: map_region.find_elements(
                By.CSS_SELECTOR, ".leaflet-container"
            )
        )
        ActionChains(self.driver).move_to_element(map_region).click().perform()
        WebDriverWait(self.driver, 10).until(
            EC.presence_of_element_located(
                (
                    By.CSS_SELECTOR,
                    ".leaflet-marker-icon[title='Pomična oznaka lokacije']",
                )
            )
        )

    def search_address(self):
        self.click(self.FIND_ON_MAP)

    def save(self):
        self.click(self.SAVE)

    def add_requirement(self):
        previous_count = len(self.requirement_labels())
        self.click(self.ADD_REQUIREMENT)
        WebDriverWait(self.driver, 10).until(
            lambda _: len(self.requirement_labels()) == previous_count + 1
        )

    def wait_for_requirements(self, expected):
        self.wait_visible(self.REQUIREMENTS)
        WebDriverWait(self.driver, 10).until(
            lambda _: self.requirement_labels() == expected
        )
        return self

    def requirement_labels(self):
        return [
            field.get_attribute("value")
            for field in self.driver.find_elements(
                By.XPATH,
                f"{self.REQUIREMENTS[1]}//input[starts-with(@id, 'requirement-') "
                "and contains(@id, '-label')]",
            )
        ]

    def set_requirement_label(self, index, label):
        field = self.wait_visible((By.ID, f"requirement-{index}-label"))
        field.click()
        field.send_keys(Keys.CONTROL, "a")
        field.send_keys(label)

    def requirement_label_error(self, index):
        field = self.wait_visible((By.ID, f"requirement-{index}-label"))
        WebDriverWait(self.driver, 10).until(
            lambda _: field.get_attribute("aria-invalid") == "true"
        )
        error_id = field.get_attribute("aria-describedby")
        if not error_id:
            raise AssertionError("Naziv stavke nema povezanu poruku greške.")
        return self.wait_visible((By.ID, error_id)).text

    def set_requirement_type(self, index, label):
        field_locator = (By.ID, f"requirement-{index}-type")
        self.click(field_locator)
        listbox_id = WebDriverWait(self.driver, 10).until(
            lambda driver: driver.find_element(*field_locator).get_attribute(
                "aria-controls"
            )
        )
        listbox = self.wait_visible((By.ID, listbox_id))
        option = WebDriverWait(self.driver, 10).until(
            lambda _: next(
                (
                    option
                    for option in listbox.find_elements(
                        By.CSS_SELECTOR, "[role='option']"
                    )
                    if option.is_displayed() and option.text.strip() == label
                ),
                False,
            )
        )
        option.click()
        WebDriverWait(self.driver, 10).until(
            lambda _: self.requirement_types()[index] == label
        )

    def requirement_types(self):
        return [
            self.wait_visible((By.ID, f"requirement-{index}-type")).text.strip()
            for index, _ in enumerate(self.requirement_labels())
        ]

    def requirement_count(self, index):
        group = self.wait_visible(
            (
                By.XPATH,
                f"//*[@role='group' and @aria-labelledby='requirement-{index}-count']",
            )
        )
        return int(
            group.find_element(
                By.XPATH, ".//*[@aria-live='polite']"
            ).text
        )

    def set_requirement_count(self, index, value):
        current = self.requirement_count(index)
        while current != value:
            step = "Povećaj" if current < value else "Smanji"
            button = self.requirement_count_button(index, step)
            if not button.is_enabled():
                raise AssertionError(
                    f"Gumb '{step}' je onemogućen prije broja {value}."
                )
            button.click()
            previous = current
            WebDriverWait(self.driver, 10).until(
                lambda _: self.requirement_count(index) != previous
            )
            current = self.requirement_count(index)

    def requirement_count_button(self, index, label):
        group = self.wait_visible(
            (
                By.XPATH,
                f"//*[@role='group' and @aria-labelledby='requirement-{index}-count']",
            )
        )
        return group.find_element(By.XPATH, f".//button[@aria-label='{label}']")

    def requirement_is_required(self, index):
        switches = self.driver.find_elements(
            *(
                By.XPATH,
                f"{self.REQUIREMENTS[1]}//input[@type='checkbox' "
                "and @aria-label='Obavezno']",
            )
        )
        return switches[index].is_selected()

    def set_requirement_required(self, index, required):
        switches = self.driver.find_elements(
            *(
                By.XPATH,
                f"{self.REQUIREMENTS[1]}//input[@type='checkbox' "
                "and @aria-label='Obavezno']",
            )
        )
        if switches[index].is_selected() != required:
            switches[index].send_keys(Keys.SPACE)

    def file_count_status(self):
        return self.wait_visible(
            (
                By.XPATH,
                f"{self.REQUIREMENTS[1]}//*[@role='status' "
                "and starts-with(normalize-space(), 'Datoteke:')]",
            )
        ).text

    def remove_requirement(self, index):
        buttons = self.driver.find_elements(
            By.XPATH,
            f"{self.REQUIREMENTS[1]}//button[@aria-label='Ukloni']",
        )
        buttons[index].click()

    def move_requirement_up_with_keyboard(self, index):
        buttons = self.driver.find_elements(
            By.XPATH,
            f"{self.REQUIREMENTS[1]}//button[@aria-label='Pomakni gore']",
        )
        buttons[index].send_keys(Keys.ENTER)

    def wait_for_alert(self, message):
        return self.wait_visible(
            (
                By.XPATH,
                f"//*[@role='alert' and normalize-space()='{message}']",
            )
        )

    def requirement_builder_is_visible(self):
        return bool(self.driver.find_elements(*self.REQUIREMENTS))

    def field_error(self, label):
        field = self.field(label)
        WebDriverWait(self.driver, 10).until(
            lambda driver: field.get_attribute("aria-invalid") == "true"
        )
        error_id = field.get_attribute("aria-describedby")
        if not error_id:
            raise AssertionError(f"Polje '{label}' nema povezanu poruku greške.")
        return self.wait_visible((By.ID, error_id)).text

    def clear_performance_log(self):
        self.driver.get_log("performance")

    def opportunity_save_was_requested(self):
        for entry in self.driver.get_log("performance"):
            message = json.loads(entry["message"])["message"]
            if message["method"] != "Network.requestWillBeSent":
                continue
            request = message["params"]["request"]
            if (
                request["method"] == "POST"
                and "/api/v1/opportunities" in request["url"]
            ):
                return True
        return False

    def wait_for_details(self):
        WebDriverWait(self.driver, 10).until(
            lambda driver: driver.current_url.rstrip("/").rsplit("/", 1)[-1]
            != "new"
        )

    def wait_for_saved(self, opportunity_id):
        self.wait_for_path(f"/opportunities/{opportunity_id}")
        return self
