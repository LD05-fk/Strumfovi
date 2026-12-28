# Prijava, sesija i odjava

Sve putanje u ovom dokumentu počinju s `/api/v1`.
Preglednik šalje sesijski kolačić `SESSION`; frontend koristi zajednički `apiFetch`.

## GET /auth/csrf

Javno dostupan endpoint. Vraća `200 OK`:

```json
{
  "headerName": "X-XSRF-TOKEN",
  "token": "vrijednost-tokena"
}
```

Ako token još ne postoji, postavlja kolačić `XSRF-TOKEN` koji JavaScript smije
čitati. Frontend šalje njegovu vrijednost u zaglavlju `X-XSRF-TOKEN` kod zahtjeva
koji mijenjaju stanje. Postojeći token ponovno se koristi.

## GET /me

Zahtijeva valjanu sesiju. Vraća `200 OK` s podacima trenutno prijavljenog korisnika:

```json
{
  "id": "5e7d9c2b-1a4f-4b3e-8c6d-7f8a9b0c1d2e",
  "displayName": "Ana Horvat",
  "email": "ana@example.com",
  "avatarUrl": null,
  "role": "ARTIST",
  "status": "ACTIVE",
  "organizerApproval": null
}
```

| Polje | Vrijednost |
| --- | --- |
| `id` | UUID korisnika |
| `displayName` | prikazano ime |
| `email` | e-mail adresa |
| `avatarUrl` | URL slike ili `null` |
| `role` | `ARTIST`, `ORGANIZER`, `ADMIN` ili `null` |
| `status` | `INVITED`, `ONBOARDING`, `ACTIVE`, `BLOCKED` ili `DELETED` |
| `organizerApproval` | `PENDING`, `APPROVED` ili `null` |

Podaci se pri svakom pozivu čitaju iz baze, pa odgovor prikazuje i promjene
profilnih podataka nastale nakon prijave.
Endpoint je dostupan i korisniku u statusu `ONBOARDING`, kojemu je `role = null`.
`organizerApproval` odnosi se na organizatore; za ostale uloge je `null`.

Bez valjane prijave, za obrisan ili nepostojeći račun te za sesiju sa starom
ulogom vraća se `401 UNAUTHENTICATED`. Blokirani račun dobiva `403 USER_BLOCKED`.
Primjer odgovora `401`:

```json
{
  "error": {
    "code": "UNAUTHENTICATED",
    "message": "Potrebno je prijaviti se."
  }
}
```

## POST /me/role

Prijavljeni korisnik u statusu `ONBOARDING` jednom odabire ulogu. Zahtjev šalje
sesijski kolačić i valjan CSRF token u zaglavlju `X-XSRF-TOKEN`.

```json
{ "role": "ORGANIZER" }
```

Dopuštene su vrijednosti `ARTIST` i `ORGANIZER`. Uspjeh vraća `200` i isti oblik
podataka kao `GET /me`, s odabranom ulogom i statusom `ACTIVE`.
Za umjetnika `organizerApproval` ostaje `null`; profil umjetnika ovdje se ne stvara.
Za organizatora postaje `APPROVED` i stvara se prazan red u `organizer_profiles`
bez naziva organizacije. Zadano odobrenje određuje
`OrganizerApprovalPolicy.defaultForNewOrganizer()`.

Promjena korisnika i stvaranje profila izvršavaju se u jednoj transakciji.
Ažuriranje uspijeva samo dok je status u bazi `ONBOARDING`, pa i kod istodobnih
zahtjeva samo jedan može uspjeti.

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Prazno ili neispravno tijelo, nedostajuća ili nedopuštena uloga, uključujući `ADMIN` |
| 401 | `UNAUTHENTICATED` | Nema valjane prijave |
| 403 | `FORBIDDEN` | Nedostaje valjan CSRF token |
| 403 | `USER_BLOCKED` | Račun je blokiran |
| 409 | `ROLE_ALREADY_CHOSEN` | Status u bazi više nije `ONBOARDING` |

Nakon potvrde transakcije `SessionAuthenticationUpdater` sprema novi principal
i ovlast `ROLE_ARTIST` ili `ROLE_ORGANIZER` u istu sesiju. Sljedeći zahtjev
s postojećim sesijskim kolačićem koristi nova prava bez ponovne prijave.

<a id="delete-me"></a>

## DELETE /me

Trajno briše račun prijavljenog korisnika, i u statusu `ONBOARDING`. Zahtjev šalje
sesijski kolačić, CSRF token u zaglavlju `X-XSRF-TOKEN` i obaveznu potvrdu:

```http
X-Confirm-Delete: OBRISI
```

Uspjeh vraća `204 No Content`, poništava trenutnu sesiju i postavlja istek kolačića
`SESSION`. Ostale sesije istog korisnika dobivaju `401` pri sljedećem zahtjevu.

U jednoj transakciji:

- red u `users` ostaje, ali anonimiziran: `display_name` postaje „Obrisani korisnik”,
  `email`, `google_sub` i `avatar_url` postaju `NULL`, a `status` `DELETED`; `role` i
  `organizer_approval` se ne mijenjaju
- brišu se profil umjetnika i organizatora, izložbe, djela, sudjelovanja i sve
  korisnikove datoteke, uključujući sadržaj preostao iz prijašnje uloge
- prijave ostaju s istim statusom, a njihove stavke gube priloženu datoteku ili djelo
- `OPEN` prilike organizatora prelaze u `CLOSED`; prilike i njihove prijave ostaju

Datoteke se s diska brišu nakon potvrde transakcije; greška se samo zapisuje u log.
Ponovna prijava istim Google računom stvara novi račun u statusu `ONBOARDING`.

