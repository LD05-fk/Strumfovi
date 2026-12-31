# 5. Ispitivanje

**Cilj:** Prikazati kako tim provjerava važno ponašanje aplikacije, što je stvarno ispitano, što rezultati pokazuju i koji poznati nedostaci ostaju. Planirano ispitivanje nije dokaz uspješnog izvođenja.

Proširivi primjeri CrisisMapa prikazuju oblikovanje ispitivanja i izvještavanje o rezultatima. Povezivanje zahtjev → obrazac uporabe → ispitivanje održavajte u [tablici sljedivosti zahtjeva](2-Analiza-zahtjeva.md); specifikacije ispitivanja i dokaze izvođenja zabilježite ovdje ili povežite s ispitivanjima u repozitoriju.

> **Stanje:** poglavlje se puni postupno. §5.1 opisuje dogovoreni pristup; §5.2–5.4 pišu DOC-20 i DOC-29 te Testing zadaci kako testovi nastaju. Odjeljci bez sadržaja još imaju upute i primjere (CrisisMap) iz [predloška kolegija](https://github.com/VladoSruk/Programsko-inzenjerstvo).

## 5.1 Pristup ispitivanju

**Cilj:** Odabrati provjere koje obuhvaćaju glavne korisničke ciljeve, važne uvjete neuspjeha i projektno specifične nefunkcijske zahtjeve.

**Pristup ispitivanju:** testovi su dio svakog zadatka, ali osnovni: pokrivaju bitne stvari (poslovna pravila, ključne interakcije, glavne tokove), bez praga pokrivenosti i bez lova na postotak. Automatski testovi su u Gitu i pokreću se u CI-ju na svakom pull requestu; ručno se provjerava ono što se ne može automatizirati.

| Razina                  | Alat                                                      | Što se provjerava                                                                                      | Gdje                           | Tko piše              | Kada se izvodi                                                                                                            |
| ----------------------- | --------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ | ------------------------------ | --------------------- | ------------------------------------------------------------------------------------------------------------------------- |
| Jedinična (backend)     | JUnit 5 + Mockito                                         | Poslovna pravila u servisima                                                                           | `backend/src/test`             | autor zadatka         | CI, svaki PR i push na `master`                                                                                           |
| Integracijska (backend) | Spring Boot Test + Testcontainers (prava PostgreSQL baza) | Ključne stvari: glavni tok endpointa, autorizacija i vlasništvo (401/403), podizanje cijelog konteksta | `backend/src/test`             | autor Backend zadatka | CI, svaki PR i push na `master`                                                                                           |
| Jedinična (frontend)    | Vitest + React Testing Library                            | Komponente i logika (npr. API klijent: CSRF zaglavlje, obrada grešaka)                                 | `frontend/src/**/*.test.ts(x)` | autor zadatka         | CI, svaki PR i push na `master`                                                                                           |
| Sustavska (E2E)         | Selenium WebDriver (Python, pytest)                       | Glavni scenarij svake funkcionalnosti i najvažnija greška ili zabrana                                  | `tests/selenium`               | Testing               | lokalno, uz pokrenut sustav (`BASE_URL`, zadano `http://localhost:5173`); CI posao e2e (relevantni PR-ovi, ručno i noćno) |
| Ručna                   | preglednik                                                | Prijava Googleom (ne automatizira se), izgled na mobitelu i računalu                                   | —                              | Testing i autor       | prije predaje faze                                                                                                        |

**Kontinuirana integracija:** GitHub Actions (`.github/workflows/ci.yml`) na svakom pull requestu i pushu na `master` izvodi posao `Backend` (`./mvnw -B verify`, svi backend testovi uključujući Testcontainers) i posao `Frontend` (lint, provjera tipova, Vitest, build). Pull request se spaja samo uz zelen CI i jedno odobrenje. Rezultati izvođenja su u kartici **Actions** repozitorija.

**SonarCloud:** jednom tjedno i ručno analizira granu `master` (`.github/workflows/sonar.yml`) i prikazuje probleme u kodu i pokrivenost backenda (JaCoCo). Samo je informativan: ne pokreće se na pull requestovima i ne blokira spajanje.

**Trenutno stanje:** backend ima testove konteksta, zajedničkih klasa, sigurnosnih pravila, CSRF-a i sesija te koristi PostgreSQL kroz Testcontainers za integracijske provjere. Frontend ima 6 jediničnih testova API klijenta. Ostali testovi nastaju uz zadatke.

### Provjera FND-05 — 19. 10. 2026.

Backend `mvn -B -ntp verify` prošao je u Dockeru (`maven:3.9-eclipse-temurin-25`),
uz Javu 25.0.4.1 i PostgreSQL 17 kroz Testcontainers: **147 testova, bez grešaka i
preskočenih testova**. Završili su i pakiranje aplikacije i JaCoCo izvještaj.

Za ovaj zadatak dodan je 21 test u [paketu `catalog`](../backend/src/test/java/hr/fer/artconnect/catalog):

- `SettingsServiceTest`: 14 provjera parsiranja, zadanih vrijednosti za nedostajuće
  ključeve i odbijanja neispravnih brojeva ili vrijednosti izvan dopuštenog raspona.
- `CatalogIntegrationTest`: 7 provjera s pravom bazom i sigurnosnim filtrima.
  Pokrivaju javni pristup, izostavljanje neaktivnih stavki, redoslijed po poziciji
  i nazivu, straničenje i praznu stranicu iza kraja, neispravne parametre
  (uključujući `pageSize=101`) te dohvat izmijenjenih postavki iz baze.

API i naredbe za ponavljanje provjere opisani su u [catalog.md](api/catalog.md#provjera).

### Provjera FND-04 — 18. 10. 2026.

Maven `verify` prošao je: **126 testova, bez grešaka i preskočenih testova**, uz Javu 25.0.4.1, Spring Boot 4.1.1, Docker i PostgreSQL 17. Provjera se pokreće iz `backend` naredbom `./mvnw -B verify`, uz Javu 25 i pokrenut Docker.

Sigurnosne provjere nalaze se u [paketu testova `auth`](../backend/src/test/java/hr/fer/artconnect/auth), a provjere zajedničke obrade grešaka u [GlobalExceptionHandlerTest](../backend/src/test/java/hr/fer/artconnect/common/GlobalExceptionHandlerTest.java).

| Provjera                                       | Rezultat                                                                                                                                                                                                                   |
| ---------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Anonimni pristup javnim GET rutama             | Prolazi.                                                                                                                                                                                                                   |
| Anonimni pristup zaštićenim rutama             | 401 `UNAUTHENTICATED`, JSON omotnica i hrvatska poruka.                                                                                                                                                                    |
| Anonimni pristup javnoj ruti s `@PreAuthorize` | 401, uključeni sigurnosni filtri; pokriven komentar na issueu #9.                                                                                                                                                          |
| Umjetnik poziva metodu za organizatora         | 403 `FORBIDDEN`; organizator može pristupiti.                                                                                                                                                                              |
| CSRF kolačić i zaglavlje                       | Ispravan token dopušta zahtjev; nedostajući ili pogrešan token vraća 403.                                                                                                                                                  |
| Razvojni CSRF izuzetak                         | Vrijedi samo za razvojne rute uz `dev`, bez aktivnog `prod`; prijava je i dalje potrebna.                                                                                                                                  |
| Sesija u PostgreSQL-u                          | Spremljeni `ArtConnectPrincipal` učitava se kroz `SESSION`, a sesije su dostupne po ID-u korisnika. Provjerava se trajanje od 8 sati i odbijanje istekle sesije s 401 nakon pomicanja zadnje aktivnosti 9 sati u prošlost. |
| Zajednički principal                           | `@AuthenticationPrincipal` i `CurrentUserProvider` vraćaju istog korisnika; provider odbija nedostajući, anonimni ili nepodržani principal. Onboarding može imati praznu ulogu.                                            |
| Hijerarhija i statusni filter                  | Uloge su namjerno odvojene. `ADMIN` ne nasljeđuje prava organizatora; statusni filter još ne ograničava onboarding.                                                                                                        |
| Produkcijski kolačići                          | `SESSION`: `HttpOnly`, `Secure`, `SameSite=Lax`; CSRF kolačić ima `Secure` i čitljiv je JavaScriptu.                                                                                                                       |

**Dodatna lokalna provjera restarta procesa:** uz odvojenu PostgreSQL bazu i privremeni pomoćni program provjeren je sljedeći postupak s testnim korisnikom `restart-test` i testnom zaštićenom rutom:

1. U prvom procesu spremljena je autentificirana sesija u bazu i zapamćen njezin kolačić.
2. Zahtjev bez kolačića vratio je 401; s kolačićem 200 i `restart-test`.
3. Proces je ugašen, a novi je pokrenut uz istu bazu, bez ponovnog stvaranja prijave.
4. Isti kolačić ponovno je vratio 200 i `restart-test`; zahtjev bez kolačića i dalje je vratio 401.

Lokalna provjera potvrdila je trajnost sesije između dvaju procesa backenda. Nije dio automatiziranih testova u repozitoriju i ne obuhvaća Google prijavu. Procesi i privremena baza ugašeni su nakon provjere.

Google prijava nije implementirana ni provjerena u FND-04. Javna dostupnost `POST /api/v1/dev/login-as` pripada zadatku prijave; trenutačni CSRF izuzetak ne ukida zahtjev za prijavom. Provjere onboardinga i blokiranja pripadaju EPIC-01 i EPIC-08.

### Provjera FND-12 — 20. 10. 2026.

| Provjera                                                                      | Rezultat |
| ----------------------------------------------------------------------------- | -------- |
| Učitavanje početne stranice - test_homepage_loads                             | Prolazi. |
| Primjer integracijskog testa (HealthIT)                                       | Prolazi. |
| renderWithProviders korišten u testu iz FND-06-FE2 (renderWithProviders.test) | Prolazi. |

**Zajednička infrastruktura (FND-12).**
Integracijski testovi nasljeđuju `IntegrationTestBase`: jedna stvarna PostgreSQL baza u Dockeru dijeli se među testovima,
tablice (osim šifrarnika) čiste se prije svakog testa, a `loginAs(role)` i `withCsrf()`
simuliraju prijavljenog korisnika.
Frontend testovi koriste `renderWithProviders`.
E2E testovi se prijavljuju preko `POST /api/v1/dev/login-as` (profil `dev`) jer se Google
prijava ne može automatizirati.
Endpoint prihvaća e-mail testnog korisnika u JSON tijelu, postavlja sesiju i dostupan je
samo kada je aktivan profil `dev` bez `prod`. Testni računi koje Liquibase stvara za lokalni
razvoj su `umjetnik@artconnect.test`, `umjetnik2@artconnect.test`,
`umjetnik3@artconnect.test`, `organizator@artconnect.test`, `admin@artconnect.test` i `novi@artconnect.test`.
E2E se u CI-ju pokreće s `e2e` na PR-ovima koji mijenjaju backend, frontend,
testove, `docker-compose.yml` ili E2E workflow te ručno i noću.
Artefakt `e2e-report` sadrži HTML izvještaj, pytest XML, logove i dokaze pada.

<details>
<summary><strong>Odabir provjera za podnošenje prijave</strong></summary>

**Primjer — CrisisMap:** Tim izravno ispituje provjeru lokacije i promjene stanja prijave kontroliranim ulazima. Zatim u pokrenutom pregledniku uz Selenium WebDriver provjerava podnošenje prijave i pripadajuće poruke o pogreškama. Zasebna provjera pokušava odobriti prijavu bez moderatorskih ovlasti. Ako je dostava obavijesti dio odobrenog opsega, ispitivanje provjerava odabir primatelja; ispitivanje potpune dostave od početka do kraja zahtijeva i aktivnog pružatelja obavijesti. Odbijanje geolokacije preglednika provjerava se uz mogućnost ručnog odabira lokacije. Automatizirani kod ispitivanja čuva se u Gitu, a svaki izvršeni rezultat upućuje na određeno izvođenje.

**Analiza primjera:** Pravilo provjere valjanosti može proći iako potpuno podnošenje prijave ne uspije. Ispitivanja preglednika i komponente zato odgovaraju na različita pitanja. Primjer obavijesti odvaja logiku odabira primatelja od stvarne dostave. Ni naziv alata ni snimka zaslona sami po sebi ne dokazuju da je cijela interakcija uspješno prošla.

</details>

## 5.2 Ispitni slučajevi

**Cilj:** Važne provjere učiniti ponovljivima bilježenjem scenarija, ulaza, koraka, očekivanog rezultata i rezultata izvođenja. Svakoj provjeri dodijelite stabilan ID koji se može koristiti u tablici sljedivosti zahtjeva.

| ID ispitnog slučaja | Scenarij ispitivanja | Ulazni podaci | Očekivani rezultat | Stvarni rezultat | Ishod | Koraci ispitivanja |
| ------------------- | -------------------- | ------------- | ------------------ | ---------------- | ----- | ------------------ |
|                     |                      |               |                    |                  |       |                    |

Scenarij određuje funkcionalnost koja se ispituje. Opaženi rezultat i **Prošlo**, **Nije prošlo** ili **Blokirano** unesite tek nakon izvođenja; do tada koristite **Nije pokrenuto**. Koraci ispitivanja moraju omogućiti drugom članu tima da ponovi provjeru. Izvorni kod automatiziranog ispitivanja čuvajte u Git repozitoriju projekta i iz relevantnog slučaja postavite poveznicu na njega; za ručnu provjeru ovdje dokumentirajte korake. Odaberite normalne slučajeve, smislene nevaljane ulaze ili granice, neuspjehe i relevantna svojstva kvalitete. Funkcionalnost koja nije implementirana predstavlja nedovršen opseg; provjera kako aplikacija obrađuje nevaljani ID valjano je negativno ispitivanje.

<details>
<summary><strong>Slučajevi podnošenja prijave na dvije razine ispitivanja</strong></summary>

**Primjer — ispitni slučajevi CrisisMapa:** Jedan neuspješan rezultat, ST-02, pokazuje razliku između provedenog slučaja i planiranih slučajeva označenih kao **Nije pokrenuto**. Datum, revizija, okruženje i dokazi oglednog izvođenja navedeni su u nastavku.

| ID ispitnog slučaja | Scenarij ispitivanja                         | Ulazni podaci                                                                               | Očekivani rezultat                                                         | Stvarni rezultat                                                       | Ishod          | Koraci ispitivanja                                                                                                 |
| ------------------- | -------------------------------------------- | ------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------- | ---------------------------------------------------------------------- | -------------- | ------------------------------------------------------------------------------------------------------------------ |
| CT-01               | Komponenta: valjana lokacija                 | Poplava; zemljopisna širina 45.82; zemljopisna dužina 16.00.                                | Koordinate prihvaćene.                                                     | Nije pokrenuto.                                                        | Nije pokrenuto | Pozvati validator lokacije s obje koordinate; provjeriti valjan rezultat.                                          |
| CT-02               | Komponenta: nedostaje lokacija               | Poplava; zemljopisna širina i dužina nisu zadane.                                           | Provjera odbija podnošenje; ništa se ne sprema.                            | Nije pokrenuto.                                                        | Nije pokrenuto | Pozvati provjeru bez lokacije; provjeriti odbijanje i da nema spremanja.                                           |
| CT-03               | Komponenta: granična vrijednost koordinata   | Prvo (90, 180), zatim (90.01, 180).                                                         | Granica prihvaćena; vrijednost izvan granice odbijena.                     | Nije pokrenuto.                                                        | Nije pokrenuto | Izvesti provjeru s oba ulaza; usporediti ishode.                                                                   |
| CT-04               | Komponenta: prijelaz prijave                 | Prijava u stanju SUBMITTED; odbijanje, zatim odobravanje.                                   | Odobravanje odbijeno; status ostaje REJECTED.                              | Nije pokrenuto.                                                        | Nije pokrenuto | Odbiti prijavu; pozvati odobravanje; provjeriti konačni status.                                                    |
| CT-05               | Komponenta: prijava ne postoji               | Repozitorij nema prijavu s ID-om 9999.                                                      | Definiran ishod „nije pronađeno”; ne stvara se izmišljena prijava.         | Nije pokrenuto.                                                        | Nije pokrenuto | Zatražiti ID 9999 nad kontroliranim podacima repozitorija; provjeriti ishod „nije pronađeno”.                      |
| CT-06               | Komponenta: primatelji obavijesti            | Potvrđena poplava blizu regije A; jedna pretplata na regiju A i jedna na regiju B.          | Odabran je samo prihvatljiv primatelj u regiji A.                          | Nije pokrenuto.                                                        | Nije pokrenuto | Pozvati odabir primatelja s dvjema pretplatama; usporediti ID-ove.                                                 |
| CT-07               | Komponenta: nevaljana vrsta kriznog događaja | Prijava sadrži vrstu događaja izvan podržanog skupa.                                        | Provjera odbija vrstu; prijava se ne sprema.                               | Nije pokrenuto.                                                        | Nije pokrenuto | Zadati nepodržanu vrijednost provjeri prijave; provjeriti odbijanje.                                               |
| ST-01               | Sustav: valjano podnošenje prijave           | Poplava; Visoka; odabrana lokacija na karti 45.82, 16.00.                                   | Prikazuje se potvrda; prijava se može ponovno dohvatiti.                   | Nije pokrenuto.                                                        | Nije pokrenuto | Otvoriti obrazac; unijeti podatke; odabrati točku; poslati; otvoriti nastalu prijavu.                              |
| ST-02               | Sustav: nedostaje obavezna lokacija          | Poplava; Visoka; opis „Water rising”; lokacija prazna.                                      | Prikazuje se pogreška specifična za lokaciju; broj prijava se ne povećava. | Prikazana je općenita pogreška poslužitelja; broj prijava ostao je 24. | Nije prošlo    | Otvoriti obrazac; unijeti podatke bez lokacije; poslati; usporediti broj prijava prije i poslije.                  |
| ST-03               | Sustav: dopuštenje geolokacije odbijeno      | Dopuštenje preglednika odbijeno; Poplava; ručno odabrana točka na karti.                    | Korisnik može ručno odabrati lokaciju i podnijeti prijavu.                 | Nije pokrenuto.                                                        | Nije pokrenuto | Odbiti dopuštenje; odabrati točku na karti; poslati; provjeriti potvrdu.                                           |
| ST-04               | Sustav: zaštićeni pregled prijave            | Prijavljeni građanin bez moderatorske uloge; prijava ID 104.                                | Odobravanje odbijeno; prijava ostaje nepromijenjena.                       | Nije pokrenuto.                                                        | Nije pokrenuto | Pokušati odobravanje kroz aplikaciju/API; provjeriti odgovor i stanje prijave.                                     |
| ST-05               | Sustav: pozadinski sustav nedostupan         | Valjani podaci prijave poplave; pozadinski sustav namjerno nedostupan u ispitnom okruženju. | Aplikacija prijavljuje neuspjeh i ne prikazuje lažnu potvrdu podnošenja.   | Nije pokrenuto.                                                        | Nije pokrenuto | Isključiti ispitni pozadinski sustav; poslati prijavu kroz preglednik; provjeriti poruku i ponašanje pri oporavku. |

**Analiza primjera:** Komponentni slučajevi izravno ispituju pravila; sustavski slučajevi ispituju vidljivo ponašanje u pokrenutoj aplikaciji. CT-03 pokazuje stvarnu graničnu vrijednost i vrijednost neposredno izvan nje; neodređena formulacija poput „vrlo dugačak ulaz” ne utvrđuje granicu. Ako tim usvoji zahtjev kvalitete NF-01 za ručni odabir lokacije, ST-03 ga također može provjeravati; nemojte stvarati drugi slučaj s istim koracima samo da biste dobili ID nefunkcijskog ispitivanja. CT-06 i ST-04 ovise o odobrenim funkcionalnostima. Redci prikazuju više tehnika i jedan ogledni neuspjeh; ne određuju obavezni broj slučajeva. Cilj performansi ili dostupnosti treba dogovoreni prag i izvediv postupak mjerenja prije nego što postane projektno ispitivanje.

**Detalji ponavljanja ST-02:** Prije radnje prebrojite pohranjene prijave u ispitnoj bazi podataka (24 u ovom oglednom izvođenju). Otvorite obrazac; odaberite Poplava i visoku razinu ozbiljnosti; unesite „Water rising”; ostavite lokaciju praznom; pošaljite; zabilježite poruku i ponovno provjerite broj prijava. Zabilježite reviziju aplikacije, prikazanu pogrešku i oba broja. Općenita pogreška ne zadovoljava očekivano objašnjenje specifično za lokaciju iako broj prijava ostaje 24.

</details>

<details>
<summary><strong>Od koraka podnošenja prijave do Selenium radnji</strong></summary>

**Primjer — CrisisMap:** Slučaj ST-01 u ovom nastavnom oblikovanju koristi polje za ručni unos koordinata. Nazivi selektora u nastavku predstavljaju elemente obrasca u ovom primjeru; tim mora pregledati vlastitu aplikaciju umjesto kopiranja tih identifikatora. Selenium IDE može snimiti interakciju, ali snimljeni slučaj i dalje treba provjeru očekivanog rezultata. Selenium WebDriver omogućuje timu da radnje i provjere napiše u verzioniranom ispitivanju.

| Korak | Postupak čitljiv čovjeku                     | Radnja Selenium WebDrivera u primjeru                                                                                 |
| ----- | -------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| 1     | Otvoriti obrazac za prijavu.                 | Otvoriti URL obrasca za prijavu u ispitnoj aplikaciji.                                                                |
| 2     | Odabrati Poplava kao vrstu kriznog događaja. | Pronaći element `incidentType` i odabrati `Flood`.                                                                    |
| 3     | Odabrati visoku razinu ozbiljnosti.          | Pronaći element `severity` i odabrati `High`.                                                                         |
| 4     | Unijeti lokaciju prijave.                    | Pronaći `locationInput` i unijeti `45.82, 16.00`.                                                                     |
| 5     | Opisati krizni događaj.                      | Pronaći `description` i unijeti `Flooding in the city center`.                                                        |
| 6     | Poslati obrazac.                             | Pronaći i kliknuti `submitReport`.                                                                                    |
| 7     | Provjeriti rezultat.                         | Pričekati `reportConfirmation`; provjeriti da sadrži referencu na prijavu; otvoriti prijavu i provjeriti njezin opis. |

**WebDriver fragment (JavaScript):**

```js
const { Builder, By, until } = require("selenium-webdriver");
const assert = require("assert");

(async () => {
  const driver = await new Builder().forBrowser("chrome").build();

  try {
    await driver.get(baseUrl + "/reports/new");
    await driver.findElement(By.id("incidentType")).sendKeys("Flood");
    await driver.findElement(By.id("severity")).sendKeys("High");
    await driver.findElement(By.id("locationInput")).sendKeys("45.82, 16.00");
    await driver
      .findElement(By.id("description"))
      .sendKeys("Flooding in the city center");
    await driver.findElement(By.id("submitReport")).click();

    const confirmation = await driver.wait(
      until.elementLocated(By.id("reportConfirmation")),
      10000,
    );

    assert((await confirmation.getText()).includes("Report"));

    const reportUrl = await driver
      .findElement(By.id("createdReportLink"))
      .getAttribute("href");

    await driver.get(reportUrl);

    assert(
      (await driver.findElement(By.id("reportDetails")).getText()).includes(
        "Flooding in the city center",
      ),
    );
  } finally {
    await driver.quit();
  }
})();
```

**Analiza primjera:** Sedmi korak provjerava potvrdu i da se podnesena prijava može ponovno dohvatiti. Eksplicitno čekanje daje aplikaciji vrijeme za prikaz asinkrone potvrde. Selektori, ruta i tekst potvrde moraju odgovarati korisničkom sučelju tima; snimanje tijeka bez provjere očekivanog rezultata nije dokaz da je ispitivanje prošlo. Verzionirajte automatizirano ispitivanje i sačuvajte rezultat izvođenja.

</details>

<details>
<summary><strong>Ispitivanja performansi, uporabljivosti i sigurnosti</strong></summary>

**Primjer — CrisisMap:** Ovi dodatni slučajevi prikazuju vrste provjera zastupljene u ranijim materijalima kolegija. Ciljevi opterećenja ili vremena izvršavanja zadatka primjenjuju se samo kada tim ima dogovoreni zahtjev i izvediv način mjerenja. Svih šest slučajeva u nastavku označeno je kao **Nije pokrenuto**.

| ID ispitnog slučaja | Scenarij ispitivanja                            | Ulazni podaci                                                                   | Očekivani rezultat                                                                                                                                    | Stvarni rezultat | Ishod          | Koraci ispitivanja                                                                                                                             |
| ------------------- | ----------------------------------------------- | ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------- | -------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| NF-P-01             | Performanse: opterećenje popisa prijava         | 20 istodobnih korisnika tijekom dvije minute; baza podataka sadrži 100 prijava. | Ako je odobreni cilj 95. percentil vremena odziva od 2 s i najviše 1 % neuspjelih zahtjeva, obje izmjerene vrijednosti zadovoljavaju cilj.            | Nije pokrenuto.  | Nije pokrenuto | Pripremiti prijave; pokrenuti JMeter ili prikladan alat za opterećenje; zabilježiti vremena odziva, stopu pogrešaka i konfiguraciju smještaja. |
| NF-P-02             | Performanse: veće opterećenje                   | Povećati broj korisnika s 20 na 40, zatim na 80 uz isti skup podataka.          | Zabilježiti opterećenje pri kojem se prvi put prekorači dogovoreni cilj kašnjenja ili stope pogrešaka; bez cilja ne tvrditi da je ispitivanje prošlo. | Nije pokrenuto.  | Nije pokrenuto | Povećavati opterećenje u koracima; sačuvati izvještaj alata i zabilježiti kada se pogreške prvi put pojavljuju.                                |
| NF-U-01             | Uporabljivost: podnošenje prijave poplave       | Tri sudionika koji prvi put koriste sučelje; svi dobivaju isti zadatak prijave. | Svaki sudionik može pronaći obrazac, unijeti lokaciju i podnijeti prijavu bez pomoći; zabilježiti vrijeme i poteškoće.                                | Nije pokrenuto.  | Nije pokrenuto | Zadati zadatak; promatrati pokušaje; zabilježiti dovršetak, vrijeme i točke nesnalaženja.                                                      |
| NF-U-02             | Pristupačnost: podnošenje samo tipkovnicom      | Navigacija tipkovnicom; mogućnost ručnog unosa lokacije.                        | Korisnik može dosegnuti sva obavezna polja, odabrati lokaciju, poslati prijavu i pročitati potvrdu bez pokazivačkog uređaja.                          | Nije pokrenuto.  | Nije pokrenuto | Navigirati samo tipkovnicom; zabilježiti redoslijed fokusa i rezultat.                                                                         |
| NF-S-01             | Sigurnost: unos prijave obrađuje se kao podatak | Opis sadrži niz `' OR '1'='1` u kontroliranom ispitnom okruženju.               | Nema neželjenog rezultata upita, neovlaštenog pristupa ni kvara poslužitelja; unos se obrađuje kao podatak.                                           | Nije pokrenuto.  | Nije pokrenuto | Poslati niz; provjeriti odgovor i pohranjeni rezultat; pregledati relevantne zapise ispitivanja.                                               |
| NF-S-02             | Sigurnost: nevaljani identitet pri pregledu     | Istekli ili nevaljani token prijave; pokušaj odobravanja prijave 104.           | Zahtjev odbijen; prijava 104 ostaje nepromijenjena.                                                                                                   | Nije pokrenuto.  | Nije pokrenuto | Pozvati zaštićenu radnju s nevaljanim identitetom; provjeriti odgovor i stanje prijave.                                                        |

**Analiza primjera:** Primjer opterećenja zahtijeva zabilježene percentile i pogreške, a ne tvrdnju da je aplikacija „podržala 1.000 korisnika”. Opažanje triju sudionika dokaz je o tim pokušajima, a ne dokaz opće uporabljivosti. Sigurnosni retci ispituju definirano ponašanje; jedan ulazni niz ne dokazuje da je aplikacija sigurna. NF-S-02 relevantan je samo kada je zaštićeni pregled prijave dio odobrenog opsega. Sustavsko ispitivanje može istodobno pružiti dokaz za nefunkcijski zahtjev: ST-03 već provjerava ručni odabir lokacije pa ponavljanje istih koraka pod novim ID-om ne donosi vrijednost.

</details>

### FND-06 - 23.10.2026.

| ID ispitnog slučaja | Scenarij ispitivanja                                  | Ulazni podaci                                                         | Očekivani rezultat                                                                                      | Stvarni rezultat                                                                        | Ishod  | Koraci ispitivanja                                                                                                                                |
| :------------------ | :---------------------------------------------------- | :-------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------ | :-------------------------------------------------------------------------------------- | :----- | :------------------------------------------------------------------------------------------------------------------------------------------------ |
| **FND-06-T1**       | Sustav: prikaz zaglavlja i podnožja                   | Početna stranica `/`; neprijavljeni posjetitelj.                      | Vidljivo je zaglavlje s logom „ArtConnect”, stavkom „Prilike”, gumbom „Prijava s Googleom” te podnožje. | Svi navedeni elementi zaglavlja i podnožje uspješno su locirani i vidljivi na stranici. | Prošlo | Otvoriti `/`; provjeriti vidljivost zaglavlja, logotipa, navigacijske stavke, gumba za prijavu i podnožja.                                        |
| **FND-06-T2**       | Sustav: nepostojeća ruta (404)                        | Nepostojeća ruta `/does-not-exist`.                                   | Prikazuje se stranica 404 s poveznicom na početnu, document.title odgovara ruti.                        | Prikazan naslov 404, poveznica vodi na `/`, a document.title odgovara ruti.             | Prošlo | Otvoriti `/does-not-exist`; provjeriti 404, poveznicu za početnu stranicu; provjeriti `document.title`.                                           |
| **FND-06-T3**       | Sustav: zatvaranje mobilnog izbornika tipkom `Escape` | Širina prozora 375 px, visina 812 px; početna stranica `/`; `Escape`. | Na širini 375 px izbornik se otvara, a `Escape` ga zatvara.                                             | Izbornik se otvara pomoću gumba; nakon `Escape` navigacija se zatvara.                  | Prošlo | Postaviti širinu preglednika na 375 px; otvoriti `/`; otvoriti izbornik; provjeriti vidljivost izbornika; `Escape`; pričekati nestanak izbornika. |
| **FND-06-T4**       | Sustav: fokusiranje tipkom `Tab`                      | Početna stranica `/`; `Tab`.                                          | Na početnoj stranici fokusiranje poveznice „Preskoči na sadržaj" tipkom `Tab`.                          | Fokus postavljen na poveznicu „Preskoči na sadržaj”.                                    | Prošlo | Otvoriti `/`; pričekati prisutnost poveznice „Preskoči na sadržaj” u DOM-u; `Tab`; dohvatiti aktivni element i provjeriti tekst.                  |

### AUTH-01-TEST - 3.11.2026.

testovi: tests/selenium/test_auth.py, page objekti: tests/selenium/page_objects/

| ID ispitnog slučaja | Scenarij ispitivanja                         | Ulazni podaci                                                                                                                                                                                                                                                                                                      | Očekivani rezultat                                                                                                              | Stvarni rezultat                                                                                                        | Ishod  | Koraci ispitivanja                                                                                                                                                                                                             |
| ------------------- | -------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------- | ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| AUTH-01-T1          | Sustav: gumb za prijavu na početnoj stranici | Početna stranica `/`; neprijavljeni posjetitelj.                                                                                                                                                                                                                                                                   | Vidljiv je gumb „Prijava s Googleom” čiji `href` je `/oauth2/authorization/google`.                                             | Gumb „Prijava s Googleom” je vidljiv, a `href` je `/oauth2/authorization/google`.                                       | Prošlo | Otvoriti `/`; pronaći gumb „Prijava s Googleom”; provjeriti vidljivost i vrijednost atributa `href`.                                                                                                                           |
| AUTH-01-T2          | Sustav: poruka o neuspjeloj prijavi          | Neprijavljeni posjetitelj; ruta `/?login=error`.                                                                                                                                                                                                                                                                   | Vidljiva je poruka o neuspjeloj prijavi.                                                                                        | Prikazano je upozorenje s porukom o neuspjeloj prijavi.                                                                 | Prošlo | Otvoriti `/?login=error`; pričekati prikaz upozorenja; provjeriti tekst poruke.                                                                                                                                                |
| AUTH-01-T3          | Sustav: umjetnik na ruti organizatora        | Prijavljen `umjetnik@artconnect.test`; ruta `/my-opportunities`.                                                                                                                                                                                                                                                   | Prikazuje se stranica 403.                                                                                                      | Prikazana je stranica 403.                                                                                              | Prošlo | Prijaviti se kao umjetnik; otvoriti `/my-opportunities`; provjeriti prikaz stranice 403.                                                                                                                                       |
| AUTH-01-T4          | Sustav: organizator na ruti umjetnika        | Prijavljen `organizator@artconnect.test`; ruta `/portfolio`.                                                                                                                                                                                                                                                       | Prikazuje se stranica 403.                                                                                                      | Prikazana je stranica 403.                                                                                              | Prošlo | Prijaviti se kao organizator; otvoriti `/portfolio`; provjeriti prikaz stranice 403.                                                                                                                                           |
| AUTH-01-T5          | Sustav: zaštićena ruta bez prijave           | Neprijavljeni posjetitelj; ruta `/portfolio`.                                                                                                                                                                                                                                                                      | Vidljiv je panel „Prijava potrebna” s gumbom za prijavu.                                                                        | Prikazan je panel „Prijava potrebna” s gumbom za prijavu.                                                               | Prošlo | Otvoriti `/portfolio`; provjeriti panel „Prijava potrebna”; provjeriti vidljivost gumba za prijavu.                                                                                                                            |
| AUTH-01-T6          | Sustav: odjava                               | Prijavljen `umjetnik@artconnect.test`; ruta `/opportunities`;                                                                                                                                                                                                                                                      | Korisnik dolazi na `/`, vidi gumb za prijavu, a `GET /api/v1/me` vraća 401.                                                     | Nakon odjave preglednik je na `/`, gumb za prijavu je vidljiv, a `GET /api/v1/me` vratio je status 401.                 | Prošlo | Prijaviti se kao umjetnik; otvoriti `/opportunities`; otvoriti korisnički izbornik; kliknuti „Odjava”; pričekati da URL bude `/`; provjeriti gumb za prijavu; iz preglednika pozvati `GET /api/v1/me` i provjeriti status 401. |
| AUTH-01-T7          | Sustav: korisnički izbornik administratora   | Prijavljen `admin@artconnect.test`; Početna stranica `/`.                                                                                                                                                                                                                                                          | Vidljiva je oznaka „Administrator”, a stavke „Profil” nema.                                                                     | Oznaka „Administrator” je vidljiva, a stavke „Profil” nema.                                                             | Prošlo | Prijaviti se kao administrator; otvoriti `/`; otvoriti korisnički izbornik; provjeriti oznaku „Administrator”; provjeriti da stavke „Profil” nema.                                                                             |
| AUTH-01-T8          | Sustav: navigacija po zaglavlju              | Neprijavljeni posjetitelj, `umjetnik@`, `organizator@` i `admin@artconnect.test`; ruta `/`; tipka Tab. Očekivane stavke: posjetitelj „Prilike”; umjetnik „Prilike”, „Moj profil”, „Moj portfolio”, „Moje prijave”; organizator „Prilike”, „Moje prilike”, „Statistika”; administrator „Prilike”, „Administracija”. | Za svaku od četiri uloge tipkom Tab prolazi se po svim stavkama navigacije, svaka stavka ima fokus i odgovara `:focus-visible`. | Za sve četiri uloge tipka Tab prolazila je po svim stavkama, svaka stavka je imala fokus i odgovarala `:focus-visible`. | Prošlo | Za svaku ulogu: prijaviti se (osim posjetitelja); otvoriti `/`; pričekati da zaglavlje prikaže očekivane stavke; za svaku stavku pritiskati Tab dok ne dobije fokus; provjeriti `:focus-visible`.                              |
| AUTH-01-T9          | Sustav: jezik dokumenta                      | Početna stranica `/`; neprijavljeni posjetitelj.                                                                                                                                                                                                                                                                   | Element `<html>` ima atribut `lang="hr"`.                                                                                       | Element `<html>` ima atribut `lang="hr"`.                                                                               | Prošlo | Otvoriti `/`; pročitati atribut `lang` elementa `html` i provjeriti da je `hr`.                                                                                                                                                |

### PORT-01 — Profil umjetnika

Integracijski izvor je [ArtistProfileFlowIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/ArtistProfileFlowIT.java),
a E2E izvor [test_portfolio.py](../tests/selenium/test_portfolio.py), uz
[ProfilePage](../tests/selenium/page_objects/profile_page.py).
Zadano/Kada/Tada u tablici odgovara zapisu Given/When/Then.
Ishodi lokalnog izvođenja i poveznice na uspješna CI izvođenja za PR #358
navedeni su u §5.3.

| ID             | Zadano (Given)                                                                                | Kada (When)                                                                                                 | Tada (Then)                                                                                                                                  | Ishod                |
| -------------- | --------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- | -------------------- |
| PORT-01-IT-01  | Prijavljeni umjetnik bez spremljenog profila; dva aktivna područja.                           | Dohvati profil, spremi biografiju, opis rada, dva područja i Instagram poveznicu pa ponovno dohvati profil. | Početni GET daje 200 i prazne nizove; PUT daje 200; novi GET vraća spremljene vrijednosti.                                                   | Prošlo               |
| PORT-01-IT-02  | Prijavljeni umjetnik.                                                                         | Pokušaj spremiti `ftp://x`, zatim `javascript:alert(1)`.                                                    | Oba zahtjeva daju 400 `VALIDATION_ERROR` i `details[0].field = links[0].url`; profil nema spremljenih poveznica.                             | Prošlo (2 ulaza)     |
| PORT-01-IT-03  | Umjetnik je spremio aktivno područje koje je zatim deaktivirano izravno u bazi.               | Isti umjetnik ponovno spremi područje, a drugi ga pokuša dodati.                                            | Postojeći odabir ostaje uz 200; novi odabir odbijen je s 400 i greškom za `artFieldIds`.                                                     | Prošlo               |
| PORT-01-IT-04  | Stvarna sesija organizatora, administratora, korisnika `ONBOARDING` ili blokiranog umjetnika. | Pošalji PUT umjetničkog profila uz ispravan CSRF token.                                                     | Svi dobivaju 403: `FORBIDDEN` za organizatora i administratora, `ONBOARDING_REQUIRED` za onboarding, `USER_BLOCKED` za blokiranog umjetnika. | Prošlo (4 korisnika) |
| PORT-01-E2E-01 | Dev umjetnik na `/profile`, s praznim obrascem.                                               | Upiši biografiju, odaberi dva područja, dodaj `https://instagram.com/test`, spremi i osvježi stranicu.      | Prikazuje se „Profil spremljen”; biografija, oba područja i poveznica ostaju nakon osvježavanja.                                             | Prošlo               |
| PORT-01-E2E-02 | Dev umjetnik na `/profile`.                                                                   | Dodaj `instagram.com/test` i pokušaj spremiti.                                                              | Greška je uz URL polje; Chromeov mrežni zapis ne sadrži PUT na `/api/v1/me/artist-profile`.                                                  | Prošlo               |
| PORT-01-E2E-03 | Prijavljeni dev organizator.                                                                  | Otvori `/profile` i korisnički izbornik.                                                                    | Vidi polje „Naziv organizacije” i stavku „Profil”; nema umjetničke biografije, područja ni stavki „Moj profil” i „Moj portfolio”.            | Prošlo               |

**Usklađenje s implementacijom:** izvorni [issue #88](https://github.com/LD05-fk/Strumfovi/issues/88)
za organizatora na `/profile` navodi 403. Aktualna [ruta](../frontend/src/App.tsx)
na toj adresi prikazuje profil prema ulozi. PORT-01-E2E-03 zato provjerava
organizatorski obrazac i odsutnost umjetničkih opcija. Umjetnički API ostaje
zabranjen organizatoru, što zasebno provjerava PORT-01-IT-04.

Integracijski testovi prijavljuju korisnika preko `dev/login-as`, koriste
stvarni `SESSION` i CSRF token iz `/auth/csrf`, uz PostgreSQL iz Testcontainersa.
[PortfolioFixtures](../backend/src/test/java/hr/fer/artconnect/portfolio/it/PortfolioFixtures.java)
nakon svakog testa briše svoje korisnike, profile, poveznice, područja i sesije.
E2E koristi dev seed: prije testa sprema izvorni sadržaj profila i priprema
prazan obrazac, a nakon testa vraća sadržaj i odjavljuje sesiju, uključujući
slučaj pada testa. Testovi istog dev umjetnika izvode se redom.

### OPP-01 — Objava i uređivanje prilike

API integracijski slučajevi su u
[OpportunityApiIT](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunityApiIT.java).
Geokodiranje se pokriva postojećim
[GeocodingIntegrationTest](../backend/src/test/java/hr/fer/artconnect/opportunity/web/GeocodingIntegrationTest.java):
umjetnik dobiva `403`, a organizator `200` s rezultatima lažnog Nominatima.
E2E slučajevi su u
[test_opportunities.py](../tests/selenium/test_opportunities.py), uz page
objekte [OpportunityFormPage](../tests/selenium/page_objects/opportunity_form_page.py)
i [OpportunityDetailPage](../tests/selenium/page_objects/opportunity_detail_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| OPP-01-IT-01 | Prilika u `PREPARATION` vlasnika O1; prijavljen je drugi organizator O2. | O2 pošalje `PUT /api/v1/opportunities/{id}`. | 403 `FORBIDDEN`; naslov, opis i vlasnik u bazi ostaju nepromijenjeni. | Prošlo |
| OPP-01-IT-02 | Prilika u `PREPARATION`; prijavljen je njezin vlasnik O1. | O1 ažurira naslov i opis preko `PUT /api/v1/opportunities/{id}`. | 200; odgovor i baza sadrže nove vrijednosti, status i vlasnik ostaju nepromijenjeni. | Prošlo |
| OPP-01-IT-03 | Prijavljen umjetnik A1; geokodiranje koristi lažni Nominatim. | A1 pozove `GET /api/v1/geocoding/search`. | 403 `FORBIDDEN`; postojeći slučaj u `GeocodingIntegrationTest.umjetnikDobiva403`. | Prošlo (postojeći test) |
| OPP-01-IT-04 | Prijavljen organizator O1; lažni Nominatim vraća jedan rezultat. | O1 pozove `GET /api/v1/geocoding/search`. | 200 s rezultatom lažnog Nominatima; postojeći slučaj u `GeocodingIntegrationTest.organizatorNaCekanjuDobivaGeokodiraneRezultateIzLaznogNominatima`. | Prošlo (postojeći test) |
| OPP-01-E2E-01 | Prijavljen dev organizator; katalogi su dostupni. | Ispuni fizičku priliku, klikne kartu za ručno postavljanje oznake i spremi. | Otvara se detalj; status je „U pripremi – vidljivo samo vama”, a karta prikazuje oznaku. | Prošlo |
| OPP-01-E2E-02 | Prijavljen dev organizator na obrascu nove prilike. | Ispuni online priliku bez poveznice i pokuša spremiti. | Uz polje poveznice se prikaže greška; POST zahtjev za spremanje nije poslan. | Prošlo |
| OPP-01-E2E-03 | Prijavljen dev umjetnik. | Otvori `/organizer/opportunities/new`. | Prikazana je stranica 403. | Prošlo |
| OPP-01-E2E-04 (`external`) | Prijavljen dev organizator; ručna provjera prije predaje. | Unese „Unska 3” i „Zagreb” te jednom klikne „Pronađi na karti”. | Prikazuje se barem jedan kandidat i oznaka je postavljena. Test se ne pokreće u CI-ju. | Prošlo (ručno) |

Integracijski testovi nasljeđuju čišćenje baze iz `IntegrationTestBase` i
postavljaju O1/O2 te priliku za svaki test. Geokodiranje koristi postojeći
lokalni lažni HTTP poslužitelj — automatizirani testovi ne pozivaju stvarni
Nominatim. E2E fixture stvara jedinstven naslov i nakon testa briše samo
priliku tog naslova. CI izvodi E2E testove s `-m "not external"`; vanjski test
treba ručno pokrenuti jednom i rezultat zabilježiti u §5.3.

### OPP-02 — Javna pretraga prilika

Izvori su [OpportunitySearchIntegrationTest](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunitySearchIntegrationTest.java)
(42 provjere nad `GET /api/v1/opportunities`, PostgreSQL iz Testcontainersa) i
[OpportunityServiceTest](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunityServiceTest.java)
(jedinične provjere pravila pretrage bez baze). Skup prilika postavlja se
izravno u bazu jer se ispituju filtriranje i vidljivost, a ne stvaranje prilike.
Pripremljene su četiri javno vidljive prilike (tri `OPEN`, jedna `CLOSED`) i
četiri koje pretraga nikad ne smije vratiti: nacrt, arhivirana, skrivena od
administratora i prilika blokiranog organizatora.

| ID           | Zadano (Given)                                                                    | Kada (When)                                                                                                                                                                                                                         | Tada (Then)                                                                                                                                                                                                                                                                                                                                    | Ishod                  |
| ------------ | --------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------- |
| OPP-02-IT-01 | Osam prilika u bazi, od kojih su tri `OPEN`.                                      | Neprijavljeni posjetitelj pozove `GET /opportunities` bez parametara.                                                                                                                                                               | 200 s točno tri prilike poredane po roku uzlazno; `meta` je `page=1, pageSize=20, total=3`; sažetak sadrži vrstu, područja, lokaciju, koordinate i organizatora, a ne opis; online prilika nema grad ni koordinate.                                                                                                                            | Prošlo                 |
| OPP-02-IT-02 | Nacrt, arhivirana i skrivena prilika vlasnika te prilika blokiranog organizatora. | Pretragu po svim javnim statusima izvede anonimni posjetitelj, pa vlasnik prilika, pa administrator.                                                                                                                                | Sva tri pozivatelja dobivaju iste četiri javno vidljive prilike; nejavne se ne pojavljuju ni vlasniku ni administratoru.                                                                                                                                                                                                                       | Prošlo (3 pozivatelja) |
| OPP-02-IT-03 | Pripremljeni skup prilika.                                                        | 25 upita: svaki filtar zasebno (`q`, `artFieldIds`, `typeIds`, `city`, `locationType`, `statuses`, raspon roka) i u kombinaciji.                                                                                                    | Svaki upit vraća točno očekivani podskup i `meta.total`; više vrijednosti istog filtra djeluje kao „ili”, različiti filtri kao „i”; `city` je točno podudaranje bez obzira na velika i mala slova i isključuje online prilike; `q` ne korjenuje (`slikar` ne nalazi „slikare”); nepostojeći UUID šifrarnika daje praznu stranicu, a ne grešku. | Prošlo (25 ulaza)      |
| OPP-02-IT-04 | Tri otvorene prilike s različitim rokovima i datumima objave.                     | `sort=-deadline`, `sort=-publishedAt` te straničenje `pageSize=2` za stranice 1 i 2.                                                                                                                                                | Poredak odgovara traženom polju i smjeru; `meta.total` ostaje 3 na svakoj stranici; druga stranica vraća preostalu prilika bez ponavljanja.                                                                                                                                                                                                    | Prošlo                 |
| OPP-02-IT-05 | Javna ruta pretrage.                                                              | Devet neispravnih upita: `statuses=PREPARATION`, nepoznata enumeracija, obrnut raspon roka, neispravan datum, neispravan UUID, nepoznata vrsta lokacije, `pageSize=101`, `page=0`, nepodržano sortiranje; dodatno `q` od 101 znaka. | Svi vraćaju 400 `VALIDATION_ERROR`, a `error.details[].field` navodi upravo pogrešni parametar.                                                                                                                                                                                                                                                | Prošlo (10 ulaza)      |
| OPP-02-IT-06 | Stranica s tri prilike, od kojih jedna ima dva područja umjetnosti.               | Pretraga uz nadziran `JdbcClient`.                                                                                                                                                                                                  | Izvedena su točno tri SQL upita (`COUNT(*)`, stranica prilika i jedan upit za sva područja stranice), pa nema N+1 upita za područja.                                                                                                                                                                                                           | Prošlo                 |
| OPP-02-IT-07 | Prazna testna baza s indeksima iz `008-opportunities.yaml`.                       | `EXPLAIN` punotekstnog upita i upita po statusu s uvjetima vidljivosti, uz isključen sekvencijalni prolaz.                                                                                                                          | Planovi koriste `ix_opp_fts` odnosno `ix_opp_public`.                                                                                                                                                                                                                                                                                          | Prošlo                 |
| OPP-02-UT-01 | Servis pretrage s nadomjesnim repozitorijem.                                      | Pretraga bez statusa, sa statusom `PREPARATION`, s obrnutim rasponom roka, s istim datumom od i do te s praznim `q` i `city`.                                                                                                       | Zadani status je `OPEN`; nejavni status i obrnut raspon vraćaju `VALIDATION_ERROR` s poljem `statuses` odnosno `deadlineFrom`; granice raspona postaju cijeli dan u zoni `Europe/Zagreb` (gornja granica je početak sljedećeg dana); prazni `q` i `city` ne ulaze u filtar.                                                                    | Prošlo (5 provjera)    |

**Ograničenje OPP-02-IT-07:** plan se traži uz `enable_seqscan = off` jer je
ispitni skup premali da bi ga planer sam odbacio. Test zato dokazuje da je
indeks _upotrebljiv_ za dani oblik upita — što je i svrha, jer bi promjena
izraza (druga konfiguracija punotekstne pretrage ili uvjet vidljivosti predan
kao parametar) indeks učinila neupotrebljivim. Ne dokazuje da ga planer odabire
na produkcijskoj količini podataka; mjerenje odziva pod opterećenjem je DOC-41.

#### OPP-02-TEST — vidljivost, filtri, karta i detalj

Slučajevi zadatka OPP-02-TEST, koji povezuju pretragu i detalj prilike, nalaze
se u
[OpportunityApiIT](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunityApiIT.java)
i
[OpportunitySearchPerformanceIT](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunitySearchPerformanceIT.java)
(naziv metode u zagradi). E2E slučajevi su u
[test_opportunities.py](../tests/selenium/test_opportunities.py) (funkcije
`test_opp_02_*`), uz page objekte
[OpportunitySearchPage](../tests/selenium/page_objects/opportunity_search_page.py)
i [OpportunityDetailPage](../tests/selenium/page_objects/opportunity_detail_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| OPP-02-IT-08 | O1 ima priliku u `PREPARATION`, arhiviranu i skrivenu (`hidden_by_admin = true` u bazi). | Anonimni pretražuje sa svim javnim statusima i otvara detalje; zatim detalje otvaraju O1 i administrator (`nejavnePrilikeNisuUAnonimnojPretraziAliIhVlasnikIAdministratorOtvaraju`). | Pretraga je prazna, anonimni dobiva 404 `NOT_FOUND` za sva tri detalja; O1 i administrator dobivaju 200. | Prošlo |
| OPP-02-IT-09 | Blokirani organizator OB ima `OPEN` priliku. | Anonimni pretražuje i otvara detalj (`prilikaBlokiranogOrganizatoraNijeJavnoVidljiva`). | Prilika nije u rezultatima; detalj vraća 404 `NOT_FOUND`. | Prošlo |
| OPP-02-IT-10 | Organizator sa statusom `DELETED` ima `OPEN` priliku. | Anonimni otvara detalj i pretražuje (`prilikaObrisanogOrganizatoraJeJavnaSAnonimiziranimImenom`). | 200; u detalju i u rezultatu pretrage `organizer.displayName = "Obrisani korisnik"`. | Prošlo |
| OPP-02-IT-11 | Prilike u gradovima „Zagreb”, „ZAGREB”, „Split” i jedna online. | `city=zagreb` (`filtarGradaNeRazlikujeVelikaIMalaSlovaIIzostavljaOnlinePrilike`). | Vraćaju se samo dvije zagrebačke, bez obzira na velika i mala slova. | Prošlo |
| OPP-02-IT-12 | Prilike samo s prvim, samo s drugim, s oba i s trećim područjem. | Dva `artFieldIds` (prvo i drugo) (`dvaPodrucjaVracajuPrilikeSBaremJednimBezDuplikata`). | Točno tri prilike, svaka jednom; prilika s oba područja nije udvostručena. | Prošlo |
| OPP-02-IT-13 | Rok 31. 12. 2026. u 23:30 po zagrebačkom vremenu i rok 1. 1. 2027. u 00:30. | `deadlineFrom=deadlineTo=2026-12-31` (`istiDatumOdIDoObuhvacaRokKasnoNavecerPoZagrebackomVremenu`). | Vraća se samo prva prilika (rok `2026-12-31T22:30:00Z`). | Prošlo |
| OPP-02-IT-14 | Naslov „Ljetna izložba keramike”. | `q=keramike`, zatim `q=slikarstvo` (`kljucnaRijecPretrazujeCijeleRijeciNaslova`). | Prvi upit vraća priliku, drugi prazan rezultat. | Prošlo |
| OPP-02-IT-15 | 25 javnih prilika; parovi dijele rok. | Dvaput `page=2&pageSize=10&sort=-deadline` (`drugaStranicaSilaznoPoRokuJeStabilna`). | `meta.total = 25`, 10 stavki silazno po roku, unutar istog roka po ID-u; oba poziva vraćaju isti poredak. | Prošlo |
| OPP-02-PERF-01 | 2000 prilika (fiksno sjeme: statusi, rokovi, 40 gradova, online, arhivirane, skrivene, 2 blokirana organizatora) i `ANALYZE`. | Pretraga s `q=keramike`, s `city=Zagreb` i sa zadanim sortiranjem; `EXPLAIN (ANALYZE)` stvarnih SQL upita koje je API izvršio (`upitPretrageKoristiIndeksIBrzJe`). | Brojanje s `q` koristi `ix_opp_fts`, brojanje s `city` koristi `ix_opp_city_lower`, stranica sa zadanim sortiranjem koristi `ix_opp_public`; svaki upit (brojanje i stranica) traje < 200 ms. | Prošlo (3 ulaza) |
| OPP-02-E2E-01 | Tri otvorene prilike s jedinstvenom riječi u naslovu: dvije u Zagrebu, jedna online. | Anonimni posjetitelj traži tu riječ i u filtar „Grad” upiše „Zagreb”, zatim osvježi stranicu. | Prikazuju se dvije kartice; URL sadrži `city=Zagreb`; nakon osvježavanja ostaju iste dvije kartice i vrijednost filtra. | Prošlo |
| OPP-02-E2E-02 | Isti rezultati pretrage. | Posjetitelj prebaci na „Karta”, klikne oznaku i „Detalji” u skočnom prozoru. | Na karti su dvije oznake, atribucija „OpenStreetMap” i obavijest „Prilike bez lokacije: 1.”; otvara se detalj te prilike. | Prošlo |
| OPP-02-E2E-03 | Postoje javne prilike. | Posjetitelj traži nepostojeću ključnu riječ i klikne „Očisti filtre”. | Prikazuje se „Nema prilika za odabrane filtre”; nakon čišćenja URL nema `q`, a popis ima rezultate. | Prošlo |

**Indeksi u OPP-02-PERF-01:** pretraga izvodi dva upita. Brojanje nema
sortiranja, pa planer filtar po ključnoj riječi ili gradu provodi kroz
`ix_opp_fts` odnosno `ix_opp_city_lower`. Stranica (`ORDER BY deadline LIMIT 20`)
na ovoj količini podataka čita `ix_opp_public` već poredan po roku i staje nakon
20 pogodaka, i kad je zadan filtar; to je za upit s ograničenjem jeftiniji put.
Test zato provjerava indeks na upitu koji ga stvarno koristi. Za razliku od
OPP-02-IT-07, planer ovdje sam bira indeks (bez `enable_seqscan = off`). Ishod
ovisi o količini i razdiobi podataka, pa test ne zamjenjuje mjerenje pod
opterećenjem (DOC-41).

### OPP-03 — Moje prilike i upravljanje statusom

API integracijski slučajevi su u
[OpportunityApiIT](../backend/src/test/java/hr/fer/artconnect/opportunity/OpportunityApiIT.java)
(naziv metode u zagradi). E2E slučajevi su u
[test_opportunities.py](../tests/selenium/test_opportunities.py) (funkcije
`test_opp_03_*`), uz page objekte
[MyOpportunitiesPage](../tests/selenium/page_objects/my_opportunities_page.py),
[OpportunitySearchPage](../tests/selenium/page_objects/opportunity_search_page.py)
i [OpportunityDetailPage](../tests/selenium/page_objects/opportunity_detail_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| OPP-03-IT-01 | Prilika u `PREPARATION` organizatora O1, rok u budućnosti. | O1 redom traži `OPEN`, `CLOSED`, `OPEN`, `CLOSED`, `SELECTION` preko `POST /opportunities/{id}/status` (`vlasnikObjavljujeZatvaraPonovnoOtvaraIZapocinjeOdabir`). | Svaki korak vraća 200 s novim statusom; `GET /opportunities?statuses=SELECTION` vraća upravo tu priliku. | Prošlo |
| OPP-03-IT-02 | Prilika O1 u `CLOSED`, sat pomaknut iza roka. | O1 traži `OPEN` (`zatvorenaPrilikaSIsteklimRokomSeNeMozePonovnoOtvoriti`). | 409 `DEADLINE_PASSED`; status u bazi ostaje `CLOSED`. | Prošlo |
| OPP-03-IT-03 | Prilika O1 u `SELECTION`. | O1 traži `OPEN`, zatim `CLOSED` (`prilikaUOdabiruNeMozeNatragUOtvorenoIliZatvoreno`). | Oba zahtjeva vraćaju 409 `INVALID_STATUS_TRANSITION`; status ostaje `SELECTION`. | Prošlo |
| OPP-03-IT-04 | Otvorena prilika O1; prijavljen je drugi organizator O2. | O2 arhivira, briše i mijenja status prilike (`drugiOrganizatorNeMozeArhiviratiObrisatiNiMijenjatiStatusTudePrilike`). | Sva tri zahtjeva vraćaju 403 `FORBIDDEN`; status, oznaka arhiviranja i vlasnik u bazi su nepromijenjeni. | Prošlo |
| OPP-03-IT-05 | O1 ima otvorenu i jednu neobjavljenu priliku. | O1 arhivira otvorenu priliku i dohvati `GET /me/opportunities?archived=true` i `?archived=false` (`arhiviranaPrilikaJeSamoNaPopisuArhiviranihMojihPrilika`). | Arhiviranje vraća status `CLOSED`; arhivirana prilika jedina je s `archived=true`, a s `archived=false` je samo druga prilika. | Prošlo |
| OPP-03-IT-06 | Prilika O1 bez prijava. | O1 pošalje `DELETE /opportunities/{id}` (`vlasnikBriseSvojuPrilikuBezPrijava`). | 204; detalj prilike vraća 404 `NOT_FOUND`, a „Moje prilike” su prazne. | Prošlo |
| OPP-03-E2E-01 | Dev organizator ima priliku „U pripremi”. | Na „Moje prilike” odabere „Objavi” i potvrdi, zatim anonimni posjetitelj pretraži `/opportunities`. | Status postaje „Otvorena”; anonimni posjetitelj vidi priliku u rezultatima pretrage. | Prošlo |
| OPP-03-E2E-02 | Dev organizator ima otvorenu priliku. | Odabere „Zatvori prijave”, pa „Ponovno otvori prijave”. | Status ide „Zatvorena” (`CLOSED`), pa „Otvorena” (`OPEN`). | Prošlo |
| OPP-03-E2E-03 | Dev organizator ima priliku bez prijava. | Odabere „Obriši” i potvrdi, zatim otvori URL prilike. | Prilika nestaje s popisa; detalj prikazuje „Prilika ne postoji ili nije dostupna.” | Prošlo |
| OPP-03-E2E-04 | Dev organizator ima otvorenu, javno vidljivu priliku. | Odabere „Arhiviraj” i potvrdi, zatim otvori karticu „Arhivirane”. | Prilika nestaje s kartice „Aktivne”, na kartici „Arhivirane” ima status „Zatvorena”, a javna pretraga po svim javnim statusima je ne vraća. | Prošlo |

Integracijski testovi nasljeđuju čišćenje baze iz `IntegrationTestBase`, a O1 i
O2 nastaju kao novi redovi `users` u svakom testu. Vrijeme daje lažni `Clock`,
pa se istek roka provjerava pomicanjem sata, bez izmjene retka u bazi. E2E
fixture `managed_opportunity` stvara priliku kroz API (po potrebi je i objavi),
s jedinstvenom riječi u naslovu, i nakon testa briše samo nju; očekivani 404
nakon testa brisanja nije greška čišćenja. Sučelje prikazuje statuse kao
„U pripremi”, „Otvorena” i „Zatvorena”, pa E2E provjerava te natpise umjesto
izraza „Otvoreno za prijave” i „Prijave zatvorene” iz opisa zadatka.

### OPP-04 — Automatsko zatvaranje i zaštite brisanja

| ID            | Zadano (Given)                                                             | Kada (When)                             | Tada (Then)                                                                                                                                                  | Ishod  |
| ------------- | -------------------------------------------------------------------------- | --------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------ |
| OPP-04-IT-01  | `OPEN` prilika s rokom u prošlosti.                                      | Pozove se `closeExpired()`.             | Status je `CLOSED`; `GET /opportunities` (zadano `OPEN`) je ne vraća, a s `statuses=CLOSED` je vraća.                                                          | Prošlo |
| OPP-04-IT-02  | Prilika automatski zatvorena.                                              | O1 traži `CLOSED→OPEN`.               | 409 `DEADLINE_PASSED`.                                                                                                                                       | Prošlo |
| OPP-04-IT-03  | Prilika automatski zatvorena; O1 je uređivanjem postavio rok u budućnosti. | O1 traži `OPEN`.                        | 200 i status `OPEN`.                                                                                                                                         | Prošlo |
| OPP-04-IT-04  | `OPEN` prilika s rokom u budućnosti.                                       | Pozove se `closeExpired()`.             | Status ostaje `OPEN`.                                                                                                                                        | Prošlo |
| OPP-04-IT-05  | Prilika s jednom prijavom (`SUBMITTED`).                                   | O1 pozove `DELETE`.                     | 409 `HAS_APPLICATIONS`; prilika i dalje postoji.                                                                                                             | Prošlo |
| OPP-04-IT-06  | Arhivirana prilika s prijavom umjetnika A1.                                | A1 otvori detalj prilike.               | A1 dobiva 200; anonimni posjetitelj dobiva 404.                                                                                                              | Prošlo |
| OPP-04-E2E-01 | Prilika s prijavom (umetnutom u bazu).                                     | Organizator odabere „Obriši” i potvrdi. | Prikazuje se dijalog „Prilika „{title}” ima prijave pa je nije moguće obrisati. Želite li je arhivirati?”, a odabir „Arhiviraj” premješta priliku na karticu „Arhivirane”. | Prošlo |


### PORT-02 — Prethodne izložbe

Zahtjevi su u [issueu #94](https://github.com/LD05-fk/Strumfovi/issues/94).
Scenariji proširuju [ArtistProfileFlowIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/ArtistProfileFlowIT.java)
i [test_portfolio.py](../tests/selenium/test_portfolio.py), uz
[ProfilePage](../tests/selenium/page_objects/profile_page.py).

| ID             | Zadano (Given)                                                                       | Kada (When)                                                                                        | Tada (Then)                                                                                                                 | Ishod                             |
| -------------- | ------------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------- | --------------------------------- |
| PORT-02-IT-01  | Umjetnik sa stvarnom sesijom i CSRF tokenom.                                         | Doda izložbu, promijeni mjesto i obriše je; nakon svake radnje dohvati `GET /api/v1/artists/{id}`. | POST daje 201, PUT 200, DELETE 204; `pastExhibitions` sadrži dodanu izložbu, zatim novo mjesto, a nakon brisanja je prazan. | Prošlo                            |
| PORT-02-IT-02  | Prijavljeni umjetnik bez izložbi.                                                    | Pokuša dodati izložbu s godinom sljedeće godine prema vremenskoj zoni aplikacije.                  | 400 `VALIDATION_ERROR` uz polje `year`; javni profil i dalje nema izložbi.                                                  | Prošlo                            |
| PORT-02-IT-03  | Izložba jednog umjetnika i sesija drugog umjetnika.                                  | Drugi umjetnik pokuša promijeniti mjesto izložbe.                                                  | 404 `NOT_FOUND`; mjesto na vlasnikovu javnom profilu ostaje nepromijenjeno.                                                 | Prošlo                            |
| PORT-02-IT-04  | Stvarna sesija organizatora ili korisnika `ONBOARDING`; postojeća izložba umjetnika. | Pošalje POST, PUT i DELETE uz ispravan CSRF token.                                                 | Svaka radnja daje 403: organizatoru `FORBIDDEN`, korisniku `ONBOARDING` `ONBOARDING_REQUIRED`.                              | Prošlo (2 korisnika, po 3 radnje) |
| PORT-02-E2E-01 | Dev umjetnik na `/profile`; jedinstven naslov testne izložbe.                        | Doda naslov, godinu i mjesto, promijeni mjesto te obriše izložbu uz potvrdu.                       | Popis nakon dodavanja prikazuje izložbu, nakon uređivanja novo mjesto, a nakon brisanja više nema tog naslova.              | Prošlo                            |

Integracija koristi PostgreSQL iz Testcontainersa i `PortfolioFixtures`, koji
nakon testa briše korisnike i pripadajuće izložbe, profile i sesije. E2E fixture
`past_exhibition_artist` čisti vlastitu testnu izložbu i kod pada, bez brisanja
postojećih izložbi. Testovi ne ovise o redoslijedu; zbog zajedničkog dev korisnika
E2E se izvodi redom. [Upute za pokretanje](../tests/Readme.md) navode ciljane naredbe.

### PORT-03 — Djela u portfoliju

Zahtjevi su u [issueu #103](https://github.com/LD05-fk/Strumfovi/issues/103).
API scenariji su u [ArtworkLifecycleIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/ArtworkLifecycleIT.java),
a E2E scenariji u [test_portfolio.py](../tests/selenium/test_portfolio.py).
Postojeći [test_auth.py](../tests/selenium/test_auth.py) pokriva organizatorov 403.

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| PORT-03-IT-01 | Umjetnik sa stvarnom sesijom i CSRF tokenom. | Stvori javno djelo, promijeni ga u privatno i obriše ga. | POST daje 201 i djelo je javno; PUT daje 200 i posjetitelj ga ne vidi, a vlasnik ga vidi; DELETE daje 204 i vlasnikov popis je prazan. | Prošlo |
| PORT-03-IT-02 | 25 javnih djela s različitim vremenima nastanka. | Posjetitelj dohvati drugu stranicu s `pageSize=10`. | Deset očekivanih djela u poretku od najnovijeg, `meta.page=2`, `meta.pageSize=10`, `meta.total=25`. | Prošlo |
| PORT-03-IT-03 | Djelo jednog umjetnika i stvarna sesija drugog umjetnika. | Drugi umjetnik pošalje PUT i DELETE. | Oba daju 404 `NOT_FOUND`; djelo ostaje javno i nepromijenjeno. | Prošlo |
| PORT-03-IT-04 | Stvarna sesija organizatora ili korisnika `ONBOARDING`. | Pošalje POST, PUT i DELETE uz ispravan CSRF token. | Sve radnje daju 403: organizatoru `FORBIDDEN`, korisniku `ONBOARDING` `ONBOARDING_REQUIRED`. | Prošlo |
| PORT-03-E2E-01 | Umjetnik na `/portfolio/artworks/new`. | Spremi obrazac bez naslova, godine i tehnike. | Uz sva tri polja prikazuju se odgovarajuće poruke obaveznosti. | Prošlo |
| PORT-03-E2E-02 | Javno testno djelo vidljivo neprijavljenom posjetitelju. | Vlasnik u obrascu odabere „Privatno” i spremi. | Djelo ostaje na vlasnikovu popisu, a nakon novog otvaranja javnog portfolija bez prijave više nije prikazano. | Prošlo |
| PORT-03-E2E-03 | Javno testno djelo vidljivo vlasniku i posjetitelju. | Vlasnik ga obriše s popisa uz potvrdu u dijalogu. | Djelo nestaje s vlastitog popisa i javnog portfolija. | Prošlo |
| PORT-03-E2E-04 | Prijavljeni organizator. | Izravno otvori `/portfolio`. | Vidi stranicu 403; koristi se postojeći test `organizer-forbidden-from-portfolio`. | Prošlo |

Integracija koristi `PortfolioFixtures`, PostgreSQL iz Testcontainersa i
privremeni korijen pohrane `@TempDir`. Nakon svakog testa brišu se njegovi
korisnici, djela i sesije. E2E fixture `public_artwork` kroz API priprema i
briše samo svoje djelo, uključujući čišćenje nakon pada. Testovi se izvode
redom zbog zajedničkog dev korisnika; svaki priprema vlastite podatke.
[Upute za testove](../tests/Readme.md#djela-u-portfoliju-port-03-test) navode ciljane naredbe.
### PORT-04 — Slike djela i datoteke

Zahtjevi su u [issueu #110](https://github.com/LD05-fk/Strumfovi/issues/110).
Scenariji koriste postojeći [ArtworkLifecycleIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/ArtworkLifecycleIT.java),
novi [FileAccessIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/FileAccessIT.java)
i [test_portfolio.py](../tests/selenium/test_portfolio.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| PORT-04-IT-01 | Vlasnik djela sa stvarnom sesijom i CSRF tokenom. | Učita tri slike, pokuša četvrtu, obriše jednu i učita zamjenu. | 201 za prve tri, 409 `IMAGE_LIMIT_REACHED` za četvrtu, 204 za brisanje i 201 za zamjenu. Obrisana datoteka i njezini metapodaci nestaju. | Prošlo |
| PORT-04-IT-02 | Djelo s tri slike učitane kroz API. | Vlasnik obriše djelo. | 204; nema djela, redova `artwork_images` i `stored_files` ni datoteka na disku. Stari URL-ovi slika daju 404. | Prošlo |
| PORT-04-IT-03 | Vlasnik djela bez slika. | Učita PDF, tekst preimenovan u `.png` i JPG od 5 MiB + 1 B. | 415 `UNSUPPORTED_FILE_TYPE`, 415 `UNSUPPORTED_FILE_TYPE`, 413 `FILE_TOO_LARGE`; baza i disk ostaju bez slika. | Prošlo |
| PORT-04-IT-04 | Postojeća slika i stvarna sesija drugog umjetnika, organizatora ili korisnika `ONBOARDING`. | Pokuša učitati i obrisati sliku. | Drugi umjetnik dobiva 404 `NOT_FOUND`, organizator 403 `FORBIDDEN`, a `ONBOARDING` 403 `ONBOARDING_REQUIRED`. Vlasnikova slika ostaje. | Prošlo |
| PORT-04-IT-05 | Javno djelo sa stvarno učitanim JPG-om i PNG-om. | Posjetitelj dohvati datoteke; zatim vlasnik promijeni djelo u privatno. | Javne slike vraćaju 200, izvorne bajtove, ispravan tip i javni cache. Privatne slike vide samo vlasnik i administrator uz `private, no-store`; posjetitelj i drugi umjetnik dobivaju 404. | Prošlo |
| PORT-04-E2E-01 | Prijavljeni umjetnik na obrascu novog djela. | Stvori javno djelo, učita `art.jpg` i `art.png`, osvježi stranicu i doda treću sliku. | Nakon stvaranja dolazi na `/portfolio/artworks/:id`, vidi dvije učitane sličice i „2/3 slike”; s trećom slikom gumb ostaje vidljiv i onemogućen. | Prošlo |
| PORT-04-E2E-02 | Djelo s tri slike. | Umjetnik ukloni jednu uz potvrdu i doda novu. | Brojač pada na 2/3, dodavanje je ponovno omogućeno, a nova slika vraća broj na 3/3. | Prošlo |
| PORT-04-E2E-03 | Umjetnik u obrascu djela bez slika. | Odabere `document.pdf` ili `big.jpg`. | Vidi „Dopuštene su samo JPG i PNG slike” ili „Slika je veća od 5 MB”; nema dodanih sličica. | Prošlo |

Granica od „5 MB” u poruci znači 5 × 1024 × 1024 bajtova, kao u postavkama
aplikacije. Mali JPG i PNG su stvarne slike iz repozitorija; veliki JPG stvara
fixture. JUnit automatski briše privremeni korijen pohrane, a E2E fixture briše
samo svoje djelo, uključujući njegove slike i datoteke. Testovi ne ovise o
redoslijedu; zbog zajedničkog dev korisnika Selenium se izvodi bez paralelizacije.
Uspješni E2E scenarij stvara djelo kroz sučelje radi provjere preusmjeravanja;
fixture ga poslije pronalazi po jedinstvenom naslovu i briše kroz API. Za
nevaljane datoteke djelo se priprema kroz API, kako navodi #110.
Naredbe i izvještaji opisani su u [uputama za testove](../tests/Readme.md#slike-djela-i-datoteke-port-04-test).

### AUTH-02-TEST — Odabir uloge pri prvoj prijavi

| ID         | Zadano                                            | Kada                                                                                     | Tada                                                                                                                   | Ishod  |
| ---------- | ------------------------------------------------- | ---------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------- | ------ |
| AUTH-02-T1 | Prijavljen `novi@artconnect.test` (`ONBOARDING`). | Otvori zaštićenu rutu `/profile`.                                                        | Preusmjeren je na `/onboarding`.                                                                                       | Prošlo |
| AUTH-02-T2 | `novi@artconnect.test` na `/onboarding`.          | Ne odabere ulogu.                                                                        | Gumb „Potvrdi” je onemogućen.                                                                                          | Prošlo |
| AUTH-02-T3 | `novi@artconnect.test` na `/onboarding`.          | Odabere „Umjetnik” i potvrdi.                                                            | Dolazi na `/profile`, izbornik prikazuje oznaku „Umjetnik”, a ponovni posjet `/onboarding` preusmjerava na `/profile`. | Prošlo |
| AUTH-02-T4 | Google račun za testiranje                        | Prijavi se Googleom, odabere ulogu i potvrdi, odjavi se i ponovno prijavi istim računom. | Nakon prve prijave je na `/onboarding`, nakon potvrde na `/profile`, a nakon ponovne prijave na `/`.                   | Prošlo |

### AUTH-03-TEST — Profil organizatora

| ID | Zadano | Kada | Tada | Ishod |
| --- | --- | --- | --- | --- |
| AUTH-03-T1 | `novi@artconnect.test` (svježe stanje) | Odabere „Organizator”. | Na `/profile` vidi profil organizatora s oznakom „Odobren”. | Prošlo. |
| AUTH-03-T2 | Prijavljen `organizator@artconnect.test`.| Promijeni naziv u „Galerija E2E”, spremi i osvježi stranicu. | Polje prikazuje „Galerija E2E”. |Prošlo.|
| AUTH-03-T3 | Prijavljen `organizator@artconnect.test`. | Upiše 201 znak. | Vidi validacijsku grešku i spremanje se ne šalje. | Prošlo |

### AUTH-04-TEST — Brisanje računa

E2E izvor je [test_account_deletion.py](../tests/selenium/test_account_deletion.py), uz
[DeleteAccountDialog](../tests/selenium/page_objects/delete_account_dialog.py) i
[OpportunityApplicationsPage](../tests/selenium/page_objects/opportunity_applications_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| AUTH-04-E2E-01 | Prijavljen `umjetnik@artconnect.test`. | U dijalogu „Brisanje računa” upiše „obrisi” malim slovima. | Gumb „Obriši račun” ostaje onemogućen. | Prošlo |
| AUTH-04-E2E-02 | Prijavljen `umjetnik@artconnect.test`, u dijalogu je upisano „OBRISI”. | Odabere „Odustani”. | Dijalog se zatvara, a korisnik ostaje prijavljen. | Prošlo |
| AUTH-04-E2E-03 | Umjetnik ima javno djelo sa slikom i prijavu na `OPEN` priliku organizatora. | Upiše „OBRISI” i potvrdi. | Dolazi na `/` s porukom „Vaš račun je obrisan.” i gumbom za prijavu; profil i slika, prije brisanja javno dostupni, vraćaju 404; organizator u popisu prijava vidi autora „Obrisani korisnik”. | Prošlo |
| AUTH-04-E2E-04 | Organizator ima priliku u statusu `OPEN`. | Obriše račun kroz dijalog. | Prilika je `CLOSED`, a organizator je „Obrisani korisnik”. | Prošlo |
| AUTH-04-E2E-05 | `admin@artconnect.test` je jedini aktivni administrator. | Upiše „OBRISI” i potvrdi. | Dijalog prikazuje poruku za `LAST_ADMIN`, a korisnik ostaje prijavljen. | Prošlo |
| AUTH-04-E2E-06 | Prijavljen `novi@artconnect.test` (`ONBOARDING`). | Obriše račun kroz dijalog. | Dolazi na `/` kao neprijavljen posjetitelj. | Prošlo |
| AUTH-04-E2E-07 | Račun `umjetnik@artconnect.test` je obrisan. | Pozove se `POST /api/v1/dev/login-as` s tom adresom. | Odgovor je 404 `NOT_FOUND`. | Prošlo |

### PORT-05 — Javni portfolio i matrica vidljivosti

Integracijski izvor je [PortfolioVisibilityIT](../backend/src/test/java/hr/fer/artconnect/portfolio/it/PortfolioVisibilityIT.java)
za redoslijed polja i blokirani profil. Provjere privatnih/skrivenih djela i
blokiranog umjetnika na rutama djela nalaze se u
[ArtworkReadIntegrationTest](../backend/src/test/java/hr/fer/artconnect/artwork/ArtworkReadIntegrationTest.java),
a provjere slika u
[FileDownloadIntegrationTest](../backend/src/test/java/hr/fer/artconnect/file/web/FileDownloadIntegrationTest.java).
Ostali javni statusi profila ostaju pokriveni u
[ArtistPublicProfileIntegrationTest](../backend/src/test/java/hr/fer/artconnect/artist/ArtistPublicProfileIntegrationTest.java).
E2E izvor je [test_portfolio.py](../tests/selenium/test_portfolio.py) s page
objektom [PublicPortfolioPage](../tests/selenium/page_objects/public_portfolio_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| PORT-05-IT-01 | Umjetnik s tri područja različitih kataloških pozicija i dvije poveznice. | Spremi profil obrnutim redoslijedom područja uz stvarnu sesiju i CSRF token pa anonimno dohvati `GET /api/v1/artists/{id}`. | Profil vraća područja prema kataloškoj poziciji (ne redoslijedu slanja), poveznice redom kojim su spremljene, a `participations` je prazan. | Prošlo |
| PORT-05-IT-02 | Umjetnik ima javno, privatno i administrativno skriveno djelo. | Posjetitelj čita popis i detalj; vlasnik i administrator čitaju privatno djelo. | Popis sadrži samo javno djelo; detalj privatnog i skrivenog djela je 404; vlasnik i administrator dobivaju 200 za privatno djelo, a vlasnik vidi `hiddenByAdmin=true`. | Prošlo |
| PORT-05-IT-03 | Privatno i skriveno djelo imaju slike. | Posjetitelj, vlasnik i administrator čitaju datoteke slika. | Posjetitelju su privatna i skrivena slika 404; vlasnik i administrator dobivaju 200. | Prošlo |
| PORT-05-IT-04 | Umjetnik je blokiran, a ima profil, javno djelo i sliku. | Posjetitelj otvara profil, popis djela, detalj djela i sliku. | Sve četiri javne rute vraćaju 404. | Prošlo |
| PORT-05-E2E-01 | Dev umjetnik; jedinstvena prethodna izložba, jedno javno i jedno privatno djelo stvoreni preko API-ja. | Neprijavljeni posjetitelj otvara `/artists/{artistId}`, klikne javno djelo i pritisne Esc. | Profil i izložba su vidljivi, prikazano je samo javno djelo, sudjelovanja se ne prikazuju, a lightbox se otvara i zatvara. | Prošlo |
| PORT-05-E2E-02 | Neprijavljeni posjetitelj. | Otvara `/artists/{nepostojeći UUID}`. | Prikazuje se „Umjetnik nije pronađen”. | Prošlo |

Integracijski testovi koriste PostgreSQL iz Testcontainersa i `PortfolioFixtures`;
slike za provjeru preuzimanja spremaju se pod privremeni `@TempDir`. E2E prijava
umjetnika preko `POST /api/v1/dev/login-as` služi samo postavljanju testnih
podataka; preglednik ostaje neprijavljen. Fixture briše samo vlastite zapise,
pa su testovi neovisni o postojećim seed podacima i redoslijedu.

### APP-01-TEST — graditelj zahtjeva prijave i javni detalj

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| APP-01-E2E-01 | Organizator na `/organizer/opportunities/new`. | Doda stavke „Portfolio slike” (IMAGES, najviše 5, obavezno), „Motivacijsko pismo” (PDF, 1, obavezno), „Video rada” (LINK, 1, neobavezno) i spremi priliku. | Nakon ponovnog učitavanja `/organizer/opportunities/:id/edit` prikazuju se iste tri stavke istim redoslijedom. | Prošlo |
| APP-01-E2E-02 | Stavka s brojem 1; zatim broj 10. | Korisnik klikne `−` (na broju 1); korisnik klikne `+` (na broju 10) | Na broju 1 broj ostaje 1 i gumb je onemogućen; na broju 10 `+` je onemogućen. | Prošlo |
| APP-01-E2E-03 | Stavke IMAGES 6 i PDF 4. | Korisnik pokuša povećati PDF na 5. | `+` je onemogućen i pokazatelj prikazuje „Datoteke: 10 / 10”. | Prošlo |
| APP-01-E2E-04 | Postojeće stavke. | Organizator pomakne zadnju stavku na vrh tipkovnicom i spremi. | Javni detalj prikazuje novi redoslijed. | Prošlo |
| APP-01-E2E-05 | Postojeća stavka. | Organizator je ukloni i spremi. | Više se ne prikazuje u uređivanju ni na detalju. | Prošlo |
| APP-01-E2E-06 | Prazan naziv stavke. | Organizator spremi. | Prikazuje se poruka uz polje i zahtjev se ne šalje. | Prošlo |
| APP-01-E2E-07 | Objavljena prilika (OPEN) sa zahtjevima. | Neprijavljeni posjetitelj otvori `/opportunities/:id`. | Vidi odjeljak „Što treba priložiti” s čipovima „Obavezno”/„Neobavezno”. | Prošlo |
| APP-01-E2E-08 | Prilika bez stavki. | Posjetitelj otvori detalj. | Vidi „Prijava ne zahtijeva priloge.” | Prošlo |
| APP-01-E2E-09a | Prilika organizatora A u pripremi (PREPARATION). | Organizator B otvori `/organizer/opportunities/:id/edit`. | Vidi „Prilika nije pronađena.” i ne vidi graditelj. | Prošlo |
| APP-01-E2E-09b | Objavljena prilika organizatora A (OPEN). | Organizator B otvori `/organizer/opportunities/:id/edit`. | Vidi „Nemate pristup ovoj prilici.” i ne vidi graditelj. | Nije prošlo: prikazuje se cijeli obrazac s graditeljem (test označen `xfail`) |

### STAT-01 — Statistika organizatora

Integracijski izvor je
[OrganizerStatisticsIntegrationTest](../backend/src/test/java/hr/fer/artconnect/statistics/OrganizerStatisticsIntegrationTest.java),
a E2E izvor [test_statistics.py](../tests/selenium/test_statistics.py), uz
[StatisticsPage](../tests/selenium/page_objects/statistics_page.py).

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| STAT-01-E2E-01 | Organizator A ima P1 sa prijavama U i V u statusu `ACCEPTED` te W u statusu `WITHDRAWN`, P2 sa prijavom U u statusu `ACCEPTED` i P3 bez prijava. | Organizator A otvori `/organizer/statistics` i API statistike. | Prikazuje se slikarstvo 2, fotografija 2 i skulptura 1; P1 ima 2, P2 ima 1, a P3 ima 0 prijava. KPI „Prihvaćeni umjetnici” iznosi 2. | Prošlo |
| STAT-01-E2E-02 | Organizator B ima vlastitu priliku i prijave u statusima `SUBMITTED` i `REJECTED`. | Organizator A otvori stranicu i API statistike. | Nijedna prilika ni prijava organizatora B nije prikazana ni uračunata. | Prošlo |
| STAT-01-E2E-03 | Novi organizator nema prilika. | Otvori `/organizer/statistics`. | Prikazuje se prazno stanje i gumb „Nova prilika” koji vodi na `/organizer/opportunities/new`. | Prošlo |
| STAT-01-E2E-04 | Organizator A ima prikazane prilike u tablici po prilikama. | Klikne naslov P1. | Preglednik otvara `/organizer/opportunities/:id/applications` za P1. | Prošlo |
| STAT-01-E2E-05 | Prijavljeni umjetnik i neprijavljeni posjetitelj. | Umjetnik otvori `/organizer/statistics`, zatim oba pozivatelja pozovu `GET /api/v1/me/statistics`. | Umjetnik na stranici vidi 403; API vraća 403 `FORBIDDEN` za umjetnika i 401 `UNAUTHENTICATED` bez sesije. | Prošlo |
| STAT-01-E2E-06 | Stranica statistike prikazuje poveznice prilika u tablici. | Korisnik na stranici ponavlja tipku `Tab`. | Fokus redom prolazi poveznicama prilika u tablici. | Prošlo |

### ADM-01-BE5 — skriveni sadržaj i sadržaj blokiranih korisnika

Integracijski izvor je [ContentVisibilityIntegrationTest](../backend/src/test/java/hr/fer/artconnect/admin/ContentVisibilityIntegrationTest.java),
a jedinični [VisibilityPolicyTest](../backend/src/test/java/hr/fer/artconnect/auth/VisibilityPolicyTest.java).
Blokada se u slučajevima 01–04 postavlja izravno u bazi, pa prilika blokiranog
organizatora ostaje `OPEN` i `404` je posljedica samo pravila vidljivosti.
Korištenje indeksa `ix_opp_public` uz skrivene prilike i blokirane organizatore
provjerava OPP-02-PERF-01.

| ID | Zadano (Given) | Kada (When) | Tada (Then) | Ishod |
| --- | --- | --- | --- | --- |
| ADM-01-BE5-IT-01 | Organizator ima javnu i skrivenu `OPEN` priliku. | Anonimni posjetitelj, drugi organizator, vlasnik i administrator pretražuju; drugi korisnici i vlasnik/administrator otvaraju detalj; umjetnik se prijavljuje (`skrivenaPrilikaNijeUPretraziADetaljVideSamoVlasnikIAdministrator`). | Pretraga svima vraća samo javnu priliku; detalj skrivene je 404 za druge, a 200 s `hiddenByAdmin=true` za vlasnika i administratora; prijava na skrivenu je 404, na javnu 201. | Prošlo |
| ADM-01-BE5-IT-02 | Blokirani organizator ima `OPEN` priliku. | Pretraga, detalj i prijava za sve četiri vrste pozivatelja (`prilikuBlokiranogOrganizatoraVidiSamoAdministrator`). | Prilike nema u pretrazi ni za administratora; detalj je 404 za druge, `403 USER_BLOCKED` za vlasnika, 200 za administratora; prijava je 404. | Prošlo |
| ADM-01-BE5-IT-03 | Umjetnik ima javno, skriveno javno i skriveno privatno djelo sa slikama; privatno je priloženo uz prijavu na priliku organizatora. | Posjetitelj, drugi umjetnik i taj organizator, pa vlasnik i administrator čitaju profil, popis djela, detalj i slike (`skrivenoDjeloNijeUPortfolijuADetaljISlikuVideSamoVlasnikIAdministrator`). | Drugima profil 200, popis samo javno djelo, skriveno djelo i obje skrivene slike 404; vlasnik i administrator vide sva tri djela i slike. | Prošlo |
| ADM-01-BE5-IT-04 | Blokirani umjetnik ima javno djelo sa slikom priloženo uz prijavu. | Profil, popis djela, detalj i slika za sve četiri vrste pozivatelja i organizatora prilike (`sadrzajBlokiranogUmjetnikaVidiSamoAdministrator`). | Sve četiri rute su 404 za druge, `403 USER_BLOCKED` za vlasnika i 200 za administratora. | Prošlo |
| ADM-01-BE5-IT-05 | Organizator s `OPEN` prilikom i umjetnik s javnim djelom. | Administrator ih blokira pa odblokira preko `/admin/users/{id}/block` i `/unblock` (`nakonOdblokiranjaSadrzajJePonovnoJavnoVidljiv`). | Tijekom blokade javne rute su 404; nakon odblokiranja detalj prilike, profil, popis, detalj djela i slika vraćaju 200, a prilika (sada `CLOSED`) je u pretrazi po statusu `CLOSED`. | Prošlo |

## 5.3 Provedena ispitivanja i rezultati

### AUTH-04-TEST — lokalno izvođenje 31. 12. 2026.

Zasebna prazna baza s dev seedom, backend s profilom `dev`, frontend na
`http://localhost:5173` i Selenium (headless Chrome).

`pytest tests/selenium/test_account_deletion.py --html=report.html --self-contained-html --junitxml=test-results/pytest.xml`
— prošlo je svih **7 AUTH-04 E2E testova**. Cijeli paket
`pytest tests/selenium -m "not external"` zatim je dao 68 prolaza i jedan
očekivani pad (`xfail`, APP-01-E2E-09b).

Usporedba baze prije i poslije pokazala je da su dev računi, profil umjetnika,
izložbe i djela vraćeni te da nema zaostalih prilika, prijava ni datoteka. Isto
vrijedi i kad test namjerno padne nakon brisanja računa. Zadnji administrator
provjeren je i u bazi s još jednim aktivnim administratorom, kojeg test
privremeno blokira.

### STAT-01 — lokalno izvođenje 27. 12. 2026.

Lokalno `docker compose` okruženje, backend s profilom `dev`, Selenium
(headless Chrome) i frontend na `http://localhost:5173`.

`pytest tests/selenium/test_statistics.py --html=report.html --self-contained-html --junitxml=test-results/pytest-statistics.xml`
— prošlo je **6 STAT-01 E2E testova**, po jedan za svaki slučaj iz §5.2,
bez grešaka i preskakanja.

Testni fixture kroz API priprema P1 i P2 organizatora A, P3 bez prijava,
priliku organizatora B te prijave u statusima `SUBMITTED`, `ACCEPTED`,
`REJECTED` i `WITHDRAWN`. Prije i nakon testa reset STAT-01 podataka uklanja
prilike s naslovom prefiksa `E2E statistika ` za dva dev organizatora,
prije brisanja prilika uklanja povezane prijave, a ostale povezane tablice
nestaju kaskadnim stranim ključevima. Reset je dostupan samo u profilu `dev`.

Izvođenje potvrđuje brojeve slikarstva 2, fotografije 2 i skulpture 1,
P1=2, P2=1, P3=0 te KPI „Prihvaćeni umjetnici”=2. Povezani testovi provjeravaju
odsutnost podataka organizatora B, prazno stanje novog organizatora, prijelaz
na prijave prilike, 403/401 API i stranice te tipkovnički fokus.

### PORT-04 — lokalno izvođenje 13. 11. 2026.

Ispitana je radna promjena za [issue #110](https://github.com/LD05-fk/Strumfovi/issues/110)
na grani `test/PORT-04-TEST`, temeljena na reviziji `c140f11`. Ona uključuje
frontend iz [PR-a #374](https://github.com/LD05-fk/Strumfovi/pull/374).
Okruženje: Windows, Maven u Dockeru s Javom 25.0.4.1 i Spring Bootom 4.1.1,
PostgreSQL 16 kroz Testcontainers. E2E koristi zasebni PostgreSQL 17,
backend s profilom `dev` na portu 18080, Vite na 15173, Python 3.12.6,
pytest 9.2.0 i Chrome headless (`BASE_URL=http://127.0.0.1:15173`).

- `mvn -B '-Dtest=ArtworkLifecycleIT,FileAccessIT,PortfolioVisibilityIT' test`:
  **13 testova prošlo, bez grešaka i preskakanja; BUILD SUCCESS**.
  `ArtworkLifecycleIT` ima deset provjera, `FileAccessIT` jednu, a povezani
  `PortfolioVisibilityIT` dvije. Pokriveni su svi integracijski scenariji
  PORT-04 iz §5.2 i povezana pravila vidljivosti portfolija.
- Selenium: `pytest tests/selenium/test_portfolio.py -k 'artwork_images or artwork_empty or artwork_made_private or artwork_deleted'`:
  **6 testova prošlo za 92,86 s**, bez grešaka i preskakanja. Tri nova testa
  pokrivaju slike, a tri postojeća obavezna polja, privatnost i brisanje djela.
  Glavni tok uključuje stvaranje javnog djela u obrascu, preusmjeravanje,
  JPG i PNG, osvježavanje, granicu od tri slike, brisanje i ponovno dodavanje.
- Vitest za `ArtworkImageUploader.test.tsx`: **14 testova prošlo**.
  Prošli su i `npm run typecheck` te `npm run lint`; lint javlja četiri
  postojeća upozorenja u drugim dijelovima frontenda i obrascu djela.
- Privremeni test namjerno je pao nakon stvaranja djela i učitavanja slike:
  **jedan očekivani pad, bez grešaka čišćenja**. Spremljeni su PNG, HTML
  stranice i samostalni pytest HTML/XML izvještaj. Privremeni test nije dio
  repozitorija. Provjera potvrđuje čišćenje i dokaze pada, a ne grešku aplikacije.
- SQL provjera nakon testova potvrdila je **nula testnih djela, datoteka i sesija**
  u zasebnoj E2E bazi. Korijeni pohrane integracijskih testova koriste `@TempDir`;
  E2E djela i njihove slike brišu se kroz API i nakon pada testa.

Prema #110, na granici dodavanja gumb ostaje vidljiv i onemogućen. Frontend
iz #109 ga je skrivao; ova promjena usklađuje prikaz sa zahtjevom i postojećim
pravilima učitavanja. [Snimka stanja s tri slike](images/port04-image-limit.png).

Lokalni izvještaji nastali su u `backend/target/surefire-reports/` i
`test-results/port04-final/`. [Backend CI](../.github/workflows/ci.yml)
automatski pokreće `IT` klase preko Failsafea i sprema `backend-test-reports`.
[E2E workflow](../.github/workflows/e2e.yml) pokreće Selenium i sprema
`e2e-report`, uključujući PNG/HTML dokaze pada. Navedeni brojevi odnose se na
lokalno izvođenje; rezultat pojedinog CI izvođenja dostupan je na PR-u.
Nije ponovno pokrenut puni lokalni `mvn verify`; provjere su ciljane na
promijenjeno ponašanje i povezana pravila.

AUTH-01-TEST - 3.11.2026. - revizija `7125d91` (grana `feature/AUTH-01-TEST`), lokalno docker-compose okruženje s profilom dev, Selenium (headless Chrome); svih 9 ispitnih slučajeva prošlo.

AUTH-02-TEST - 8.11.2026. - lokalno docker-compose okruženje s profilom dev, Selenium (headless Chrome); sva tri ispitna slučaja prošla. Ručni slučaj AUTH-02-T4 (prijava stvarnim Google računom) izveden na produkciji, prošao.

AUTH-03-TEST - 12.11.2026. - lokalno docker-compose okruženje s profilom dev, Selenium (headless Chrome); sva tri ispitna slučaja prošla.

**Cilj:** Navesti reviziju aplikacije, okruženje i dokaze potrebne za tumačenje stvarnih rezultata u tablici ispitnih slučajeva. Dodajte kratak zapis izvođenja kada te podatke nije moguće jasno prenijeti poveznicom na kod ispitivanja ili CI izvođenje.

### OPP-01-TEST — lokalno izvođenje 12. 11. 2026.

Radna kopija testirana je na Windowsu, s Python 3.12.6, pytest 9.2.0,
Selenium 4.52.0 i headless Chrome 157.0.8103.51. Za E2E je korištena
izolirana privremena PostgreSQL 17 baza, backend na portu 8080 i frontend na
portu 15173. Integracijski testovi koristili su PostgreSQL iz Testcontainersa.

- Iz `backend/`, `.\mvnw.cmd -B '-Dit.test=OpportunityApiIT,GeocodingIntegrationTest' verify` završio je s `BUILD SUCCESS`: **9 testova prošlo**, bez grešaka i preskakanja (2 nova testa za uređivanje i 7 postojećih geokodirnih testova). Failsafe izvještaji nalaze se u `backend/target/failsafe-reports/`.
- Iz korijena repozitorija, `$env:BASE_URL='http://127.0.0.1:15173'; python -m pytest tests/selenium/test_opportunities.py -m 'not external' --html=report.html --self-contained-html --junitxml=test-results/pytest-opportunities.xml`: **3 testa prošla, 1 vanjski test isključen**, bez grešaka. HTML i JUnit XML izvještaji su generirani.
- Vanjski slučaj OPP-01-E2E-04 pokrenut je ručno 13. 11. 2026. naredbom `python -m pytest tests/selenium/test_opportunities.py::test_opp_01_external_nominatim_search_finds_unska_3 --html=report.html --self-contained-html --junitxml=test-results/pytest-external.xml`: **1 test prošao za 7,96 sekundi**. Izvještaji su generirani u `report.html` i `test-results/pytest-external.xml`. CI i dalje isključuje vanjski test s `-m "not external"`.

### OPP-02-TEST — lokalno izvođenje 13. 11. 2026.

Radna kopija na temelju `master` (`6d0ca59`), testirano na Linuxu s Python
3.14.8, pytest 9.2.0, Selenium 4.52.0 i headless Chrome 157 (driver preko
Selenium Managera). Za E2E su korišteni PostgreSQL iz `docker compose`, backend
s profilom `dev` na portu 8080 i frontend na portu 5173. Integracijski testovi
koristili su PostgreSQL iz Testcontainersa.

- Iz `backend/`, `./mvnw verify -Dit.test=OpportunityApiIT,OpportunitySearchPerformanceIT`, pokrenuto dvaput: oba puta **19 testova prošlo** (16 u `OpportunityApiIT`, od kojih 8 novih OPP-02, i 3 ulaza u `OpportunitySearchPerformanceIT`). Failsafe izvještaji s nazivima scenarija nalaze se u `backend/target/failsafe-reports/`.
- Iz `tests/selenium/`, `pytest test_opportunities.py -k opp_02`: **3 testa prošla**. Cijeli Selenium skup (`pytest . -m "not external"`) pokrenut je dvaput zaredom: oba puta **45 testova prošlo**, 1 vanjski isključen; nakon izvođenja u bazi nije ostala nijedna prilika s naslovom `E2E…`.

### OPP-03-TEST — lokalno izvođenje 13. 11. 2026.

Grana `feature/OPP-3-TEST` na temelju `master` (`a20fb4d`), testirano na Linuxu
s Python 3.14.8, pytest 9.2.0, Selenium 4.52.0 i headless Chrome 157 (driver
preko Selenium Managera). Za E2E su korišteni PostgreSQL iz `docker compose`,
backend s profilom `dev` na portu 8080 i frontend na portu 5173.
Integracijski testovi koristili su PostgreSQL iz Testcontainersa.

- Iz `backend/`, `./mvnw verify -Dit.test=OpportunityApiIT`: **8 testova prošlo** (6 novih OPP-03 i 2 postojeća OPP-01), bez grešaka i preskakanja. Failsafe izvještaj s nazivima scenarija nalazi se u `backend/target/failsafe-reports/`.
- Iz `tests/selenium/`, `pytest test_opportunities.py -m "not external" --junitxml=...`: **7 testova prošlo** (4 nova OPP-03 i 3 postojeća OPP-01), 1 vanjski test isključen. OPP-03 E2E testovi pokrenuti su još dva puta zaredom i oba puta prošli; nakon izvođenja u bazi nije ostala nijedna prilika s naslovom `E2E…`.

### OPP-04-TEST — 17. 12. 2026.

Lokalno `docker compose` okruženje, backend s profilom `dev`, Selenium (headless Chrome) za E2E testove.
Testcontainers PostgreSQL za integracijske testove.

`./mvnw verify -Dit.test=OpportunityAutoCloseIT` - prošlo svih **6 ispitnih slučajeva**, OPP-04-IT-01 - OPP-04-IT-06.
`pytest tests/selenium/test_opportunities_phase2.py --html=report.html` -  prošao E2E test, OPP-04-E2E-01.


### PORT-03 — lokalno izvođenje 8. 11. 2026.

Ispitana je promjena za [issue #103](https://github.com/LD05-fk/Strumfovi/issues/103)
na grani `test/PORT-03-TEST`, temeljena na reviziji `510fe20`.
Okruženje: Windows 11, Maven u Dockeru s Javom 25.0.4.1, Spring Boot 4.1.1,
Python 3.12.6, pytest 9.2.0, Selenium 4.52.0 i Chrome 156.0.8078.79 headless.
Integracija koristi PostgreSQL 16 iz Testcontainersa. E2E koristi zaseban
privremeni PostgreSQL 17, backend s profilom `dev` na portu 18080 i Vite na
portu 15173 (`BASE_URL=http://127.0.0.1:15173`).

- Ciljani `mvn -B '-Dtest=ArtworkLifecycleIT,ArtistProfileFlowIT' test`:
  **18 provjera prošlo**, bez grešaka i preskakanja; `BUILD SUCCESS`.
  Nova klasa ima 5 provjera, a povezana klasa profila i izložbi 13.
  Surefire XML/TXT izvještaji nastali su u `backend/target/surefire-reports/`.
- Prvo E2E izvođenje nije uspjelo zbog nepotpunih lokalnih ovisnosti frontenda
  (nedostajali su `dayjs` i `@mui/x-date-pickers`). Lokalni `node_modules`
  osvježen je prema postojećem `package-lock.json`. Drugo izvođenje prekinulo je
  gašenje privremenog Vite procesa; frontend je zatim pokrenut u trajnoj sesiji.
  Ti problemi testnog okruženja nisu zahtijevali promjenu koda aplikacije.
- Završni Selenium skup: **8 testova prošlo za 91,32 sekunde**, bez grešaka
  i preskakanja. Pokrenut je cijeli `test_portfolio.py` (7 testova) i postojeći
  `organizer-forbidden-from-portfolio` iz `test_auth.py`. Nastali su samostalni
  HTML i JUnit XML izvještaj. Time su pokrivena sva četiri E2E scenarija PORT-03
  te povezani testovi profila i izložbi.
- Privremeni test namjerno je pao nakon pripreme i prikaza javnog djela.
  Potvrđeni su jedan očekivani pad, nula grešaka čišćenja, PNG/HTML dokazi
  i snimka zaslona ugrađena u HTML izvještaj. Test je zatim uklonjen; to je
  provjera čišćenja i izvještavanja, a ne pad funkcionalnosti aplikacije.
- Završni SQL upiti nakon uspješnog skupa i namjernog pada potvrdili su
  **nula testnih djela, testnih poveznica i prijavljenih sesija** u E2E bazi.

[Backend CI](../.github/workflows/ci.yml) izvodi novu `ArtworkLifecycleIT` preko
Failsafea i sprema `backend-test-reports`, a [E2E workflow](../.github/workflows/e2e.yml)
izvodi cijelu Selenium mapu i sprema `e2e-report`, uključujući PNG/HTML dokaze pada.
[Upute za testove](../tests/Readme.md#djela-u-portfoliju-port-03-test) navode naredbe
za ponavljanje provjere.

### PORT-05 — lokalno izvođenje 9. 11. 2026.

Ispitana je radna kopija grane `test/PORT-05-TEST`, temeljena na reviziji
`510fe20`. Integracija je koristila Javu 25.0.4.1, Maven wrapper i PostgreSQL 16
iz Testcontainersa. E2E je koristio Python 3.14.7, pytest 9.2.0, Selenium
4.52.0, Chrome 157 headless i zasebni PostgreSQL 17 bez trajnog volumena; backend
je radio s profilom `dev`, a frontend na lokalnim testnim portovima.

- Iz `backend/`, `.\mvnw.cmd -B '-Dtest=PortfolioVisibilityIT,ArtworkReadIntegrationTest,ArtistPublicProfileIntegrationTest,FileDownloadIntegrationTest' test` završio je s `BUILD SUCCESS`: **16 provjera prošlo**, bez grešaka i preskakanja. Surefire XML/TXT izvještaji nalaze se u `backend/target/surefire-reports/`.
- `python -m pytest tests/selenium/test_portfolio.py --html=report.html --self-contained-html --junitxml=test-results/pytest.xml` uz `BASE_URL` izoliranog frontenda završio je s **6 testova prošlo**, bez grešaka i preskakanja. HTML i JUnit XML izvještaji nastali su; testni E2E zapisi i sesije uklonjeni su nakon izvođenja.
- Backend CI preko `mvn verify` pokreće `PortfolioVisibilityIT` preko Failsafea i postojeće Surefire provjere; E2E workflow pokreće cijelu mapu Selenium testova. Za ovu radnu kopiju još nema novog GitHub Actions izvođenja; CI rezultat zabilježiti nakon pokretanja workflowa na PR-u.

### PORT-02 — lokalno izvođenje 4. 11. 2026.

Ispitana je radna promjena za [issue #94](https://github.com/LD05-fk/Strumfovi/issues/94)
na grani `test/PORT-02-TEST`, temeljena na reviziji `3290486`.
Okruženje: Windows 11, Java 25.0.4.1 i Maven u Dockeru, Spring Boot 4.1.1,
Python 3.12.6, pytest 9.2.0, Selenium 4.52.0 i Chrome 156.0.8078.79 headless.
Integracija koristi PostgreSQL 16 iz Testcontainersa. E2E koristi zaseban
privremeni PostgreSQL 17, backend s profilom `dev` na portu 18080 i Vite na
portu 15173 (`BASE_URL=http://127.0.0.1:15173`).

- Ciljani `mvn -B '-Dtest=ArtistProfileFlowIT' test`: **13 provjera prošlo**,
  uključujući 5 novih za izložbe, bez grešaka i preskakanja; `BUILD SUCCESS`.
  Surefire XML/TXT izvještaji nastali su u `backend/target/surefire-reports/`.
- `pytest tests/selenium/test_portfolio.py`: **4 testa prošla** za 50,16 sekundi,
  uključujući novi tok izložbe i tri postojeća testa profila. Nema grešaka ni
  preskakanja; generirani su samostalni HTML i JUnit XML izvještaj.
- Zaseban privremeni test namjerno je pao nakon dodavanja izložbe. Provjereno je
  da nakon čišćenja nema testnih izložbi ni prijavljenih sesija, da su nastali
  PNG/HTML dokazi te da su oba uključena u HTML izvještaj. XML bilježi jedan
  očekivani pad i nula grešaka pripreme/čišćenja. To je provjera testne
  infrastrukture, a ne pad funkcionalnosti; privremeni test je uklonjen.
- Završni SQL upiti nakon četiri E2E testa potvrdili su nula testnih izložbi,
  nula testnih Instagram poveznica i nula prijavljenih sesija; izvorna biografija
  i opis rada dev umjetnika ostali su sačuvani.

CI konfiguracija već obuhvaća izmijenjene testove: [backend workflow](../.github/workflows/ci.yml)
izvodi `ArtistProfileFlowIT` preko Failsafea i sprema `backend-test-reports`,
a [E2E workflow](../.github/workflows/e2e.yml) izvodi cijelu Selenium mapu i
sprema `e2e-report`, uključujući dokaze pada. Za ovu radnu promjenu još nema
novog GitHub Actions rezultata; navedeni prolazi odnose se na lokalno izvođenje.

### PORT-01 — izvođenja uz PR #358

**Promjena:** [PR #358 — Integracijski i E2E testovi profila umjetnika](https://github.com/LD05-fk/Strumfovi/pull/358).

**Lokalno izvođenje — 1. 11. 2026.:** Windows 11, uz Javu
25.0.4.1, Spring Boot 4.1.1, Python 3.12.6, pytest 9.2.0, Selenium 4.52.0
i Chrome 156 headless. Integracija koristi PostgreSQL 16 u Testcontainersu;
E2E koristi zaseban PostgreSQL 17 u Dockeru, backend s profilom `dev` na portu
18080 i Vite na portu 15173 (`BASE_URL=http://127.0.0.1:15173`).

- `ArtistProfileFlowIT`: svih **8 provjera prošlo**, bez grešaka i preskakanja.
  Ciljano izvođenje `./mvnw '-Dtest=ArtistProfileFlowIT' test` završilo je s
  `BUILD SUCCESS`. Dodatno su prošla 6 testa iz `ArtistProfileIntegrationTest`
  i 4 iz `ArtistProfileUpdateIntegrationTest`.
- Selenium: **8 testova prošlo**, od čega 3 nova iz `test_portfolio.py` i
  5 postojećih testova početne stranice i rasporeda. Novi scenariji prošli su
  i u obrnutom redoslijedu. Završno izvođenje trajalo je 64,79 sekundi.
- Završni upit u E2E bazu potvrdio je vraćenu izvornu biografiju, nula
  testnih Instagram poveznica i nula prijavljenih sesija. Privremena baza,
  backend i frontend zatim su ugašeni.

Tijekom prvih izvođenja ispravljeni su testni podaci (ograničenje duljine
i jedinstvenost šifre/naziva područja) te lokator potvrde spremanja
(`role="status"`). Gore su navedeni rezultati završnih uspješnih izvođenja.

**Provjera izvještavanja — 1. 11. 2026.:** nakon dodavanja dokaza pada,
privremenim testovima na jednostavnoj HTML stranici namjerno su izazvani
jedan pad pripreme (`setup`) i jedan pad tijela testa (`call`), uz jedan
uspješan test. Potvrđeno je stvaranje oba para PNG/HTML datoteka, očekivani
rezultati u pytest XML-u i dostupnost snimke i izvora stranice u HTML
izvještaju. Uspješan test nije stvarao dokaze pada. Privremeni test je
uklonjen. To je provjera izvještavanja, a ne dodatni neuspjeh aplikacije.
Oba izmijenjena workflowa prošla su statičku provjeru actionlintom 1.7.12.

**GitHub Actions — 1. 11. 2026.:** oba workflowa pokrenuta su događajem
`pull_request` za PR #358, a svi poslovi završili su uspješno na
`ubuntu-latest`. Poveznice vode na konkretna izvođenja:

| Posao    | Provjera                                                                       | Rezultat i dokaz                                                                                               |
| -------- | ------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------------- |
| Backend  | `./mvnw -B verify`, uključujući integracijske testove i spremanje izvještaja.  | Prošlo — [Backend izvođenje](https://github.com/LD05-fk/Strumfovi/actions/runs/41352021066/job/124984078389).  |
| Frontend | Lint, provjera tipova, testovi i build.                                        | Prošlo — [Frontend izvođenje](https://github.com/LD05-fk/Strumfovi/actions/runs/41352021066/job/124984078517). |
| e2e      | Pokretanje aplikacije s dev prijavom, Selenium testovi i spremanje izvještaja. | Prošlo — [E2E izvođenje](https://github.com/LD05-fk/Strumfovi/actions/runs/41352021040/job/124984077881).      |

Artefakt `backend-test-reports` spremljen je u [CI izvođenju](https://github.com/LD05-fk/Strumfovi/actions/runs/41352021066),
a `e2e-report` u [E2E izvođenju](https://github.com/LD05-fk/Strumfovi/actions/runs/41352021040).

**Ponavljanje i izvještaji:** [upute za testove](../tests/Readme.md)
navode preduvjete i ciljane naredbe. [Backend CI](../.github/workflows/ci.yml)
izvodi `mvn verify`, uključujući `ArtistProfileFlowIT` preko Failsafea;
artefakt `backend-test-reports` sprema dostupne Surefire i Failsafe XML/TXT izvještaje
i kada test padne. [E2E workflow](../.github/workflows/e2e.yml) podiže bazu
preko Docker Composea, backend i frontend te sprema `e2e-report`: čitljiv
`report.html`, `test-results/pytest.xml`, logove i PNG/HTML dokaze pada.
Dokazi se snimaju prije čišćenja, kod pada pripreme ili tijela testa ako je
preglednik dostupan.

### APP-01-TEST — lokalno izvođenje 20. 12. 2026.

Lokalno `docker compose` okruženje, backend s profilom `dev`, Selenium (headless Chrome) za E2E testove.

`pytest tests/selenium/test_application_requirements.py --html=report.html` - prošlo je 9 od 10 ispitnih slučajeva (APP-01-E2E-01 – APP-01-E2E-09a). APP-01-E2E-09b nije prošao: organizator B na uređivanju tuđe objavljene prilike vidi obrazac s graditeljem umjesto poruke zabrane. Test je označen `xfail(strict=True)`, pa CI ostaje zelen dok se nedostatak ne ispravi, a nakon ispravka oznaku treba ukloniti.

Stupci **Stvarni rezultat** i **Ishod** iznad mjerodavni su rezultati za pojedinačni slučaj. Nemojte kopirati sve rezultate u drugu obaveznu tablicu. Neuspješna i blokirana izvođenja zabilježite iskreno; pri ponovnom izvođenju zadržite relevantnu povijest umjesto prikazivanja starog uspješnog rezultata kao trenutačnog.

<details>
<summary><strong>Bilježenje neuspješnog izvođenja bez izmišljanja prolaza</strong></summary>

**Primjer — scenarij pregleda CrisisMapa:** Tijekom izvođenja ST-02 korisnik podnosi prijavu bez odabira lokacije. Aplikacija prikazuje općenitu pogrešku poslužitelja umjesto da navede da lokacija nedostaje.

| ID ispitivanja ili izvođenja                                                       | Datum i revizija aplikacije | Okruženje | Opaženi rezultat i ishod | Dokaz |
| ---------------------------------------------------------------------------------- | --------------------------- | --------- | ------------------------ | ----- |
| `tests/evidence/ST-02-error.png`; `tests/evidence/ST-02-db-check.txt`; zadatak #18 |

**Analiza primjera:** Revizija i okruženje čine izvođenje prepoznatljivim; snimka zaslona podupire opaženu poruku, dok zabilježeni broj prijava podupire zasebnu tvrdnju da ništa nije spremljeno. Zadatak prati nedostatak. Nakon ispravka ponovno izvedite ST-02 i ažurirajte njegov rezultat; prethodni neuspjeh zadržite u povijesti izvođenja ili zadatka.

</details>

## 5.4 Poznati nedostaci i ograničenja ispitivanja

**Cilj:** Omogućiti čitatelju da vidi nedostatke koji utječu na uporabu trenutačne aplikacije i važno ponašanje koje tim nije mogao provjeriti.

| Problem ili ograničenje | Korisniku vidljiv učinak ili neprovjereno ponašanje | Dokaz ili poveznica na zadatak |
| ----------------------- | --------------------------------------------------- | ------------------------------ |
| Uređivač prilike ne provjerava vlasništvo objavljene prilike | Organizator na `/organizer/opportunities/:id/edit` tuđe objavljene prilike vidi cijeli obrazac s graditeljem zahtjeva umjesto poruke „Nemate pristup ovoj prilici.”; spremanje odbija backend. | APP-01-E2E-09b |

Detaljnu reprodukciju nedostatka i napredak čuvajte u alatu za praćenje zadataka, uz kratku poveznicu ovdje za nedostatke koji bitno utječu na aplikaciju ili demonstraciju. Ako je obavezna funkcionalnost nedovršena, jasno to navedite u završnim rezultatima; nemojte je nazivati poznatim nedostatkom niti uspješnim ispitivanjem. Iskreno zabilježite i nedostajuću mogućnost ispitivanja, primjerice vanjskog pružatelja koji tijekom izvođenja nije bio dostupan. Ovaj odjeljak ne zahtijeva drugi potpuni dnevnik problema.

<details>
<summary><strong>Razlikovanje neuspjele provjere od neprovjerene integracije</strong></summary>

**Primjer — CrisisMap:**

| Problem ili ograničenje                                    | Korisniku vidljiv učinak ili neprovjereno ponašanje                                            | Dokaz ili poveznica na zadatak                                                 |
| ---------------------------------------------------------- | ---------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| Pogreška zbog nedostajuće lokacije previše je općenita     | Građanin ne može prepoznati što mora ispraviti prije podnošenja prijave.                       | Zadatak #18; dokaz izvođenja ST-02.                                            |
| Pružatelj obavijesti nije bio dostupan tijekom ispitivanja | Tim u tom izvođenju nije provjerio dostavu obavijesti. Podnošenje prijave i dalje može raditi. | Primjer zapisa blokiranog izvođenja `tests/evidence/notification-blocked.txt`. |

**Analiza primjera:** Prvi redak opisuje opaženi nedostatak; drugi ograničenje dostupnih dokaza. Nijedan se ne smije prikazati kao uspješno ispitivanje obavijesti. Redak uklonite ili ažurirajte kada se promijene zabilježeni dokazi tima.

</details>

**Završna provjera:** ID-ovi ispitivanja i očekivani ishodi odgovaraju primjenjivim zahtjevima i obrascima uporabe. Izvedeni rezultati upućuju na stvarnu reviziju aplikacije i pregledljivo izvođenje ili ponovljivo opažanje. Važni neuspjesi i otvoreni nedostaci ostaju vidljivi, dok završni opis isporučenih funkcionalnosti odražava ono što podržavaju ispitivanja i pokrenuta aplikacija.
