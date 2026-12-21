# Mjesečni izvještaji

## GET /admin/reports

`GET /api/v1/admin/reports` vraća spremljene izvještaje redom od najnovijeg mjeseca. Zahtjev traži sesiju administratora (`SESSION`), a dohvat ne mijenja podatke. [OpenAPI](openapi.yaml)

| Parametar | Dopuštene vrijednosti | Zadano |
| --- | --- | --- |
| `page` | cijeli broj od 1 naviše | `1` |
| `pageSize` | cijeli broj od 1 do 100 | `20` |

Zahtjev `GET /api/v1/admin/reports?pageSize=1` uz tri spremljena izvještaja može vratiti sljedeći odgovor `200`.

```json
{
  "data": [
    {
      "id": "1a7d6a4e-5343-471c-8e15-883dc0da1f66",
      "periodMonth": "2026-12",
      "newArtists": 12,
      "totalArtists": 150,
      "newOpportunities": 8,
      "totalOpportunities": 75,
      "newApplications": 40,
      "totalApplications": 200,
      "generatedAt": "2027-01-01T00:00:00Z",
      "automatic": true
    }
  ],
  "meta": { "page": 1, "pageSize": 1, "total": 3 }
}
```

`periodMonth` ima oblik `YYYY-MM`. `automatic` je `true` kad u spremljenom izvještaju nema ID-ja korisnika koji ga je generirao. Ako izvještaja još nema, odgovor sadrži `data: []` i `meta.total: 0`. [Pravila brojanja i raspored](../4-Arhitektura-i-oblikovanje.md#443-automatski-mjesečni-izvještaj-rep-01)

| Status | Kod greške |
| --- | --- |
| `400` | `VALIDATION_ERROR` za neispravne parametre straničenja |
| `401` | `UNAUTHENTICATED` bez sesije |
| `403` | `FORBIDDEN` za nedostatnu ulogu, `ONBOARDING_REQUIRED` za nedovršenu registraciju ili `USER_BLOCKED` za blokirani račun |