| Status | Kod | Razlog |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | `X-Confirm-Delete` nedostaje ili nije točno `OBRISI` |
| 401 | `UNAUTHENTICATED` | Nema valjane prijave |
| 403 | `FORBIDDEN` | Nedostaje valjan CSRF token |
| 403 | `USER_BLOCKED` | Račun je blokiran |
| 409 | `LAST_ADMIN` | Korisnik je jedini aktivni administrator |

## Provjera statusa računa i uloge

`OnboardingEnforcementFilter` prije provjere prava pristupa čita aktualni status
i ulogu prijavljenog korisnika iz baze. To vrijedi za zahtjeve pod `/api/v1/**`,
uključujući javne rute kada zahtjev ima prijavljenu sesiju. Iznimke su
`POST /api/v1/auth/logout` i `GET /api/v1/auth/csrf`.

- Ako račun ne postoji ili je obrisan, vraća se `401 UNAUTHENTICATED`.
- Ako je račun blokiran, vraća se `403 USER_BLOCKED` s porukom „Vaš račun je blokiran.”
- Ako se uloga u bazi razlikuje od uloge u sesiji, vraća se `401 UNAUTHENTICATED`.

U tim se slučajevima poništava sesija s kojom je zahtjev poslan. Svaka druga
sesija istog korisnika provjerava se kad pošalje svoj sljedeći zahtjev. CSRF
zaštita za zahtjeve koji mijenjaju stanje može prije ove provjere vratiti
`403 FORBIDDEN`.

## Ograničenje tijekom odabira uloge

Nakon provjere računa prijavljeni korisnik u statusu `ONBOARDING` može pozvati
sljedeće rute. Ostale rute pod `/api/v1/` vraćaju `403 ONBOARDING_REQUIRED`.

- `GET /api/v1/me`
- `DELETE /api/v1/me`
- `POST /api/v1/me/role`
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/csrf`
- `GET /api/v1/opportunities/{opportunityId}` (uz uobičajena pravila javne vidljivosti prilike)

Anonimni posjetitelji i dalje mogu pregledavati javne rute. Prijavljeni korisnik
u onboardingu prvo mora odabrati ulogu za pristup ostalim API rutama. Iznimka za
javni detalj prilike zadržava uobičajena pravila vidljivosti.

## POST /dev/login-as

Javno dostupan samo u profilu `dev` (i ne uz profil `prod`). Ovaj endpoint služi
za razvojno i Selenium testiranje umjesto Google prijave. U produkciji ruta nije
registrirana.

Tijelo zahtjeva:

```json
{
  "email": "umjetnik@artconnect.test"
}
```

`email` mora biti valjana e-mail adresa duljine do 254 znaka. Uspjeh vraća
`200 OK` s objektom `CurrentUser` kao u `GET /me` te postavlja novi kolačić
sesije `SESSION`. Prethodna sesija, ako postoji, dobiva novi ID.

| Status | Kod | Značenje |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Nedostaje e-mail ili je neispravnog formata/duljine |
| 404 | `NOT_FOUND` | Korisnik ne postoji ili je u statusu `DELETED` |

Pretraga e-maila ne razlikuje velika i mala slova. Prijava ažurira
`last_login_at`; korisnik u statusu `INVITED` prelazi u `ACTIVE`. Ne postavlja se
`google_sub`. CSRF provjera za `/api/v1/dev/**` isključena je samo u profilu
`dev` bez `prod`.

## POST /auth/logout

Zahtjev nema tijelo. Preglednik šalje `SESSION`, kolačić `XSRF-TOKEN` i njegovu
vrijednost u zaglavlju `X-XSRF-TOKEN`.

Uspjeh vraća `204 No Content`, bez tijela i preusmjeravanja. Spring Security
poništava sesiju, briše njezin zapis iz baze, čisti sigurnosni kontekst i postavlja
istek kolačića `SESSION` (`Max-Age=0`). Briše se i CSRF kolačić.
Naknadni poziv `/me` sa starom sesijom vraća `401`.

Odjava je idempotentna: i bez aktivne sesije vraća `204` ako je CSRF token valjan.
Za ponovljeni poziv nakon odjave frontend prvo dohvaća novi token preko `/auth/csrf`.
Bez valjanog CSRF tokena u kolačiću i zaglavlju vraća `403 Forbidden` s kodom
`FORBIDDEN`, a postojeća sesija ostaje aktivna.

## Provjere

`AuthControllerTest` provjerava oblik odgovora, onboarding, aktualne podatke iz
baze i greške prijave. `CurrentUserDtoTest` provjerava mapiranje entiteta u DTO.
`AuthEndpointsIntegrationTest` koristi PostgreSQL i stvarni zapis sesije za
provjeru CSRF-a, osvježavanja profilnih podataka i ponašanja pri odjavi.
`SecurityConfigTest` dodatno provjerava podudaranje CSRF kolačića i zaglavlja.

`RoleSelectionServiceTest` i `RoleSelectionIntegrationTest` provjeravaju izbor
obiju uloga, odobrenje i profil organizatora, neispravne zahtjeve, ponovljeni i
istodobni odabir te prava na sljedećem zahtjevu s istim JDBC sesijskim kolačićem.
`AccountDeletionServiceTest` i `AccountDeletionIntegrationTest` provjeravaju brisanje
računa po ulogama, datoteke, sesije, ponovnu prijavu i greške.
`OnboardingEnforcementFilterTest` provjerava iznimke po metodi i putanji te
prednost aktualnog statusa iz baze pred statusom u sesiji.
