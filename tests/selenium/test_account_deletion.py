from datetime import datetime, timedelta, timezone
from pathlib import Path
from uuid import uuid4

import pytest
import requests

from database import execute_sql
from page_objects.delete_account_dialog import DeleteAccountDialog
from page_objects.home_page import HomePage
from page_objects.opportunity_applications_page import OpportunityApplicationsPage
from page_objects.user_menu import UserMenu

ARTIST = "umjetnik@artconnect.test"
ORGANIZER = "organizator@artconnect.test"
ADMIN = "admin@artconnect.test"
NEW_USER = "novi@artconnect.test"

# Brisanje uklanja ove podatke iz retka korisnika; vrijednosti su iz dev seeda.
SEED_IDENTITY = {
    ARTIST: ("dev-artist-1", "Testni Umjetnik"),
    ORGANIZER: ("dev-organizer-1", "Testni Organizator"),
    ADMIN: ("dev-admin-1", "Testni Administrator"),
    NEW_USER: ("dev-onboarding-1", "Novi Korisnik"),
}
DELETED_NAME = "Obrisani korisnik"
LAST_ADMIN_MESSAGE = (
    "Vi ste jedini aktivni administrator. "
    "Prije brisanja dodijelite ulogu administratora drugom korisniku."
)


def _json(response):
    assert response.ok, (
        f"{response.request.method} {response.url}: "
        f"{response.status_code} {response.text}"
    )
    return response.json()


def _api_session(base_url, email):
    """API prijava koja ne mijenja korisnika prijavljenog u pregledniku."""
    session = requests.Session()
    _json(session.post(
        f"{base_url}/api/v1/dev/login-as", json={"email": email}, timeout=10
    ))
    csrf = _json(session.get(f"{base_url}/api/v1/auth/csrf", timeout=10))
    session.headers["X-XSRF-TOKEN"] = csrf["token"]
    return session


def _read_content(session, api, user):
    """Sadržaj koji brisanje računa uklanja, u obliku u kojem ga API ponovno prima."""
    if user["role"] == "ORGANIZER":
        profile = _json(session.get(f"{api}/me/organizer-profile", timeout=10))
        return {"organizationName": profile["organizationName"]}
    if user["role"] != "ARTIST":
        return None

    profile = _json(session.get(f"{api}/me/artist-profile", timeout=10))
    public = _json(session.get(f"{api}/artists/{user['id']}", timeout=10))
    artworks = _json(session.get(
        f"{api}/artists/{user['id']}/artworks?pageSize=100", timeout=10
    ))
    return {
        "profile": {
            "biography": profile["biography"],
            "artistStatement": profile["artistStatement"],
            "artFieldIds": [field["id"] for field in profile["artFields"]],
            "links": [
                {"label": link["label"], "url": link["url"]}
                for link in profile["links"]
            ],
        },
        "exhibitions": [
            {key: exhibition[key] for key in ("title", "year", "place")}
            for exhibition in public["pastExhibitions"]
        ],
        # Popis počinje najnovijim djelom, a vraćamo ih redom kojim su nastala.
        "artworks": [
            {
                key: artwork[key]
                for key in (
                    "title", "year", "technique", "dimensions",
                    "description", "visibility",
                )
            }
            for artwork in reversed(artworks["data"])
        ],
    }


def _restore_account(base_url, email, user, content):
    google_sub, display_name = SEED_IDENTITY[email]
    # Uloga ostaje u retku i nakon brisanja; korisnik bez uloge vraća se u onboarding.
    restored = execute_sql(f"""
        UPDATE users
        SET email = '{email}', google_sub = '{google_sub}',
            display_name = '{display_name}', deleted_at = NULL,
            status = CASE WHEN role IS NULL THEN 'ONBOARDING' ELSE 'ACTIVE' END
        WHERE id = '{user["id"]}' AND status = 'DELETED'
        RETURNING id;
    """)
    if not restored or content is None:
        return

    api = f"{base_url}/api/v1"
    with _api_session(base_url, email) as session:
        if user["role"] == "ORGANIZER":
            _json(session.put(f"{api}/me/organizer-profile", json=content, timeout=10))
            return
        _json(session.put(
            f"{api}/me/artist-profile", json=content["profile"], timeout=10
        ))
        for exhibition in content["exhibitions"]:
            _json(session.post(f"{api}/past-exhibitions", json=exhibition, timeout=10))
        for artwork in content["artworks"]:
            _json(session.post(f"{api}/artworks", json=artwork, timeout=10))


