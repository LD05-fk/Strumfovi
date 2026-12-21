import { z } from 'zod'
import { hr } from '../../i18n/hr'
import type { PublicSettings } from '../settings/types'
import type { Requirement } from './types'

const applicationFileSchema = z.object({
  id: z.uuid(),
  originalName: z.string(),
  contentType: z.string(),
  sizeBytes: z.number().int().nonnegative(),
  url: z.string(),
})

const applicationItemSchema = z.object({
  requirementId: z.uuid(),
  type: z.enum(['IMAGES', 'PDF', 'TEXT', 'LINK', 'PORTFOLIO_WORKS']),
  maxCount: z.number().int().min(1).max(10),
  required: z.boolean(),
  textValues: z.array(z.string().trim().min(1).max(5000)),
  urlValues: z.array(z.string()),
  fileIds: z.array(applicationFileSchema),
  artworkIds: z.array(z.string().uuid()),
})

export function createApplicationSchema(
  requirements: Requirement[],
  publicSettings: PublicSettings,
) {
  return z
    .object({
      items: z.array(applicationItemSchema).max(100),
    })
    .superRefine((values, context) => {
      const requirementsById = new Map(
        requirements.map((requirement) => [requirement.id, requirement]),
      )

      let fileCount = 0

      values.items.forEach((item, index) => {
        const requirement = requirementsById.get(item.requirementId)

        if (!requirement) {
          context.addIssue({
            code: 'custom',
            path: ['items', index, 'requirementId'],
            message: hr.applications.requirements.validation.invalidRequirement,
          })
          return
        }

        if (item.type !== requirement.type) {
          context.addIssue({
            code: 'custom',
            path: ['items', index, 'type'],
            message: hr.applications.requirements.validation.invalidItem,
          })
          return
        }

        if (item.maxCount !== requirement.maxCount) {
          context.addIssue({
            code: 'custom',
            path: ['items', index, 'maxCount'],
            message: hr.applications.requirements.validation.itemMaxCount,
          })
          return
        }

        switch (item.type) {
          case 'TEXT':
            if (requirement.required && item.textValues.length === 0) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'textValues'],
                message: hr.applications.requirements.validation.textRequired,
              })
            }

            if (item.textValues.length > requirement.maxCount) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'textValues'],
                message: hr.applications.requirements.validation.itemMaxCount,
              })
            }

            item.textValues.forEach((text, textIndex) => {
              if (text.length === 0) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'textValues', textIndex],
                  message: hr.applications.requirements.validation.textRequired,
                })
              } else if (text.length > 5000) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'textValues', textIndex],
                  message: hr.applications.requirements.validation.textMax,
                })
              }
            })
            break

          case 'LINK':
            if (requirement.required && item.urlValues.length === 0) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'urlValues'],
                message: hr.applications.requirements.validation.urlRequired,
              })
            }

            if (item.urlValues.length > requirement.maxCount) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'urlValues'],
                message: hr.applications.requirements.validation.itemMaxCount,
              })
            }

            item.urlValues.forEach((url, urlIndex) => {
              let validUrl = false

              try {
                const parsed = new URL(url)
                validUrl =
                  (parsed.protocol === 'http:' ||
                    parsed.protocol === 'https:') &&
                  parsed.hostname.length > 0
              } catch {
                validUrl = false
              }

              if (!validUrl) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'urlValues', urlIndex],
                  message: hr.applications.requirements.validation.urlFormat,
                })
              } else if (url.length > 1024) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'urlValues', urlIndex],
                  message: hr.applications.requirements.validation.urlMax,
                })
              }
            })
            break

          case 'IMAGES':
            if (requirement.required && item.fileIds.length === 0) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'fileIds'],
                message: hr.applications.requirements.validation.fileRequired,
              })
            }

            if (item.fileIds.length > requirement.maxCount) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'fileIds'],
                message: hr.applications.requirements.validation.itemMaxCount,
              })
            }

            item.fileIds.forEach((file, fileIndex) => {
              if (
                file.contentType !== 'image/jpeg' &&
                file.contentType !== 'image/png'
              ) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'fileIds', fileIndex],
                  message: hr.applications.requirements.validation.imageType,
                })
              }

              if (file.sizeBytes > publicSettings.applicationMaxImageBytes) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'fileIds', fileIndex],
                  message:
                    hr.applications.requirements.validation.imageTooLarge,
                })
              }
            })

            fileCount += item.fileIds.length
            break

          case 'PDF':
            if (requirement.required && item.fileIds.length === 0) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'fileIds'],
                message: hr.applications.requirements.validation.fileRequired,
              })
            }

            if (item.fileIds.length > requirement.maxCount) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'fileIds'],
                message: hr.applications.requirements.validation.itemMaxCount,
              })
            }

            item.fileIds.forEach((file, fileIndex) => {
              if (file.contentType !== 'application/pdf') {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'fileIds', fileIndex],
                  message: hr.applications.requirements.validation.pdfType,
                })
              }

              if (file.sizeBytes > publicSettings.applicationMaxPdfBytes) {
                context.addIssue({
                  code: 'custom',
                  path: ['items', index, 'fileIds', fileIndex],
                  message: hr.applications.requirements.validation.pdfTooLarge,
                })
              }
            })

            fileCount += item.fileIds.length
            break

          case 'PORTFOLIO_WORKS':
            if (requirement.required && item.artworkIds.length === 0) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'artworkIds'],
                message:
                  hr.applications.requirements.validation.artworkRequired,
              })
            }

            if (item.artworkIds.length > requirement.maxCount) {
              context.addIssue({
                code: 'custom',
                path: ['items', index, 'artworkIds'],
                message: hr.applications.requirements.validation.itemMaxCount,
              })
            }
            break
        }
      })

      if (fileCount > publicSettings.applicationMaxFiles) {
        context.addIssue({
          code: 'custom',
          path: ['items'],
          message: hr.applications.requirements.validation.fileCountMax(
            publicSettings.applicationMaxFiles,
          ),
        })
      }
    })
}
