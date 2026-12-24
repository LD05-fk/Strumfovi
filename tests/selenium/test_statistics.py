from datetime import datetime, timedelta, timezone
from uuid import uuid4

import pytest
import requests
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from page_objects.statistics_page import StatisticsPage


ORGANIZER_A = "organizator@artconnect.test"
ORGANIZER_B = "organizator2@artconnect.test"
ARTIST_U = "umjetnik@artconnect.test"
ARTIST_V = "umjetnik2@artconnect.test"
ARTIST_W = "umjetnik3@artconnect.test"


def _first(payload, name=None):
    items = payload["data"] if isinstance(payload, dict) else payload
    if name:
        return next(item for item in items if item["name"] == name)
    return next(item for item in items if item.get("active", True))


def _json(response, description):
    assert response.status_code < 400, (
        f"{description}: očekivan uspješan odgovor, "
        f"dobiven {response.status_code}: {response.text}"
    )
    return response.json()

def _reset_statistics_fixture(base_url):
    response = requests.post(
        f"{base_url}/api/v1/dev/reset-statistics-fixture",
        timeout=10,
    )
    assert response.status_code == 200, (
        "Reset STAT-01 fixture nije uspio: "
        f"{response.status_code}: {response.text}"
    )

def _create_opportunity(session, base_url, title, field_names, publish=True):
    types = _json(
        session.get(f"{base_url}/api/v1/opportunity-types", timeout=10),
        "Dohvat tipova prilika",
    )
    fields = _json(
        session.get(f"{base_url}/api/v1/art-fields?pageSize=100", timeout=10),
        "Dohvat područja",
    )

    field_ids = [
        _first(fields, field_name)["id"]
        for field_name in field_names
    ]

    deadline = datetime.now(timezone.utc) + timedelta(days=30)
    opportunity = _json(
        session.post(
            f"{base_url}/api/v1/opportunities",
            json={
                "title": title,
                "description": "E2E podaci za statistiku organizatora.",
                "typeId": _first(types)["id"],
                "artFieldIds": field_ids,
                "deadline": deadline.strftime("%Y-%m-%dT%H:%M:%SZ"),
                "location": {
                    "type": "ONLINE",
                    "onlineUrl": "https://example.org/statistics",
                },
            },
            timeout=10,
        ),
        "Stvaranje prilike",
    )

    opportunity_id = opportunity["id"]
    _json(
        session.put(
            f"{base_url}/api/v1/opportunities/{opportunity_id}/requirements",
            json={"items": []},
            timeout=10,
        ),
        "Postavljanje zahtjeva",
    )
    if publish:
        published = _json(
            session.post(
                f"{base_url}/api/v1/opportunities/{opportunity_id}/status",
                json={"status": "OPEN"},
                timeout=10,
            ),
            "Objava prilike",
        )
        return published
    return opportunity


def _submit(session, base_url, opportunity_id):
    return _json(
        session.post(
            f"{base_url}/api/v1/opportunities/{opportunity_id}/applications",
            json={"items": []},
            timeout=10,
        ),
        "Predaja prijave",
    )


@pytest.fixture
def statistics_fixture(login_as, base_url):
    _reset_statistics_fixture(base_url)
    organizer_a = login_as(ORGANIZER_A)
    organizer_b = login_as(ORGANIZER_B)
    created_by_owner = {
        ORGANIZER_A: [organizer_a, []],
        ORGANIZER_B: [organizer_b, []],
    }

    suffix = uuid4()

    p1_title = f"E2E statistika P1 {suffix}"
    p2_title = f"E2E statistika P2 {suffix}"
    p3_title = f"E2E statistika P3 {suffix}"
    b_title = f"E2E statistika organizatora B {suffix}"

    p1 = _create_opportunity(
        organizer_a,
        base_url,
        p1_title,
        ["Slikarstvo", "Fotografija"],
    )
    p2 = _create_opportunity(
        organizer_a,
        base_url,
        p2_title,
        ["Skulptura"],
    )
    p3 = _create_opportunity(
        organizer_a,
        base_url,
        p3_title,
        ["Slikarstvo"],
        publish=False
    )
    created_by_owner[ORGANIZER_A][1].extend([p1["id"], p2["id"], p3["id"]])

    b_opportunity = _create_opportunity(
        organizer_b,
        base_url,
        b_title,
        ["Fotografija"],
    )
    created_by_owner[ORGANIZER_B][1].append(b_opportunity["id"])

    artist_u = login_as(ARTIST_U)
    accepted_p1 = _submit(artist_u, base_url, p1["id"])
    accepted_p2 = _submit(artist_u, base_url, p2["id"])

    artist_v = login_as(ARTIST_V)
    submitted_p1 = _submit(artist_v, base_url, p1["id"])
    rejected_b = _submit(artist_v, base_url, b_opportunity["id"])

    artist_w = login_as(ARTIST_W)
    withdrawn_p1 = _submit(artist_w, base_url, p1["id"])
    _json(
        artist_w.post(
            f"{base_url}/api/v1/applications/{withdrawn_p1['id']}/withdraw",
            timeout=10,
        ),
        "Povlačenje prijave",
    )
    submitted_b = _submit(artist_w, base_url, b_opportunity["id"])

    organizer_a = login_as(ORGANIZER_A)
    _json(
        organizer_a.post(
            f"{base_url}/api/v1/applications/{accepted_p1['id']}/status",
            json={"status": "ACCEPTED", "message": None},
            timeout=10,
        ),
        "Prihvaćanje prijave U na P1",
    )
    _json(
        organizer_a.post(
            f"{base_url}/api/v1/applications/{submitted_p1['id']}/status",
            json={"status": "ACCEPTED", "message": None},
            timeout=10,
        ),
        "Prihvaćanje prijave V na P1",
    )
    _json(
        organizer_a.post(
            f"{base_url}/api/v1/applications/{accepted_p2['id']}/status",
            json={"status": "ACCEPTED", "message": None},
            timeout=10,
        ),
        "Prihvaćanje prijave U na P2",
    )

    organizer_b = login_as(ORGANIZER_B)
    _json(
        organizer_b.post(
            f"{base_url}/api/v1/applications/{rejected_b['id']}/status",
            json={"status": "REJECTED", "message": "E2E odbijanje"},
            timeout=10,
        ),
        "Odbijanje prijave na prilici organizatora B",
    )

    yield {
        "p1": p1,
        "p2": p2,
        "p3": p3,
        "titles": {
            "p1": p1_title,
            "p2": p2_title,
            "p3": p3_title,
            "b": b_title,
        },
    }

    _reset_statistics_fixture(base_url)