@pytest.fixture
def disposable_account(login_as, base_url):
    """Prijavljuje dev korisnika čiji račun test smije obrisati i nakon testa ga vraća."""
    accounts = []

    def _login(email):
        session = login_as(email)
        user = _json(session.get(f"{base_url}/api/v1/me", timeout=10))
        content = _read_content(session, f"{base_url}/api/v1", user)
        accounts.append((email, user, content))
        return session, user

    yield _login
    for email, user, content in accounts:
        _restore_account(base_url, email, user, content)


@pytest.fixture
def open_opportunity(base_url):
    """Otvorena prilika dev organizatora, stvorena kroz API."""
    api = f"{base_url}/api/v1"
    opportunity_id = None
    with _api_session(base_url, ORGANIZER) as session:
        types = _json(session.get(f"{api}/opportunity-types", timeout=10))
        fields = _json(session.get(f"{api}/art-fields?pageSize=100", timeout=10))
        types = types["data"] if isinstance(types, dict) else types
        deadline = datetime.now(timezone.utc) + timedelta(days=30)
        try:
            opportunity_id = _json(session.post(f"{api}/opportunities", json={
                "title": f"E2E brisanje računa {uuid4()}",
                "description": "Prilika za E2E provjeru brisanja računa.",
                "typeId": next(item["id"] for item in types if item.get("active", True)),
                "artFieldIds": [fields["data"][0]["id"]],
                "deadline": deadline.strftime("%Y-%m-%dT%H:%M:%SZ"),
                "location": {
                    "type": "ONLINE", "onlineUrl": "https://example.org/e2e",
                },
            }, timeout=10))["id"]
            yield _json(session.post(
                f"{api}/opportunities/{opportunity_id}/status",
                json={"status": "OPEN"},
                timeout=10,
            ))
        finally:
            # API ne dopušta brisanje prilike s prijavama, a organizator je možda obrisan.
            if opportunity_id is not None:
                execute_sql(
                    "DELETE FROM applications "
                    f"WHERE opportunity_id = '{opportunity_id}';"
                    f"DELETE FROM opportunities WHERE id = '{opportunity_id}';"
                )


@pytest.fixture
def artist_with_content(disposable_account, open_opportunity, base_url):
    """Umjetnik s javnim djelom, slikom i prijavom na otvorenu priliku."""
    api = f"{base_url}/api/v1"
    session, user = disposable_account(ARTIST)
    artwork = _json(session.post(f"{api}/artworks", json={
        "title": f"E2E brisanje računa {uuid4()}",
        "year": 2024,
        "technique": "Akril",
        "dimensions": None,
        "description": None,
        "visibility": "PUBLIC",
    }, timeout=10))
    try:
        image_path = Path(__file__).parent / "fixtures" / "art.jpg"
        with image_path.open("rb") as image:
            uploaded = _json(session.post(
                f"{api}/artworks/{artwork['id']}/images",
                files={"file": ("art.jpg", image, "image/jpeg")},
                data={"altText": "E2E slika"},
                timeout=10,
            ))
        application = _json(session.post(
            f"{api}/opportunities/{open_opportunity['id']}/applications",
            json={"items": []},
            timeout=10,
        ))
        yield {
            "id": user["id"],
            "file_id": uploaded["file"]["id"],
            "application_id": application["id"],
            "opportunity_id": open_opportunity["id"],
        }
    finally:
        # Ako je račun obrisan, djelo je nestalo s njim, a sesija više ne vrijedi.
        response = session.delete(f"{api}/artworks/{artwork['id']}", timeout=10)
        if response.status_code not in (401, 403, 404):
            response.raise_for_status()


@pytest.fixture
def only_active_admin():
    """Privremeno blokira ostale administratore, npr. stvarni račun u lokalnoj bazi."""
    blocked = execute_sql(f"""
        UPDATE users SET status = 'BLOCKED', blocked_at = now()
        WHERE role = 'ADMIN' AND status = 'ACTIVE' AND email <> '{ADMIN}'
        RETURNING id;
    """)
    yield
    if blocked:
        ids = ", ".join(f"'{user_id}'" for user_id in blocked)
        execute_sql(
            "UPDATE users SET status = 'ACTIVE', blocked_at = NULL "
            f"WHERE id IN ({ids});"
        )


