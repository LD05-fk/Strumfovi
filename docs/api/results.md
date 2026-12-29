# Rezultati prilike

Rezultati su vezani uz priliku i mogu se objaviti jednom, a zatim ispravljati.
Objava rezultata ujedno završava priliku (`SELECTION` → `FINISHED`).

## PUT /opportunities/{opportunityId}/results

`PUT /api/v1/opportunities/{opportunityId}/results` objavljuje ili ispravlja
rezultate. Potrebni su valjana sesija, uloga `ORGANIZER`, vlasništvo prilike i
CSRF token (`X-XSRF-TOKEN`).

Prva objava dopuštena je samo u `SELECTION`; ispravak samo u `FINISHED`.
Prilika mora imati očekivano stanje rezultata: u `SELECTION` još ne smije
postojati zapis rezultata, a u `FINISHED` zapis mora postojati. Nedosljedno
stanje vraća `409 INVALID_STATUS_TRANSITION`, zapisuje upozorenje i ne mijenja
podatke.

### Zahtjev

```json
{
  "announcement": "Hvala svima na sudjelovanju.",
  "participants": [
    { "artistId": "a1b2c3d4-0001-4e5f-8a9b-000000000001", "rank": 1 },
    { "artistId": "a1b2c3d4-0001-4e5f-8a9b-000000000002", "rank": null }
  ]
}
```

| Polje | Ograničenje |
| --- | --- |
| `announcement` | Obavezna neprazna tekstualna vrijednost, 1–10000 znakova; samo razmaci nisu dopušteni |
| `participants` | Obavezan niz od 0 do 500 sudionika; prazan niz je dopušten |
| `participants[i].artistId` | Obavezan UUID; ne smije se ponavljati |
| `participants[i].rank` | Neobavezan ili `null`; ako je zadan, cijeli broj 1–3 i jedinstven u popisu |

Svaki navedeni umjetnik mora imati prijavu na tu priliku u statusu `ACCEPTED`
i korisnički račun koji nije obrisan. Sudionici ne moraju svi imati plasman.

### Uspjeh i pohrana

Uspjeh vraća `200 OK` i objekt `Results` opisan u
[GET /opportunities/{opportunityId}/results](#get-opportunitiesopportunityidresults).
Prva objava stvara rezultat i sudjelovanja te postavlja status prilike na
`FINISHED`. Ispravak zamjenjuje popis sudionika i plasmane te ažurira objavu i
`updatedAt`, ali čuva `publishedAt`. Sve promjene su jedna transakcija; događaj
`ResultsPublishedEvent` sadrži `opportunityId` i objavljuje se nakon commita.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Nevaljana objava, previše sudionika, nevaljan/ponovljen plasman ili ponovljen `artistId`; `details[].field` navodi točno polje |
| 401 | `UNAUTHENTICATED` | Nema valjane sesije |
| 403 | `FORBIDDEN` | Korisnik nije organizator ili nije vlasnik prilike; uključuje i nedostajući/nevaljani CSRF token |
| 403 | `ONBOARDING_REQUIRED` | Korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | Korisnički račun je blokiran |
| 404 | `NOT_FOUND` | Prilika ne postoji |
| 409 | `INVALID_STATUS_TRANSITION` | Status nije `SELECTION`/`FINISHED` ili zapis rezultata nije usklađen sa statusom |
| 409 | `PARTICIPANT_NOT_ACCEPTED` | Umjetnik nema prihvaćenu prijavu ili mu je račun obrisan; detalji navode `participants[i].artistId` |

Provjere valjanosti, statusa, prihvaćenih prijava i računa prethode izmjenama.
Svaka greška ostavlja rezultat, sudjelovanja i priliku nepromijenjenima.

## GET /opportunities/{opportunityId}/results

`GET /api/v1/opportunities/{opportunityId}/results` javno vraća objavljene
rezultate. Ako postoji sesija, vidljivost se provjerava istim pravilima kao
`GET /api/v1/opportunities/{opportunityId}`: vlasnik i administrator vide
priliku, javno vidljive prilike dostupne su svima, a arhiviranu priliku vidi
umjetnik koji se na nju prijavio. Skrivena ili inače nevidljiva prilika ne
otkriva rezultate.

Odgovor `200 OK`:

```json
{
  "opportunityId": "a1b2c3d4-0001-4e5f-8a9b-000000000001",
  "announcement": "Hvala svima na sudjelovanju.",
  "publishedAt": "2026-12-28T10:00:00Z",
  "updatedAt": "2026-12-28T10:00:00Z",
  "participants": [
    {
      "artist": {
        "id": "a1b2c3d4-0001-4e5f-8a9b-000000000002",
        "displayName": "Ana",
        "avatarUrl": null,
        "deleted": false
      },
      "rank": 1
    }
  ]
}
```

Sudionici su poredani po plasmanu uzlazno, nerangirani na kraju, pa po
`artist.displayName` prema hrvatskoj abecedi. Za obrisani račun vraćaju se `deleted = true`,
`displayName = "Obrisani korisnik"` i `avatarUrl = null`. Rezultat i sudionici
se dohvaćaju bez N+1 upita.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 404 | `NOT_FOUND` | Prilika ne postoji, nije vidljiva pozivatelju ili još nema objavljenih rezultata |
