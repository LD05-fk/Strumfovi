import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import { artFieldsQueryKey } from '../artist-profile/artistProfileQueries'
import { publicSettingsQueryKey } from '../settings/publicSettingsQueries'
import { opportunityTypesQueryKey } from '../opportunities/opportunityQueries'
import type { PublicSettings } from '../settings/types'
import type {
  CatalogItem,
  CatalogItemInput,
  CatalogItemPage,
  CatalogKind,
} from './catalogTypes'

export const adminCatalogQueryKey = (kind: CatalogKind) =>
  ['admin-catalog', kind] as const
export const adminSettingsQueryKey = ['admin-settings'] as const

export function useAdminCatalog(kind: CatalogKind, page: number) {
  const params = new URLSearchParams({ page: String(page), pageSize: '20' })
  return useQuery({
    queryKey: [...adminCatalogQueryKey(kind), page, 20],
    queryFn: () =>
      apiFetch<CatalogItemPage>(`/admin/${kind}?${params.toString()}`),
  })
}

async function invalidateCatalog(
  queryClient: ReturnType<typeof useQueryClient>,
  kind: CatalogKind,
) {
  const publicKey =
    kind === 'art-fields' ? artFieldsQueryKey : opportunityTypesQueryKey
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: adminCatalogQueryKey(kind) }),
    queryClient.invalidateQueries({ queryKey: publicKey }),
  ])
}

export function useCreateCatalogItem(kind: CatalogKind) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: CatalogItemInput) =>
      apiFetch<CatalogItem>(`/admin/${kind}`, { method: 'POST', json: input }),
    onSuccess: () => invalidateCatalog(queryClient, kind),
  })
}

export function useUpdateCatalogItem(kind: CatalogKind) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string; input: CatalogItemInput }) =>
      apiFetch<CatalogItem>(`/admin/${kind}/${id}`, {
        method: 'PUT',
        json: input,
      }),
    onSuccess: () => invalidateCatalog(queryClient, kind),
  })
}

export function useDeleteCatalogItem(kind: CatalogKind) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      apiFetch<void>(`/admin/${kind}/${id}`, { method: 'DELETE' }),
    onSuccess: () => invalidateCatalog(queryClient, kind),
  })
}

export function useAdminSettings() {
  return useQuery({
    queryKey: adminSettingsQueryKey,
    queryFn: () => apiFetch<PublicSettings>('/admin/settings'),
  })
}

export function useUpdateAdminSettings() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (limits: PublicSettings) =>
      apiFetch<PublicSettings>('/admin/settings', {
        method: 'PUT',
        json: limits,
      }),
    onSuccess: (settings) => {
      queryClient.setQueryData(adminSettingsQueryKey, settings)
    },
  })
}

export async function refreshPublicSettings(
  queryClient: ReturnType<typeof useQueryClient>,
) {
  await queryClient.invalidateQueries({
    queryKey: publicSettingsQueryKey,
    refetchType: 'none',
  })
  return queryClient.fetchQuery({
    queryKey: publicSettingsQueryKey,
    queryFn: () => apiFetch<PublicSettings>('/settings/public'),
    staleTime: 0,
  })
}