def _delete_through_dialog(driver, base_url):
    """Briše prijavljenog korisnika i provjerava da završi kao posjetitelj na početnoj."""
    dialog = DeleteAccountDialog(driver, base_url).open_from_menu()
    dialog.type_confirmation("OBRISI").submit()
    dialog.wait_for_success()
    dialog.wait_for_path("/")
    home = HomePage(driver, base_url)
    home.wait_visible(home.LOGIN_BUTTON)
    assert not driver.find_elements(*UserMenu.MENU_BUTTON)
    assert home.me_status() == 401


def test_auth_04_lowercase_confirmation_keeps_submit_disabled(
    driver, base_url, disposable_account
):
    disposable_account(ARTIST)
    dialog = DeleteAccountDialog(driver, base_url).open_from_menu()

    dialog.type_confirmation("obrisi")

    assert dialog.confirmation_value() == "obrisi"
    assert not dialog.submit_is_enabled()


def test_auth_04_cancel_keeps_user_signed_in(driver, base_url, disposable_account):
    disposable_account(ARTIST)
    dialog = DeleteAccountDialog(driver, base_url).open_from_menu()
    dialog.type_confirmation("OBRISI")

    dialog.cancel()

    assert HomePage(driver, base_url).me_status() == 200
    UserMenu(driver, base_url).open_menu()


def test_auth_04_artist_deletion_removes_content_and_anonymizes_application(
    driver, base_url, login_as, artist_with_content
):
    api = f"{base_url}/api/v1"
    artist_url = f"{api}/artists/{artist_with_content['id']}"
    file_url = f"{api}/files/{artist_with_content['file_id']}"
    # Bez ovoga bi 404 nakon brisanja mogao značiti i pogrešno pripremljene podatke.
    assert requests.get(artist_url, timeout=10).status_code == 200
    assert requests.get(file_url, timeout=10).status_code == 200

    _delete_through_dialog(driver, base_url)

    assert requests.get(artist_url, timeout=10).status_code == 404
    assert requests.get(file_url, timeout=10).status_code == 404

    organizer = login_as(ORGANIZER)
    opportunity_id = artist_with_content["opportunity_id"]
    applications = _json(organizer.get(
        f"{api}/opportunities/{opportunity_id}/applications", timeout=10
    ))["data"]
    assert [
        (item["id"], item["artist"]["displayName"], item["artist"]["deleted"])
        for item in applications
    ] == [(artist_with_content["application_id"], DELETED_NAME, True)]
    page = OpportunityApplicationsPage(driver, base_url).open_for(opportunity_id)
    assert page.artist_names() == [DELETED_NAME]


def test_auth_04_organizer_deletion_closes_open_opportunity(
    driver, base_url, open_opportunity, disposable_account
):
    assert open_opportunity["status"] == "OPEN"
    disposable_account(ORGANIZER)

    _delete_through_dialog(driver, base_url)

    opportunity = _json(requests.get(
        f"{base_url}/api/v1/opportunities/{open_opportunity['id']}", timeout=10
    ))
    assert opportunity["status"] == "CLOSED"
    assert opportunity["organizer"]["displayName"] == DELETED_NAME


def test_auth_04_last_admin_cannot_delete_account(
    driver, base_url, only_active_admin, disposable_account
):
    disposable_account(ADMIN)
    dialog = DeleteAccountDialog(driver, base_url).open_from_menu()

    dialog.type_confirmation("OBRISI").submit()

    assert dialog.error_message() == LAST_ADMIN_MESSAGE
    assert HomePage(driver, base_url).me_status() == 200


def test_auth_04_onboarding_user_deletion_signs_out(
    driver, base_url, reset_dev_user, disposable_account
):
    reset_dev_user()
    _, user = disposable_account(NEW_USER)
    assert user["status"] == "ONBOARDING"

    _delete_through_dialog(driver, base_url)


def test_auth_04_deleted_user_cannot_use_dev_login(base_url, disposable_account):
    session, _ = disposable_account(ARTIST)
    deleted = session.delete(
        f"{base_url}/api/v1/me", headers={"X-Confirm-Delete": "OBRISI"}, timeout=10
    )
    assert deleted.status_code == 204

    response = requests.post(
        f"{base_url}/api/v1/dev/login-as", json={"email": ARTIST}, timeout=10
    )

    assert response.status_code == 404
    assert response.json()["error"]["code"] == "NOT_FOUND"
