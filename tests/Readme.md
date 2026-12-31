# Testovi (E2E)

E2E testovi koriste Selenium (Python, pytest).
U CI-ju E2E pokreće posao e2e na PR-u koji mijenja backend, frontend, testove,
`docker-compose.yml` ili E2E workflow, te ručno i noćno.
Izvještaji su artefakti workflowa u kartici Actions.

## Preduvjeti

Python 3.12+, Google Chrome i Docker s Docker Compose.
pip install -r tests/requirements.txt
Sustav mora raditi prema `HOW_TO_RUN.md`
(baza, backend s profilom `dev`, frontend na http://localhost:5173).

## Pokretanje

pytest tests/selenium --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
Iz korijena repozitorija.
Izvještaj u report.html.

Kod pada testa tijekom pripreme ili izvođenja, ako je preglednik dostupan,
`test-results/` sadrži PNG snimku zaslona i HTML stranice. Naziv datoteke
odgovara testu i fazi (`setup` ili `call`). Oba dokaza dostupna su i kroz
HTML izvještaj. Čišćenje podataka i odjava izvode se nakon snimanja pada.

CI i kod pada sprema `e2e-report` (`report.html`, `test-results/`, logovi
backenda i frontenda). Backend posao zasebno sprema `backend-test-reports`
sa Surefire i Failsafe izvještajima iz `backend/target/`.

## Struktura

- `tests/selenium/conftest.py` – preglednik, `login_as(email)`, `cleanup`
- `tests/selenium/database.py` – SQL za pripremu i čišćenje koje API ne omogućuje
- `tests/selenium/page_objects/base_page.py` - temeljna klasa za sve page objekte u Selenium E2E testovima
- `tests/selenium/page_objects/` – jedan page objekt po stranici
- `tests/selenium` – testovi

## Prijava

Google prijava se ne automatizira.
`login_as(email)` poziva `POST /api/v1/dev/login-as`.
Korisnici: organizator@artconnect.test, umjetnik@artconnect.test, admin@artconnect.test, novi@artconnect.test(bez uloge)

## Profil umjetnika (PORT-01-TEST)

Tri E2E scenarija profila (bez testa izložbi):

```bash
pytest tests/selenium/test_portfolio.py -k 'not past_exhibition and not artwork' --html=report.html --self-contained-html
```

`ProfilePage` sadrži unos biografije, odabir područja i dodavanje poveznice.
Testovi provjeravaju spremanje i osvježavanje, grešku nevaljanog URL-a bez slanja
PUT zahtjeva te odvajanje umjetničkog i organizatorskog profila.
Prema aktualnom kodu organizator na `/profile` vidi vlastiti obrazac, a ne 403
naveden u izvornom issueu #88. Ne vidi umjetnički obrazac ni stavke „Moj profil”
i „Moj portfolio”; njegova stavka „Profil” vodi na organizatorski obrazac.

`portfolio_artist` prije testa sprema izvorni sadržaj dev profila i priprema
prazan obrazac. Nakon testa, čak i ako test padne, uklanja testne unose vraćanjem
izvornog sadržaja. Dev korisnici ostaju u bazi, a testne sesije se odjavljuju.
Testovi se izvode redom, bez paralelnog korištenja istog dev umjetnika.

Integracijski `ArtistProfileFlowIT` koristi `IntegrationTestBase`, stvarnu
sesiju iz `dev/login-as` i CSRF token iz `/auth/csrf`. `PortfolioFixtures`
stvara korisnike i područja samo za taj test te ih zajedno sa sesijama briše
nakon svakog testa. Ciljano pokretanje iz `backend/`:

```bash
./mvnw '-Dtest=ArtistProfileFlowIT' test
```

Klasa završava s `IT`, pa je redoviti `mvn verify` pokreće preko Failsafea.

## Prethodne izložbe (PORT-02-TEST)

`ArtistProfileFlowIT` dodatno provjerava dodavanje, uređivanje i brisanje izložbe
uz ponovni dohvat javnog profila nakon svake promjene. Pokriva i buduću godinu
(400), uređivanje tuđe izložbe (404) te sve tri radnje za organizatora i
korisnika `ONBOARDING` (403 s odgovarajućim kodom). Koristi iste stvarne sesije,
CSRF tokene i automatsko čišćenje kroz `PortfolioFixtures`.

Jedan E2E test prolazi dodavanje, promjenu mjesta i brisanje uz potvrdu:

```bash
pytest tests/selenium/test_portfolio.py -k past_exhibition --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

`ProfilePage` upravlja dijalozima i čeka promjene u popisu. Fixture
`past_exhibition_artist` prijavljuje dev umjetnika i priprema jedinstven naslov.
Ako test padne prije brisanja, preko API-ja briše samo tu testnu izložbu.
Postojeće izložbe ostaju netaknute. Prijava i odjava koriste postojeći `login_as`.
Za sve E2E testove portfolija, profila, izložbi i djela pokrenite gornju naredbu bez `-k` filtra.

Postojeći backend i E2E workflowi automatski uključuju ove scenarije i spremaju
izvještaje te PNG/HTML dokaze pada opisane iznad.

## Djela u portfoliju (PORT-03-TEST)

`ArtworkLifecycleIT` koristi stvarnu sesiju i CSRF token. Provjerava stvaranje
djela, promjenu u privatno i brisanje, drugu stranicu od 25 javnih djela
te zabrane uređivanja i brisanja tuđeg djela. Organizator i korisnik
`ONBOARDING` odbijaju se za dodavanje, uređivanje i brisanje uz pripadne kodove.
`PortfolioFixtures` priprema djela s različitim datumima i nakon testa briše
njegove podatke i sesije. Korijen pohrane je `@TempDir` za ovu testnu klasu.

Ciljano pokretanje iz `backend/`:

```bash
./mvnw '-Dtest=ArtworkLifecycleIT' test
```

Tri nova E2E testa provjeravaju obavezna polja, promjenu javnog djela u privatno
i brisanje uz potvrdu. Koriste `ArtworkFormPage`, `MyPortfolioPage` i
`PublicPortfolioPage`. Fixture `public_artwork` stvara jedno javno djelo kroz
API te ga nakon testa briše, čak i kod pada. Postojeća djela ostaju netaknuta.
Prije promjene potvrđuje se da posjetitelj vidi djelo; nakon promjene ponovno
se otvara javna stranica bez prijave i čeka učitavanje galerije.
Organizatorov 403 već pokriva `test_auth_01_wrong_role_sees_403` u `test_auth.py`.
Sva četiri scenarija iz issuea pokrenite iz korijena repozitorija:

```bash
pytest tests/selenium/test_portfolio.py tests/selenium/test_auth.py -k 'test_artwork or organizer-forbidden-from-portfolio' --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

Postojeći CI izvodi novu `IT` klasu preko Failsafea i Selenium testove kroz
E2E posao. Izvještaji i dokazi pada spremaju se kao artefakti opisani iznad.

## Javni portfolio (PORT-05)

`PublicPortfolioPage` i `test_portfolio.py` provjeravaju javni profil, prethodnu
izložbu, skrivanje privatnog djela, odsutnost praznog odjeljka sudjelovanja,
otvaranje/zatvaranje lightboxa i stranicu za nepostojećeg umjetnika. Fixture se
prijavljuje kroz `POST /api/v1/dev/login-as` samo radi stvaranja izložbe i
javnog/privatnog djela preko API-ja; preglednik ostaje neprijavljen. Nakon testa
brišu se samo zapisi stvoreni za taj test.

```bash
pytest tests/selenium/test_portfolio.py -k 'visitor or unknown_artist' --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

Integracijski `PortfolioVisibilityIT` provjerava redoslijed područja prema
kataloškoj poziciji (zahtjev ih šalje obrnutim redoslijedom), redoslijed
poveznica javnog profila te nedostupnost profila blokiranog umjetnika. Matrica
privatnih i skrivenih djela/slika te blokiranog umjetnika dodatno je pokrivena
u `ArtworkReadIntegrationTest` i `FileDownloadIntegrationTest`; pohrana slika
u potonjem koristi privremeni `@TempDir`. Ciljane integracijske provjere izvode
se preko Maven Surefire/Failsafe ciljeva, a u CI-ju ih pokreće `mvn verify`.

## Slike djela i datoteke (PORT-04-TEST)

`ArtworkLifecycleIT` dodatno učitava tri slike, provjerava odbijanje četvrte
(409 `IMAGE_LIMIT_REACHED`), briše jednu i uspješno dodaje zamjenu. Brisanje
djela s tri slike mora ukloniti djelo, slike, metapodatke i datoteke s diska;
stare adrese datoteka tada vraćaju 404. Provjeravaju se i PDF, tekst preimenovan
u PNG (415), JPG od točno 5 MiB + 1 B (413) te zabrane učitavanja i brisanja
za drugog umjetnika, organizatora i korisnika `ONBOARDING`.

`FileAccessIT` učitava JPG i PNG te provjerava njihov izvorni sadržaj, tip,
veličinu i cache zaglavlje bez prijave. Nakon promjene djela u privatno,
slike ostaju dostupne vlasniku i administratoru, a drugima daju 404.
Obje klase koriste stvarne sesije, CSRF i `PortfolioFixtures`. Svaka ima
vlastiti `@TempDir` korijen pohrane, a podaci i sesije čiste se i nakon pada.

Ciljano pokretanje iz `backend/` uz Javu 25 i Docker:

```bash
./mvnw '-Dtest=ArtworkLifecycleIT,FileAccessIT' test
```

Za provjere nevaljanih datoteka Selenium koristi `public_artwork` za pripremu
i brisanje djela kroz API. Glavni scenarij stvara javno djelo kroz obrazac kako
bi provjerio i preusmjeravanje na njegovo uređivanje. `artwork_image_artist`
priprema prijavu i jedinstveni naslov te kroz API briše to djelo i nakon pada.
`ArtworkFormPage` dodaje sliku, čeka brojač i stvarno učitane sličice te
briše sliku uz potvrdu. Jedan test prolazi učitavanje JPG-a i PNG-a,
osvježavanje, granicu od tri slike, brisanje i ponovno dodavanje.
Dva povezana slučaja provjeravaju poruke za PDF i prevelik JPG.
Male datoteke su u `tests/selenium/fixtures/`; `artwork_image_files`
stvara `big.jpg` veličine 5 MiB + 1 B u pytest privremenoj mapi.

```bash
pytest tests/selenium/test_portfolio.py -k artwork_images --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

Frontend iz [PORT-04-FE #109](https://github.com/LD05-fk/Strumfovi/issues/109)
uključen je u `master`. Prema zahtjevu #110, na granici gumb za dodavanje
ostaje vidljiv i onemogućen; nakon uklanjanja slike ponovno je dostupan.
Postojeći CI automatski izvodi obje `IT` klase preko Failsafea i nove
Selenium testove te sprema Surefire/Failsafe, pytest i PNG/HTML dokaze pada.

## Objava, uređivanje i geokodiranje prilika (OPP-01-TEST)

`OpportunityApiIT` koristi `IntegrationTestBase`, PostgreSQL iz Testcontainersa
i testne organizatore. Provjerava zabranu uređivanja tuđe prilike te uspješno
uređivanje prilike njezina vlasnika. Uloge za geokodiranje ne dupliciraju se:
`GeocodingIntegrationTest` već provjerava umjetnikov `403` i organizatorov `200`
s lažnim Nominatimom na `artconnect.geocoding.base-url`.

Ciljano pokretanje integracijskih slučajeva iz `backend/`:

```powershell
.\mvnw.cmd -B '-Dit.test=OpportunityApiIT' verify
```

Selenium testovi u `test_opportunities.py` pokrivaju objavu fizičke prilike s
ručno kliknutom oznakom, obaveznu poveznicu za online priliku i odbijanje
umjetnika na obrascu organizatora. Fixture briše samo prilike s jedinstvenim
naslovom testa. Pad E2E testa sprema PNG i HTML dokaze kao i ostali Selenium
testovi.

Pokretanje automatiziranih OPP-01 E2E testova iz korijena repozitorija:

```powershell
pytest tests/selenium/test_opportunities.py -m "not external" --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

Vanjski test `test_opp_01_external_nominatim_search_finds_unska_3` označen je
`external` i isključen je iz CI-ja. Pokrenuti ga ručno samo jednom prije predaje,
jer šalje jedan zahtjev javnom Nominatimu:

```powershell
pytest tests/selenium/test_opportunities.py -m external --html=report.html --self-contained-html --junitxml=test-results/pytest-external.xml
```

Zabilježiti njegov stvarni rezultat u §5.3 dokumenta
[5-Ispitivanje.md](../docs/5-Ispitivanje.md).

## Javna pretraga, karta i detalj prilika (OPP-02-TEST)

`OpportunityApiIT` provjerava vidljivost preko pretrage i detalja (nacrt,
arhivirana i skrivena prilika, blokirani i obrisani organizator) te filtre
grada, područja, raspona roka i ključne riječi i straničenje.
`OpportunitySearchPerformanceIT` na 2000 prilika izvodi `EXPLAIN (ANALYZE)`
stvarnih upita pretrage i provjerava indekse i trajanje < 200 ms.

```bash
./mvnw verify -Dit.test=OpportunityApiIT,OpportunitySearchPerformanceIT
```

E2E testovi `test_opp_02_*` koriste page objekt `OpportunitySearchPage`
(filtri, prikaz karte, prazno stanje). Fixture `public_search_opportunities`
kroz zasebnu API sesiju organizatora stvara tri otvorene prilike s jedinstvenom
riječi u naslovu, pa preglednik ostaje neprijavljen; nakon testa briše samo njih.

```bash
pytest tests/selenium/test_opportunities.py -k opp_02 --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

## Moje prilike i upravljanje statusom (OPP-03-TEST)

`OpportunityApiIT` pokriva puni životni ciklus prilike (objava, zatvaranje,
ponovno otvaranje, početak odabira), odbijene prijelaze `DEADLINE_PASSED` i
`INVALID_STATUS_TRANSITION`, zabranu arhiviranja, brisanja i promjene statusa
tuđe prilike te popis `GET /me/opportunities?archived=true|false`.

E2E testovi `test_opp_03_*` u `test_opportunities.py` koriste page objekt
`MyOpportunitiesPage` (radnje kroz izbornik „Radnje” i dijalog potvrde) i
`OpportunitySearchPage`. Fixture `managed_opportunity` stvara priliku dev
organizatora kroz API i nakon testa briše samo nju.

```bash
pytest tests/selenium/test_opportunities.py -k opp_03 --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```

## Brisanje računa (AUTH-04-TEST)

E2E testovi `test_auth_04_*` stvarno brišu dev račune. Fixture `disposable_account`
prije testa pročita sadržaj računa, a nakon testa (i neuspjelog) vraća isti račun
kroz SQL te njegov profil, izložbe i djela kroz API. Fixture `only_active_admin`
privremeno blokira ostale aktivne administratore u bazi.

Slike djela i sudjelovanja dev umjetnika koje ste sami dodali u lokalnu bazu ne
vraćaju se, a otvorene prilike dev organizatora ostaju zatvorene.

```bash
pytest tests/selenium/test_account_deletion.py --html=report.html --self-contained-html --junitxml=test-results/pytest.xml
```
