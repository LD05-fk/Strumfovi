# Prilike

Ovaj dokument opisuje stvaranje, uređivanje i promjenu statusa prilike, zahtjeve
prijave te geokodiranje adrese.

## POST /opportunities

`POST /api/v1/opportunities` stvara privatni nacrt. Pristup ima prijavljeni,
aktivni korisnik s ulogom `ORGANIZER`, uključujući organizatora na čekanju
(`organizerApproval = PENDING`). Potrebni su sesijski kolačić i CSRF token:
vrijednost kolačića `XSRF-TOKEN` šalje se u zaglavlju `X-XSRF-TOKEN`.

### Podaci zahtjeva

| Polje | Obavezno | Ograničenje |
| --- | --- | --- |
| `title` | da | 3–200 znakova |
| `description` | da | 1–10000 znakova |
| `typeId` | da | UUID postojeće aktivne vrste prilike |
| `artFieldIds` | da | 1–10 UUID-ova postojećih aktivnih područja, bez duplikata |
| `deadline` | da | ISO-8601 datum i vrijeme s pomakom, strogo nakon sadašnjeg trenutka |
| `criteria` | ne | tekst do 5000 znakova ili `null` |
| `prize` | ne | tekst do 2000 znakova ili `null` |
| `location` | da | objekt opisan u nastavku |
| `eventStart` | ne | datum i vrijeme s pomakom ili `null` |
| `eventEnd` | ne | samo uz `eventStart`, ne prije njega; jednak trenutak je dopušten |

Datumi događanja nisu obavezni ni za jednu vrstu prilike. Datumi s različitim
pomacima uspoređuju se kao stvarni trenuci. Tekstovi se obrezuju prije provjera;
prazni `criteria` i `prize` spremaju se kao `null`.

| Polje lokacije | Ograničenje |
| --- | --- |
| `type` | obavezno: `PHYSICAL` ili `ONLINE` |
| `streetAddress` | do 200 znakova; obavezna neprazna adresa za `PHYSICAL` |
| `city` | do 100 znakova; obavezan neprazan grad za `PHYSICAL` |
| `postalCode` | neobavezno, do 10 znakova |
| `latitude` | broj od −90 do 90, obavezan za `PHYSICAL` |
| `longitude` | broj od −180 do 180, obavezan za `PHYSICAL` |
| `onlineUrl` | do 1024 znaka; za `ONLINE` obavezna valjana HTTP/HTTPS poveznica s nazivom poslužitelja |

Za `PHYSICAL` se `onlineUrl` ignorira i sprema kao `null`. Koordinate se prvo
provjeravaju pa zaokružuju na šest decimala; polovice se zaokružuju od nule.
Za `ONLINE` se adresa, grad, poštanski broj i koordinate ignoriraju i spremaju
kao `null`. Stvaranje prilike ne poziva vanjski servis za geokodiranje:
koordinate dolaze iz prethodnog pretraživanja adrese ili ručnog odabira na karti.

### Primjer fizičke prilike

UUID-ove treba zamijeniti stvarnim vrijednostima iz aktivnih šifrarnika, a rok
postaviti u budućnost u odnosu na trenutak slanja.

```json
{
  "title": "Izložba mladih umjetnika",
  "description": "Poziv za izlaganje radova u galeriji.",
  "typeId": "a1b2c3d4-0001-4e5f-8a9b-000000000001",
  "artFieldIds": ["3f1c2a8e-6b1d-4c7e-9a52-1d0e7b4c9f10"],
  "deadline": "2027-01-10T23:00:00+01:00",
  "criteria": "Prijaviti najviše tri rada.",
  "prize": null,
  "location": {
    "type": "PHYSICAL",
    "streetAddress": "Ilica 1",
    "city": "Zagreb",
    "postalCode": "10000",
    "latitude": 45.8131234,
    "longitude": 15.9771234
  },
  "eventStart": "2027-02-01T18:00:00+01:00",
  "eventEnd": "2027-02-10T20:00:00+01:00"
}
```

### Primjer online prilike

```json
{
  "title": "Online radionica ilustracije",
  "description": "Zajednička radionica za mlade ilustratore.",
  "typeId": "a1b2c3d4-0001-4e5f-8a9b-000000000003",
  "artFieldIds": ["3f1c2a8e-6b1d-4c7e-9a52-1d0e7b4c9f10"],
  "deadline": "2027-01-10T23:00:00+01:00",
  "location": {
    "type": "ONLINE",
    "onlineUrl": "https://example.org/radionica"
  }
}
```

