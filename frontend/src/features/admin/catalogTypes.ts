export type CatalogKind = 'art-fields' | 'opportunity-types'

export type CatalogItem = {
  id: string
  code: string
  name: string
  active: boolean
  position: number
}

export type CatalogItemInput = Omit<CatalogItem, 'id'>

export type CatalogItemPage = {
  data: CatalogItem[]
  meta: {
    page: number
    pageSize: number
    total: number
  }
}
