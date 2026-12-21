import re
from datetime import datetime, timedelta, timezone
from uuid import uuid4
import pytest
from page_objects.opportunity_detail_page import OpportunityDetailPage
from page_objects.opportunity_form_page import OpportunityFormPage


ORGANIZER = "organizator@artconnect.test"
SECOND_ORGANIZER = "organizator2@artconnect.test"
TYPE_LABELS = {
    "IMAGES": "Slike (JPG/PNG)",
    "PDF": "PDF dokument",
    "LINK": "Poveznica",
}
DEFAULT_REQUIREMENTS = [
    {
        "label": "Portfolio slike",
        "type": "IMAGES",
        "maxCount": 5,
        "required": True,
    },
    {
        "label": "Motivacijsko pismo",
        "type": "PDF",
        "maxCount": 1,
        "required": True,
    },
    {
        "label": "Video rada",
        "type": "LINK",
        "maxCount": 1,
        "required": False,
    },
]


def _first(payload):
    items = payload["data"] if isinstance(payload, dict) else payload
    return next(item for item in items if item.get("active", True))


@pytest.fixture
def requirement_opportunity(base_url, login_as):
    session = login_as(ORGANIZER)
    created_ids = []

    def _create(requirements=None, status="PREPARATION"):
        types = session.get(f"{base_url}/api/v1/opportunity-types", timeout=10)
        types.raise_for_status()
        fields = session.get(
            f"{base_url}/api/v1/art-fields?pageSize=100", timeout=10
        )
        fields.raise_for_status()
        title = f"E2E zahtjevi {uuid4()}"
        deadline = datetime.now(timezone.utc) + timedelta(days=30)
        response = session.post(
            f"{base_url}/api/v1/opportunities",
            json={
                "title": title,
                "description": "Prilika za E2E provjeru zahtjeva prijave.",
                "typeId": _first(types.json())["id"],
                "artFieldIds": [_first(fields.json())["id"]],
                "deadline": deadline.strftime("%Y-%m-%dT%H:%M:%SZ"),
                "location": {
                    "type": "ONLINE",
                    "onlineUrl": "https://example.org/e2e",
                },
            },
            timeout=10,
        )
        response.raise_for_status()
        opportunity_id = response.json()["id"]
        created_ids.append(opportunity_id)

        updated = session.put(
            f"{base_url}/api/v1/opportunities/{opportunity_id}/requirements",
            json={"items": requirements or []},
            timeout=10,
        )
        updated.raise_for_status()

        if status == "OPEN":
            published = session.post(
                f"{base_url}/api/v1/opportunities/{opportunity_id}/status",
                json={"status": "OPEN"},
                timeout=10,
            )
            published.raise_for_status()

        return {"id": opportunity_id, "title": title}

    try:
        yield _create
    finally:
        for opportunity_id in reversed(created_ids):
            deleted = session.delete(
                f"{base_url}/api/v1/opportunities/{opportunity_id}",
                timeout=10,
            )
            if deleted.status_code != 404:
                deleted.raise_for_status()


@pytest.fixture
def new_opportunity_owner(login_as, base_url):
    session = login_as(ORGANIZER)
    title = f"E2E graditelj {uuid4()}"
    try:
        yield title
    finally:
        response = session.get(
            f"{base_url}/api/v1/me/opportunities?pageSize=100", timeout=10
        )
        response.raise_for_status()
        for opportunity in response.json()["data"]:
            if opportunity["title"] == title:
                deleted = session.delete(
                    f"{base_url}/api/v1/opportunities/{opportunity['id']}",
                    timeout=10,
                )
                if deleted.status_code != 404:
                    deleted.raise_for_status()


def _edit(page, opportunity_id, requirement_labels):
    page.open_edit(opportunity_id)
    page.wait_for_requirements(requirement_labels)


def test_app_01_e2e_01_saves_and_reloads_requirements_in_order(
    driver, base_url, new_opportunity_owner
):
    form = OpportunityFormPage(driver, base_url).open()
    form.fill_required_opportunity_fields(new_opportunity_owner)

    for requirement in DEFAULT_REQUIREMENTS:
        form.add_requirement()
        index = len(form.requirement_labels()) - 1
        form.set_requirement_label(index, requirement["label"])
        form.set_requirement_type(index, TYPE_LABELS[requirement["type"]])
        form.set_requirement_count(index, requirement["maxCount"])
        form.set_requirement_required(index, requirement["required"])

    form.save()
    form.wait_for_details()
    match = re.search(r"/opportunities/([0-9a-f-]{36})$", driver.current_url)
    assert match, f"Očekivan je detalj prilike, dobiven URL: {driver.current_url}"

    form.open_edit(match.group(1))
    expected_labels = [item["label"] for item in DEFAULT_REQUIREMENTS]
    form.wait_for_requirements(expected_labels)
    driver.refresh()
    form.wait_for_requirements(expected_labels)
    assert form.requirement_types() == [
        TYPE_LABELS[item["type"]] for item in DEFAULT_REQUIREMENTS
    ]
    assert [form.requirement_count(i) for i in range(3)] == [5, 1, 1]
    assert [form.requirement_is_required(i) for i in range(3)] == [
        True,
        True,
        False,
    ]


