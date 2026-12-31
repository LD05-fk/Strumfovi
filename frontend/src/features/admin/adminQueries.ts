import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import { toAdminUsersApiQuery } from './adminSearchParams'
import type {
  AdminUser,
  AdminUsersPage,
  AdminUsersParams,
  UserRole,
} from './types'

export function useAdminUsers(
  params: AdminUsersParams,
  options: { enabled?: boolean } = {},
) {
  const query = toAdminUsersApiQuery(params).toString()

  return useQuery({
    queryKey: ['admin-users', query],
    queryFn: () =>
      apiFetch<AdminUsersPage>(`/admin/users?${query}`),
    enabled: options.enabled ?? true,
    placeholderData: keepPreviousData,
  })
}

async function invalidateAdminUsers(
  queryClient: ReturnType<typeof useQueryClient>,
) {
  await queryClient.invalidateQueries({ queryKey: ['admin-users'] })
}

export function useChangeAdminUserRole() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: UserRole }) =>
      apiFetch<AdminUser>(`/admin/users/${userId}/role`, {
        method: 'POST',
        json: { role },
      }),
    onSuccess: () => invalidateAdminUsers(queryClient),
  })
}

export function useBlockAdminUser() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (userId: string) =>
      apiFetch<AdminUser>(`/admin/users/${userId}/block`, {
        method: 'POST',
      }),
    onSuccess: () => invalidateAdminUsers(queryClient),
  })
}

export function useUnblockAdminUser() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (userId: string) =>
      apiFetch<AdminUser>(`/admin/users/${userId}/unblock`, {
        method: 'POST',
      }),
    onSuccess: () => invalidateAdminUsers(queryClient),
  })
}