### Odgovor

Uspjeh vraća `201 Created`, zaglavlje
`Location: /api/v1/opportunities/{id}` i puni objekt prilike:

- `id`, `title`, `description`, `deadline`, `criteria`, `prize`;
- `type` kao `{ id, code, name }` i `artFields` kao niz takvih objekata;
- `location`, `eventStart`, `eventEnd`;
- `status = PREPARATION`, `archived = false`, `hiddenByAdmin = false`, `publishedAt = null`;
- `organizer` kao `{ id, displayName, organizationName }`; naziv organizacije može biti `null`;
- `createdAt` i `updatedAt` kao datum i vrijeme s pomakom;
- `hasResults = false`, `myApplicationId = null`.

Vlasnik je uvijek trenutni korisnik. Klijent ne određuje vlasnika, status ni
vrijeme stvaranja. Spremanje prilike i veza s umjetničkim područjima obavlja
se zajedno; odbijeni zahtjev ne stvara priliku.

Ova ruta sprema nacrt. Uređivanje je opisano u nastavku; javni dohvat, objava i
definiranje zahtjeva prijave zasebni su zadaci. Zaglavlje `Location` određuje
adresu resursa; stvaranje ne implementira `GET` na toj adresi.

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | obavezna polja, ograničenja, duplikati područja, lokacija, rok, datumi događanja ili nepostojeći/neaktivni šifrarnici |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nema ulogu organizatora, račun nije aktivan ili nedostaje valjan CSRF token |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | organizator je blokiran |

