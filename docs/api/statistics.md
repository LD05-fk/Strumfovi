# Statistika organizatora

## GET /me/statistics

Vraća statistiku prilika prijavljenog organizatora. Pristup: sesija s ulogom `ORGANIZER`.
Odobrenje organizatora na čekanju (`organizer_approval = PENDING`) ne ograničava pristup.
Endpoint nema parametre ni straničenje.

### Odgovor

`200 OK` i objekt `OrganizerStatistics`:

```json
{
  "applicationsByArtField": [
    { "artField": { "id": "uuid", "code": "slikarstvo", "name": "Slikarstvo" }, "count": 12 }
  ],
  "acceptedArtists": 4,
  "applicationsByOpportunity": [
    { "opportunityId": "uuid", "title": "Ljetni salon", "count": 8 }
  ]
}
```

`artField` je `CatalogRef` (`id`, `code`, `name`); `count` i `acceptedArtists` su cijeli brojevi.
Organizator bez prilika ili prijava dobiva prazne nizove i `acceptedArtists: 0`.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | Nema valjane sesije |
| 403 | `FORBIDDEN` | Uloga nije `ORGANIZER` |
| 403 | `ONBOARDING_REQUIRED` | Korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | Račun je blokiran |

### Poslovna pravila

1. Sve tri metrike ograničene su na prilike organizatora iz trenutačne sesije; API ne prima ID organizatora.
2. Prijave u statusu `WITHDRAWN` ne ulaze ni u jednu metriku.
3. Pri brojanju područja, svaka nepovučena prijava broji se jednom za svako područje svoje prilike. Područja bez prijava izostavljaju se, a deaktivirana područja ostaju uključena ako su vezana uz priliku.
4. `acceptedArtists` broji različite umjetnike s barem jednom prihvaćenom prijavom; umjetnik prihvaćen na više prilika broji se jednom, a anonimizirani umjetnik ostaje uključen. `applicationsByOpportunity` sadrži sve prilike organizatora, uključujući arhivirane, one u pripremi i one bez prijava (`count: 0`). Područja se sortiraju po broju silazno, zatim po `position` i nazivu; prilike po broju silazno, zatim po `created_at` silazno.

### Koristi

- STAT-01-FE
