import type { Artwork } from '../portfolio/types'

export const REQUIREMENT_MAX_COUNT = 10
export const REQUIREMENT_MAX_ITEMS = 20

export const REQUIREMENT_TYPES = [
  'IMAGES',
  'PDF',
  'TEXT',
  'LINK',
  'PORTFOLIO_WORKS',
] as const

export type RequirementType = (typeof REQUIREMENT_TYPES)[number]

export type Requirement = {
  id: string
  label: string
  type: RequirementType
  maxCount: number
  required: boolean
  position: number
}

export type RequirementFormValue = {
  id?: string
  label: string
  type: RequirementType
  maxCount: number
  required: boolean
}

export type RequirementsUpdate = {
  items: RequirementFormValue[]
}

export type RequirementsUpdateResponse = {
  data: Requirement[]
  affectedApplications: number
}

export type RequirementsResponse = {
  data: Requirement[]
}

export type ApplicationStatus =
  | 'SUBMITTED'
  | 'UNDER_REVIEW'
  | 'NEEDS_INFO'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'WITHDRAWN'

export type StoredApplicationFile = {
  id: string
  originalName: string
  contentType: string
  sizeBytes: number
  url: string
}

export type ApplicationRequirementFormValue = {
  requirementId: string
  type: RequirementType
  maxCount: number
  required: boolean
  textValues: string[]
  urlValues: string[]
  fileIds: StoredApplicationFile[]
  artworkIds: string[]
}

export type ApplicationFormValues = {
  items: ApplicationRequirementFormValue[]
}

export type ApplicationItemInput = {
  requirementId: string
  textValue?: string
  urlValue?: string
  fileId?: string
  artworkId?: string
}

export type ApplicationInput = {
  items: ApplicationItemInput[]
}

export type ApplicationItemDto = {
  id: string
  requirementId: string
  textValue: string | null
  urlValue: string | null
  file: StoredApplicationFile | null
  artwork: Artwork | null
}

export type ApplicationDto = {
  id: string
  status: ApplicationStatus
  statusMessage: string | null
  submittedAt: string
  decidedAt: string | null
  opportunity: {
    id: string
    title: string
    status: string
    eventStart: string | null
  }
  artist: {
    id: string
    displayName: string
    avatarUrl: string | null
    deleted: boolean
  }
  items: ApplicationItemDto[]
  requirements: Requirement[]
  missingRequirementIds: string[]
  history: Array<{
    fromStatus: ApplicationStatus | null
    toStatus: ApplicationStatus
    message: string | null
    changedAt: string
    bySystem: boolean
  }>
}

export type ApplicationSummary = {
  id: string
  status: ApplicationStatus
  statusMessage: string | null
  submittedAt: string
  decidedAt: string | null
  opportunity: {
    id: string
    title: string
    status: string
    eventStart: string | null
  }
  artist: {
    id: string
    displayName: string
    avatarUrl: string | null
    deleted: boolean
  }
}

export type ApplicationSummaryPage = {
  data: ApplicationSummary[]
  meta: {
    page: number
    pageSize: number
    total: number
  }
}

export function toApplicationInput(
  values: ApplicationFormValues,
): ApplicationInput {
  const items: ApplicationItemInput[] = []

  for (const item of values.items) {
    switch (item.type) {
      case 'TEXT':
        for (const textValue of item.textValues) {
          items.push({
            requirementId: item.requirementId,
            textValue: textValue.trim(),
          })
        }
        break

      case 'LINK':
        for (const urlValue of item.urlValues) {
          items.push({
            requirementId: item.requirementId,
            urlValue: urlValue.trim(),
          })
        }
        break

      case 'IMAGES':
      case 'PDF':
        for (const file of item.fileIds) {
          items.push({
            requirementId: item.requirementId,
            fileId: file.id,
          })
        }
        break

      case 'PORTFOLIO_WORKS':
        for (const artworkId of item.artworkIds) {
          items.push({
            requirementId: item.requirementId,
            artworkId,
          })
        }
        break
    }
  }

  return { items }
}

export function emptyApplicationFormValues(
  requirements: Requirement[],
): ApplicationFormValues {
  return {
    items: requirements.map((requirement) => ({
      requirementId: requirement.id,
      type: requirement.type,
      maxCount: requirement.maxCount,
      required: requirement.required,
      textValues: [],
      urlValues: [],
      fileIds: [],
      artworkIds: [],
    })),
  }
}