def test_stat_01_e2e_tables_api_and_keyboard(
    driver,
    base_url,
    login_as,
    statistics_fixture,
):
    session = login_as(ORGANIZER_A)
    response = session.get(
        f"{base_url}/api/v1/me/statistics",
        timeout=10,
    )
    assert response.status_code == 200, (
        "STAT-01 API: očekivano 200, stvarno "
        f"{response.status_code}; {response.text}"
    )

    payload = response.json()

    fields = {
        row["artField"]["name"]: row["count"]
        for row in payload["applicationsByArtField"]
    }
    assert fields == {
        "Slikarstvo": 2,
        "Fotografija": 2,
        "Skulptura": 1,
    }, (
        "STAT-01 područja: očekivano "
        "{'Slikarstvo': 2, 'Fotografija': 2, 'Skulptura': 1}, "
        f"stvarno {fields}"
    )

    assert payload["acceptedArtists"] == 2, (
        "STAT-01 KPI: očekivano Prihvaćeni umjetnici=2, "
        f"stvarno {payload['acceptedArtists']}"
    )

    opportunities = {
        row["title"]: row["count"]
        for row in payload["applicationsByOpportunity"]
    }
    assert opportunities[statistics_fixture["titles"]["p1"]] == 2
    assert opportunities[statistics_fixture["titles"]["p2"]] == 1
    assert opportunities[statistics_fixture["titles"]["p3"]] == 0
    assert statistics_fixture["titles"]["b"] not in opportunities

    page = StatisticsPage(driver, base_url).open()
    page.wait_for_heading()

    art_field_table = page.table_text(page.ART_FIELD_TABLE)
    assert "Slikarstvo" in art_field_table
    assert "Fotografija" in art_field_table
    assert "Skulptura" in art_field_table

    opportunity_table = page.table_text(page.OPPORTUNITY_TABLE)
    assert statistics_fixture["titles"]["p1"] in opportunity_table
    assert statistics_fixture["titles"]["p2"] in opportunity_table
    assert statistics_fixture["titles"]["p3"] in opportunity_table
    assert statistics_fixture["titles"]["b"] not in opportunity_table

    accepted_card = page.accepted_artists()
    assert "2" in accepted_card, (
        "STAT-01 UI KPI: očekivano Prihvaćeni umjetnici=2, "
        f"stvarno {accepted_card}"
    )

    links = page.opportunity_links()
    focused_urls = page.tab_until_links_are_focused(links)
    actual_titles = [
        link.text
        for link in links
    ]
    assert len(focused_urls) == len(links), (
        f"Očekivani redoslijed tipkovničkog fokusa: {actual_titles}, "
        f"dostignute poveznice: {focused_urls}"
    )

    p1_link = next(
        link for link in links
        if link.text == statistics_fixture["titles"]["p1"]
    )
    p1_link.click()
    page.wait_for_path(
        f"/organizer/opportunities/{statistics_fixture['p1']['id']}/applications"
    )


def test_stat_01_empty_state_for_new_organizer(
    driver,
    base_url,
    onboarding_user,
):
    onboarding_user.post(
        f"{base_url}/api/v1/me/role",
        json={"role": "ORGANIZER"},
        timeout=10,
    ).raise_for_status()

    page = StatisticsPage(driver, base_url).open()
    page.wait_for_heading()

    WebDriverWait(driver, 10).until(
        EC.presence_of_element_located(
            (By.XPATH, "//*[contains(normalize-space(), 'Još nema prijava')]")
        )
    )

    new_opportunity = driver.find_element(
        By.XPATH,
        "//a[normalize-space()='Nova prilika']",
    )
    assert new_opportunity.get_attribute("href").endswith(
        "/organizer/opportunities/new"
    )
    new_opportunity.click()
    page.wait_for_path("/organizer/opportunities/new")


def test_stat_01_artist_forbidden_browser_and_api(
    driver,
    base_url,
    login_as,
):
    artist_session = login_as(ARTIST_U)

    page = StatisticsPage(driver, base_url).open()
    page.wait_visible(page.FORBIDDEN)

    response = artist_session.get(
        f"{base_url}/api/v1/me/statistics",
        timeout=10,
    )
    assert response.status_code == 403
    assert response.json()["error"]["code"] == "FORBIDDEN"

    anonymous = requests.Session()
    response = anonymous.get(
        f"{base_url}/api/v1/me/statistics",
        timeout=10,
    )
    assert response.status_code == 401
    assert response.json()["error"]["code"] == "UNAUTHENTICATED"