def test_app_01_e2e_02_count_buttons_are_disabled_at_item_minimum_and_maximum(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity()
    form = OpportunityFormPage(driver, base_url)
    _edit(form, opportunity["id"], [])
    form.add_requirement()

    assert form.requirement_count(0) == 1
    assert form.requirement_count_button(0, "Smanji").is_enabled() is False
    form.set_requirement_count(0, 10)
    assert form.requirement_count(0) == 10
    assert form.requirement_count_button(0, "Povećaj").is_enabled() is False


def test_app_01_e2e_03_file_count_limit_disables_increment_at_ten(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity()
    form = OpportunityFormPage(driver, base_url)
    _edit(form, opportunity["id"], [])

    for label, requirement_type, count in (
        ("Portfolio slike", "IMAGES", 6),
        ("Motivacijsko pismo", "PDF", 4),
    ):
        form.add_requirement()
        index = len(form.requirement_labels()) - 1
        form.set_requirement_label(index, label)
        form.set_requirement_type(index, TYPE_LABELS[requirement_type])
        form.set_requirement_count(index, count)

    assert form.file_count_status() == "Datoteke: 10 / 10"
    assert form.requirement_count_button(1, "Povećaj").is_enabled() is False
    assert form.requirement_count(1) == 4


def test_app_01_e2e_04_keyboard_reorder_is_visible_on_public_detail(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity(
        requirements=DEFAULT_REQUIREMENTS,
        status="OPEN",
    )
    form = OpportunityFormPage(driver, base_url)
    _edit(
        form,
        opportunity["id"],
        [item["label"] for item in DEFAULT_REQUIREMENTS],
    )

    form.move_requirement_up_with_keyboard(2)
    form.wait_for_requirements(
        ["Portfolio slike", "Video rada", "Motivacijsko pismo"]
    )
    form.move_requirement_up_with_keyboard(1)
    expected = ["Video rada", "Portfolio slike", "Motivacijsko pismo"]
    form.wait_for_requirements(expected)
    form.save()
    form.wait_for_saved(opportunity["id"])

    driver.delete_all_cookies()
    detail = OpportunityDetailPage(driver, base_url).open_path(
        f"/opportunities/{opportunity['id']}"
    )
    detail.wait_for_requirement_labels(expected)


def test_app_01_e2e_05_removed_requirement_disappears_from_editor_and_detail(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity(
        requirements=DEFAULT_REQUIREMENTS,
        status="OPEN",
    )
    form = OpportunityFormPage(driver, base_url)
    _edit(
        form,
        opportunity["id"],
        [item["label"] for item in DEFAULT_REQUIREMENTS],
    )
    form.remove_requirement(1)
    expected = ["Portfolio slike", "Video rada"]
    form.wait_for_requirements(expected)
    form.save()
    form.wait_for_saved(opportunity["id"])

    form.open_edit(opportunity["id"])
    form.wait_for_requirements(expected)
    assert "Motivacijsko pismo" not in form.requirement_labels()

    driver.delete_all_cookies()
    detail = OpportunityDetailPage(driver, base_url).open_path(
        f"/opportunities/{opportunity['id']}"
    )
    detail.wait_for_requirement_labels(expected)
    assert "Motivacijsko pismo" not in detail.requirement_labels()


def test_app_01_e2e_06_empty_requirement_label_shows_error_without_saving(
    driver, base_url, new_opportunity_owner
):
    form = OpportunityFormPage(driver, base_url).open()
    form.fill_required_opportunity_fields(new_opportunity_owner)
    form.add_requirement()
    form.clear_performance_log()
    form.save()

    assert form.requirement_label_error(0) == "Naziv stavke je obavezan."
    assert not form.opportunity_save_was_requested()
    assert driver.current_url.endswith("/organizer/opportunities/new")


def test_app_01_e2e_07_public_detail_shows_required_and_optional_requirements(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity(
        requirements=DEFAULT_REQUIREMENTS,
        status="OPEN",
    )
    driver.delete_all_cookies()
    detail = OpportunityDetailPage(driver, base_url).open_path(
        f"/opportunities/{opportunity['id']}"
    )
    expected = [item["label"] for item in DEFAULT_REQUIREMENTS]
    detail.wait_for_requirement_labels(expected)

    assert detail.requirement_chip_count("Obavezno") == 2
    assert detail.requirement_chip_count("Neobavezno") == 1


def test_app_01_e2e_08_public_detail_explains_when_no_requirements_exist(
    driver, base_url, requirement_opportunity
):
    opportunity = requirement_opportunity(requirements=[], status="OPEN")
    driver.delete_all_cookies()
    detail = OpportunityDetailPage(driver, base_url).open_path(
        f"/opportunities/{opportunity['id']}"
    )

    assert detail.wait_for_empty_requirements()


@pytest.mark.parametrize(
    ("status", "message"),
    [
        # Backend skriva neobjavljenu tuđu priliku pa uređivač vidi 404.
        ("PREPARATION", "Prilika nije pronađena."),
        # Objavljena prilika je javna (GET vraća 200), pa uređivač mora sam
        # odbiti tuđu priliku porukom zabrane.
        pytest.param(
            "OPEN",
            "Nemate pristup ovoj prilici.",
            marks=pytest.mark.xfail(
                strict=True,
                reason="Uređivač ne provjerava vlasništvo objavljene prilike "
                "i drugom organizatoru prikazuje graditelj.",
            ),
        ),
    ],
)
def test_app_01_e2e_09_other_organizer_cannot_edit_or_see_requirement_builder(
    driver, base_url, login_as, requirement_opportunity, status, message
):
    opportunity = requirement_opportunity(
        requirements=DEFAULT_REQUIREMENTS,
        status=status,
    )
    login_as(SECOND_ORGANIZER)
    page = OpportunityFormPage(driver, base_url).open_edit(opportunity["id"])

    assert page.wait_for_alert(message).is_displayed()
    assert not page.requirement_builder_is_visible()
