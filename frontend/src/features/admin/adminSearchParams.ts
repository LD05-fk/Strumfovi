import { z } from 'zod'
import type { AdminUsersParams } from './types'
import { hr } from '../../i18n/hr'

export const adminUserQuerySchema = z.object({
  q: z.string().max(100, hr.admin.queryMax),
  role: z.enum(['ARTIST', 'ORGANIZER', 'ADMIN']).nullable(),
  status: z
    .enum(['INVITED', 'ONBOARDING', 'ACTIVE', 'BLOCKED', 'DELETED'])
    .nullable(),
  organizerApproval: z.enum(['PENDING', 'APPROVED']).nullable(),
  page: z.number().int().min(1),
})

export const DEFAULT_ADMIN_USERS_PARAMS: AdminUsersParams = {
  q: '',
  role: null,
  status: null,
  organizerApproval: null,
  page: 1,
}

export function parseAdminUsersParams(
  query: URLSearchParams,
): AdminUsersParams {
  const pageValue = Number(query.get('page'))
  const page =
    Number.isInteger(pageValue) && pageValue >= 1 ? pageValue : 1
  const parsedRole = adminUserQuerySchema.shape.role.safeParse(
    query.get('role'),
  )
  const parsedStatus = adminUserQuerySchema.shape.status.safeParse(
    query.get('status'),
  )
  const parsedApproval = adminUserQuerySchema.shape.organizerApproval.safeParse(
    query.get('organizerApproval'),
  )

  return {
    q: query.get('q') ?? '',
    role: parsedRole.success ? parsedRole.data : null,
    status: parsedStatus.success ? parsedStatus.data : null,
    organizerApproval: parsedApproval.success ? parsedApproval.data : null,
    page,
  }
}

export function toAdminUsersQuery(params: AdminUsersParams): URLSearchParams {
  const query = new URLSearchParams()

  if (params.q !== '') query.set('q', params.q)
  if (params.role !== null) query.set('role', params.role)
  if (params.status !== null) query.set('status', params.status)
  if (params.organizerApproval !== null) {
    query.set('organizerApproval', params.organizerApproval)
  }
  if (params.page !== 1) query.set('page', String(params.page))

  return query
}

export function toAdminUsersApiQuery(
  params: AdminUsersParams,
): URLSearchParams {
  const query = toAdminUsersQuery(params)
  query.set('pageSize', '20')
  return query
}

export function hasActiveAdminFilters(params: AdminUsersParams): boolean {
  const query = toAdminUsersQuery(params)
  query.delete('page')
  return query.size > 0
}
