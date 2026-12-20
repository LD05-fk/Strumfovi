# Prijave na prilike

Sve putanje počinju s `/api/v1`. Rute predaje (`POST /opportunities/{opportunityId}/applications`)
i dopune (`PUT /applications/{applicationId}`) dodaju se uz svoje zadatke; obje provjeravaju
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
