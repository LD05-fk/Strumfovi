import { describe, expect, it } from 'vitest'
import {
  adminUserQuerySchema,
  parseAdminUsersParams,
  toAdminUsersApiQuery,
  toAdminUsersQuery,
} from './adminSearchParams'

describe('admin user search params', () => {
  it('čita filtre i stranicu iz URL-a', () => {
    const params = parseAdminUsersParams(
      new URLSearchParams(
        'q=marta&role=ARTIST&status=ACTIVE&organizerApproval=PENDING&page=3',
      ),
    )

    expect(params).toEqual({
      q: 'marta',
      role: 'ARTIST',
      status: 'ACTIVE',
      organizerApproval: 'PENDING',
      page: 3,
    })
  })

  it('ne prihvaća nepoznate enum vrijednosti i nevaljanu stranicu', () => {
    const params = parseAdminUsersParams(
      new URLSearchParams(
        'role=UNKNOWN&status=UNKNOWN&organizerApproval=UNKNOWN&page=0',
      ),
    )

    expect(params.role).toBeNull()
    expect(params.status).toBeNull()
    expect(params.organizerApproval).toBeNull()
    expect(params.page).toBe(1)
  })

  it('kodira URL i API stranice sa pageSize=20', () => {
    const params = {
      q: 'ana',
      role: 'ORGANIZER' as const,
      status: 'ACTIVE' as const,
      organizerApproval: 'PENDING' as const,
      page: 2,
    }

    expect(toAdminUsersQuery(params).toString()).toBe(
      'q=ana&role=ORGANIZER&status=ACTIVE&organizerApproval=PENDING&page=2',
    )
    expect(toAdminUsersApiQuery(params).get('pageSize')).toBe('20')
  })

  it('Zod provjerava duljinu pretrage i dopuštene uloge', () => {
    const base = {
      q: '',
      role: null,
      status: null,
      organizerApproval: null,
      page: 1,
    }

    expect(
      adminUserQuerySchema.safeParse({ ...base, q: 'a'.repeat(100) }).success,
    ).toBe(true)
    expect(
      adminUserQuerySchema.safeParse({ ...base, q: 'a'.repeat(101) }).success,
    ).toBe(false)
    expect(
      adminUserQuerySchema.safeParse({ ...base, role: 'INVALID' }).success,
    ).toBe(false)
  })
})
