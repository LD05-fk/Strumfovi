# Učitane datoteke

Sve putanje počinju s `/api/v1`. Ovaj endpoint je **jedini** način posluživanja
učitanih datoteka — volumen s datotekama nije izravno dostupan preglednikom.
Pravo pristupa ovisi o namjeni datoteke (`purpose`), a ne o tome tko ju je
učitao: slika djela prati pravila vidljivosti djela, prilog prijave vidljiv je
vlasniku, administratoru i organizatoru prilike na koju se odnosi prijava.

Adresa datoteke dolazi iz polja `file.url` u odgovorima koji sadrže slike, npr.
`ArtworkImage` u [djelima](artworks.md).

## POST /files

Umjetnik šalje jedan prilog prijave kao `multipart/form-data` polje `file`.
Zahtjev zahtijeva ulogu `ARTIST`.

| Obaveznost | Polje | Tip | Opis |
| --- | --- | --- | --- |
| Da | `file` | binarni fajl | JPG, PNG ili PDF |

Vrsta se određuje iz prvih bajtova sadržaja, ne iz proširenja ni `Content-Type`
zaglavlja. JPG počinje s `FF D8 FF`, PNG s
`89 50 4E 47 0D 0A 1A 0A`, a PDF s `25 50 44 46 2D` (`%PDF-`).

| Status | Kod | Tijelo/uvjet |
| --- | --- | --- |
| `201 Created` | - | `StoredFile` prikazan dolje |
| `400 Bad Request` | `VALIDATION_ERROR` | Nedostaje `file` ili je datoteka prazna |
| `401 Unauthorized` | `UNAUTHENTICATED` | Korisnik nije prijavljen |
| `403 Forbidden` | `FORBIDDEN` | Uloga nije `ARTIST` |
| `403 Forbidden` | `ONBOARDING_REQUIRED` | Prijavljen korisnik još nije odabrao ulogu |
| `403 Forbidden` | `USER_BLOCKED` | Prijavljeni korisnik je blokiran |
| `413 Content Too Large` | `FILE_TOO_LARGE` | Slika prelazi `upload.application.maxImageBytes`, ili PDF prelazi `upload.application.maxPdfBytes` |
| `415 Unsupported Media Type` | `UNSUPPORTED_FILE_TYPE` | Sadržaj nije JPEG, PNG ni PDF |

`201` vraća:

```json
{
  "id": "UUID",
  "originalName": "ime.datoteke",
  "contentType": "image/jpeg",
  "sizeBytes": 1234,
  "url": "/api/v1/files/UUID"
}
```

`contentType` je otkrivena vrsta. Izvorni naziv uklanja putanju i skraćuje se na
najviše 255 znakova. Granice su inkluzivne i čitaju se iz `system_settings`.
Datoteka se zapisuje na `/data/uploads/{storage_key}` ili konfigurirano mjesto
volumena, uz red `stored_files` s `purpose = APPLICATION_ATTACHMENT`.
Ako zapis u bazi ne uspije, datoteka se uklanja s diska.

Nevezani prilozi prijave stariji od 24 sata satnim poslom
`UnlinkedAttachmentCleanupJob` brišu se s diska i iz `stored_files`.
Mlađi i vezani prilozi te slike djela ostaju. Ako datoteka nedostaje na disku,
posao bilježi `WARN` i ipak briše red.

## GET /files/{fileId}

Poslužuje sadržaj datoteke. Putanja je javna; ako postoji sesija, prijavljeni
korisnik uzima se u obzir pri odluci o pristupu. Odgovor se šalje kao stream,
bez učitavanja cijele datoteke u memoriju.

| Parametar | Tip | Opis |
| --- | --- | --- |
| `fileId` | UUID | ID iz `file.id`, odnosno iz adrese `file.url` |

### Odgovor `200 OK`

Tijelo je sadržaj datoteke, uz zaglavlja:

| Zaglavlje | Vrijednost |
| --- | --- |
| `Content-Type` | `image/jpeg`, `image/png` ili `application/pdf` (zapisana vrsta sadržaja) |
| `Content-Length` | veličina datoteke u bajtovima |
| `Content-Disposition` | `inline; filename="<izvorno ime>"; filename*=UTF-8''<izvorno ime>` |
| `X-Content-Type-Options` | `nosniff` |
| `Cache-Control` | `public, max-age=3600` za javne slike, `private, no-store` za sve ostalo |

`Content-Disposition` je `inline`, pa se slika i PDF otvaraju u pregledniku.
Izvorno ime dolazi u oba oblika: ASCII zamjena za starije klijente i
`filename*=UTF-8''` s postotkovnim kodiranjem za imena s hrvatskim znakovima.

Javnom slikom smatra se slika djela koje je `PUBLIC`, nije skriveno
(`hiddenByAdmin: false`) i čiji je autor aktivan. Sve ostalo — privatno ili
skriveno djelo, blokiran ili obrisan autor, prilog prijave — dobiva
`private, no-store`, pa se ne kešira ni u pregledniku ni na posredniku, čak ni
kad ga vlasnik ili administrator smije vidjeti.

### Pravo pristupa

| Pozivatelj | Slika javnog djela | Slika privatnog djela | Slika skrivenog djela | Slika djela blokiranog ili obrisanog autora | Prilog prijave |
| --- | --- | --- | --- | --- | --- |
| Posjetitelj (neprijavljen) | 200 | `404 NOT_FOUND` | `404 NOT_FOUND` | `404 NOT_FOUND` | `403 FORBIDDEN` |
| Drugi umjetnik ili organizator druge prilike | 200 | `404 NOT_FOUND` | `404 NOT_FOUND` | `404 NOT_FOUND` | `403 FORBIDDEN` |
| Vlasnik datoteke/djela | 200 | 200 | 200 | `403 USER_BLOCKED` ili `401 UNAUTHENTICATED` | 200 |
| Organizator prilike na koju se odnosi prijava | 200 | 200 | `404 NOT_FOUND` | `404 NOT_FOUND` | 200 |
| Administrator | 200 | 200 | 200 | 200 | 200 |

Ako je pozivateljev račun blokiran ili obrisan, njegova se sesija poništava pri
sljedećem zahtjevu, neovisno o vrsti datoteke.

Slika djela koristi isto pravilo vidljivosti kao samo djelo (vidi
[djela](artworks.md#pravila-vidljivosti-za-oba-get-endpointa)): odbijanje je
`404`, a ne `403`, kako se ne bi otkrilo da privatna ili skrivena datoteka
postoji. Organizator vidi privatnu sliku samo ako je djelo priloženo uz prijavu
na njegovu priliku. Djelo skriveno od administratora ostaje dostupno samo
vlasniku i administratoru. Organizator vidi prilog prijave samo ako ga
`application_items.file_id` povezuje s prijavom na njegovu priliku; veza vrijedi
i za povučenu prijavu. Nevezani prilog ostaje dostupan samo vlasniku i
administratoru.

Slika koja je učitana, ali još nije vezana na djelo, dostupna je samo vlasniku i
administratoru.

### Greške

| Status | Kod | Kada |
| --- | --- | --- |
| 403 | `FORBIDDEN` | prilog prijave (`APPLICATION_ATTACHMENT`) kojemu pozivatelj nije vlasnik, administrator ni organizator prilike kojoj je prilog povezan |
| 403 | `ONBOARDING_REQUIRED` | prijavljeni korisnik još nije odabrao ulogu (opće pravilo za `/api/v1/**`) |
| 404 | `NOT_FOUND` | `fileId` nije ispravan UUID, datoteka ne postoji, nema je na disku, ili je slika koju pozivatelj ne smije vidjeti |

Datoteka zapisana u bazi koja je nestala s diska vraća `404 NOT_FOUND` i
zapisuje se u log na razini `ERROR`.

### Nuspojave

Nema — zahtjev samo čita.
