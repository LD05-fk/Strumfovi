# Model podataka

## `monthly_reports`

Tablica čuva jedan izvještaj po kalendarskom mjesecu. `period_month` označava mjesec njegovim prvim danom, npr. `2026-12-01` za prosinac 2026.

| Stupac | Tip | Dopušta `NULL` | Zadano ili ograničenje |
| --- | --- | --- | --- |
| `id` | `uuid` | ne | Primarni ključ `pk_monthly_reports`. Aplikacija generira UUID v4. |
| `period_month` | `date` | ne | Jedinstveni indeks `ux_monthly_reports_period_month` i provjera `ck_monthly_reports_first_day`. |
| `new_artists` | `integer` | ne | Novi umjetnici u mjesecu. |
| `total_artists` | `integer` | ne | Ukupno umjetnika do kraja mjeseca. |
| `new_opportunities` | `integer` | ne | Nove prilike u mjesecu. |
| `total_opportunities` | `integer` | ne | Ukupno prilika do kraja mjeseca. |
| `new_applications` | `integer` | ne | Nove prijave u mjesecu. |
| `total_applications` | `integer` | ne | Ukupno prijava do kraja mjeseca. |
| `generated_at` | `timestamptz` | ne | `now()` ako upis ne zada vrijeme generiranja. |
| `generated_by` | `uuid` | da | Strani ključ `fk_monthly_reports_generated_by` na `users(id)`. `NULL` znači da je izvještaj generiran automatski. |

Jedinstveni indeks podržava dohvat od najnovijeg mjeseca i ažuriranje postojećeg izvještaja naredbom `ON CONFLICT (period_month) DO UPDATE`. Migracija stvara praznu tablicu, a rollback je briše. [Liquibase migracija](../backend/src/main/resources/db/changelog/changes/050-monthly-reports.yaml)
