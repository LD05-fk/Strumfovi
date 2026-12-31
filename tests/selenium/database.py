import subprocess


def execute_sql(statement):
    """Izvodi SQL u lokalnoj bazi iz docker-compose.yml i vraća ispisane retke."""
    try:
        result = subprocess.run(
            [
                "docker",
                "compose",
                "exec",
                "-T",
                "db",
                "sh",
                "-c",
                'psql -qtA -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" "$POSTGRES_DB"',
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
    return result.stdout.split()
