# 3. Obrasci uporabe

**Cilj:** Prikazati interakcije između aktera i sustava ArtConnect. Svaki obrazac opisuje kako akter ostvaruje svoj cilj i što se događa kad važan korak ne uspije. Obrasci su izvedeni iz odobrenih funkcijskih zahtjeva ([analiza zahtjeva](2-Analiza-zahtjeva.md#21-funkcijski-zahtjevi)).

## 3.1 Dijagram obrazaca uporabe

![Pregledni dijagram obrazaca uporabe](assets/diagrams/3-1-artconnect-system-UC.svg)

**Slika 3.1. Dijagram obrazaca uporabe sustava ArtConnect** · **PlantUML izvor:** [izvor](puml/3-1-artconnect-system-UC.puml)

| ID | Obrazac uporabe | Akter(i) |
| --- | --- | --- |
| UC-01 | Prijaviti se i upravljati računom | Posjetitelj, prijavljeni korisnik, Google OAuth 2.0 |
| UC-02 | Urediti profil i portfolio | Umjetnik, organizator |
| UC-03 | Pregledati javne profile i portfolije | Posjetitelj |
| UC-04 | Upravljati prilikama | Organizator, OpenStreetMap / Nominatim, Planer (automatsko zatvaranje) |
| UC-05 | Pregledati prilike | Posjetitelj, umjetnik, OpenStreetMap / Nominatim |
| UC-06 | Postaviti uvjete i prijaviti se na priliku | Organizator, umjetnik |
| UC-07 | Odlučivati o prijavama | Organizator, umjetnik |
| UC-08 | Objaviti rezultate i dodati u kalendar | Organizator, umjetnik, Google Calendar |
| UC-09 | Pregledati statistiku i izvještaje | Organizator, administrator, Planer |
| UC-10 | Upravljati platformom | Administrator |

Veze obrazaca sa zahtjevima su u §3.3 i u [sljedivosti zahtjeva](2-Analiza-zahtjeva.md#26-sljedivost-zahtjeva).

Obrasci UC-06 do UC-10 isporučuju se u 2. ciklusu. Opisani su sažeto, kao dogovoreno ponašanje; detalji će se dopuniti uz implementaciju.

## 3.2 Specifikacije obrazaca uporabe

### UC-01 Prijaviti se i upravljati računom

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Posjetitelj (prijava); prijavljeni korisnik (upravljanje računom) |
| **Vanjski akter** | Google OAuth 2.0 |
| **Povezani zahtjevi** | FR-01 |
| **Preduvjeti** | Korisnik ima Google račun. |
| **Glavni uspješni tok** | 1. Posjetitelj se prijavi Google računom.<br>2. Sustav stvara ili prepoznaje korisnika i uspostavlja sesiju.<br>3. Novi korisnik odabire ulogu umjetnika ili organizatora (`POST /api/v1/me/role`).<br>4. Sustav aktivira račun i preusmjerava korisnika na profil. |
| **Alternativni tokovi** | **3a. Uloga je već odabrana:** sustav vraća `409 ROLE_ALREADY_CHOSEN`.<br>**3b. Prije odabira uloge:** ostale rute vraćaju `403 ONBOARDING_REQUIRED`.<br>**3c. Pozvani korisnik:** unaprijed dodijeljena uloga aktivira se prijavom, a odabir se preskače. |
| **Rezultat** | Korisnik ima ulogu i aktivan račun. |

Detalji su u [API dokumentaciji prijave](api/auth.md).

#### Brisanje vlastitog računa (2. ciklus)

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Prijavljeni korisnik |
| **Povezani zahtjevi** | FR-01; AUTH-04 |
| **Preduvjeti** | Korisnik je prijavljen. |
| **Glavni uspješni tok** | 1. Korisnik odabire „Obriši račun” i potvrđuje radnju upisom riječi „OBRISI”.<br>2. Sustav (`DELETE /api/v1/me`) anonimizira osobne podatke: ime postaje „Obrisani korisnik”, a e-adresa, Google identitet i slika profila brišu se. Brišu se i profil, djela, izložbe, sudjelovanja i datoteke korisnika.<br>3. Sustav poništava sesiju i vraća korisnika na početnu stranicu. |
| **Alternativni tokovi** | **1a. Korisnik odustane:** račun ostaje nepromijenjen.<br>**2a. Organizator ima otvorene prilike:** prilike se zatvaraju, ali ostaju vidljive uz autora „Obrisani korisnik”.<br>**2b. Umjetnik ima prijave:** prijave ostaju s istim statusom uz ime „Obrisani korisnik”, ali bez priloženih datoteka i djela. Sudjelovanja se brišu zajedno s plasmanom, a tekst objave rezultata ostaje.<br>**2c. Korisnik je jedini aktivni administrator:** `409 LAST_ADMIN`, račun ostaje nepromijenjen. |
| **Rezultat** | Račun je anonimiziran; podaci drugih korisnika (prijave, rezultati) ostaju sačuvani. |


### UC-02 Urediti profil i portfolio

| Element specifikacije | Opis                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| :--- |-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Primarni akter** | Umjetnik, organizator                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| **Povezani zahtjevi** | FR-02                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| **Preduvjeti** | Korisnik je prijavljen s ulogom `ARTIST` ili `ORGANIZER`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| **Glavni uspješni tok** | 1. Umjetnik uređuje umjetnički profil (`PUT /api/v1/me/artist-profile`) i otvara popis vlastitih djela (`GET /api/v1/artists/{artistId}/artworks`).<br>2. Umjetnik odabire dodavanje djela, unosi naslov, godinu, tehniku, dimenzije, opis i vidljivost te sprema (`POST /api/v1/artworks`). Nakon stvaranja ostaje na obrascu spremljenog djela.<br>3. Umjetnik po želji dodaje JPG ili PNG slike spremljenom djelu (`POST /api/v1/artworks/{artworkId}/images`); postavlja alternativni tekst za svaku učitanu sliku. Može ukloniti postojeću sliku (`DELETE /api/v1/artworks/{artworkId}/images/{imageId}`).<br>4. Umjetnik uređuje postojeće djelo (`PUT /api/v1/artworks/{artworkId}`) ili ga odabire za brisanje s popisa ili obrasca.<br>5. Sustav sprema promjene i prikazuje ih na javnom profilu.<br>6. Organizator uređuje naziv organizacije (`PUT /api/v1/me/organizer-profile`). |
| **Alternativni tokovi** | **1a. Umjetnik pregledava vlastiti popis:** prikazuju se sva njegova djela, uključujući `PRIVATE` i skrivena od administratora; prikazuju se najviše dva reda, a ostala djela dostupna su na sljedećim stranicama; straničenje se zadržava u URL-u.<br>**2a. Nevaljani unos:** klijentska validacija ili odgovor `400 VALIDATION_ERROR` prikazuje grešku uz odgovarajuće polje i ništa ne sprema.<br>**2b. Djelo s vidljivošću `PRIVATE`:** ne prikazuje se javno.<br>**2c. Prazno polje dimenzija ili opisa:** sprema se kao `null` i briše prethodnu vrijednost.<br>**2d. Djelo nije pronađeno:** sustav prikazuje obavijest „Djelo nije pronađeno” i povratak na portfolio. Tuđe javno djelo ne tretira se kao nepostojeće.<br>**2e. Nevaljana ili prevelika slika:** klijentska provjera prikazuje poruku prije slanja; odgovor poslužitelja za nepodržani tip (`415`), preveliku datoteku (`413`) ili dosegnuti limit slika (`409`) prikazuje odgovarajuću poruku, bez prekoračenja limita.<br>**2f. Učitavanje više slika:** slike se šalju jedna po jedna i postupak staje na prvoj pogrešci.<br>**3a. Nespremljene promjene:** pri napuštanju obrasca sustav traži potvrdu prije odbacivanja unosa.<br>**3b. Brisanje djela:** sustav traži potvrdu; nakon potvrde briše djelo i slike. Ako je uklonjena posljednja stavka na stranici, sustav prikazuje prethodnu stranicu.<br>**3c. Brisanje ne uspije:** djelo ostaje prikazano, a sustav obavještava umjetnika o pogrešci. |
| **Rezultat** | Profil i portfolio su ažurirani; umjetnik može pregledavati, dodavati, uređivati i brisati vlastita djela i njihove slike. |

Detalji su u [API dokumentaciji umjetnika](api/artists.md) i [djela](api/artworks.md).

#### Uređivanje profila umjetnika i prethodnih izložbi

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Povezani zahtjevi** | FR-02; PORT-01, PORT-02 |
| **Preduvjeti** | Korisnik je prijavljen s ulogom `ARTIST`. |
| **Glavni uspješni tok** | 1. Umjetnik otvara `/profile`.<br>2. Uređuje biografiju, umjetničku izjavu, područja umjetnosti (najviše 10) i poveznice (najviše 10) te sprema (`PUT /api/v1/me/artist-profile`).<br>3. Dodaje prethodnu izložbu s naslovom, godinom i mjestom (`POST /api/v1/past-exhibitions`).<br>4. Po potrebi uređuje ili uz potvrdu briše postojeću izložbu (`PUT` ili `DELETE /api/v1/past-exhibitions/{id}`).<br>5. Promjene se prikazuju na javnom portfoliju. |
| **Alternativni tokovi** | **2a. Nevaljan unos** (npr. predug tekst ili poveznica bez `http(s)`): `400 VALIDATION_ERROR`, greška se prikazuje uz polje.<br>**3a. Godina izložbe u budućnosti ili prije 1900.:** `400 VALIDATION_ERROR` uz polje godine.<br>**4a. Tuđa izložba:** `404 NOT_FOUND`, ništa se ne mijenja. |
| **Rezultat** | Profil i popis prethodnih izložbi su ažurirani i vidljivi na javnom portfoliju. |

#### Uređivanje profila organizatora

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator |
| **Povezani zahtjevi** | FR-02; AUTH-03 |
| **Preduvjeti** | Korisnik je prijavljen s ulogom `ORGANIZER`; može i čekati odobrenje. |
| **Glavni uspješni tok** | 1. Organizator otvara `/profile`.<br>2. Vidi svoje ime s Google računa (samo za čitanje) i status odobrenja („Odobren” ili „Čeka odobrenje”).<br>3. Unosi naziv organizacije i sprema (`PUT /api/v1/me/organizer-profile`). |
| **Alternativni tokovi** | **3a. Naziv dulji od 200 znakova:** `400 VALIDATION_ERROR`, greška se prikazuje uz polje.<br>**3b. Prazan naziv:** sprema se kao prazan (naziv nije obavezan). |
| **Rezultat** | Naziv organizacije je spremljen; status odobrenja ne mijenja se. |

### UC-03 Pregledati javne profile i portfolije

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Posjetitelj |
| **Povezani zahtjevi** | FR-02, FR-07 |
| **Preduvjeti** | Nema; pregled ne traži prijavu. |
| **Glavni uspješni tok** | 1. Posjetitelj otvara javnu poveznicu `/artists/{userId}`; prijava nije potrebna.<br>2. Sustav prikazuje profil umjetnika, javna djela i prethodne izložbe, uz paginaciju galerije.<br>3. Posjetitelj otvara djelo u dijalogu i pregledava njegove slike. |
| **Alternativni tokovi** | **2a. Djelo nije javno ili ga je administrator sakrio:** djelo se ne prikazuje; vlasniku se u javnom prikazu također prikazuju samo javna i neskrivena djela.<br>**2b. Profil nema javnih djela:** prikazuje se poruka da umjetnik još nema javnih djela.<br>**2c. Zatražena stranica galerije izvan je raspona:** URL se ne preusmjerava; prikazuje se prazno stanje s mogućnošću povratka na dostupnu stranicu.<br>**2d. Profil ne postoji ili više nije dostupan:** sustav prikazuje „Umjetnik nije pronađen”.<br>**2e. Greška poslužitelja:** sustav prikazuje grešku s mogućnošću ponovnog pokušaja.<br>**3a. Dijalog djela:** zatvara se tipkom Escape, a slike se mijenjaju strelicama; zatvaranjem se vraća fokus na otvoreno djelo. |
| **Rezultat** | Posjetitelj vidi javni portfolio umjetnika, a vlasnik može otvoriti uređivanje profila ili kopirati javnu poveznicu. |

### UC-04 Upravljati prilikama

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Vanjski akter** | OpenStreetMap / Nominatim (geokodiranje adrese), Planer (automatsko zatvaranje prijava nakon roka) |
| **Povezani zahtjevi** | FR-03, FR-04 |
| **Preduvjeti** | Organizator ima aktivan račun s ulogom `ORGANIZER` i prijavljenu sesiju. |
| **Glavni uspješni tok** | 1. Organizator unosi naslov, opis, vrstu, područja umjetnosti, rok i lokaciju (fizička s koordinatama ili online s poveznicom); sustav sprema nacrt u statusu `PREPARATION`.<br>2. Organizator uređuje priliku (`PUT /api/v1/opportunities/{id}`); status ostaje isti.<br>3. Organizator otvara „Moje prilike” na `/my-opportunities`; sustav dohvaća njegove prilike (`GET /api/v1/me/opportunities`) i omogućuje filtriranje po statusu i odabir aktivnih ili arhiviranih prilika.<br>4. Organizator mijenja status prilike (`POST /api/v1/opportunities/{id}/status`): `PREPARATION` → `OPEN`, `OPEN` → `CLOSED` ili `CLOSED` → `SELECTION`.<br>5. Organizator briše priliku ili je arhivira. |
| **Alternativni tokovi** | **1a. Nevaljani unos ili rok u prošlosti:** sustav odbija spremanje (`400`).<br>**1b. Adresa nije pronađena:** organizator ručno odabire koordinate na karti.<br>**3a. Pregled bez prilika:** prazan popis uz podatke o stranici.<br>**4a. Nedopušten prijelaz** (npr. isti status ili `FINISHED`): `409 INVALID_STATUS_TRANSITION`, a `FINISHED` postiže se samo objavom rezultata (UC-08).<br>**4b. Otvaranje s rokom u prošlosti:** `409 DEADLINE_PASSED`; prijelaz `PREPARATION` → `OPEN` i `CLOSED` → `OPEN` traže rok u budućnosti.<br>**4c. Objava bez odobrenja:** dok ADM-02-BE nije gotov, svi organizatori smatraju se odobrenima; nakon toga prvo otvaranje bez odobrenja vraća `403 ORGANIZER_NOT_APPROVED`.<br>**4d. Arhivirana prilika:** svaka promjena statusa odbijena je s `409 INVALID_STATUS_TRANSITION`.<br>**5a. Prilika ima prijave:** brisanje je odbijeno (`409 HAS_APPLICATIONS`), a organizator može samo arhivirati.<br>**5b. Automatsko zatvaranje:** Planer zatvara prijave kad rok istekne (zadatak OPP-04, 2. ciklus). |
| **Rezultat** | Prilika je spremljena, uređena, arhivirana ili obrisana. |

Detalji su u [API dokumentaciji prilika](api/opportunities.md), za [pregled organizatorovih prilika](api/opportunities.md#get-apiv1meopportunities), [promjenu statusa](api/opportunities.md#post-opportunitiesopportunityidstatus), [arhiviranje](api/opportunities.md#post-opportunitiesopportunityidarchive) i [brisanje](api/opportunities.md#delete-opportunitiesopportunityid).

#### Objava prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator |
| **Povezani zahtjevi** | FR-03; OPP-01-FE2; OPP-01-FE3 |
| **Preduvjeti** | Korisnik je prijavljen s ulogom `ORGANIZER`. Ruta `/organizer/opportunities/new` zaštićena je provjerom uloge. |
| **Glavni uspješni tok** | 1. Organizator otvara obrazac za novu priliku.<br>2. Sustav dohvaća aktivne vrste prilika i područja umjetnosti (`GET /api/v1/opportunity-types`, `GET /api/v1/art-fields`).<br>3. Organizator unosi naslov, opis, vrstu, jedno do deset područja, rok prijave te po želji kriterije, nagradu i datume događanja.<br>4. Organizator odabire fizičku ili online lokaciju. Za fizičku unosi ulicu, poštanski broj i grad, zatim po želji pokreće geokodiranje gumbom „Pronađi na karti” (`GET /api/v1/geocoding/search`) i odabire rezultat ili ručno postavlja oznaku na karti. Za online lokaciju unosi HTTP(S) poveznicu.<br>5. Sustav provjerava unos prema pravilima `OpportunityInput`. Rok mora biti u budućnosti; kraj događanja može se unijeti samo uz početak i ne može mu prethoditi.<br>6. Datumi i vremena prikazuju se u vremenskoj zoni `Europe/Zagreb` i šalju kao ISO-8601 vrijednosti s pomakom.<br>7. Organizator sprema obrazac (`POST /api/v1/opportunities`). Sustav stvara priliku u statusu `PREPARATION`, osvježava relevantne podatke, prikazuje poruku „Prilika je spremljena” i vodi na `/opportunities/{id}`. |
| **Alternativni tokovi** | **2a. Dohvat nije uspio:** sustav prikazuje stanje pogreške i omogućuje ponovni pokušaj.<br>**4a. Adresa nije pronađena:** sustav prikazuje poruku, a organizator ručno postavlja oznaku klikom na kartu ili gumbom „Postavi oznaku u središte karte”; oznaku može povući radi ispravka točke.<br>**4b. Geokodiranje vraća `429 RATE_LIMITED`:** sustav obavještava da je previše upita i predlaže ponovni pokušaj za trenutak.<br>**4c. Geokodiranje vraća `502 GEOCODING_UNAVAILABLE`:** sustav obavještava da usluga karte nije dostupna; organizator može ručno postaviti oznaku.<br>**4d. Promjena adrese nakon geokodiranja:** oznaka ostaje postavljena, a sustav savjetuje ponovno traženje na karti.<br>**5a. Nevaljan unos:** poruke validacije prikazuju se uz pripadajuća polja, a zahtjev se ne šalje.<br>**7a. API vraća `400 VALIDATION_ERROR`:** detalji pogreške mapiraju se na polja obrasca.<br>**7b. API vraća `403`:** sustav obavještava organizatora da nema pristup.<br>**7c. Druga pogreška poslužitelja:** prikazuje se obavijest o pogrešci; unesene vrijednosti ostaju u obrascu.<br>**8a. Pokušaj napuštanja s nespremljenim promjenama:** sustav traži potvrdu prije odbacivanja unosa. |
| **Rezultat** | Nova prilika spremljena je kao nacrt. |

#### Uređivanje prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Povezani zahtjevi** | FR-03; OPP-01-FE2; OPP-01-FE3 |
| **Preduvjeti** | Organizator je prijavljen s ulogom `ORGANIZER`, a prilika postoji i pripada mu. |
| **Glavni uspješni tok** | 1. Organizator otvara `/organizer/opportunities/{id}/edit`.<br>2. Sustav dohvaća priliku (`GET /api/v1/opportunities/{id}`) i aktivne šifrarnike te popunjava obrazac postojećim podacima.<br>3. Ako trenutačna vrsta ili područje umjetnosti nije među aktivnim opcijama, i dalje se prikazuje kao odabrano s oznakom „(neaktivno)” i ostaje u obrascu.<br>4. Postojeća fizička lokacija prikazuje se s oznakom na spremljenim koordinatama; organizator može urediti adresu, ponovno geokodirati ili ručno ispraviti položaj. Za online lokaciju uređuje HTTP(S) poveznicu.<br>5. Organizator uređuje osnovna polja i datume. Pri uređivanju rok može biti u prošlosti; ostala pravila polja i datuma događanja vrijede kao pri stvaranju.<br>6. Organizator sprema promjene (`PUT /api/v1/opportunities/{id}`). Sustav osvježava relevantne podatke, prikazuje poruku „Prilika je spremljena” i vodi na `/opportunities/{id}`. |
| **Alternativni tokovi** | **2a. Dohvat je u tijeku:** sustav prikazuje stanje učitavanja.<br>**2b. API vraća `403` ili `404`:** sustav prikazuje odgovarajuću poruku i poveznicu na „Moje prilike”.<br>**2c. Druga pogreška poslužitelja:** sustav prikazuje stanje pogreške s mogućnošću ponovnog pokušaja.<br>**4a. Adresa nije pronađena:** organizator ručno postavlja ili ispravlja oznaku na karti.<br>**4b. Geokodiranje vraća `429 RATE_LIMITED` ili `502 GEOCODING_UNAVAILABLE`:** sustav prikazuje odgovarajuću poruku; fizičku lokaciju moguće je postaviti ručno.<br>**5a. Nevaljan unos ili API `400 VALIDATION_ERROR`:** pogreške se prikazuju uz pripadajuća polja, uključujući polja lokacije.<br>**6a. Pokušaj napuštanja s nespremljenim promjenama:** sustav traži potvrdu prije odbacivanja unosa. |
| **Rezultat** | Postojeća prilika ažurirana je; njezin status i vlasnik ostaju nepromijenjeni. |

**Opseg OPP-01-FE2 i OPP-01-FE3:** zajednički obrazac obuhvaća osnovna polja, datume, spremanje i lokaciju. Lokacija podržava fizički ili online odabir, eksplicitno pokretano geokodiranje, izbor rezultata te ručno postavljanje i pomicanje oznake na karti. „Zahtjevi prijave” ostaju mjesto za uključivanje funkcionalnosti APP-01-FE1.

#### Promjena statusa prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Povezani zahtjevi** | FR-04; OPP-03 |
| **Preduvjeti** | Organizator je prijavljen s ulogom `ORGANIZER`, a prilika pripada njegovu računu. Stranici „Moje prilike” pristupa na `/my-opportunities`; za promjenu statusa prilika može biti otvorena i iz popisa ili iz vlastitog detalja. |
| **Glavni uspješni tok** | 1. Sustav dohvaća organizatorove prilike (`GET /api/v1/me/opportunities`) i prikazuje kartice „Aktivne” i „Arhivirane”, filtar statusa te straničenje.<br>2. Organizator odabire dopuštenu statusnu radnju u traci radnji. Za `PREPARATION` nudi se „Objavi” (`OPEN`), za `OPEN` „Zatvori prijave” (`CLOSED`), a za `CLOSED` „Započni odabir” (`SELECTION`). „Ponovno otvori prijave” (`OPEN`) nudi se za `CLOSED` samo dok je rok u budućnosti. Za `SELECTION` i `FINISHED` ne nude se statusne radnje. Arhivirana prilika nema statusnih radnji.<br>3. Sustav traži potvrdu radnje. Organizator je potvrđuje, a sustav šalje `POST /api/v1/opportunities/{id}/status` s ciljnim statusom.<br>4. Sustav sprema promjenu, osvježava popis i detalj prilike te prikazuje potvrdu uspjeha. |
| **Alternativni tokovi** | **1a. Nema prilika:** sustav prikazuje prazno stanje i poveznicu za stvaranje nove prilike (`/organizer/opportunities/new`).<br>**1b. Dohvat traje ili ne uspije:** sustav prikazuje stanje učitavanja odnosno grešku s mogućnošću ponovnog pokušaja.<br>**2a. Rok je istekao:** ponovno otvaranje nije ponuđeno; ako je rok istekao prije slanja zahtjeva, API vraća `409 DEADLINE_PASSED` i sustav upućuje organizatora da produlji rok uređivanjem prilike.<br>**3a. Organizator odustane:** dijalog se zatvara bez slanja zahtjeva i prilika ostaje nepromijenjena.<br>**4a. Prijelaz više nije dopušten ili je prilika arhivirana:** API vraća `409 INVALID_STATUS_TRANSITION`; sustav prikazuje poruku i osvježava podatke.<br>**4b. Organizator nema odobrenje za objavu:** kada se provjera odobrenja aktivira u ADM-02-BE, API vraća `403 ORGANIZER_NOT_APPROVED`, a sustav prikazuje poruku poslužitelja.<br>**4c. Ostala greška poslužitelja:** sustav prikazuje obavijest o grešci, a podaci se ponovno dohvaćaju prema potrebi. |
| **Rezultat** | Status prilike promijenjen je dopuštenim prijelazom; vlasnik prilike ostaje isti. |

#### Brisanje ili arhiviranje prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Povezani zahtjevi** | FR-04; OPP-03; OPP-04 |
| **Preduvjeti** | Organizator je prijavljen s ulogom `ORGANIZER`, a prilika pripada njegovu računu. Radnja je dostupna iz trake radnji na popisu „Moje prilike” (`/my-opportunities`) ili na detalju prilike. |
| **Glavni uspješni tok** | 1. Organizator odabire „Obriši”.<br>2. Sustav prikazuje dijalog za potvrdu brisanja i upozorava da se radnja ne može poništiti.<br>3. Organizator potvrđuje brisanje; sustav šalje `DELETE /api/v1/opportunities/{id}`.<br>4. API potvrđuje brisanje (`204 No Content`), sustav osvježava popis i uklanja priliku iz prikaza. Ako je radnja pokrenuta s detalja, sustav vodi organizatora na `/my-opportunities`. |
| **Alternativni tokovi** | **1a. Prilika je već arhivirana:** „Obriši” ostaje dostupno, ali se ne nude statusne radnje ni dodatna radnja „Arhiviraj”.<br>**2a. Organizator odustane:** dijalog se zatvara, bez slanja zahtjeva i promjene prilike.<br>**3a. Prilika ima prijave:** ako na priliku postoji barem jedna prijava, i povučena (`WITHDRAWN`), API vraća `409 HAS_APPLICATIONS` i ništa ne briše; sustav u dijalogu nudi arhiviranje. Ako organizator odabere „Arhiviraj”, sustav šalje `POST /api/v1/opportunities/{id}/archive`.<br>**3b. Brisanje ili arhiviranje ne uspije:** sustav prikazuje obavijest o grešci i zadržava priliku u prikazu.<br>**3c. Prilika ne postoji ili ne pripada organizatoru:** API vraća `404 NOT_FOUND` odnosno `403 FORBIDDEN`; sustav prikazuje odgovarajuću poruku i osvježava prikaz. |
| **Rezultat** | Prilika je obrisana ili arhivirana. Arhiviranje je ne vraća u popis aktivnih prilika; status se ne mijenja osim što se prilika u statusu `OPEN` pri arhiviranju zatvara (`CLOSED`). Arhiviranu priliku i dalje vide umjetnici koji imaju prijavu na nju. |

### UC-05 Pregledati prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Posjetitelj, umjetnik |
| **Vanjski akter** | OpenStreetMap / Nominatim (karta i pretraga lokacija) |
| **Povezani zahtjevi** | FR-04 |
| **Preduvjeti** | Nema; pregled ne traži prijavu. |
| **Glavni uspješni tok** | 1. Korisnik otvara `/opportunities`; prikazuju se otvorene prilike (zadani status `OPEN`), poredane po najbližem roku, 20 po stranici.<br>2. Sužava pretragu filtrima: ključna riječ, područja umjetnosti, vrste prilike, grad, vrsta lokacije, status i raspon roka prijave. Ključna riječ i grad šalju se tek kad korisnik prestane tipkati, a svaka promjena filtra vraća pretragu na prvu stranicu.<br>3. Mijenja redoslijed (rok prijave ili vrijeme objave) i prelazi među stranicama rezultata.<br>4. Po potrebi prebacuje prikaz s popisa na kartu, koja prikazuje do 100 rezultata s koordinatama.<br>5. Otvara pojedinu priliku s kartice ili iz skočnog opisa na karti.<br>6. Adresu pretrage može podijeliti ili spremiti: filtri, sortiranje, stranica i prikaz zapisani su u URL upitu, pa i gumbi natrag i naprijed vraćaju prethodne pretrage. |
| **Alternativni tokovi** | **2a. Arhivirana ili neobjavljena prilika:** ne prikazuje se u javnoj pretrazi.<br>**2b. Nevaljan raspon roka:** poruka se prikazuje uz polje "Rok od" i zahtjev se ne šalje. Ako takav raspon stigne iz dijeljene adrese, API vraća `400 VALIDATION_ERROR`, a poruka se prikazuje uz filtre.<br>**2c. Nema rezultata:** prazno stanje. Uz postavljene filtre nudi se "Očisti filtre", a bez njih poruka da još nema objavljenih prilika.<br>**3a. Stranica izvan raspona:** prazno stanje s povratkom na prvu stranicu.<br>**4a. Prilika bez koordinata (online):** ne prikazuje se na karti. Obavijest javlja koliko je takvih prilika i je li prikazan samo dio rezultata.<br>**4b. Kartografske pločice nisu dostupne:** sustav prikazuje upozorenje.<br>**5a. Dohvaćanje nije uspjelo:** prikazuje se poruka API-ja i "Pokušaj ponovno". |
| **Rezultat** | Korisnik vidi javno objavljene prilike. Rokovi i datumi prikazani su u zoni `Europe/Zagreb`. |

#### Pregled detalja prilike

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Posjetitelj, umjetnik, organizator (vlasnik prilike) |
| **Vanjski akter** | OpenStreetMap (karta i poveznica na lokaciju) |
| **Povezani zahtjevi** | FR-04; FR-05; OPP-02-BE1; OPP-02-DES; OPP-01-FE1; APP-01 |
| **Preduvjeti** | Prilika postoji i vidljiva je korisniku; prijava nije obavezna za javno vidljive prilike. |
| **Glavni uspješni tok** | 1. Korisnik otvara `/opportunities/{id}`.<br>2. Sustav dohvaća detalj (`GET /api/v1/opportunities/{id}`) i, ako postoji prijavljena sesija, trenutnog korisnika (`GET /api/v1/me`).<br>3. Sustav prikazuje naslov, organizatora, status, vrstu, područja umjetnosti, opis, kriterije, nagradu, rok i datume događanja. Datumi i vremena prikazuju se u vremenskoj zoni `Europe/Zagreb`; opis, kriteriji i nagrada prikazuju se kao običan tekst.<br>4. Sustav dohvaća zahtjeve prijave (`GET /api/v1/opportunities/{id}/requirements`) i prikazuje odjeljak „Što treba priložiti”. Svaka stavka prikazuje vrstu i tekstualnu oznaku, naziv, najveći broj priloga te čip „Obavezno” ili „Neobavezno”.<br>5. Za fizičku lokaciju sustav prikazuje adresu, kartu s nepomičnom oznakom, atribuciju OpenStreetMap i poveznicu za otvaranje lokacije na OpenStreetMapu. Za online lokaciju prikazuje vanjsku poveznicu u novoj kartici.<br>6. Ako je korisnik vlasnik prilike, sustav prikazuje vlasničku traku i oznake statusa; za priliku u pripremi prikazuje „U pripremi - vidljivo samo vama”. Akcije vlasnika, gumb „Prijavi se” i rezultati prikazuju se kao mjesta za uključivanje pripadajućih funkcionalnosti. |
| **Alternativni tokovi** | **2a - Dohvat je u tijeku:** sustav prikazuje stanje učitavanja.<br>**2b - Prilika ne postoji ili nije vidljiva korisniku (`404 NOT_FOUND`):** sustav prikazuje poruku „Prilika ne postoji ili nije dostupna” i poveznicu na popis prilika.<br>**2c - Druga pogreška poslužitelja:** sustav prikazuje poruku pogreške i omogućuje ponovni pokušaj.<br>**4a - Prilika nema zahtjeve:** sustav prikazuje „Prijava ne zahtijeva priloge.”.<br>**4b - Dohvat zahtjeva nije uspio:** sustav prikazuje poruku pogreške i gumb „Pokušaj ponovno”, bez zasebne obrade 404 jer je 404 obrazaca prilike već obrađen u točki **2b**.<br>**5a - Kartografske pločice nisu dostupne:** sustav prikazuje upozorenje, a poveznica na OpenStreetMap ostaje dostupna ako su koordinate poznate. |
| **Rezultat** | Korisnik vidi dostupne detalje prilike, njezinu lokaciju i zahtjeve prijave; vlasnik vidi dodatne oznake vlasništva. |

### UC-06 Postaviti uvjete i prijaviti se na priliku

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (uvjeti), umjetnik (prijava) |
| **Povezani zahtjevi** | FR-05 |
| **Preduvjeti** | Prilika postoji; za predaju prijave prilika je u statusu `OPEN`. |
| **Glavni uspješni tok** | 1. Organizator određuje što prijava mora sadržavati.<br>2. Umjetnik predaje prijavu prema tim uvjetima.<br>3. Umjetnik pregledava vlastite prijave, prati njihove statuse te po potrebi dopunjuje prijavu za koju je zatražena dopuna ili povlači neodlučenu prijavu. |
| **Alternativni tokovi** | **2a. Prilika nije otvorena:** predaja nije moguća. |
| **Rezultat** | Uvjeti su spremljeni, a prijava predana i vidljiva umjetniku i organizatoru. |

**Stanja prijave:** „Predana” (`SUBMITTED`), „U pregledu” (`UNDER_REVIEW`), „Potrebna dopuna” (`NEEDS_INFO`), „Prihvaćena” (`ACCEPTED`), „Odbijena” (`REJECTED`) i „Povučena” (`WITHDRAWN`). Prve tri su neodlučene, a zadnje tri završne.

#### Definiranje zahtjeva prijave

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Povezani zahtjevi** | FR-05; APP-01, APP-05 |
| **Preduvjeti** | Organizator je prijavljen s ulogom `ORGANIZER`, odobren je i prilika mu pripada. Obrasci `/organizer/opportunities/new` i `/organizer/opportunities/{id}/edit` dostupni su samo organizatoru. |
| **Glavni uspješni tok** | 1. Organizator otvara obrazac nove ili postojeće prilike.<br>2. Sustav dohvaća javne postavke (`GET /api/v1/settings/public`) i pri uređivanju postojeće zahtjeve (`GET /api/v1/opportunities/{id}/requirements`).<br>3. Organizator dodaje, uređuje, premješta ili uklanja stavke. Svaka stavka ima naziv od 1 do 200 znakova nakon trimanja, vrstu `IMAGES`, `PDF`, `TEXT`, `LINK` ili `PORTFOLIO_WORKS`, `maxCount` od 1 do 10 i oznaku obaveznosti.<br>4. Sustav prikazuje granice: najviše 20 stavki, zbroj `maxCount` za slike i PDF-ove ne smije prijeći `applicationMaxFiles` te gumbi −/+ i „Dodaj stavku” postaju nedostupni na granicama.<br>5. Organizator sprema priliku. Pri stvaranju sustav prvo sprema osnovnu priliku (`POST /api/v1/opportunities`) i zatim zamjenjuje zahtjeve (`PUT /api/v1/opportunities/{id}/requirements`). Pri uređivanju prvo sprema osnovna polja (`PUT /api/v1/opportunities/{id}`), a zatim zamjenjuje zahtjeve.<br>6. Nakon uspjeha sustav invalidira podatke zahtjeva, prikazuje potvrdu i vodi na `/opportunities/{id}`. |
| **Alternativni tokovi** | **2a. Dohvat postavki ili zahtjeva nije uspio:** sustav prikazuje stanje pogreške i „Pokušaj ponovno”; obrazac se ne prikazuje s podrazumijevanim ograničenjem koje nije dohvaćeno.<br>**2b. U obrazac je dodano više od 20 stavki ili je zbroj datotečnih stavki veći od `applicationMaxFiles`:** klijentska validacija sprječava spremanje i prikazuje poruku uz popis odnosno pokazatelj datoteka.<br>**3a. API vraća `400 VALIDATION_ERROR`:** `items[i].label` mapira se na naziv stavke, `items[i].id` na odgovarajuću stavku, a `items` na cijeli popis/pokazatelj datoteka.<br>**5a. Osnovna prilika je uspješno stvorena, ali zamjena zahtjeva ne uspije:** sustav ne ponavlja stvaranje, preusmjerava na `/organizer/opportunities/{noviId}/edit`, zadržava unesene stavke u obrascu i prikazuje poruku „Zahtjevi nisu spremljeni. Pokušajte ponovno.” Sljedeći Spremi prvo uređuje postojeću priliku, ne stvara novu.<br>**5b. Izmjena zahtjeva nakon prijava:** ako prilika nije u statusu „U pripremi” (`PREPARATION`), obrazac prije spremanja iznad stavki prikazuje upozorenje da predane prijave koje više ne zadovoljavaju zahtjeve automatski prelaze u „Potrebna dopuna” ([dizajn APP-05](design-system/screens.html)). Pri spremanju postojeći odgovori i prilozi se zadržavaju pri ažuriranju postojeće stavke, osim ako joj se promijeni vrsta: tada se brišu odgovori i veze na priloge te stavke. Uklonjene stavke brišu se zajedno s odgovorima i prilozima, a neodlučene prijave koje više ne zadovoljavaju uvjete prelaze u „Potrebna dopuna”. Prihvaćene, odbijene i povučene prijave ne mijenjaju se. Nakon spremanja toast „Zahtjevi spremljeni.” navodi i broj prebačenih prijava (`affectedApplications`) kad je veći od nule, a podaci o zahtjevima, prijavama prilike i „Mojim prilikama” osvježavaju se.<br>**6a. Pokušaj napuštanja s nespremljenim promjenama:** sustav traži potvrdu prije odbacivanja promjena. |
| **Rezultat** | Zahtjevi su spremljeni u istom redoslijedu kao niz obrasca i prikazuju se na detalju prilike u odjeljku „Što treba priložiti”. |

#### Predaja prijave

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Povezani zahtjevi** | FR-05; APP-02 |
| **Preduvjeti** | Umjetnik je prijavljen s ulogom `ARTIST`, prilika je javno vidljiva i u statusu `OPEN`, rok prijave nije prošao, a umjetnik nema aktivnu (nepovučenu) prijavu na nju. Zaštićena ruta `/opportunities/:id/apply` postoji samo za umjetnike. |
| **Glavni uspješni tok** | 1. Umjetnik na detalju prilike odabire „Prijavi se”; korisnik bez prijave preusmjerava se na Google prijavu, a prilika koja je zatvorena, istekla ili već prijavljena prikazuje odgovarajuće stanje gumba. Umjetnik s postojećom prijavom vidi „Pogledaj moju prijavu”.<br>2. Aplikacija na `/opportunities/:id/apply` dohvaća priliku, njezine zahtjeve i javne postavke te obrazuje obrazac za `TEXT`, `LINK`, `IMAGES`, `PDF` i `PORTFOLIO_WORKS`. Za polje `PORTFOLIO_WORKS` umjetnik u dijalogu bira vlastita djela uz najveći dopušteni broj `maxCount`.<br>3. Umjetnik upisuje tekst i poveznice te učitava datoteke. Klijentska Zod provjera ograničava tekst na 1–5000 znakova, HTTP(S) poveznicu na najviše 1024 znaka, MIME i nastavak datoteke te veličinu iz javnih postavki. POST `/api/v1/files` učitava datoteku kao privremeni prilog prijave.<br>4. Umjetnik predaje obrazac (`POST /api/v1/opportunities/{id}/applications`). Backend u jednoj transakciji sprema prijavu u statusu „Predana” (`SUBMITTED`), stavke i prvi zapis povijesti statusa te vraća `201 Created`.<br>5. Frontend poništava podatke detalja prilike i „Mojih prijava”, prikazuje toast „Prijava predana” i vodi na `/applications/:id`. Detalj prilike umjesto gumba „Prijavi se” sada prikazuje poveznicu „Pogledaj moju prijavu”. |
| **Alternativni tokovi** | **1a. Umjetnik još nije prijavljen:** gumb vodi na `/oauth2/authorization/google`.<br>**1b. Korisnik nije ARTIST ili pokušava izravno otvoriti zaštićenu rutu:** sustav prikazuje stranicu zabrane.<br>**2a. Prilika ili zahtjevi se ne mogu dohvatiti:** prikazuje se stanje pogreške i ponovni pokušaj; obrazac se ne prikazuje s neutvrđenim ograničenjima.<br>**2b. Datoteka je prevelika ili ima neispravan MIME/nastavak:** klijentska provjera sprečava učitavanje i prikazuje poruku uz odgovarajuću stavku. Ako odgovor poslužitelja glasi `413 FILE_TOO_LARGE` ili `415 UNSUPPORTED_FILE_TYPE`, frontend isto pokazuje uz polje datoteke.<br>**2c. Nedostaje obavezna stavka, broj stavki prelazi `maxCount`, ukupni broj datoteka prelazi `applicationMaxFiles` ili neispravan je tekst/URL:** Zod validacija sprječava predaju i poruka se prikazuje uz odgovarajuće polje, karticu ili indikator datoteka.<br>**2d. POST predaje vraća `400 VALIDATION_ERROR`:** detalji `items[i].*` mapiraju se na stavku, `requirements.<requirementId>` na karticu stavke, a `items` na pokazatelj datoteka; prijava se ne predaje.<br>**2e. Prilika nije otvorena ili je rok prošao:** `409 OPPORTUNITY_NOT_OPEN` odnosno `409 DEADLINE_PASSED` prikazuju se u Alertu, predaja se onemogućuje i klijentsko stanje prilike osvježava se.<br>**2f. Umjetnik već ima aktivnu prijavu:** `409 ALREADY_APPLIED` osvježava `myApplicationId`, prikazuje Alert i poveznicu na postojeću prijavu.<br>**2g. Prilika ne postoji ili više nije javno vidljiva (skrivena, arhivirana, blokiran organizator):** `404 NOT_FOUND` prikazuje se kao pogreška bez predaje.<br>**2h. Umjetnik je ranije povukao prijavu:** nova predaja je dopuštena dok je prilika otvorena; stara prijava ostaje „Povučena”.<br>**2i. Djelo je sakrio administrator:** ne može se odabrati niti priložiti.<br>**2j. Umjetnik napušta obrazac dok ima nespremljene promjene:** React Router blokira navigaciju, a `beforeunload` traži potvrdu prije napuštanja preglednika. |
| **Rezultat** | Prijava je predana u statusu „Predana”; detalj prijave i toast potvrđuju uspjeh, a detalj prilike i popis „Moje prijave” koriste osvježen podatak o predanoj prijavi. |

#### Pregled vlastitih prijava

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Povezani zahtjevi** | FR-05; APP-03 |
| **Preduvjeti** | Umjetnik je prijavljen s ulogom `ARTIST`. |
| **Glavni uspješni tok** | 1. Umjetnik u navigaciji odabire „Moje prijave” i otvara `/applications`. Sustav prikazuje njegove prijave (`GET /api/v1/me/applications`), zadano bez filtra statusa, po 20 prijava na stranici.<br>2. Uz svaku prijavu prikazuju se naslov prilike kao poveznica na `/applications/{id}`, tekstualni status, datum predaje, datum odluke i datum početka događanja, u zoni `Europe/Zagreb`.<br>3. Umjetnik odabire filtar statusa. Sustav dohvaća prijave s odabranim statusom i vraća prikaz na prvu stranicu.<br>4. Umjetnik prelazi na drugu stranicu ili otvara detalj prijave. Parametri filtra i stranice čuvaju se u URL-u, pa se pri povratku na popis zadržava prethodni prikaz. |
| **Alternativni tokovi** | **2a. Umjetnik nema prijava:** prikazuje se prazno stanje s poveznicom „Pregledaj prilike” na `/opportunities`.<br>**2b. Nema prijava s odabranim statusom:** prikazuje se poruka „Nema prijava s odabranim statusom”.<br>**2c. Prijava ima status „Potrebna dopuna” (`NEEDS_INFO`):** status se dodatno ističe tekstualnom oznakom.<br>**2d. Zatražena stranica prelazi posljednju dostupnu:** nakon uspješnog dohvaćanja sustav vraća umjetnika na posljednju postojeću stranicu.<br>**2e. Dohvat prijava ne uspije:** prikazuje se poruka pogreške i mogućnost ponovnog pokušaja.<br>**2f. Korisnik nije umjetnik:** stavka „Moje prijave” nije prikazana u navigaciji, a pristup zaštićenoj ruti nije dopušten. |
| **Rezultat** | Umjetnik vidi vlastite prijave, njihove statuse i osnovne podatke te može otvoriti detalj odabrane prijave. |

#### Dopuna prijave

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Povezani zahtjevi** | FR-05; APP-03 |
| **Preduvjeti** | Umjetnik je prijavljen s ulogom `ARTIST` i ima vlastitu prijavu u statusu `NEEDS_INFO`. |
| **Glavni uspješni tok** | 1. Umjetnik otvara detalj prijave (`/applications/{id}`) i vidi status „Potrebna dopuna”, poruku organizatora, nezadovoljene stavke, postojeće priloge i povijest statusa (`GET /api/v1/applications/{id}`).<br>2. Odabire „Dopuni i ponovno predaj”. Sustav prikazuje obrazac dopune s trenutnim zahtjevima prilike i postojećim odgovorima.<br>3. Umjetnik dopunjava tekstualne odgovore, poveznice i priloge te po potrebi odabire vlastita djela. Validacija odgovara ograničenjima obrasca prijave (`POST /api/v1/files` za učitavanje datoteka).<br>4. Umjetnik ponovno predaje cijeli popis stavki (`PUT /api/v1/applications/{id}`).<br>5. Sustav sprema dopunjenu prijavu u statusu „Predana” (`SUBMITTED`), briše prethodnu poruku organizatora i dodaje novi zapis u povijest statusa.<br>6. Frontend osvježava detalj prijave, popis „Moje prijave” i detalj prilike te prikazuje toast „Prijava ponovno predana”. |
| **Alternativni tokovi** | **2a. Prijava nije u statusu „Potrebna dopuna”**: akcija dopune nije ponuđena.<br>**3a. Neispravan unos ili nedostaju obavezne stavke:** klijentska validacija sprječava predaju i prikazuje greške uz odgovarajuća polja.<br>**4a. API vraća `400 VALIDATION_ERROR`:** prikazuju se greške uz odgovarajuće stavke ili polja, a prijava ostaje nepromijenjena.<br>**4b. Status prijave promijenio se u međuvremenu:** `409 INVALID_STATUS_TRANSITION`; prikazuje se poruka „Status prijave se u međuvremenu promijenio” i ponovno se dohvaća prijava.<br>**4c. Prijava ne postoji ili pripada drugom korisniku:** `404 NOT_FOUND` odnosno `403 FORBIDDEN`.<br>**4d. Dopuna nije dopuštena za trenutačni status:** prijava ostaje nepromijenjena. |
| **Rezultat** | Prijava je ponovno predana u statusu „Predana”, poruka organizatora je uklonjena, a povijest prikazuje prijelaz „Potrebna dopuna” → „Predana”. |

#### Povlačenje prijave

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Povezani zahtjevi** | FR-05; APP-03 |
| **Preduvjeti** | Umjetnik je prijavljen s ulogom `ARTIST` i ima vlastitu prijavu u jednom od statusa `SUBMITTED`, `UNDER_REVIEW` ili `NEEDS_INFO`. |
| **Glavni uspješni tok** | 1. Umjetnik otvara detalj vlastite prijave (`/applications/{id}`) i pregledava njezin status.<br>2. Odabire „Povuci prijavu”. Sustav prikazuje dijalog za potvrdu povlačenja.<br>3. Umjetnik potvrđuje povlačenje. Sustav šalje zahtjev (`POST /api/v1/applications/{id}/withdraw`).<br>4. Sustav mijenja status prijave u „Povučena” (`WITHDRAWN`) i dodaje zapis o promjeni u povijest statusa.<br>5. Frontend osvježava detalj prijave, popis „Moje prijave” i detalj prilike te prikazuje toast „Prijava povučena”. Akcije dopune i povlačenja više se ne prikazuju. |
| **Alternativni tokovi** | **2a. Umjetnik odustane od povlačenja:** zatvaranjem dijaloga prijava ostaje nepromijenjena.<br>**3a. Status prijave promijenio se u međuvremenu:** `409 INVALID_STATUS_TRANSITION`; prikazuje se poruka „Status prijave se u međuvremenu promijenio” i ponovno se dohvaća prijava.<br>**3b. Prijava je već odlučena ili povučena:** povlačenje nije dopušteno, a prijava ostaje nepromijenjena.<br>**3c. Prijava ne postoji ili pripada drugom korisniku:** `404 NOT_FOUND` odnosno `403 FORBIDDEN`. |
| **Rezultat** | Prijava ima status „Povučena”, promjena je zabilježena u povijesti, a akcije dopune i povlačenja više nisu dostupne. |

Detalji ruta i odgovora bit će u API dokumentaciji prijava.

### UC-07 Odlučivati o prijavama

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Sudionik** | Umjetnik (prati odluku) |
| **Povezani zahtjevi** | FR-06; APP-04 |
| **Preduvjeti** | Na priliku organizatora predana je barem jedna prijava. |
| **Glavni uspješni tok** | 1. Organizator-vlasnik otvara popis prijava na svoju priliku (`GET /api/v1/opportunities/{id}/applications`), zadano bez povučenih, i po želji filtrira po statusu.<br>2. Otvara prijavu i pregledava priloge.<br>3. Organizator-vlasnik mijenja status (`POST /api/v1/applications/{id}/status`) u „U pregledu”, „Potrebna dopuna” (uz poruku), „Prihvaćena” ili „Odbijena” (uz razlog). Status smije mijenjati i dok je prilika otvorena.<br>4. Sustav bilježi promjenu u povijesti prijave, a umjetnik vidi novi status i poruku. |
| **Alternativni tokovi** | **1a. Nema prijava:** prikazuje se poruka „Još nema prijava”.<br>**3a. Nedostaje poruka ili razlog:** za „Potrebna dopuna” i „Odbijena” promjena se ne sprema (`400 VALIDATION_ERROR`).<br>**3b. Nedopušten prijelaz** (npr. prijava je već odlučena ili povučena): `409 INVALID_STATUS_TRANSITION`.<br>**3c. Tuđa prilika:** `403 FORBIDDEN`.<br>**3d. Administrator pokušava promijeniti status:** `403 FORBIDDEN` (administrator smije pregledavati popis i detalj prijave, ali ne i mijenjati status). |
| **Rezultat** | Prijava ima novi status, a umjetnik vidi odluku. |

### UC-08 Objaviti rezultate i dodati u kalendar

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (objava), umjetnik (pregled i kalendar) |
| **Vanjski akter** | Google Calendar |
| **Povezani zahtjevi** | FR-07 |
| **Preduvjeti** | Prilika je u statusu `SELECTION` i ima prihvaćene prijave. |
| **Glavni uspješni tok** | 1. Organizator objavljuje rezultate.<br>2. Sustav prikazuje rezultate i dodaje sudjelovanje na portfolio umjetnika.<br>3. Prihvaćeni umjetnik dodaje događanje u svoj Google kalendar. |
| **Alternativni tokovi** | **1a. Ispravak rezultata:** promjena se vidi i na portfoliju. |
| **Rezultat** | Rezultati su vidljivi, a umjetnik može dodati događanje u kalendar. |

#### Objava rezultata

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (vlasnik prilike) |
| **Povezani zahtjevi** | FR-07; RES-01, RES-02, RES-03 |
| **Preduvjeti** | Prilika je u statusu `SELECTION`. |
| **Glavni uspješni tok** | 1. Organizator odabire „Objavi rezultate”.<br>2. Upisuje tekst objave i odabire sudionike među umjetnicima s prihvaćenom prijavom; plasman (1.–3. mjesto) je opcionalan.<br>3. Potvrđuje objavu (`PUT /api/v1/opportunities/{id}/results`).<br>4. Sustav sprema rezultate, prebacuje priliku u `FINISHED` i dodaje sudjelovanje na portfolio svakog sudionika. |
| **Alternativni tokovi** | **2a. Odabran umjetnik bez prihvaćene prijave ili s obrisanim računom:** `409 PARTICIPANT_NOT_ACCEPTED`.<br>**3a. Prilika nije u `SELECTION` ili `FINISHED`:** `409 INVALID_STATUS_TRANSITION`.<br>**4a. Ispravak:** organizator kasnije mijenja rezultate istim obrascem; `publishedAt` ostaje nepromijenjen, a promjena se prikazuje i na portfoliju.<br>**4b. Zapis rezultata nije usklađen sa statusom prilike:** API vraća `409 INVALID_STATUS_TRANSITION` i ništa ne mijenja. |
| **Rezultat** | Rezultati su objavljeni na detalju prilike, a prilika je završena. |

#### Pregled rezultata prilike

| Element specifikacije | Opis |
| --- | --- |
| **Primarni akter** | Posjetitelj, umjetnik, organizator, administrator |
| **Povezani zahtjevi** | FR-07; RES-01 |
| **Preduvjeti** | Prilika je vidljiva pozivatelju i za nju su objavljeni rezultati. |
| **Glavni uspješni tok** | 1. Korisnik otvara rezultate na detalju prilike.<br>2. Sustav dohvaća `GET /api/v1/opportunities/{id}/results` i prikazuje objavu te sudionike poredane po plasmanu, a zatim po imenu.<br>3. Obrisani račun prikazuje se kao `"Obrisani korisnik"` bez avatara. |
| **Alternativni tokovi** | **1a. Prilika ne postoji, rezultati nisu objavljeni ili pozivatelj nema pravo vidjeti priliku:** API vraća `404 NOT_FOUND`.<br>**1b. Prilika je arhivirana:** rezultate i dalje vidi umjetnik koji se prijavio na priliku; neprijavljenom posjetitelju rezultati nisu vidljivi. |
| **Rezultat** | Korisnik vidi objavljene rezultate u granicama pravila vidljivosti prilike. |

#### Dodavanje događanja u Google kalendar

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Umjetnik |
| **Vanjski akter** | Google Calendar |
| **Povezani zahtjevi** | FR-07; CAL-01 |
| **Preduvjeti** | Umjetnikova prijava je prihvaćena, a prilika ima datum početka događanja. |
| **Glavni uspješni tok** | 1. Umjetnik na prihvaćenoj prijavi odabire „Dodaj u Google kalendar”.<br>2. Sustav otvara Google kalendar s popunjenim naslovom, datumom i lokacijom.<br>3. Umjetnik sprema događaj u svoj kalendar. |
| **Alternativni tokovi** | **1a. Prilika nema datum početka:** gumb se ne prikazuje.<br>**2a. Nema datuma završetka:** događaj traje jedan sat. |
| **Rezultat** | Događanje je u umjetnikovu kalendaru. |

### UC-09 Pregledati statistiku i izvještaje

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Organizator (statistika), administrator (izvještaji) |
| **Vanjski akter** | Planer (mjesečni izvještaj) |
| **Povezani zahtjevi** | FR-08; STAT-01, REP-01 |
| **Preduvjeti** | Korisnik je prijavljen s ulogom `ORGANIZER` ili `ADMIN`. |
| **Glavni uspješni tok** | 1. Organizator otvara „Statistika” (`GET /api/v1/me/statistics`) i vidi broj prijava po prilici i po području umjetnosti te broj prihvaćenih umjetnika.<br>2. Planer jednom mjesečno izrađuje izvještaj o korištenju: umjetnici, objavljene prilike i predane prijave, za svaku brojku novi u mjesecu i ukupno.<br>3. Administrator pregledava izvještaje (`GET /api/v1/admin/reports`). |
| **Alternativni tokovi** | **1a. Organizator nema prilika:** prikazuje se poruka i gumb „Nova prilika”.<br>**1b. Organizator ima prilike, ali nema prijava:** kartica prihvaćenih umjetnika prikazuje 0; tablica područja prikazuje redak „Nema prijava.”, tablica prilika sve prilike 0.<br>**1c. Dohvat statistike ne uspije:** prikazuje se poruka pogreške i gumb „Pokušaj ponovno”.<br>**3a. Izvještaj još ne postoji:** prikazuje se prazno stanje. |
| **Rezultat** | Organizator vidi statistiku svojih prilika, a administrator mjesečne izvještaje. |

### UC-10 Upravljati platformom

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09 |
| **Preduvjeti** | Administrator je prijavljen s ulogom `ADMIN`. |
| **Glavni uspješni tok** | 1. Administrator otvara „Administracija”, koja vodi na `/admin/users` i prikazuje popis korisnika (`GET /api/v1/admin/users`). Filtri i stranica ostaju u URL-u kao `q`, `role`, `status`, `organizerApproval` i `page`.<br>2. Administrator mijenja uloge, uključujući pregled i potvrdu posljedica u dijalogu.<br>3. Blokira i odblokira korisnike preko potvrde s posljedicama.<br>4. Sakriva i vraća neprimjeren sadržaj.<br>5. Uređuje šifrarnike i postavke. |
| **Alternativni tokovi** | **1a. Neispravni parametri filtra:** klijentska validacija ili `400 VALIDATION_ERROR` sprječava poziv i prikazuje poruku uz filter.<br>**1b. Korisnik bez uloge `ADMIN` ručno otvori `/admin/*`:** prikazuje se stranica 403.<br>**1c. Račun dobije `403 USER_BLOCKED` na bilo kojem pozivu:** aplikacija preusmjerava na `/?error=USER_BLOCKED` i prikazuje „Vaš račun je blokiran”. |
| **Rezultat** | Korisnici, sadržaj, šifrarnici i postavke su ažurirani. Filteri ostaju vidljivi u URL-u, a redak popisa odražava uspješnu radnju. |

Detalji su u [API dokumentaciji administracije](api/admin.md#post-apiv1adminusersuseridrole).
Sekvenca zahtjeva prikazana je u [dijagramu promjene uloge](puml/sekvenca-promjena-uloge.puml).

#### Promjena uloge

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09; ADM-01 |
| **Preduvjeti** | Administrator je prijavljen; ciljni korisnik postoji i ima status `ACTIVE` ili `BLOCKED`. |
| **Glavni uspješni tok** | 1. Administrator na `/admin/users` odabire „Uloga”; dijalog prikazuje novu ulogu i posljedice promjene.<br>2. Potvrđuje promjenu (`POST /api/v1/admin/users/{userId}/role`).<br>3. Sustav mijenja ulogu, čuva ostale podatke i status korisnika te u istoj transakciji primjenjuje posljedice na prilike ili prijave. Sučelje ažurira redak i prikazuje poruku uspjeha.<br>4. Pri sljedećem API zahtjevu sustav odbacuje staru sesiju i vraća `401 UNAUTHENTICATED`; korisnik se ponovno prijavljuje s novom ulogom. |
| **Alternativni tokovi** | **2a. Korisnik već ima tu ulogu:** `409 SAME_ROLE`, poruka iz `error.message` prikazuje se u dijalogu.<br>**2b. Jedini aktivni administrator mijenja svoju ulogu iz `ADMIN`:** `409 LAST_ADMIN`, poruka iz `error.message` prikazuje se u dijalogu.<br>**2c. Status je `INVITED`, `ONBOARDING` ili `DELETED`:** `409 INVALID_STATUS_TRANSITION`, poruka iz `error.message` prikazuje se u dijalogu.<br>**2d. Organizator mijenja ulogu:** njegove prilike `OPEN` prelaze u `CLOSED`, odobrenje organizatora postaje `null`; druge prilike ostaju nepromijenjene.<br>**2e. Umjetnik mijenja ulogu:** prijave `SUBMITTED`, `UNDER_REVIEW` i `NEEDS_INFO` prelaze u `WITHDRAWN` uz sistemsku povijest; `ACCEPTED`, `REJECTED` i već `WITHDRAWN` ostaju nepromijenjene.<br>**2f. Nova uloga je `ORGANIZER`:** odobrenje organizatora postaje `PENDING`.<br>**2g. Druga API greška:** prikazuje se globalna obavijest. |
| **Rezultat** | Korisnik ima novu ulogu, a postojeći profilni podaci, djela, izložbe i podaci drugih sudionika ostaju sačuvani. |

#### Blokiranje korisnika

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09; ADM-01 |
| **Preduvjeti** | Administrator je prijavljen. Za blokiranje korisnik mora biti u statusu `ACTIVE` ili `ONBOARDING`, a za odblokiranje u statusu `BLOCKED`. |
| **Glavni uspješni tok** | 1. Administrator odabire „Blokiraj”; dijalog navodi posljedice blokiranja i traži potvrdu (`POST /api/v1/admin/users/{userId}/block`).<br>2. Sustav bilježi blokadu, skriva korisnikov portfolio i prilike iz javnih prikaza te zatvara njegove otvorene prilike ako je organizator. Redak prikazuje novi status, a sučelje poruku uspjeha.<br>3. Ako blokirani korisnik pošalje zaštićeni zahtjev, aplikacija ga preusmjerava na `/?error=USER_BLOCKED`, prikazuje „Vaš račun je blokiran” i sesija se poništava. Google prijava je odbijena dok traje blokada.<br>4. Za odblokiranje administrator odabire „Odblokiraj” i potvrđuje dijalog (`POST /api/v1/admin/users/{userId}/unblock`). Korisniku se vraća pristup; zatvorene prilike ostaju zatvorene. |
| **Alternativni tokovi** | **1a. Administrator pokuša blokirati sebe** → `409 CANNOT_BLOCK_SELF`, poruka iz `error.message` prikazuje se u dijalogu; na vlastitom retku nema gumba „Blokiraj”.<br>**1b. Status korisnika ne dopušta traženu radnju** → `409 INVALID_STATUS_TRANSITION`, poruka iz `error.message` prikazuje se u dijalogu.<br>**1c. Korisnik ne postoji** → `404 NOT_FOUND`.<br>**1d. Druga API greška** → prikazuje se globalna obavijest. |
| **Rezultat** | Račun je blokiran ili mu je vraćen pristup. Odblokirani korisnik s ulogom je aktivan, a korisnik bez uloge nastavlja odabir uloge. |

#### Skrivanje i vraćanje sadržaja

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09; ADM-03 |
| **Preduvjeti** | Administrator je prijavljen; prilika ili djelo postoji. |
| **Glavni uspješni tok** | 1. Administrator na prilici ili djelu odabire „Sakrij” (`POST /api/v1/admin/opportunities/{id}/hide`, odnosno `/artworks/{id}/hide`).<br>2. Sadržaj nestaje iz javnih prikaza; vlasnik ga i dalje vidi s oznakom da je skriven. Status i prijave prilike te vidljivost djela se ne mijenjaju.<br>3. Na popisu skrivenog sadržaja (`GET /api/v1/admin/hidden-content`) administrator ga može vratiti (`.../restore`). |
| **Alternativni tokovi** | **1a. Sadržaj je već skriven:** radnja „Sakrij” nije ponuđena, nudi se „Vrati”.<br>**1b. Prilika ili djelo ne postoji** → `404 NOT_FOUND`.<br>**2a. Skriveno djelo:** ne može se priložiti novoj prijavi. |
| **Rezultat** | Sadržaj je skriven ili vraćen u javni prikaz. |

#### Uređivanje šifrarnika

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09; ADM-04 |
| **Preduvjeti** | Administrator je prijavljen. |
| **Glavni uspješni tok** | 1. Administrator otvara `/admin/catalogs?tab=art-fields` ili `/admin/catalogs?tab=opportunity-types`; sustav dohvaća aktivne i neaktivne stavke iz `GET /api/v1/admin/art-fields` ili `GET /api/v1/admin/opportunity-types`.<br>2. Administrator dodaje ili uređuje stavku kroz obrazac s poljima `code`, `name`, `active` i `position` (`POST` ili `PUT /api/v1/admin/{art-fields|opportunity-types}[/{itemId}]`).<br>3. Administrator može obrisati stavku (`DELETE /api/v1/admin/{art-fields|opportunity-types}/{itemId}`).<br>4. Sustav osvježava popis i javni šifrarnik; aktivne stavke dostupne su u filtrima i obrascima. |
| **Alternativni tokovi** | **2a. Šifra ili naziv već postoji:** `409 DUPLICATE_CODE`; greška se prikazuje uz polja šifre i naziva.<br>**2b. Neispravan unos:** `400 VALIDATION_ERROR`; `details[].field` prikazuje grešku uz odgovarajuće polje.<br>**3a. Stavka se koristi:** brisanje vraća `409 IN_USE`; administrator vidi poruku i može odabrati „Deaktiviraj”, čime se šalje `PUT` s `active: false` umjesto brisanja.<br>**3b. Stavka je u međuvremenu obrisana:** `404 NOT_FOUND`; dijalog se zatvara, a popis osvježava.<br>**4a. Dohvat ne uspije:** prikazuje se stanje pogreške s mogućnošću ponovnog pokušaja. |
| **Rezultat** | Šifrarnici su ažurirani; deaktivirane stavke više se ne nude u filtrima i obrascima. |

#### Uređivanje ograničenja uploada

| Element specifikacije | Opis |
| :--- | :--- |
| **Primarni akter** | Administrator |
| **Povezani zahtjevi** | FR-09; ADM-04 |
| **Preduvjeti** | Administrator je prijavljen. |
| **Glavni uspješni tok** | 1. Administrator otvara `/admin/settings` i pregledava spremljena ograničenja (`GET /api/v1/admin/settings`).<br>2. Mijenja veličine slika djela, slika/PDF-ova prijave u MB te najveće brojeve slika i datoteka.<br>3. Sustav pretvara veličine u bajtove, provjerava ograničenja i sprema svih pet vrijednosti (`PUT /api/v1/admin/settings`).<br>4. Nakon uspjeha sustav prikazuje „Postavke spremljene” i odmah dohvaća `GET /api/v1/settings/public`; novi limiti koriste se u portfoliju i prijavama. |
| **Alternativni tokovi** | **1a. Dohvat ne uspije:** prikazuje se stanje pogreške s ponovnim pokušajem; obrazac se ne prikazuje s podrazumijevanim vrijednostima.<br>**2a. Nevaljan unos:** Zod validacija nakon pretvorbe u bajtove sprječava spremanje; backend `400 VALIDATION_ERROR` prikazuje detalje uz polja.<br>**2b. Veličine se unose u binarnim MB (1 MB = 1.048.576 bajtova); prihvaća se decimalni zarez, a pretvorba zaokružuje na najbliži cijeli bajt.<br>**3a. Uspješan PUT, ali neuspješan javni GET:** spremljene vrijednosti i potvrda uspjeha ostaju prikazane, a sustav javlja da javna ograničenja nisu osvježena. |
| **Rezultat** | Postavke su ažurirane, a osvježene javne vrijednosti koriste se za provjere datoteka u portfoliju i prijavama. |

## 3.3 Provjera dosljednosti obrazaca uporabe

**Obrasci i zahtjevi.** Svaki obrazac povezan je s barem jednim zahtjevom, a svaki zahtjev visokog prioriteta (FR-01–FR-06, FR-09) ima obrazac.

| Obrazac uporabe | Funkcijski zahtjevi | Ciklus |
| --- | --- | --- |
| UC-01 Prijaviti se i upravljati računom | FR-01 | 1.; brisanje računa u 2. |
| UC-02 Urediti profil i portfolio | FR-02 | 1. |
| UC-03 Pregledati javne profile i portfolije | FR-02, FR-07 | 1.; sudjelovanja u 2. |
| UC-04 Upravljati prilikama | FR-03, FR-04 | 1.; automatsko zatvaranje u 2. |
| UC-05 Pregledati prilike | FR-04 | 1. |
| UC-06 Postaviti uvjete i prijaviti se na priliku | FR-05 | 2. |
| UC-07 Odlučivati o prijavama | FR-06 | 2. |
| UC-08 Objaviti rezultate i dodati u kalendar | FR-07 | 2. |
| UC-09 Pregledati statistiku i izvještaje | FR-08 | 2. |
| UC-10 Upravljati platformom | FR-09 | 2. |

**Akteri i nazivi.** Akteri i nazivi obrazaca u tablici §3.1, na dijagramima i u specifikacijama su isti, a odgovaraju akterima iz [§2.3](2-Analiza-zahtjeva.md#23-dionici-i-akteri).

**Pronađene nedosljednosti i ispravci:**

| Nedosljednost | Ispravak |
| --- | --- |
| Promjena statusa i brisanje ili arhiviranje prilike bili su vezani uz FR-03, a upravljanje statusima pripada FR-04. | Podobrasci su povezani s FR-04. |
| Naziv vanjskog aktera bio je „OpenStreetMap/Nominatim” u tablicama, a „OpenStreetMap / Nominatim” na dijagramima. | Svugdje je „OpenStreetMap / Nominatim”. |
| UC-08 je kao preduvjet imao samo prihvaćene prijave, a rezultati se objavljuju tek u statusu prilike `SELECTION`. | Preduvjet uključuje status `SELECTION`. |
| UC-07 nije spominjao „Potrebna dopuna” ni obaveznu poruku ili razlog. | Dodani su svi statusi i pravilo o poruci. |
| Brisanje računa (FR-01) nije imalo opis toka. | Dodan je podobrazac „Brisanje vlastitog računa”. |
| Obrasci UC-11 (obavijesti) i UC-12 (dnevnik administratorskih radnji) opisivali su mogućnosti koje su 6. 12. 2026. stavljene izvan opsega. | Obrasci su uklonjeni iz tablice, specifikacija i dijagrama §3.1; odluka je zapisana u [§2.5](2-Analiza-zahtjeva.md). |
