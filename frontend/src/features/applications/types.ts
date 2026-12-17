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
