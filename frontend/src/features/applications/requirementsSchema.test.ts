import { describe, expect, it } from 'vitest'
import { hr } from '../../i18n/hr'
import { createRequirementsSchema } from './requirementsSchema'

describe('createRequirementsSchema', () => {
  it('prihvaća ispravne i trimirane stavke', () => {
    const result = createRequirementsSchema(10).safeParse([
      {
        id: '00000000-0000-4000-8000-000000000001',
        label: '  Portfolio  ',
        type: 'PDF',
        maxCount: 2,
        required: true,
      },
    ])

    expect(result.success).toBe(true)

    if (result.success) {
      expect(result.data[0].label).toBe('Portfolio')
    }
  })

  it('odbija praznu ili predugačku oznaku', () => {
    const schema = createRequirementsSchema(10)

    expect(
      schema.safeParse([
        {
          label: '   ',
          type: 'TEXT',
          maxCount: 1,
          required: true,
        },
      ]).success,
    ).toBe(false)

    expect(
      schema.safeParse([
        {
          label: 'x'.repeat(201),
          type: 'TEXT',
          maxCount: 1,
          required: true,
        },
      ]).success,
    ).toBe(false)
  })

  it('odbija maxCount izvan granica 1–10', () => {
    const schema = createRequirementsSchema(10)

    expect(
      schema.safeParse([
        {
          label: 'Stavka',
          type: 'TEXT',
          maxCount: 0,
          required: true,
        },
      ]).success,
    ).toBe(false)

    expect(
      schema.safeParse([
        {
          label: 'Stavka',
          type: 'TEXT',
          maxCount: 11,
          required: true,
        },
      ]).success,
    ).toBe(false)
  })

  it('odbija više od 20 stavki', () => {
    const items = Array.from({ length: 21 }, (_, index) => ({
      label: `Stavka ${index + 1}`,
      type: 'TEXT' as const,
      maxCount: 1,
      required: false,
    }))

    const result = createRequirementsSchema(10).safeParse(items)

    expect(result.success).toBe(false)

    if (!result.success) {
      expect(
        result.error.issues.some(
          (issue) =>
            issue.message === hr.applications.requirements.validation.itemsMax,
        ),
      ).toBe(true)
    }
  })

  it('odbija zbroj IMAGES i PDF iznad applicationMaxFiles', () => {
    const result = createRequirementsSchema(10).safeParse([
      {
        label: 'Slike',
        type: 'IMAGES',
        maxCount: 6,
        required: true,
      },
      {
        label: 'PDF',
        type: 'PDF',
        maxCount: 5,
        required: true,
      },
    ])

    expect(result.success).toBe(false)

    if (!result.success) {
      expect(
        result.error.issues.some(
          (issue) =>
            issue.message ===
            hr.applications.requirements.validation.fileCountMax(10),
        ),
      ).toBe(true)
    }
  })

  it('tekstualne stavke ne ulaze u zbroj datoteka', () => {
    expect(
      createRequirementsSchema(1).safeParse([
        {
          label: 'Motivacija',
          type: 'TEXT',
          maxCount: 10,
          required: true,
        },
      ]).success,
    ).toBe(true)
  })
})
