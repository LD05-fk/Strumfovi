# Prijave na prilike

Sve putanje počinju s `/api/v1`. Predaja ([`POST /opportunities/{opportunityId}/applications`](#post-opportunitiesopportunityidapplications))
i dopuna ([`PUT /applications/{applicationId}`](#put-applicationsapplicationid)) provjeravaju
stavke prijave prema pravilima ispod.

## Stavka prijave

Tijelo predaje i dopune sadrži `items`, popis stavki oblika `ApplicationItemInput`:

```json
{ "requirementId": "uuid", "textValue": "…", "urlValue": null, "fileId": null, "artworkId": null }
```

Svaka stavka odgovara na jedan zahtjev prilike ([zahtjevi prijave](opportunities.md#get-opportunitiesopportunityidrequirements))
i ima točno jednu vrijednost. Stavke istog zahtjeva spremaju se redoslijedom kojim su poslane
(`position` je redni broj unutar zahtjeva).

## Pravila valjanosti prijave

Sve povrede vraćaju se odjednom u jednom odgovoru `400 VALIDATION_ERROR`; svaka je jedan zapis
u `details`. Polje `field` označava gdje je greška:

| `field` | Značenje |
| --- | --- |
| `items[i].<svojstvo>` | Greška u stavki s indeksom `i` (od 0) i njezinu svojstvu, npr. `items[2].fileId` |
| `requirements.<requirementId>` | Greška u broju stavki za zahtjev s tim ID-om |
| `items` | Greška koja se odnosi na cijelu prijavu |

```json
{ "error": { "code": "VALIDATION_ERROR", "message": "Prijava nije ispravna.", "details": [
  { "field": "items[1].fileId", "issue": "Datoteka nije pronađena." },
  { "field": "requirements.6f1c…", "issue": "„Motivacijsko pismo” je obavezno priložiti." }
] } }
```

**Po stavci (`items[i].…`):**

- `requirementId` je obavezan i mora biti zahtjev te prilike.
- Postavljena je točno jedna vrijednost, i to ona koja odgovara vrsti zahtjeva: `TEXT` → `textValue`, `LINK` → `urlValue`, `IMAGES` i `PDF` → `fileId`, `PORTFOLIO_WORKS` → `artworkId`. Nedostajuća vrijednost prijavljuje se na očekivanom svojstvu, a suvišna na svojem.
- `textValue`: nakon uklanjanja razmaka na rubovima od 1 do 5000 znakova.
- `urlValue`: potpuna adresa sa shemom `http` ili `https`, najviše 1024 znaka.
- `fileId`: datoteka postoji i pripada umjetniku, učitana je kao prilog prijave ([POST /files](files.md#post-files)), za `IMAGES` je `image/jpeg` ili `image/png`, a za `PDF` `application/pdf`. Ne smije biti priložena uz drugu prijavu (pri dopuni smije ostati uz istu) niti se ponoviti u istom tijelu.
- `artworkId`: djelo postoji, pripada umjetniku i administrator ga nije sakrio (javno i privatno djelo su jednako dopušteni). Isto djelo ne smije se ponoviti uz isti zahtjev.

**Po zahtjevu (`requirements.<requirementId>`):**

- Broj stavki zahtjeva najviše je `maxCount`.
- Obavezan zahtjev (`required = true`) ima barem jednu stavku; neobavezan smije ostati bez stavki.

**Cijela prijava (`items`):**

- Ukupan broj stavki s `fileId` najviše je `upload.application.maxFiles` iz postavki sustava (zadano 10).

## Usklađenost spremljene prijave

Kad organizator izmijeni zahtjeve, spremljena prijava ocjenjuje se prema novim zahtjevima.
Zahtjev nije zadovoljen ako je obavezan a nema stavku, ili ima više stavki od `maxCount`; prazne
stavke (obrisana datoteka ili djelo) ne broje se. Za nezadovoljene zahtjeve umjetnik dobiva poruku
na hrvatskom, najviše 2000 znakova, npr.:

> Organizator je izmijenio zahtjeve prijave. Dopunite prijavu: „Motivacijsko pismo” – nedostaje (priložite 1 do 1); „Portfolio slike” – priloženo 6, dopušteno najviše 4.

Ako je popis predug, završava s „… i još N stavki”.

## POST /opportunities/{opportunityId}/applications

Umjetnik predaje prijavu na priliku. Pristup: sesija s ulogom `ARTIST`.

Tijelo je `ApplicationInput`:

```json
{ "items": [
  { "requirementId": "a1d3…01", "fileId": "f0a1…01" },
  { "requirementId": "a1d3…02", "textValue": "Poštovani, prijavljujem se…" },
  { "requirementId": "a1d3…04", "artworkId": "c9e8…01" }
] }
```

`items` je obavezan i ima najviše 100 stavki ([oblik stavke](#stavka-prijave)). Prilika bez
zahtjeva prihvaća prazan popis `items`.

### Odgovor

`201 Created`, zaglavlje `Location: /api/v1/applications/{id}` i objekt `Application`:

```json
{
  "id": "5d2e…10",
  "status": "SUBMITTED",
  "statusMessage": null,
  "submittedAt": "2026-10-20T14:32:11Z",
  "decidedAt": null,
  "opportunity": { "id": "3f6c…10", "title": "Zimski salon", "status": "OPEN", "eventStart": null },
  "artist": { "id": "7b1e…33", "displayName": "Ivana Kovačić", "avatarUrl": null, "deleted": false },
  "items": [
    { "id": "e100…01", "requirementId": "a1d3…01", "textValue": null, "urlValue": null,
      "file": { "id": "f0a1…01", "originalName": "veduta.jpg", "contentType": "image/jpeg",
                "sizeBytes": 2483120, "url": "/api/v1/files/f0a1…01" },
      "artwork": null }
  ],
  "requirements": [
    { "id": "a1d3…01", "label": "Fotografije radova", "type": "IMAGES", "maxCount": 3, "required": true, "position": 0 }
  ],
  "missingRequirementIds": [],
  "history": [
    { "fromStatus": null, "toStatus": "SUBMITTED", "message": null, "changedAt": "2026-10-20T14:32:11Z", "bySystem": false }
  ]
}
```

- `items` su stavke redoslijedom slanja; `file` je `StoredFile`, a `artwork` puni zapis djela
  ([Artwork](artworks.md)); oba su `null` kad stavka nema takav prilog.
- `requirements` su trenutni zahtjevi prilike, a `missingRequirementIds` zahtjevi koje prijava
  trenutno ne zadovoljava ([usklađenost](#usklađenost-spremljene-prijave)); pri predaji je prazan.
- `artist.displayName` je „Obrisani korisnik” za obrisani račun.
- `history[].bySystem` je `true` kad je prijelaz napravio sustav.

### Greške

Provjere prilike i stavki izvode se redom `404` → `409 OPPORTUNITY_NOT_OPEN` → `409 DEADLINE_PASSED`
→ `409 ALREADY_APPLIED` → `400` za stavke; prva koja ne prođe određuje odgovor.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `FORBIDDEN` | uloga nije `ARTIST` |
| 403 | `USER_BLOCKED` | račun je blokiran |
| 400 | `VALIDATION_ERROR` | tijelo nema `items` ili ima više od 100 stavki |
| 404 | `NOT_FOUND` | prilika ne postoji ili nije javno vidljiva (u pripremi, skrivena, arhivirana, blokiran organizator) |
| 409 | `OPPORTUNITY_NOT_OPEN` | status prilike nije `OPEN` |
| 409 | `DEADLINE_PASSED` | prilika je `OPEN`, ali je `deadline ≤ now()` |
| 409 | `ALREADY_APPLIED` | umjetnik već ima prijavu na priliku u statusu različitom od `WITHDRAWN` |
| 400 | `VALIDATION_ERROR` | stavke ne zadovoljavaju [pravila valjanosti](#pravila-valjanosti-prijave) |

### Poslovna pravila

- Rok se provjerava pri svakoj predaji, neovisno o poslu automatskog zatvaranja.
- Jedna aktivna prijava po umjetniku i prilici (indeks `ux_app_active`). Predaja zaključava
  red prilike, pa od dvije istovremene predaje druga dobiva `409 ALREADY_APPLIED`.
- Nakon povlačenja umjetnik se smije ponovno prijaviti dok je prilika otvorena; stvara se nova
  prijava, a stara ostaje `WITHDRAWN`.
- U jednoj transakciji nastaju red `applications` (`status = SUBMITTED`, `submitted_at = now()`,
  `status_message = NULL`), redovi `application_items` i zapis `application_status_history`
  (`from_status = NULL`, `to_status = SUBMITTED`, `changed_by` = umjetnik). Priložene datoteke time
  postaju vezane uz prijavu, pa ih [čišćenje nevezanih priloga](files.md) više ne briše.

## GET /opportunities/{opportunityId}/applications

Straničeni popis prijava na priliku. Pristup: organizator-vlasnik prilike ili administrator.
Radi neovisno o statusu prilike te uključuje skrivene i arhivirane prilike.

Parametri upita:

| Parametar | Opis |
| --- | --- |
| `status` | Neobavezan; jedan ili više `ApplicationStatus` (`?status=SUBMITTED&status=NEEDS_INFO` ili `?status=SUBMITTED,NEEDS_INFO`). Bez njega vraćaju se svi statusi osim `WITHDRAWN`. |
| `sort` | `submittedAt` uzlazno ili `-submittedAt` silazno; zadano `-submittedAt`. |
| `page` | Stranica, od 1 (zadano 1). |
| `pageSize` | Veličina stranice, 1 do 100 (zadano 20). |

### Odgovor

`200 OK` i `ApplicationSummaryPage`, istog oblika kao [popis umjetnikovih prijava](#get-meapplications).
Polja sažetka uključuju `id`, `status`, `statusMessage`, `submittedAt`, `decidedAt`, `opportunity` i `artist`.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | nepoznat status, nedopušten `sort` ili neispravno straničenje |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | uloga nije `ORGANIZER` ili `ADMIN`, ili organizator nije vlasnik prilike |
| 404 | `NOT_FOUND` | prilika ne postoji |

### Poslovna pravila

- Filtar `status` podržava više vrijednosti; kad je poslan, vraćaju se samo navedeni statusi, uključujući `WITHDRAWN` samo ako je izričito zatražen.
- Organizator vidi isključivo prijave na vlastitu priliku; administrator može pregledati prijave svake postojeće prilike.
- Redoslijed po `submittedAt` ima `id` kao stabilni dodatni ključ.

## GET /me/applications

Popis prijava prijavljenog umjetnika. Pristup: sesija s ulogom `ARTIST`.

Parametri upita:

| Parametar | Opis |
| --- | --- |
| `status` | Neobavezan; jedan ili više `ApplicationStatus` (`?status=SUBMITTED&status=NEEDS_INFO` ili `?status=SUBMITTED,NEEDS_INFO`). Bez njega vraćaju se sve prijave, i `WITHDRAWN`. |
| `page` | Stranica, od 1 (zadano 1) |
| `pageSize` | Veličina stranice, 1 do 100 (zadano 20) |

### Odgovor

`200 OK` i `ApplicationSummaryPage`. Zadani i jedini redoslijed je od najnovije prijave prema
najstarijoj (`created_at DESC`, pa `id`); ponovna predaja nakon dopune ne mijenja mjesto prijave.

```json
{
  "data": [
    {
      "id": "5d2e…10",
      "status": "NEEDS_INFO",
      "statusMessage": "Organizator je izmijenio zahtjeve prijave. Dopunite prijavu: „Web stranica” – nedostaje (priložite 1 do 1).",
      "submittedAt": "2026-10-20T14:32:11Z",
      "decidedAt": null,
      "opportunity": { "id": "3f6c…10", "title": "Zimski salon", "status": "OPEN", "eventStart": null },
      "artist": { "id": "7b1e…33", "displayName": "Ivana Kovačić", "avatarUrl": null, "deleted": false }
    }
  ],
  "meta": { "page": 1, "pageSize": 20, "total": 1 }
}
```

`ApplicationSummary` ima ista polja kao [`Application`](#get-applicationsapplicationid) bez `items`, `requirements`,
`missingRequirementIds` i `history`.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | nepoznat `status`, `page < 1` ili `pageSize` izvan 1..100 |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | račun je blokiran |
| 403 | `FORBIDDEN` | uloga nije `ARTIST` (organizator i administrator) |

### Poslovna pravila

- Umjetnik vidi svoje prijave i kad je prilika skrivena, arhivirana ili u bilo kojem statusu.
- Prilika i umjetnik učitavaju se istim upitom za cijelu stranicu, neovisno o broju prijava.

## GET /applications/{applicationId}

Detalj prijave. Pristup: umjetnik čija je prijava, organizator kojem pripada prilika ili
administrator.

### Odgovor

`200 OK` i objekt `Application`:

```json
{
  "id": "5d2e…10",
  "status": "NEEDS_INFO",
  "statusMessage": "Dodajte poveznicu na web stranicu.",
  "submittedAt": "2026-10-20T14:32:11Z",
  "decidedAt": null,
  "opportunity": { "id": "3f6c…10", "title": "Zimski salon", "status": "OPEN", "eventStart": null },
  "artist": { "id": "7b1e…33", "displayName": "Ivana Kovačić", "avatarUrl": null, "deleted": false },
  "items": [
    { "id": "e100…01", "requirementId": "a1d3…01", "textValue": null, "urlValue": null, "file": null,
      "artwork": { "id": "c9e8…01", "artistId": "7b1e…33", "title": "Veduta", "year": 2024,
                   "technique": "Ulje na platnu", "dimensions": null, "description": null,
                   "visibility": "PRIVATE", "hiddenByAdmin": false,
                   "images": [ { "id": "b2c3…01", "file": { "id": "f0a1…01", "originalName": "veduta.jpg",
                     "contentType": "image/jpeg", "sizeBytes": 2483120, "url": "/api/v1/files/f0a1…01" },
                     "altText": null } ],
                   "createdAt": "2026-09-01T10:00:00Z" } },
    { "id": "e100…02", "requirementId": "a1d3…02", "textValue": "Poštovani, prijavljujem se…",
      "urlValue": null, "file": null, "artwork": null }
  ],
  "requirements": [
    { "id": "a1d3…01", "label": "Djela iz portfolija", "type": "PORTFOLIO_WORKS", "maxCount": 2, "required": true, "position": 0 },
    { "id": "a1d3…02", "label": "Motivacijsko pismo", "type": "TEXT", "maxCount": 1, "required": true, "position": 1 },
    { "id": "a1d3…03", "label": "Web stranica", "type": "LINK", "maxCount": 1, "required": true, "position": 2 }
  ],
  "missingRequirementIds": ["a1d3…03"],
  "history": [
    { "fromStatus": null, "toStatus": "SUBMITTED", "message": null, "changedAt": "2026-10-20T14:32:11Z", "bySystem": false },
    { "fromStatus": "SUBMITTED", "toStatus": "NEEDS_INFO", "message": "Dodajte poveznicu na web stranicu.",
      "changedAt": "2026-10-22T09:15:00Z", "bySystem": false }
  ]
}
```

- `items` su poredane po poretku zahtjeva (`requirements[].position`), a unutar zahtjeva po
  redoslijedu slanja. Priložena djela vide se i kad su privatna. Kad je priložena datoteka ili
  djelo obrisano, stavka ostaje s `file` i `artwork` jednakim `null`.
- `requirements` su trenutni zahtjevi prilike poredani po `position`.
- `missingRequirementIds` su zahtjevi koje prijava trenutno ne zadovoljava
  ([usklađenost](#usklađenost-spremljene-prijave)) dok je u statusu `SUBMITTED`, `UNDER_REVIEW`
  ili `NEEDS_INFO`; za `ACCEPTED`, `REJECTED` i `WITHDRAWN` popis je prazan.
- `history` je poredan po `changedAt` uzlazno. `bySystem` je `true` kad prijelaz nije napravio
  korisnik (npr. automatska promjena nakon izmjene zahtjeva). Poruke (zahtjev za dopunom, razlog
  odbijanja) vidljive su i umjetniku.
- `artist.displayName` je „Obrisani korisnik”, a `avatarUrl` `null` za obrisani račun.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | račun je blokiran |
| 403 | `FORBIDDEN` | prijava pripada drugom umjetniku ili prilici drugog organizatora |
| 404 | `NOT_FOUND` | prijava ne postoji ili `applicationId` nije UUID |

### Poslovna pravila

- Umjetnik vidi svoju prijavu i kad je prilika skrivena ili arhivirana.
- Zahtjev nema nuspojava.

## PUT /applications/{applicationId}

Umjetnik dopunjuje prijavu u statusu `NEEDS_INFO` i ponovno je predaje. Pristup: umjetnik čija je
prijava (CSRF).

Tijelo je `ApplicationInput` kao pri [predaji](#post-opportunitiesopportunityidapplications): cijeli
novi popis stavki, najviše 100, koji zamjenjuje sve dosadašnje stavke.

### Odgovor

`200 OK` i objekt [`Application`](#get-applicationsapplicationid) sa `status = SUBMITTED`,
`statusMessage = null`, novim `submittedAt`, novim stavkama i zadnjim zapisom povijesti
`{ "fromStatus": "NEEDS_INFO", "toStatus": "SUBMITTED", "message": null, "bySystem": false }`.

### Greške

Provjere se izvode redom `404` → `403` → `409` → `400` za stavke; prva koja ne prođe određuje odgovor.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | račun je blokiran |
| 403 | `FORBIDDEN` | uloga nije `ARTIST` ili prijava pripada drugom umjetniku |
| 400 | `VALIDATION_ERROR` | tijelo nema `items` ili ima više od 100 stavki |
| 404 | `NOT_FOUND` | prijava ne postoji ili `applicationId` nije UUID |
| 409 | `INVALID_STATUS_TRANSITION` | prijava nije u statusu `NEEDS_INFO` |
| 400 | `VALIDATION_ERROR` | stavke ne zadovoljavaju [pravila valjanosti](#pravila-valjanosti-prijave) prema trenutnim zahtjevima prilike |

### Poslovna pravila

- Dopuna nije ograničena statusom prilike ni rokom: organizator smije tražiti dopunu i nakon roka,
  pa umjetnik smije odgovoriti i kad je prilika `CLOSED` ili `SELECTION`.
- Datoteke već priložene uz ovu prijavu smiju se ponovno navesti; datoteka koja više nije navedena
  postaje nevezana i briše je [čišćenje nevezanih priloga](files.md).
- U jednoj transakciji brišu se stari redovi `application_items` i umeću novi, prijava dobiva
  `status = SUBMITTED`, `status_message = NULL` i `submitted_at = now()` (`created_at` se ne mijenja),
  a u `application_status_history` upisuje se `NEEDS_INFO → SUBMITTED` s `changed_by` = umjetnik.
  Neuspjela provjera ne mijenja ništa.
- Servis zaključava red prilike pa red prijave, istim redom kao izmjena zahtjeva, pa se dopuna i
  izmjena zahtjeva ne isprepliću.

## POST /applications/{applicationId}/withdraw

Umjetnik povlači svoju prijavu prije odluke. Pristup: umjetnik čija je prijava (CSRF). Bez tijela.

### Odgovor

`200 OK` i objekt [`Application`](#get-applicationsapplicationid) sa `status = WITHDRAWN`,
`statusMessage = null`, nepromijenjenim stavkama, praznim `missingRequirementIds` i zadnjim zapisom
povijesti `{ "fromStatus": "<prethodni>", "toStatus": "WITHDRAWN", "message": null, "bySystem": false }`.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | račun je blokiran |
| 403 | `FORBIDDEN` | uloga nije `ARTIST` ili prijava pripada drugom umjetniku |
| 404 | `NOT_FOUND` | prijava ne postoji ili `applicationId` nije UUID |
| 409 | `INVALID_STATUS_TRANSITION` | prijava je `ACCEPTED`, `REJECTED` ili `WITHDRAWN` |

### Poslovna pravila

- Povlačenje je dopušteno iz `SUBMITTED`, `UNDER_REVIEW` i `NEEDS_INFO`, u bilo kojem statusu prilike.
- Prijava dobiva `status = WITHDRAWN` i `status_message = NULL`, a u `application_status_history`
  upisuje se prijelaz s `changed_by` = umjetnik. Stavke i datoteke ostaju vezane uz prijavu.
- Povučena prijava ne brani novu: dok je prilika otvorena, umjetnik se smije ponovno prijaviti.

## POST /applications/{applicationId}/status

Organizator-vlasnik prilike mijenja status prijave. Pristup: sesija s ulogom `ORGANIZER`, vlasništvo nad
prilikom i CSRF token. Administrator, umjetnik i drugi organizator dobivaju `403 FORBIDDEN`.
Promjena je dopuštena i dok je prilika `OPEN`.

Tijelo je `ApplicationStatusChange`:

```json
{ "status": "NEEDS_INFO", "message": "Dodajte poveznicu na web stranicu." }
```

`status` je obavezan i može biti `UNDER_REVIEW`, `NEEDS_INFO`, `ACCEPTED` ili `REJECTED`.
`message` je neobavezan (može biti `null`) i ima najviše 2000 znakova. Obavezan je za `NEEDS_INFO`
i `REJECTED`; poruka prazna nakon uklanjanja rubnih razmaka nije dopuštena. Sve neprazne poruke
pohranjuju se trimane, a opcionalna prazna poruka kao `null`.

### Odgovor

`200 OK` i objekt [`Application`](#get-applicationsapplicationid) s novim statusom i `statusMessage`.
U `history` se dodaje prijelaz s organizatorom kao autorom (`bySystem = false`) i istom porukom
koja je vidljiva umjetniku. Za `ACCEPTED` i `REJECTED` postavlja se `decidedAt`.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | ciljni status nije dopušten u zahtjevu, poruka je dulja od 2000 znakova ili nedostaje/prazna je za `NEEDS_INFO` i `REJECTED`; za poruku je `field = "message"` |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | pozivatelj nije organizator-vlasnik prilike (uključujući administratora) |
| 404 | `NOT_FOUND` | prijava ne postoji |
| 409 | `INVALID_STATUS_TRANSITION` | prijelaz iz trenutačnog statusa nije dopušten, uključujući isti status |

### Dopušteni prijelazi

| Iz | U |
| --- | --- |
| `SUBMITTED` | `UNDER_REVIEW`, `NEEDS_INFO`, `ACCEPTED`, `REJECTED` |
| `UNDER_REVIEW` | `NEEDS_INFO`, `ACCEPTED`, `REJECTED` |
| `NEEDS_INFO` | `REJECTED` |
| `ACCEPTED`, `REJECTED`, `WITHDRAWN` | — |

Poruka je opcionalna za `UNDER_REVIEW` i `ACCEPTED`. Ako nije poslana, `status_message` postaje
`NULL`; prethodna poruka ne ostaje u statusu. Status, poruka, `updated_at`, `decided_at` (za
`ACCEPTED`/`REJECTED`) i zapis povijesti spremaju se u jednoj transakciji. Neuspjela provjera ne
mijenja prijavu niti povijest.
