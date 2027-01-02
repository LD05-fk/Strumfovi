import { z } from 'zod'
import { hr } from '../../i18n/hr'
import type { PublicSettings } from '../settings/types'

const BYTES_PER_MB = 1_048_576
const DECIMAL_MB_PATTERN = /^\d+(?:[.,]\d+)?$/
const INTEGER_PATTERN = /^\d+$/

export function mbToBytes(mb: number) {
  if (!Number.isFinite(mb)) {
    throw new Error(hr.admin.settings.invalidNumber)
  }
  return Math.round(mb * BYTES_PER_MB)
}

export function bytesToMb(bytes: number) {
  return bytes / BYTES_PER_MB
}

function readMb(value: string) {
  const normalized = value.trim()
  if (!DECIMAL_MB_PATTERN.test(normalized)) return undefined
  const mb = Number(normalized.replace(',', '.'))
  if (!Number.isFinite(mb)) return undefined
  return mbToBytes(mb)
}

export const uploadLimitsSchema = z
  .object({
    artworkMaxImageBytes: z.string(),
    artworkMaxImages: z.string(),
    applicationMaxImageBytes: z.string(),
    applicationMaxPdfBytes: z.string(),
    applicationMaxFiles: z.string(),
  })
  .superRefine((values, context) => {
    const sizes = [
      'artworkMaxImageBytes',
      'applicationMaxImageBytes',
      'applicationMaxPdfBytes',
    ] as const

    for (const field of sizes) {
      const bytes = readMb(values[field])
      if (bytes === undefined) {
        context.addIssue({
          code: 'custom',
          path: [field],
          message: hr.admin.settings.invalidMb,
        })
      } else if (bytes < 102400 || bytes > 52428800) {
        context.addIssue({
          code: 'custom',
          path: [field],
          message: hr.admin.settings.sizeRange,
        })
      }
    }

    const counts: {
      field: 'artworkMaxImages' | 'applicationMaxFiles'
      min: number
      max: number
    }[] = [
      { field: 'artworkMaxImages', min: 1, max: 10 },
      { field: 'applicationMaxFiles', min: 1, max: 30 },
    ]
    for (const { field, min, max } of counts) {
      const value = values[field].trim()
      const count = INTEGER_PATTERN.test(value) ? Number(value) : NaN
      if (!Number.isInteger(count) || count < min || count > max) {
        context.addIssue({
          code: 'custom',
          path: [field],
          message: hr.admin.settings.countRange,
        })
      }
    }
  })

export type UploadLimitsFormInput = z.input<typeof uploadLimitsSchema>
export type UploadLimits = PublicSettings

export function toUploadLimits(values: UploadLimitsFormInput): UploadLimits {
  const artworkMaxImageBytes = readMb(values.artworkMaxImageBytes)
  const applicationMaxImageBytes = readMb(values.applicationMaxImageBytes)
  const applicationMaxPdfBytes = readMb(values.applicationMaxPdfBytes)
  if (
    artworkMaxImageBytes === undefined ||
    applicationMaxImageBytes === undefined ||
    applicationMaxPdfBytes === undefined
  ) {
    throw new Error(hr.admin.settings.invalidLimits)
  }

  const artworkMaxImages = Number(values.artworkMaxImages.trim())
  const applicationMaxFiles = Number(values.applicationMaxFiles.trim())
  if (
    !Number.isInteger(artworkMaxImages) ||
    !Number.isInteger(applicationMaxFiles)
  ) {
    throw new Error(hr.admin.settings.invalidCounts)
  }

  return {
    artworkMaxImageBytes,
    artworkMaxImages,
    applicationMaxImageBytes,
    applicationMaxPdfBytes,
    applicationMaxFiles,
  }
}

export function toUploadLimitsFormInput(
  limits: UploadLimits,
): UploadLimitsFormInput {
  return {
    artworkMaxImageBytes: String(bytesToMb(limits.artworkMaxImageBytes)),
    artworkMaxImages: String(limits.artworkMaxImages),
    applicationMaxImageBytes: String(bytesToMb(limits.applicationMaxImageBytes)),
    applicationMaxPdfBytes: String(bytesToMb(limits.applicationMaxPdfBytes)),
    applicationMaxFiles: String(limits.applicationMaxFiles),
  }
}
