import { z } from 'zod'
import { hr } from '../../i18n/hr'
import {
  REQUIREMENT_TYPES,
  REQUIREMENT_MAX_COUNT,
  REQUIREMENT_MAX_ITEMS,
} from './types'

const requirementItemSchema = z.object({
  id: z.uuid().optional(),
  label: z
    .string()
    .trim()
    .min(1, hr.applications.requirements.validation.labelRequired)
    .max(200, hr.applications.requirements.validation.labelMax),
  type: z.enum(REQUIREMENT_TYPES),
  maxCount: z
    .number()
    .int(hr.applications.requirements.validation.maxCountInteger)
    .min(1, hr.applications.requirements.validation.maxCountMin)
    .max(
      REQUIREMENT_MAX_COUNT,
      hr.applications.requirements.validation.maxCountMax,
    ),
  required: z.boolean(),
})

export function createRequirementsSchema(applicationMaxFiles: number) {
  return z
    .array(requirementItemSchema)
    .max(
      REQUIREMENT_MAX_ITEMS,
      hr.applications.requirements.validation.itemsMax,
    )
    .superRefine((items, context) => {
      const fileCount = items.reduce(
        (total, item) =>
          item.type === 'IMAGES' || item.type === 'PDF'
            ? total + item.maxCount
            : total,
        0,
      )

      if (fileCount > applicationMaxFiles) {
        context.addIssue({
          code: 'custom',
          message:
            hr.applications.requirements.validation.fileCountMax(
              applicationMaxFiles,
            ),
        })
      }
    })
}