Greške koriste zajedničku omotnicu. Primjer za nedostajuću koordinatu:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Podaci prilike nisu ispravni.",
    "details": [{
      "field": "location.latitude",
      "issue": "Zemljopisna širina je obavezna za fizičku lokaciju."
    }]
  }
}
```

Provjere se izvršavaju prije spremanja. Odgovor može sadržavati jednu ili više
grešaka; nakon ispravka prikazanih polja mogu se pokazati ostale greške.
Neispravan JSON ili vrijednosti koje se ne mogu pretvoriti u očekivani tip
vraćaju zajedničku grešku validacije tijela zahtjeva.

## PUT /opportunities/{opportunityId}

`PUT /api/v1/opportunities/{opportunityId}` uređuje vlastitu priliku. Pristup ima
prijavljeni, aktivni organizator, uključujući organizatora na čekanju odobrenja.
Potrebni su sesijski kolačić i valjan CSRF token kao za stvaranje prilike.

### Podaci zahtjeva i pravila

Tijelo je isti `OpportunityInput` kao za [stvaranje](#post-opportunities).
Zamjenjuje sva unosiva polja i cijeli skup `artFieldIds`. Izostavljene opcionalne
vrijednosti brišu prethodne kriterije, nagradu ili datume događanja.
Prazan skup područja nije dopušten: i dalje treba odabrati 1–10 različitih područja.

Vrijede ista ograničenja tekstova, lokacije i datuma događanja uz dvije razlike:

- `deadline` je obavezan, ali smije biti jednak sadašnjem trenutku ili u prošlosti.
- Neaktivna vrsta smije ostati samo ako je trenutačna vrsta te prilike.
  Neaktivno područje smije ostati samo ako je već povezano s tom prilikom.
  Dodavanje druge neaktivne vrste ili novog neaktivnog područja vraća `400`.
  Nepostojeći šifrarnici također se odbijaju.

Uređivanje je dopušteno u svakom statusu, uključujući arhivirane i skrivene
prilike. Zahtjev ne mijenja vlasnika, status, arhiviranost, skrivenost,
`hiddenAt`, `publishedAt` ni `createdAt`. Postavlja `updatedAt` na trenutačno vrijeme.
Prošli rok ne zatvara priliku u ovom zahtjevu; automatsko zatvaranje zaseban je zadatak.

Lokacija se u cijelosti zamjenjuje. Promjena `PHYSICAL` u `ONLINE` briše adresu,
grad, poštanski broj i koordinate; promjena u `PHYSICAL` briše online poveznicu.
Sve provjere prethode promjenama, a prilika i razlika veza s područjima spremaju
se u jednoj transakciji. Odbijeni zahtjev ne mijenja postojeću priliku.

### Odgovor i greške

Uspjeh vraća `200 OK` s punim objektom prilike u istom obliku kao kod stvaranja,
uz ažurirane vrijednosti i očuvane podatke o statusu i vlasniku.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravan UUID, JSON ili unos, nepostojeći šifrarnici ili nove neaktivne stavke |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nije organizator ili vlasnik, račun nije aktivan ili CSRF token nije valjan |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | organizator je blokiran |
| 404 | `NOT_FOUND` | prilika s navedenim ID-om ne postoji |

Greške koriste istu zajedničku omotnicu kao kod stvaranja.

## GET /opportunities

`GET /api/v1/opportunities` javno pretražuje prilike. Sesija nije potrebna i ne
mijenja rezultat: pretraga uvijek vraća **samo javno vidljive prilike**, pa ni
vlasnik ni administrator ovdje ne vide svoje nacrte, arhivirane ni skrivene
prilike (za njih postoji `GET /api/v1/me/opportunities`). Javno vidljiva je
prilika statusa `OPEN`, `CLOSED`, `SELECTION` ili `FINISHED` koja nije arhivirana
ni skrivena od administratora i čiji organizator nije blokiran — ista pravila kao
kod `GET /opportunities/{opportunityId}`.

### Parametri

Svi su neobavezni. Parametri koji primaju više vrijednosti ponavljaju se u upitu
(`?typeIds=...&typeIds=...`).

| Parametar | Zadano | Ograničenje i značenje |
| --- | --- | --- |
| `q` | — | najviše 100 znakova; punotekstna pretraga **naslova i opisa**. Prazan niz ili samo razmaci se ignoriraju |
| `artFieldIds` | — | UUID niz; prilika zadovoljava filtar ako ima **barem jedno** od navedenih područja |
| `typeIds` | — | UUID niz; vrsta prilike je jedna od navedenih |
| `city` | — | najviše 100 znakova; **točno podudaranje** bez obzira na velika i mala slova, nakon uklanjanja rubnih razmaka. Online prilike nemaju grad pa ovaj filtar uvijek ispadaju |
| `locationType` | — | `PHYSICAL` ili `ONLINE` |
| `statuses` | `[OPEN]` | niz iz `OPEN`, `CLOSED`, `SELECTION`, `FINISHED`. `PREPARATION` vraća 400 |
| `deadlineFrom` | — | datum (`YYYY-MM-DD`); rok je **u ili nakon** tog dana |
| `deadlineTo` | — | datum (`YYYY-MM-DD`); rok je **u ili prije** tog dana |
| `sort` | `deadline` | `deadline`, `-deadline`, `publishedAt` ili `-publishedAt`; prefiks `-` znači silazno |
| `page` | `1` | najmanje 1 |
| `pageSize` | `20` | 1–100 |

Granice raspona roka tumače se kao **cijeli dani u zoni `Europe/Zagreb`** i obje
su uključene: `deadlineFrom=2026-12-01&deadlineTo=2026-12-01` vraća prilike s
rokom bilo kada tijekom 1. prosinca 2026. Obrnut raspon
(`deadlineFrom > deadlineTo`) vraća 400 s poljem `deadlineFrom`.

Različiti filtri se kombiniraju konjunkcijom (prilika mora zadovoljiti sve), a
više vrijednosti istog filtra disjunkcijom. Uz sortirno polje uvijek ide `id`
kao sekundarni ključ, pa je straničenje stabilno i kod jednakih rokova.

Punotekstna pretraga koristi PostgreSQL konfiguraciju `simple`, bez
korjenovanja: `q=zagreb` i `q=zagrebu` daju različite rezultate. Pojam se traži
i u naslovu i u opisu, pa prilika može biti u rezultatu zbog riječi koja se ne
vidi u sažetku.

### Odgovor

Uobičajena omotnica stranice: `{ "data": OpportunitySummary[], "meta": { page, pageSize, total } }`.
`meta.total` je ukupan broj prilika koje zadovoljavaju iste uvjete, neovisno o
stranici. `OpportunitySummary` je isti oblik kao u `GET /api/v1/me/opportunities`,
ali **bez** polja `archived`, `hiddenByAdmin` i `applicationCounts`; ne sadrži
opis, uvjete ni nagradu — za njih treba detalj prilike. `artFields` su poredani
po `position` šifrarnika. Vremena su u ISO-8601 obliku s pomakom (`Z` za UTC).

```http
GET /api/v1/opportunities?city=Zagreb&typeIds=370c6b71-d193-40dd-8b2d-a4860212703f&sort=-deadline
```

```json
{
  "data": [{
    "id": "00000000-0000-4000-8000-000000000001",
    "title": "Izložba mladih umjetnika",
    "type": { "id": "370c6b71-d193-40dd-8b2d-a4860212703f", "code": "izlozba", "name": "Izložba" },
    "artFields": [{ "id": "69f07177-26bd-4c07-9e1c-2aecdaa47859", "code": "slikarstvo", "name": "Slikarstvo" }],
    "deadline": "2027-01-10T22:00:00Z",
    "status": "OPEN",
    "locationType": "PHYSICAL",
    "city": "Zagreb",
    "latitude": 45.815000,
    "longitude": 15.981900,
    "eventStart": null,
    "organizer": {
      "id": "00000000-0000-4000-8000-000000000003",
      "displayName": "Testni Organizator",
      "organizationName": "Galerija Nova"
    }
  }],
  "meta": { "page": 1, "pageSize": 20, "total": 1 }
}
```

Primjeri kombinacija:

| Upit | Značenje |
| --- | --- |
| `?` | otvorene prilike, rok uzlazno, prva stranica od 20 |
| `?q=keramika&locationType=PHYSICAL` | otvorene fizičke prilike koje u naslovu ili opisu imaju riječ „keramika” |
| `?artFieldIds=<slikarstvo>&artFieldIds=<grafika>` | otvorene prilike iz slikarstva **ili** grafike |
| `?statuses=CLOSED&statuses=SELECTION` | prilike kojima su prijave zatvorene ili je odabir u tijeku |
| `?deadlineFrom=2026-12-01&deadlineTo=2026-12-31&sort=-publishedAt` | prilike s rokom u prosincu 2026., najnovije objavljene prve |

### Greške

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | `statuses=PREPARATION` ili nepoznata vrijednost enumeracije, neispravan UUID ili datum, obrnut raspon roka, `q` dulji od 100 znakova, `page < 1`, `pageSize` izvan 1–100, nepodržano sortirno polje |

`error.details[].field` navodi parametar (`statuses`, `deadlineFrom`, `typeIds`,
`pageSize`, `sort`…). Nepostojeći `typeIds` ili `artFieldIds` **nije** greška —
rezultat je prazna stranica s `meta.total = 0`.

## GET /opportunities/{opportunityId}

`GET /api/v1/opportunities/{opportunityId}` vraća puni detalj prilike. Ruta je
javna; valjana sesija nije obavezna, ali određuje vidi li pozivatelj i nejavnu
priliku. Korisnik u statusu `ONBOARDING` može dohvatiti javno vidljiv detalj;
vrijede ista pravila vidljivosti kao i za druge pozivatelje. Uspjeh vraća objekt
`Opportunity` u istom obliku kao kod stvaranja, uključujući sva polja lokacije.
`artFields` su poredani po `position` šifrarnika,
a `hasResults` je `true` ako za priliku postoji redak u `opportunity_results`,
inače `false`. Obrisani organizator ostaje prikazan kao `"Obrisani korisnik"`.
Objavljeni rezultati dohvaćaju se zasebno preko
[`GET /opportunities/{opportunityId}/results`](results.md#get-opportunitiesopportunityidresults).

`myApplicationId` je za prijavljenog korisnika s ulogom `ARTIST` ID njegove prijave
na tu priliku u statusu različitom od `WITHDRAWN` (najviše jedna, indeks
`ux_app_active`). Ako umjetnik nema takvu prijavu (ili ima samo povučene), te za
neprijavljene i ostale uloge, vrijednost je `null`. Frontend po njoj bira između
gumba „Prijavi se” i poveznice na postojeću prijavu.

| Pozivatelj | Vidljivost |
| --- | --- |
| Anonimni ili drugi prijavljeni korisnik | Samo prilike statusa `OPEN`, `CLOSED`, `SELECTION` ili `FINISHED`, koje nisu arhivirane ni skrivene od administratora i čiji organizator nije blokiran |
| Vlasnik prilike | Vlastita prilika u svakom statusu, uključujući arhiviranu ili skrivenu |
| Administrator | Svaka prilika |
| Umjetnik koji ima prijavu na priliku | Uz javno vidljive i arhiviranu priliku, ako nije skrivena od administratora, nije u statusu `PREPARATION` i organizator nije blokiran. Vrijedi prijava u bilo kojem statusu, i povučena (`WITHDRAWN`) |

Prilika koja ne postoji ili nije vidljiva pozivatelju vraća `404 NOT_FOUND`;
odgovor ne otkriva postojanje nejavne prilike. Neispravan UUID također vraća
`404 NOT_FOUND`. Prilike organizatora čiji je račun obrisan ostaju javno
vidljive ako zadovoljavaju ostala javna pravila.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 200 | — | Puni detalj vidljive prilike |
| 404 | `NOT_FOUND` | Prilika ne postoji, nije vidljiva pozivatelju ili je UUID neispravan |

## Zahtjevi prijave

### GET /opportunities/{opportunityId}/requirements

`GET /api/v1/opportunities/{opportunityId}/requirements` javno vraća zahtjeve
prijave prilike u rastućem redoslijedu `position`. Sesija nije obavezna; ako
postoji, vidljivost se određuje istim pravilima kao kod
`GET /api/v1/opportunities/{opportunityId}`: javno vidljive prilike dostupne su
svima, a prilike u pripremi, arhivirane ili skrivene dostupne su vlasniku i
administratoru. Arhiviranu priliku vidi i umjetnik koji ima prijavu na nju.
Blokirani organizator ne čini inače javnu priliku vidljivom.
Nevidljiva ili nepostojeća prilika vraća `404 NOT_FOUND` s uobičajenom
omotnicom greške.
Prilika bez definiranih zahtjeva vraća `{ "data": [] }`.

### PUT /opportunities/{opportunityId}/requirements

`PUT /api/v1/opportunities/{opportunityId}/requirements` zamjenjuje cijeli
popis zahtjeva vlastite prilike. Potreban je prijavljeni, aktivni organizator
koji je vlasnik prilike; promjena je dopuštena u svakom statusu, uključujući
arhiviranu i skrivenu priliku. Potrebni su kolačić sesije `SESSION` i valjan
CSRF token iz kolačića `XSRF-TOKEN` u zaglavlju `X-XSRF-TOKEN`. Blokirani
korisnik dobiva `403 USER_BLOCKED`.

Tijelo je `{ "items": [...] }` s najviše 20 stavki. Svaka stavka ima
`label` (1–200 znakova nakon trimanja), `type` (`IMAGES`, `PDF`, `TEXT`,
`LINK` ili `PORTFOLIO_WORKS`), `maxCount` (1–10) i `required`. Neobavezni `id`
određuje postojeću stavku za ažuriranje; bez `id` ili s `id: null` umeće se
nova stavka. Izostavljene postojeće stavke brišu se zajedno s odgovorima i
prilozima. Ažuriranje postojeće stavke zadržava odgovore i priloge, osim ako
se promijeni `type`: tada se brišu svi pripadajući retci `application_items`
(tekst, poveznice i veze na datoteke ili djela). Sami zapisi datoteka i djela
ostaju u bazi, ali više nisu povezani s prijavom. Nakon spremanja novih
zahtjeva sustav provjerava prijave u statusima `SUBMITTED` i `UNDER_REVIEW`;
one koje više ne zadovoljavaju zahtjeve prelaze u `NEEDS_INFO` s generiranom
porukom vidljivom umjetniku i sistemskim zapisom povijesti. Prijave u drugim
statusima ostaju nepromijenjene. `affectedApplications` je broj prijava koje
su ovim pozivom prešle u `NEEDS_INFO`. Position je indeks stavke u nizu,
počevši od nule. Isti ID ne smije se ponoviti niti pripadati drugoj prilici.
Svaka greška `400` vraća
`VALIDATION_ERROR` u zajedničkoj omotnici; `details[].field` je
`items[i].label` za neispravnu oznaku, `items[i].id` za tuđi ili ponovljeni ID,
odnosno `items` za više od 20 stavki ili prekoračen zbroj datotečnih stavki.

Zbroj `maxCount` svih stavki tipa `IMAGES` i `PDF` ne smije biti veći od
`upload.application.maxFiles` u `system_settings` (zadano 10). Cijela zamjena
i provjera prijava obavljaju se u jednoj transakciji uz zaključavanje prilike;
time se predaja prijave i izmjena zahtjeva serijaliziraju. Neispravan zahtjev
ne mijenja spremljeni popis. Odgovor `200` sadrži `{ "data": Requirement[],
"affectedApplications": integer }`.

```json
{
  "items": [
    { "label": "Fotografije radova", "type": "IMAGES", "maxCount": 3, "required": true },
    { "label": "Motivacijsko pismo", "type": "TEXT", "maxCount": 1, "required": false }
  ]
}
```

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 200 | — | Popis zahtjeva zamijenjen; neusklađene neodlučene prijave prelaze u `NEEDS_INFO` |
| 400 | `VALIDATION_ERROR` | Neispravna stavka, ID ili zbroj datotečnih stavki |
| 401 | `UNAUTHENTICATED` | Nema valjane sesije |
| 403 | `FORBIDDEN` | Korisnik nije vlasnik, nema ulogu organizatora, račun nije aktivan ili je CSRF token nevaljan |
| 403 | `ONBOARDING_REQUIRED` | Korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | Organizator je blokiran |
| 404 | `NOT_FOUND` | Prilika ne postoji |

## GET /api/v1/me/opportunities

Vraća prilike prijavljenog organizatora, uključujući sve statuse i prilike
skrivene od administratora. Prilike drugih organizatora nikad se ne vraćaju.
Potrebna je aktivna sesija i uloga `ORGANIZER`; status odobrenja organizatora
ne ograničava čitanje.

| Parametar | Obavezno | Zadano | Ograničenje |
| --- | --- | --- | --- |
| `status` | ne | — | jedan `OpportunityStatus`: `PREPARATION`, `OPEN`, `CLOSED`, `SELECTION` ili `FINISHED` |
| `archived` | ne | `false` | `false` vraća nearhivirane, `true` arhivirane prilike |
| `page` | ne | `1` | najmanje 1 |
| `pageSize` | ne | `20` | 1–100 |

Poredak je `createdAt DESC`, pa `id ASC` za stabilan redoslijed. Odgovor
koristi uobičajenu omotnicu stranice (`data`, `meta`) i u svakom zapisu
sadrži `OpportunitySummary` te `archived`, `hiddenByAdmin` i `applicationCounts`.
Primjer:

```json
{
  "data": [{
    "id": "00000000-0000-4000-8000-000000000001",
    "title": "Izložba mladih umjetnika",
    "type": { "id": "00000000-0000-4000-8000-000000000002", "code": "exhibition", "name": "Izložba" },
    "artFields": [],
    "deadline": "2027-01-10T23:00:00+01:00",
    "status": "OPEN",
    "locationType": "PHYSICAL",
    "city": "Zagreb",
    "latitude": 45.813123,
    "longitude": 15.977123,
    "eventStart": null,
    "organizer": { "id": "00000000-0000-4000-8000-000000000003", "displayName": "Galerija", "organizationName": null },
    "archived": false,
    "hiddenByAdmin": false,
    "applicationCounts": {
      "total": 0, "submitted": 0, "underReview": 0,
      "needsInfo": 0, "accepted": 0, "rejected": 0
    }
  }],
  "meta": { "page": 1, "pageSize": 20, "total": 1 }
}
```

`applicationCounts` sadrži broj prijava na priliku po statusu (`submitted`,
`underReview`, `needsInfo`, `accepted`, `rejected`); povučene (`WITHDRAWN`) se ne
broje, a `total` je zbroj ostalih pet. Prilika bez prijava ima sve nule. Brojevi
za cijelu stranicu dohvaćaju se jednim upitom, pa broj SQL upita ne ovisi o
broju prilika na stranici.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravan status, `archived`, stranica ili veličina stranice |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nema ulogu organizatora |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |

## POST /opportunities/{opportunityId}/status

`POST /api/v1/opportunities/{opportunityId}/status` mijenja status vlastite prilike.
Pristup ima prijavljeni, aktivni organizator uz sesijski kolačić i valjan CSRF
token, kao kod uređivanja. Tijelo je `{ "status": "OPEN" }`; obavezni `status`
prihvaća samo `OPEN`, `CLOSED` i `SELECTION`.

| Trenutni status | Traženi status | Uvjet |
| --- | --- | --- |
| `PREPARATION` | `OPEN` | `deadline` mora biti strogo u budućnosti |
| `OPEN` | `CLOSED` | neovisno o roku |
| `CLOSED` | `OPEN` | `deadline` mora biti strogo u budućnosti |
| `CLOSED` | `SELECTION` | neovisno o roku |

Svaki drugi par, uključujući isti status, vraća `409 INVALID_STATUS_TRANSITION`.
Arhivirana prilika odbija svaku promjenu tim kodom, neovisno o roku.
Rok jednak trenutačnom vremenu već je istekao. Datumi se uspoređuju kao stvarni
trenuci, neovisno o vremenskom pomaku. `FINISHED` se postiže isključivo objavom
rezultata kroz zasebnu rutu; `PREPARATION` se postavlja stvaranjem nacrta.

Uspjeh vraća `200 OK` s punim objektom prilike kao kod stvaranja. Mijenjaju se
samo `status`, `updatedAt` i, pri prvom otvaranju, `publishedAt`. Ponovno otvaranje
čuva vrijeme prve objave. Provjere prethode izmjenama; sve se sprema u jednoj
transakciji i odbijeni zahtjev ne mijenja podatke.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravan UUID ili JSON, nedostajući ili nepoznat status, uključujući `PREPARATION` i `FINISHED` |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nije aktivni organizator ili vlasnik, ili CSRF token nije valjan |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | organizator je blokiran |
| 404 | `NOT_FOUND` | prilika ne postoji |
| 409 | `INVALID_STATUS_TRANSITION` | nedopušten prijelaz ili arhivirana prilika |
| 409 | `DEADLINE_PASSED` | pokušaj prvog ili ponovnog otvaranja na isteku roka ili nakon njega |

Prema dogovoru u [issueu #131](https://github.com/LD05-fk/Strumfovi/issues/131)
i odluci tima od 6. 12. 2026. (odobravanje organizatora je izvan opsega), svi
organizatori smatraju se odobrenima za objavu, uključujući postojeći `PENDING`
račun. `OpportunityStatusMachine` prima `organizerApproved`, ali mu se uvijek
prosljeđuje `true`, pa se `403 ORGANIZER_NOT_APPROVED` u praksi ne vraća.

`OpportunityStatusMachine` sadrži pravila bez Springa i pristupa bazi.
[Dijagram stanja](../puml/4-6-artconnect-opportunity-SM.puml) prikazuje životni
ciklus i zasebnu objavu rezultata.

**Automatsko zatvaranje (OPP-04).** Osim ovom rutom, prilika prelazi iz `OPEN` u
`CLOSED` i bez zahtjeva: pozadinski posao svake minute (i odmah nakon pokretanja
backenda) zatvara sve prilike u statusu `OPEN` kojima je `deadline` jednak
trenutnom vremenu ili raniji. Mijenjaju se samo `status` i `updatedAt`; ostali
statusi i prilike s rokom u budućnosti ostaju nepromijenjeni. Posao nema krajnju
točku, a isključuje se postavkom opisanom u
[poglavlju 6](../6-Postavljanje-instalacija-i-konfiguracija.md#62-lokalna-instalacija-i-konfiguracija).

## POST /opportunities/{opportunityId}/archive

`POST /api/v1/opportunities/{opportunityId}/archive` arhivira vlastitu priliku.
Pristup ima prijavljeni, aktivni organizator uz sesijski kolačić i valjan CSRF
token, kao kod promjene statusa. Zahtjev nema tijelo.

Arhiviranje je dopušteno u svakom statusu, neovisno o roku i o tome ima li prilika
prijave. Prilika u statusu `OPEN` istovremeno prelazi u `CLOSED`; ostali statusi
ostaju nepromijenjeni. Zahtjev je idempotentan: arhiviranje već arhivirane prilike
vraća `200 OK` i ne mijenja ni status ni `updatedAt`.

Uspjeh vraća `200 OK` s punim objektom prilike kao kod stvaranja, uz `archived = true`
i ažurirani `updatedAt`. Vraćanja iz arhive nema, a arhivirana prilika odbija svaku
daljnju promjenu statusa s `409 INVALID_STATUS_TRANSITION`. Arhivirana prilika nije
u javnoj pretrazi, ali ostaje dostupna organizatoru i umjetnicima koji imaju prijavu
na nju (vidi [GET /opportunities/{opportunityId}](#get-opportunitiesopportunityid)).

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravan UUID |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nije organizator ili vlasnik, račun nije aktivan ili CSRF token nije valjan |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | organizator je blokiran |
| 404 | `NOT_FOUND` | prilika s navedenim ID-om ne postoji |

Greške koriste istu zajedničku omotnicu kao kod stvaranja.

## DELETE /opportunities/{opportunityId}

`DELETE /api/v1/opportunities/{opportunityId}` briše vlastitu priliku. Pristup ima
prijavljeni, aktivni organizator uz sesijski kolačić i valjan CSRF token, kao kod
uređivanja. Zahtjev nema tijelo.

Brisanje je dopušteno u svakom statusu, uključujući arhivirane i skrivene prilike.
Uspjeh vraća `204 No Content` bez tijela. Uz red u `opportunities` kaskadno nestaju
i veze u `opportunity_art_fields`. Ponovljeni zahtjev za istim ID-om vraća `404`.

Prilika koja ima barem jednu prijavu, u bilo kojem statusu i uključujući povučenu
(`WITHDRAWN`), ne briše se: odgovor je `409 HAS_APPLICATIONS` i ništa se ne mijenja.
Takvu priliku organizator može arhivirati. Provjera je u sučelju
`OpportunityDeletionGuard`, koje implementira modul prijava. Vlasništvo se provjerava
prije te provjere, pa tuđa prilika uvijek vraća `403`, neovisno o prijavama. Red
prilike zaključava se prije provjere, pa prijava predana istodobno s brisanjem ne
može nestati kaskadnim brisanjem.

| HTTP | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | neispravan UUID |
| 401 | `UNAUTHENTICATED` | nema valjane sesije |
| 403 | `FORBIDDEN` | korisnik nije organizator ili vlasnik, račun nije aktivan ili CSRF token nije valjan |
| 403 | `ONBOARDING_REQUIRED` | korisnik još nije odabrao ulogu |
| 403 | `USER_BLOCKED` | organizator je blokiran |
| 404 | `NOT_FOUND` | prilika s navedenim ID-om ne postoji |
| 409 | `HAS_APPLICATIONS` | prilika ima barem jednu prijavu, i povučenu; ništa se ne briše |

Greške koriste istu zajedničku omotnicu kao kod stvaranja.

## `GET /api/v1/geocoding/search`

Geokodira adresu preko OSM Nominatima. Frontend poziva samo ArtConnect API; javni Nominatim poziva isključivo backend. Rezultati se ne spremaju u bazu.

**Pristup:** prijavljeni korisnik s ulogom `ORGANIZER`, neovisno o tome je li organizator odobren. Organizator može geokodirati dok priprema priliku; odobrenje je potrebno zasebno za objavu prilike.

| Parametar | Obavezno | Ograničenje |
| --- | --- | --- |
| `street` | da | 3–200 znakova |
| `city` | da | 2–100 znakova |
| `postalCode` | ne | najviše 10 znakova |

Uspješan odgovor sadrži najviše pet rezultata:

```json
{
  "data": [{
    "displayName": "Unska 3, Zagreb",
    "latitude": 45.801235,
    "longitude": 15.971235,
    "city": "Zagreb",
    "postalCode": "10000"
  }]
}
```

Ako Nominatim ne pronađe adresu, odgovor je `200` s `"data": []`; organizator tada ručno postavlja oznaku na karti.

Backend traži Nominatimov `/search` s `format=jsonv2`, `addressdetails=1`, `limit=5` i `accept-language=hr`. Grad se bira redoslijedom `city`, `town`, `village`, `municipality`; koordinate se pretvaraju u brojeve i zaokružuju na šest decimala. Svaki zahtjev šalje `User-Agent: ArtConnect/1.0 (+https://artconnect-fer.duckdns.org)`.

Zahtjevi prema Nominatimu globalno su ograničeni na najviše jedan u sekundi. Zahtjev čeka slobodan termin najviše dvije sekunde; nakon toga API vraća `429 RATE_LIMITED`. Timeout, mrežna greška, HTTP 4xx/5xx ili neispravan odgovor vanjskog servisa vraća `502 GEOCODING_UNAVAILABLE`. Detalji vanjskog odgovora ne šalju se klijentu.

| HTTP | Kod greške | Značenje |
| --- | --- | --- |
| 200 | — | Rezultati su u `data`; nema rezultata znači prazan niz. |
| 400 | `VALIDATION_ERROR` | Nedostaje parametar ili ne zadovoljava ograničenje duljine. |
| 401 | `UNAUTHENTICATED` | Nema valjane sesije. |
| 403 | `FORBIDDEN` | Prijavljeni korisnik nema ulogu organizatora. |
| 429 | `RATE_LIMITED` | Globalni limit Nominatima nije dostupan unutar dvije sekunde. |
| 502 | `GEOCODING_UNAVAILABLE` | Nominatim nije dostupan ili je vratio neispravan odgovor. |

U testovima se `artconnect.geocoding.base-url` usmjerava na lokalni lažni servis; testovi nikad ne pozivaju `nominatim.openstreetmap.org`.
