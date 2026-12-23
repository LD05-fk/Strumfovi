import { describe, expect, it } from 'vitest'
import type { PublicSettings } from '../settings/types'
import type { Requirement } from './types'
import { createApplicationSchema } from './applicationSchema'

const publicSettings: PublicSettings = {
  artworkMaxImageBytes: 5 * 1024 * 1024,
  artworkMaxImages: 3,
  applicationMaxImageBytes: 5 * 1024 * 1024,
  applicationMaxPdfBytes: 10 * 1024 * 1024,
  applicationMaxFiles: 10,
}

const textRequirement: Requirement = {
  id: '00000000-0000-4000-8000-000000000001',
  label: 'Motivacijsko pismo',
  type: 'TEXT',
  maxCount: 1,
  required: true,
  position: 0,
}

const imageRequirement: Requirement = {
  id: '00000000-0000-4000-8000-000000000002',
  label: 'Fotografije',
  type: 'IMAGES',
  maxCount: 3,
  required: true,
  position: 1,
}

describe('createApplicationSchema', () => {
  it('prihvaća ispravan tekst', () => {
    const result = createApplicationSchema(
      [textRequirement],
      publicSettings,
    ).safeParse({
      items: [
        {
          requirementId: textRequirement.id,
          type: 'TEXT',
          maxCount: 1,
          required: true,
          textValues: ['Moj motivacijski tekst'],
          urlValues: [],
          fileIds: [],
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(true)
  })

  it('odbija praznu obaveznu tekstualnu stavku', () => {
    const result = createApplicationSchema(
      [textRequirement],
      publicSettings,
    ).safeParse({
      items: [
        {
          requirementId: textRequirement.id,
          type: 'TEXT',
          maxCount: 1,
          required: true,
          textValues: [''],
          urlValues: [],
          fileIds: [],
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(false)
  })

  it('odbija tekst dulji od 5000 znakova', () => {
    const result = createApplicationSchema(
      [textRequirement],
      publicSettings,
    ).safeParse({
      items: [
        {
          requirementId: textRequirement.id,
          type: 'TEXT',
          maxCount: 1,
          required: true,
          textValues: ['x'.repeat(5001)],
          urlValues: [],
          fileIds: [],
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(false)
  })

  it('provjerava http/https URL i maksimalnu duljinu', () => {
    const linkRequirement: Requirement = {
      id: '00000000-0000-4000-8000-000000000003',
      label: 'Web stranica',
      type: 'LINK',
      maxCount: 2,
      required: true,
      position: 0,
    }

    const schema = createApplicationSchema([linkRequirement], publicSettings)

    expect(
      schema.safeParse({
        items: [
          {
            requirementId: linkRequirement.id,
            type: 'LINK',
            maxCount: 2,
            required: true,
            textValues: [],
            urlValues: ['https://example.com/portfolio'],
            fileIds: [],
            artworkIds: [],
          },
        ],
      }).success,
    ).toBe(true)

    expect(
      schema.safeParse({
        items: [
          {
            requirementId: linkRequirement.id,
            type: 'LINK',
            maxCount: 2,
            required: true,
            textValues: [],
            urlValues: ['ftp://example.com'],
            fileIds: [],
            artworkIds: [],
          },
        ],
      }).success,
    ).toBe(false)
  })

  it('provjerava maksimalni broj datoteka po stavci', () => {
    const result = createApplicationSchema(
      [imageRequirement],
      publicSettings,
    ).safeParse({
      items: [
        {
          requirementId: imageRequirement.id,
          type: 'IMAGES',
          maxCount: 3,
          required: true,
          textValues: [],
          urlValues: [],
          fileIds: [
            {
              id: '00000000-0000-4000-8000-000000000010',
              originalName: '1.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/1',
            },
            {
              id: '00000000-0000-4000-8000-000000000011',
              originalName: '2.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/2',
            },
            {
              id: '00000000-0000-4000-8000-000000000012',
              originalName: '3.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/3',
            },
            {
              id: '00000000-0000-4000-8000-000000000013',
              originalName: '4.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/4',
            },
          ],
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(false)
  })

  it('provjerava ukupni zbroj IMAGES i PDF datoteka', () => {
    const pdfRequirement: Requirement = {
      id: '00000000-0000-4000-8000-000000000004',
      label: 'PDF',
      type: 'PDF',
      maxCount: 5,
      required: false,
      position: 1,
    }

    const result = createApplicationSchema([imageRequirement, pdfRequirement], {
      ...publicSettings,
      applicationMaxFiles: 10,
    }).safeParse({
      items: [
        {
          requirementId: imageRequirement.id,
          type: 'IMAGES',
          maxCount: 3,
          required: true,
          textValues: [],
          urlValues: [],
          fileIds: [
            {
              id: '00000000-0000-4000-8000-000000000020',
              originalName: '1.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/1',
            },
            {
              id: '00000000-0000-4000-8000-000000000021',
              originalName: '2.jpg',
              contentType: 'image/jpeg',
              sizeBytes: 1000,
              url: '/api/v1/files/2',
            },
          ],
          artworkIds: [],
        },
        {
          requirementId: pdfRequirement.id,
          type: 'PDF',
          maxCount: 5,
          required: false,
          textValues: [],
          urlValues: [],
          fileIds: Array.from({ length: 9 }, (_, index) => ({
            id: `00000000-0000-4000-8000-${String(index + 30).padStart(12, '0')}`,
            originalName: `${index}.pdf`,
            contentType: 'application/pdf',
            sizeBytes: 1000,
            url: `/api/v1/files/${index}`,
          })),
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(false)
  })

  it('odbija nepoznat zahtjev ili pogrešnu vrstu', () => {
    const result = createApplicationSchema(
      [textRequirement],
      publicSettings,
    ).safeParse({
      items: [
        {
          requirementId: '00000000-0000-4000-8000-999999999999',
          type: 'TEXT',
          maxCount: 1,
          required: true,
          textValues: ['Tekst'],
          urlValues: [],
          fileIds: [],
          artworkIds: [],
        },
      ],
    })

    expect(result.success).toBe(false)
  })
})
