import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { useCurrentUser } from '../../auth/useCurrentUser'
import { useAdminUsers } from '../adminQueries'
import type { AdminUser } from '../types'
import { UsersPage } from './UsersPage'

vi.mock('../../auth/useCurrentUser', () => ({
  useCurrentUser: vi.fn(),
}))

vi.mock('../adminQueries', () => ({
  useAdminUsers: vi.fn(),
  useChangeAdminUserRole: vi.fn(),
  useBlockAdminUser: vi.fn(),
  useUnblockAdminUser: vi.fn(),
}))

vi.mock('../components/ChangeRoleDialog', () => ({
  ChangeRoleDialog: () => null,
}))

vi.mock('../components/BlockUserDialog', () => ({
  BlockUserDialog: () => null,
}))

const user: AdminUser = {
  id: 'artist-1',
  displayName: 'Ana Umjetnica',
  email: 'ana@example.test',
  role: 'ARTIST',
  status: 'ACTIVE',
  organizerApproval: null,
  organizationName: null,
  createdAt: '2026-10-10T10:00:00Z',
  lastLoginAt: null,
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(useCurrentUser).mockReturnValue({
    data: { id: 'admin-1', role: 'ADMIN' },
    isPending: false,
    isError: false,
  } as ReturnType<typeof useCurrentUser>)
  vi.mocked(useAdminUsers).mockReturnValue({
    data: {
      data: [user],
      meta: { page: 1, pageSize: 20, total: 1 },
    },
    error: null,
    isPending: false,
    isError: false,
    refetch: vi.fn(),
  } as unknown as ReturnType<typeof useAdminUsers>)
})

describe('UsersPage', () => {
  it('čuva filtere u URL-u i resetira stranicu kad se promijeni pretraga', async () => {
    const userEventInstance = userEvent.setup()
    const { router } = renderWithProviders(<UsersPage />, {
      route: '/admin/users?role=ARTIST&status=ACTIVE&page=3',
    })

    await userEventInstance.type(
      screen.getByRole('textbox', { name: 'Pretraga' }),
      'ana',
    )

    expect(router.state.location.pathname).toBe('/admin/users')
    await waitFor(() =>
      expect(router.state.location.search).toBe(
        '?q=ana&role=ARTIST&status=ACTIVE',
      ),
    )
  })
})
