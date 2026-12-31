import { ThemeProvider } from '@mui/material'
import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { theme } from '../../../app/theme'
import type { AdminUser } from '../types'
import { UserCard } from './UserCard'
import { UsersTable } from './UsersTable'

const admin: AdminUser = {
  id: 'admin-1',
  displayName: 'Testni Administrator',
  email: 'admin@example.test',
  role: 'ADMIN',
  status: 'ACTIVE',
  organizerApproval: null,
  organizationName: null,
  createdAt: '2026-10-10T10:00:00Z',
  lastLoginAt: null,
}

const invited: AdminUser = {
  ...admin,
  id: 'invited-1',
  displayName: 'Pozvani korisnik',
  email: 'invited@example.test',
  role: null,
  status: 'INVITED',
}

describe('admin user list actions', () => {
  it.each([
    ['tablica', UsersTable],
    ['kartica', UserCard],
  ])('ne nudi blokiranje vlastitog računa u prikazu %s', (_view, Component) => {
    render(
      <ThemeProvider theme={theme}>
        <Component
          users={[admin]}
          currentUserId={admin.id}
          onChangeRole={vi.fn()}
          onBlockToggle={vi.fn()}
        />
      </ThemeProvider>,
    )

    expect(
      screen.getByRole('button', { name: 'Uloga' }),
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Blokiraj' }),
    ).not.toBeInTheDocument()
  })

  it('ne nudi promjenu uloge za status koji API ne dopušta', () => {
    render(
      <ThemeProvider theme={theme}>
        <UsersTable
          users={[invited]}
          currentUserId="another-admin"
          onChangeRole={vi.fn()}
          onBlockToggle={vi.fn()}
        />
      </ThemeProvider>,
    )

    expect(
      screen.queryByRole('button', { name: 'Uloga' }),
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: 'Blokiraj' }),
    ).not.toBeInTheDocument()
  })
})
