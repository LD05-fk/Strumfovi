import subprocess
from datetime import datetime, timedelta, timezone
from uuid import uuid4
import pytest
from page_objects.my_opportunities_page import MyOpportunitiesPage

ORGANIZER = "organizator@artconnect.test"
ARTIST = "umjetnik@artconnect.test"


def _first(payload):
    items = payload["data"] if isinstance(payload, dict) else payload
    return next(item for item in items if item.get("active", True))


def _execute_database_sql(statement):
    try:
        subprocess.run(
            [
                "docker",
                "compose",
                "exec",
                "-T",
                "db",
                "sh",
                "-c",
                'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" "$POSTGRES_DB"',
            ],
            input=statement,
            text=True,
            capture_output=True,
            check=True,
            timeout=15,
        )
    except subprocess.CalledProcessError as error:
        stderr = error.stderr.strip() if error.stderr else "(nema stderr izlaza)"
        raise RuntimeError(
            f"SQL naredba nije uspjela (izlazni kod {error.returncode})."
            f"\nstderr:\n{stderr}"
        ) from error


@pytest.fixture
def opportunity_with_application(base_url, login_as):
    session = login_as(ORGANIZER)
    opportunity_id = None
    application_id = str(uuid4())
    title = f"E2E prijave {uuid4()}"
    try:
        types = session.get(f"{base_url}/api/v1/opportunity-types", timeout=10)
        types.raise_for_status()
        fields = session.get(
            f"{base_url}/api/v1/art-fields?pageSize=100", timeout=10)
        fields.raise_for_status()
        deadline = datetime.now(timezone.utc) + timedelta(days=30)
        created = session.post(
            f"{base_url}/api/v1/opportunities",
            json={
                "title": title,
                "description": "Prilika za E2E provjeru zaštite brisanja.",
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
        created.raise_for_status()
        opportunity_id = created.json()["id"]

        published = session.post(
            f"{base_url}/api/v1/opportunities/{opportunity_id}/status",
            json={"status": "OPEN"},
            timeout=10,
        )
        published.raise_for_status()

        _execute_database_sql(
            f"""
            DO $$
            DECLARE artist_id uuid;
            BEGIN
                SELECT id INTO artist_id FROM users WHERE email = '{ARTIST}';
                IF artist_id IS NULL THEN
                    RAISE EXCEPTION 'Seed artist {ARTIST} is missing';
                END IF;
                INSERT INTO applications (id, opportunity_id, artist_id, status)
                VALUES ('{application_id}'::uuid, '{opportunity_id}'::uuid, artist_id, 'SUBMITTED');
            END $$;
            """
        )
        yield {"id": opportunity_id, "title": title}
    finally:
        if opportunity_id is not None:
            _execute_database_sql(
                f"DELETE FROM applications WHERE id = '{application_id}'::uuid;"
            )
            deleted = session.delete(
                f"{base_url}/api/v1/opportunities/{opportunity_id}", timeout=10
            )
            if deleted.status_code != 404:
                deleted.raise_for_status()


def test_opp_04_delete_with_application_offers_archiving(
    driver, base_url, opportunity_with_application
):
    opportunity = opportunity_with_application
    page = MyOpportunitiesPage(driver, base_url).open()
    page.wait_for_opportunity(opportunity["title"])

    message = page.reject_delete_with_applications(opportunity["title"])
    assert message == (
        f"Prilika „{opportunity['title']}” ima prijave pa je nije moguće obrisati. "
        "Želite li je arhivirati?"
    )

    page.archive_after_rejected_delete()
    page.wait_for_opportunity_removed(opportunity["title"])
    page.open_archived_tab()
    archived = page.wait_for_opportunity(opportunity["title"])
    assert "Zatvorena" in archived.text
