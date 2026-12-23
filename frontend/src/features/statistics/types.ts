import type { CatalogReference } from '../opportunities/types'

export type ApplicationsByArtField = {
  artField: CatalogReference
  count: number
}

export type ApplicationsByOpportunity = {
  opportunityId: string
  title: string
  count: number
}

export type OrganizerStatistics = {
  applicationsByArtField: ApplicationsByArtField[]
  acceptedArtists: number
  applicationsByOpportunity: ApplicationsByOpportunity[]
}
