import { describe, expect, it } from 'vitest'
import { catalogItemSchema } from './catalogSchemas'
import {
  bytesToMb,
  mbToBytes,
  toUploadLimits,
  toUploadLimitsFormInput,
  uploadLimitsSchema,
} from './uploadLimitsSchema'

describe('catalogItemSchema', () => {
  it('validates the catalog fields and trims the name before length checks', () => {
    const result = catalogItemSchema.safeParse({
      code: 'street-art',
      name: '  Keramika  ',
      position: '999',
      active: true,
    })

    expect(result.success).toBe(true)
    if (result.success) expect(result.data.name).toBe('Keramika')
  })

  it('rejects invalid codes, blank names, and empty or out-of-range positions', () => {
    for (const input of [
      { code: 'Upper', name: 'Keramika', position: '1', active: true },
      { code: 'ok', name: ' a ', position: '1', active: true },
      { code: 'ok', name: 'Keramika', position: '', active: true },
      { code: 'ok', name: 'Keramika', position: '1000', active: true },
    ]) {
      expect(catalogItemSchema.safeParse(input).success).toBe(false)
    }
  })
})

describe('upload limit units and validation', () => {
  const validValues = {
    artworkMaxImageBytes: '5',
    artworkMaxImages: '3',
    applicationMaxImageBytes: '5',
    applicationMaxPdfBytes: '10',
    applicationMaxFiles: '10',
  }

  it('round-trips byte boundaries and non-round MB values', () => {
    for (const bytes of [102400, 102399, 52428800, 52428801, 1_500_000]) {
      expect(mbToBytes(bytesToMb(bytes))).toBe(bytes)
    }
    expect(bytesToMb(102400)).toBe(0.09765625)
  })

  it('accepts decimal commas and rounds converted bytes', () => {
    const parsed = uploadLimitsSchema.safeParse({
      ...validValues,
      artworkMaxImageBytes: '1,2',
    })
    expect(parsed.success).toBe(true)
    if (parsed.success) {
      expect(toUploadLimits(parsed.data).artworkMaxImageBytes).toBe(1_258_291)
    }
  })

  it('enforces the inclusive byte boundaries after MB conversion', () => {
    for (const bytes of [102400, 52428800]) {
      expect(
        uploadLimitsSchema.safeParse({
          ...validValues,
          artworkMaxImageBytes: String(bytesToMb(bytes)),
        }).success,
      ).toBe(true)
    }
    for (const bytes of [102399, 52428801]) {
      expect(
        uploadLimitsSchema.safeParse({
          ...validValues,
          artworkMaxImageBytes: String(bytesToMb(bytes)),
        }).success,
      ).toBe(false)
    }
  })

  it('rejects blank, malformed, exponential, and out-of-range input', () => {
    for (const value of ['', '   ', '2,5abc', '1,2,3', '1e5', '0.09', '50.01']) {
      expect(
        uploadLimitsSchema.safeParse({
          ...validValues,
          artworkMaxImageBytes: value,
        }).success,
      ).toBe(false)
    }
    expect(
      uploadLimitsSchema.safeParse({
        ...validValues,
        artworkMaxImages: '',
        applicationMaxFiles: '1.5',
      }).success,
    ).toBe(false)
  })

  it('preserves exact loaded byte values when converted to the form', () => {
    const saved = {
      artworkMaxImageBytes: 102400,
      artworkMaxImages: 1,
      applicationMaxImageBytes: 52428800,
      applicationMaxPdfBytes: 1_500_000,
      applicationMaxFiles: 30,
    }
    const form = toUploadLimitsFormInput(saved)
    expect(form.artworkMaxImageBytes).toBe('0.09765625')
    expect(toUploadLimits(form)).toEqual(saved)
  })
})
