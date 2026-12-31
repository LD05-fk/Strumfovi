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

export const APPLICATION_STATUSES = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'NEEDS_INFO',
  'ACCEPTED',
  'REJECTED',
  'WITHDRAWN',
] as const

export type ApplicationStatus = (typeof APPLICATION_STATUSES)[number]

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

export type OpportunityApplicationsParams = {
  status?: ApplicationStatus
  sort?: 'submittedAt' | '-submittedAt'
  page?: number
}

export type ApplicationItemEntry = {
  input: ApplicationItemInput
  // mjesto u obrascu iz kojeg je stavka nastala; backend u greškama broji poslane stavke, a ne zahtjeve
  requirementIndex: number
  valueIndex: number
}

export function toApplicationItemEntries(
  values: ApplicationFormValues,
): ApplicationItemEntry[] {
  const entries: ApplicationItemEntry[] = []

  values.items.forEach((item, requirementIndex) => {
    const add = (
      valueIndex: number,
      value: Omit<ApplicationItemInput, 'requirementId'>,
    ) =>
      entries.push({
        input: { requirementId: item.requirementId, ...value },
        requirementIndex,
        valueIndex,
      })

    switch (item.type) {
      case 'TEXT':
        item.textValues.forEach((text, valueIndex) => {
          const textValue = text.trim()
          if (textValue) add(valueIndex, { textValue })
        })
        break

      case 'LINK':
        item.urlValues.forEach((url, valueIndex) => {
          const urlValue = url.trim()
          if (urlValue) add(valueIndex, { urlValue })
        })
        break

      case 'IMAGES':
      case 'PDF':
        item.fileIds.forEach((file, valueIndex) =>
          add(valueIndex, { fileId: file.id }),
        )
        break

      case 'PORTFOLIO_WORKS':
        item.artworkIds.forEach((artworkId, valueIndex) =>
          add(valueIndex, { artworkId }),
        )
        break
    }
  })

  return entries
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

export function applicationFormValuesFromDto(
  application: ApplicationDto,
): ApplicationFormValues {
  const itemsByRequirement = new Map<string, ApplicationItemDto[]>()

  application.items.forEach((item) => {
    const existing = itemsByRequirement.get(item.requirementId) ?? []
    existing.push(item)
    itemsByRequirement.set(item.requirementId, existing)
  })

  return {
    items: application.requirements.map((requirement) => {
      const items = itemsByRequirement.get(requirement.id) ?? []

      return {
        requirementId: requirement.id,
        type: requirement.type,
        maxCount: requirement.maxCount,
        required: requirement.required,
        textValues: items
          .filter((item) => item.textValue !== null)
          .map((item) => item.textValue as string),
        urlValues: items
          .filter((item) => item.urlValue !== null)
          .map((item) => item.urlValue as string),
        fileIds: items
          .filter((item) => item.file !== null)
          .map((item) => item.file as StoredApplicationFile),
        artworkIds: items
          .filter((item) => item.artwork !== null)
          .map((item) => (item.artwork as Artwork).id),
      }
    }),
  }
}
