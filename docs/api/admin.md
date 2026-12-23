# Administracija

## GET /api/v1/admin/users

Endpoint iz ADM-01-BE2 (#200) vraća stranični popis korisnika za
administratorsku stranicu i popis organizatora koji čekaju odobrenje.
Zahtijeva valjanu sesiju i ulogu `ADMIN`. Za ovaj GET nije potreban CSRF token.

- Pristup: samo `ADMIN`.
- `q`: neobavezan dio imena ili e-maila, najviše 100 znakova; pretraga ne razlikuje velika i mala slova. Znakovi `%` i `_` traže se doslovno.
- Izostavljen ili prazan `q` ne ograničava rezultate pretrage.
- `role`: `ARTIST`, `ORGANIZER` ili `ADMIN`.
- `status`: `INVITED`, `ONBOARDING`, `ACTIVE`, `BLOCKED` ili `DELETED`.
- `organizerApproval`: `PENDING` ili `APPROVED`.
- Svi zadani filtri vrijede istodobno. Bez filtra po statusu uključeni su i obrisani korisnici.
- `page`: najmanje 1, zadano 1. `pageSize`: 1–100, zadano 20.
- Redoslijed: `createdAt DESC`; kod jednakih datuma `id DESC` osigurava stabilan redoslijed stranica.
- `organizationName` dolazi iz `organizer_profiles`; korisnici bez profila ostaju u popisu s vrijednošću `null`.

Odgovor je postojeći `PageResponse<AdminUser>`: `{ data, meta: { page, pageSize, total } }`.
`AdminUser` sadrži `id`, `displayName`, `email`, `role`, `status`,
`organizerApproval`, `organizationName`, `createdAt` i `lastLoginAt`.
Vrijednosti `email`, `role`, `organizerApproval`, `organizationName` i
`lastLoginAt` mogu biti `null`, prema API ugovoru. Datumi koriste `OffsetDateTime`.

Primjer zahtjeva za organizatore koji čekaju odobrenje:

```http
GET /api/v1/admin/users?role=ORGANIZER&organizerApproval=PENDING&page=1&pageSize=20
```

Odgovor `200 OK` (`AdminUserPage`):

```json
{
  "data": [
    {
      "id": "8f1c2a4e-5b6d-4e7f-9a0b-1c2d3e4f5a6b",
      "displayName": "Marko Horvat",
      "email": "marko@example.test",
      "role": "ORGANIZER",
      "status": "ACTIVE",
      "organizerApproval": "PENDING",
      "organizationName": "Galerija",
      "createdAt": "2026-10-02T10:00:00Z",
      "lastLoginAt": null
    }
  ],
  "meta": { "page": 1, "pageSize": 20, "total": 1 }
}
```

`meta.total` broji sve rezultate koji odgovaraju filtrima, prije straničenja.
Ako nema rezultata ili je stranica iza kraja popisa, `data` je prazan niz.
Prazan rezultat je uspješan odgovor 200.

### Greške

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | `q` dulji od 100 znakova, nepoznata vrijednost enuma ili neispravno straničenje |
| 401 | `UNAUTHENTICATED` | nema valjane sesije, račun je obrisan ili sesija ima staru ulogu |
| 403 | `FORBIDDEN` | prijavljeni korisnik nema ulogu `ADMIN` |
| 403 | `USER_BLOCKED` | račun je blokiran |

Greške koriste zajedničku omotnicu. Primjer za `pageSize=101`:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Neki podaci nisu ispravni.",
    "details": [
      { "field": "pageSize", "issue": "Veličina stranice smije biti najviše 100." }
    ]
  }
}
```

### Izvedba

`AdminUserController` provjerava ulogu preko `@PreAuthorize` i validira
`AdminUserQueryParams`, koji nasljeđuje zajedničko straničenje.
`AdminUserService` unutar transakcije za čitanje dohvaća podatke iz
`AdminUserRepository` i koristi zajednički `AdminUserMapper` za pretvorbu u DTO.
Entiteti se ne vraćaju u API odgovoru. Upit koristi `LEFT JOIN` na profil
organizatora i zaseban upit za ukupan broj rezultata.

Upit koristi postojeće tablice. Indeks `ix_users_role_status` već postoji;
hoće li ga upit koristiti, ovisi o filtrima i planu izvršavanja PostgreSQL-a.
Nove migracije nisu potrebne.

### Validacija i sigurnosne provjere

Za neispravne parametre endpoint vraća `400 VALIDATION_ERROR` s detaljem
po polju, bez valjane sesije `401 UNAUTHENTICATED`, a korisniku bez
administratorske uloge `403 FORBIDDEN`.

Prije provjere administratorske uloge `OnboardingEnforcementFilter` vraća
`403 USER_BLOCKED` za blokirani račun te `401 UNAUTHENTICATED` za obrisan ili
nepostojeći račun ili sesiju sa starom ulogom. U tim slučajevima poništava
sesiju tog zahtjeva. Korisniku u statusu `ONBOARDING` vraća
`403 ONBOARDING_REQUIRED`.

## POST /api/v1/admin/users/{userId}/role

Administrator može promijeniti ulogu korisniku u statusu `ACTIVE` ili
`BLOCKED`; status računa ostaje nepromijenjen. Zahtjev traži sesiju s ulogom
`ADMIN` i CSRF token u kolačiću `XSRF-TOKEN` i zaglavlju `X-XSRF-TOKEN`.
Tijelo je:

```json
{ "role": "ARTIST" }
```

`role` mora biti `ARTIST`, `ORGANIZER` ili `ADMIN`. Odgovor `200 OK` je jedan
objekt `AdminUser` istog oblika kao u popisu korisnika.

Posljedice promjene primjenjuju se u istoj transakciji:

- Odlazak iz `ORGANIZER` zatvara sve njegove prilike u statusu `OPEN` i
  postavlja `organizer_approval` na `null`. Druge prilike i postojeći profil
  ostaju.
- Odlazak iz `ARTIST` mijenja prijave `SUBMITTED`, `UNDER_REVIEW` i
  `NEEDS_INFO` u `WITHDRAWN`. Za svaku se dodaje red povijesti s izvornim
  statusom, `to_status = WITHDRAWN`, `changed_by = null` i porukom
  „Prijava je povučena zbog promjene uloge korisnika.” Ostale prijave, profil,
  djela i izložbe ostaju.
- Pri ulasku u `ORGANIZER` odobrenje postaje `PENDING`; nedostajući
  `organizer_profiles` red stvara se prazan. Pri ulasku u `ARTIST` nedostajući
  `artist_profiles` red stvara se prazan. Postojeći profili se ne brišu.
- Vlastitu ulogu administrator smije promijeniti ako nakon toga ostaje barem
  jedan aktivan administrator.

Promjena ne poništava sesije odmah. Pri sljedećem API zahtjevu
`OnboardingEnforcementFilter` odbacuje sesiju čija se uloga razlikuje od
uloge u bazi, poništava je i vraća `401 UNAUTHENTICATED`; korisnik se zatim
prijavljuje ponovno.

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | nevaljani `userId`, tijelo ili vrijednost uloge |
| 401 | `UNAUTHENTICATED` | nema valjane sesije ili sesija sadrži staru ulogu |
| 403 | `FORBIDDEN` | prijavljeni korisnik nije administrator ili nedostaje CSRF token |
| 403 | `USER_BLOCKED` | račun administratora koji šalje zahtjev je blokiran |
| 404 | `NOT_FOUND` | traženi korisnik ne postoji |
| 409 | `SAME_ROLE` | korisnik već ima traženu ulogu |
| 409 | `LAST_ADMIN` | jedini aktivni administrator pokušava promijeniti svoju ulogu iz `ADMIN` |
| 409 | `INVALID_STATUS_TRANSITION` | korisnik nije u statusu `ACTIVE` ili `BLOCKED` |

### Provjera

`AdminUserServiceTest` provjerava prosljeđivanje filtara i pretvorbu straničenja.
`AdminUserIntegrationTest` na PostgreSQL-u 17 provjerava pretragu, kombinacije
filtara, mapiranje, stabilan redoslijed, straničenje, dopuštene `null` vrijednosti,
uključivanje obrisanih računa i HTTP odgovore 200/400/401/403.

Promjenu uloge pokrivaju `UserRoleChangeServiceTest` i
`UserRoleChangeIntegrationTest`, uključujući posljedice za prilike i prijave,
`SAME_ROLE`, `LAST_ADMIN`, staru sesiju i rollback neuspjele transakcije.

Pokretanje iz direktorija `backend` uz JDK 25 i dostupan Docker:

```sh
./mvnw -B verify
```

## POST /api/v1/admin/users/{userId}/block

Administrator može blokirati račun u statusu `ACTIVE` ili `ONBOARDING`.
Zahtjev je bez tijela i traži valjanu sesiju, ulogu `ADMIN` te CSRF token
u kolačiću `XSRF-TOKEN` i zaglavlju `X-XSRF-TOKEN`.
Odgovor je `200 OK` s jednim objektom `AdminUser` u statusu `BLOCKED`.

Sustav upisuje vrijeme blokade u `blocked_at` i osvježava `updated_at`.
Ako je korisnik organizator, njegove prilike u statusu `OPEN` prelaze u
`CLOSED` u istoj transakciji. Postojeći sigurnosni filter pri sljedećem
zaštićenom zahtjevu s njegovom sesijom dok traje blokada vraća `403 USER_BLOCKED` i poništava
tu sesiju. Sljedeći zahtjev s poništenom sesijom vraća `401 UNAUTHENTICATED`.
Sesija koja je još valjana i tijekom blokade nije poslala zaštićeni zahtjev može se nastaviti koristiti nakon odblokiranja.
Google prijava blokiranog korisnika završava preusmjeravanjem na `/?error=USER_BLOCKED`.

## POST /api/v1/admin/users/{userId}/unblock

Vrijede isti zahtjevi za pristup i CSRF token. Zahtjev je bez tijela.
Račun mora biti u statusu `BLOCKED`. Nakon odblokiranja prelazi u `ACTIVE`
ako ima ulogu ili u `ONBOARDING` ako je još treba odabrati. Sustav briše
`blocked_at` i osvježava `updated_at`. Zatvorene prilike ostaju u statusu
`CLOSED`. Odgovor je `200 OK` s ažuriranim objektom `AdminUser`.

### Greške blokiranja i odblokiranja

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | `userId` nije valjani UUID |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nema ulogu `ADMIN` ili nedostaje valjani CSRF token |
| 403 | `USER_BLOCKED` | račun koji šalje zahtjev je blokiran |
| 403 | `ONBOARDING_REQUIRED` | račun koji šalje zahtjev još mora odabrati ulogu |
| 404 | `NOT_FOUND` | traženi korisnik ne postoji |
| 409 | `CANNOT_BLOCK_SELF` | administrator je pokušao blokirati vlastiti račun |
| 409 | `INVALID_STATUS_TRANSITION` | trenutačni status računa ne dopušta traženu radnju |

## Skrivanje i vraćanje sadržaja

- `POST /api/v1/admin/opportunities/{opportunityId}/hide` i `…/restore`
- `POST /api/v1/admin/artworks/{artworkId}/hide` i `…/restore`

Rute traže ulogu `ADMIN` i CSRF token, nemaju tijelo i vraćaju `204`. Mijenjaju
samo `hidden_by_admin`, `hidden_at` i `updated_at`: status i prijave prilike te
vidljivost djela (`PUBLIC`/`PRIVATE`) ostaju isti. Ponovljeni poziv ne mijenja ništa.

Skriveni sadržaj vide samo vlasnik (s `hiddenByAdmin = true`) i administrator
(`VisibilityPolicy`). Prilika nestaje iz javne pretrage, a djelo i njegove slike
iz portfolija; njihov detalj ostalima vraća `404`.

Iznimke su postojeće prijave (`GET /api/v1/applications/{applicationId}`): umjetnik
i dalje vidi naslov i status skrivene prilike na koju se prijavio, a organizator
podatke djela priloženog prije skrivanja, ali ne može otvoriti njegove slike (`404`).

Greške: `400 VALIDATION_ERROR` (neispravan UUID), `401 UNAUTHENTICATED`,
`403 FORBIDDEN` (nije `ADMIN`), `404 NOT_FOUND` (prilika ili djelo ne postoji).

## Administracija šifrarnika

ADM-04-BE1 (#218) dodaje upravljanje područjima umjetnosti i vrstama prilika.
Sve rute zahtijevaju sesiju i ulogu `ADMIN`. POST, PUT i DELETE dodatno
zahtijevaju CSRF token u zaglavlju `X-XSRF-TOKEN`.

Iste operacije dostupne su na obje osnovne putanje:

- `/api/v1/admin/art-fields`
- `/api/v1/admin/opportunity-types`

| Metoda | Putanja | Uspješan odgovor |
| --- | --- | --- |
| GET | osnovna putanja | 200, `CatalogItemPage` |
| POST | osnovna putanja | 201, `CatalogItem` i zaglavlje `Location` |
| PUT | osnovna putanja + `/{itemId}` | 200, `CatalogItem` |
| DELETE | osnovna putanja + `/{itemId}` | 204, bez tijela |

`itemId` je UUID. GET vraća aktivne i neaktivne stavke, poredane po
`position ASC`, zatim `name ASC`. Koristi parametre `page` (najmanje 1,
zadano 1) i `pageSize` (1–100, zadano 20).
Odgovor je `{ data, meta: { page, pageSize, total } }`; prazna stranica
vraća 200 s praznim nizom `data`.

### Dodavanje i uređivanje

POST i PUT primaju sva četiri obavezna polja:

| Polje | Tip | Ograničenje |
| --- | --- | --- |
| code | string | 2–40 znakova, izraz `^[a-z0-9-]+$`, jedinstven u tom šifrarniku |
| name | string | 2–80 znakova, ne smije biti prazan ili sadržavati samo razmake, jedinstven u tom šifrarniku |
| active | boolean | `true` ili `false` |
| position | integer | 0–999 |

Bjeline na početku i kraju naziva `name` uklanjaju se metodom `strip()` prije
validacije, provjere duplikata i spremanja. Primjerice, `"Keramika "`
i `"Keramika"` smatraju se istim nazivom.

Decimalni unos za `position` vraća 400 `VALIDATION_ERROR`. Zajednička
Jackson postavka `accept-float-as-int: false` sprječava skraćivanje decimalnih
JSON brojeva pri čitanju cjelobrojnih polja.

Primjer POST zahtjeva na `/api/v1/admin/art-fields`:

```json
{ "code": "keramika", "name": "Keramika", "active": true, "position": 6 }
```

Odgovor 201 sadrži ista polja i generirani `id`. `Location` je
`/api/v1/admin/art-fields/{id}`. PUT prima isti oblik i može promijeniti
i šifru. Pri provjeri jedinstvenosti izuzima se stavka koja se uređuje.
Ista šifra ili naziv u drugom šifrarniku nisu duplikati.

### Deaktivacija i brisanje

PUT s `active: false` deaktivira stavku. Ona nestaje iz javnih
`GET /api/v1/art-fields` i `GET /api/v1/opportunity-types`, dok
postojeće veze u profilima i prilikama ostaju sačuvane. Ponovnim slanjem
`active: true` stavka se vraća u javni popis.

DELETE briše samo nekorištene stavke, bez obzira na njihovu aktivnost:

- Područje je korišteno ako postoji veza u `artist_profile_art_fields`
  ili `opportunity_art_fields`.
- Vrsta prilike je korištena ako postoji red u `opportunities` s tim `type_id`.

Korištenu stavku administrator može deaktivirati. Strani ključevi dodatno
štite od brisanja ako se veza stvori nakon provjere korištenja.

### Greške šifrarnika

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravna polja, UUID ili straničenje; detalji po polju |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | nema administratorske uloge ili nedostaje valjan CSRF token za promjenu |
| 404 | `NOT_FOUND` | stavka za PUT ili DELETE ne postoji |
| 409 | `DUPLICATE_CODE` | šifra ili naziv već postoji, uključujući neaktivne stavke |
| 409 | `IN_USE` | pokušaj brisanja korištene stavke |

Greške koriste istu omotnicu `ErrorResponse` kao ostali endpointi.
Provjera duplikata prethodi spremanju, a UNIQUE greška pri istovremenom
spremanju također se prevodi u `DUPLICATE_CODE`.

### Izvedba i provjera

Dva kontrolera koriste dvije instance zajedničkog `CatalogAdminService<T>`.
`CatalogEntry` sadrži zajednička polja entiteta; tablice ostaju odvojene.
Repozitoriji provjeravaju korištenje SQL upitima. Nema novih migracija.

`CatalogAdminServiceTest` provjerava zajedničku logiku i obradu UNIQUE/FK
grešaka. `CatalogAdminIntegrationTest` koristi PostgreSQL 17 i provjerava
oba skupa ruta, dozvole, CSRF, validaciju, duplikate, strane ključeve,
straničenje i očuvanje veza nakon deaktivacije.

Servisi za unos profila umjetnika i prilika te dohvat prilike još nisu
implementirani. Pri njihovoj implementaciji treba odbiti neaktivne stavke
pri novom unosu i omogućiti prikaz stavki koje postojeći zapisi već koriste.
Test deaktivacije zasad provjerava čitljivost postojećih veza SQL spajanjem;
provjera kroz endpoint prilike ostaje za integraciju s tim servisom.

## Postavke ograničenja uploada

`GET /api/v1/admin/settings` čita, a `PUT /api/v1/admin/settings` mijenja
ograničenja uploada u `system_settings`. Oba endpointa traže valjanu sesiju i
ulogu `ADMIN`. PUT dodatno traži CSRF token u kolačiću `XSRF-TOKEN` i zaglavlju
`X-XSRF-TOKEN`. GET ne traži CSRF token.

Oba endpointa vraćaju `200 OK` i objekt `UploadLimits`:

| Polje | Ograničenje | Zadana vrijednost |
| --- | --- | --- |
| `artworkMaxImageBytes` | 102400–52428800 bajtova | 5242880 (5 MiB) |
| `artworkMaxImages` | 1–10 slika po djelu | 3 |
| `applicationMaxImageBytes` | 102400–52428800 bajtova | 5242880 (5 MiB) |
| `applicationMaxPdfBytes` | 102400–52428800 bajtova | 10485760 (10 MiB) |
| `applicationMaxFiles` | 1–30 datoteka po prijavi | 10 |

PUT prima svih pet cjelobrojnih polja, primjerice:

```json
{
  "artworkMaxImageBytes": 5242880,
  "artworkMaxImages": 3,
  "applicationMaxImageBytes": 5242880,
  "applicationMaxPdfBytes": 10485760,
  "applicationMaxFiles": 10
}
```

Sve se vrijednosti spremaju zajedno u jednoj transakciji. Postavke se odmah
primjenjuju: javni `GET /api/v1/settings/public` vraća nove vrijednosti, a
validacija novih uploada koristi ažurirane limite. Svaka vrijednost izvan
granica vraća `400 VALIDATION_ERROR` s detaljem za odgovarajuće polje; zapis
se ne mijenja.

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | PUT s neispravnim ili izostavljenim poljem; detalji po polju |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nema ulogu `ADMIN` ili nedostaje valjani CSRF token za PUT |
