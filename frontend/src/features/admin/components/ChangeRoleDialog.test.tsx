import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ThemeProvider } from '@mui/material'
import { useState } from 'react'
import { theme } from '../../../app/theme'
import { ApiError } from '../../../api/client'
import { useNotify } from '../../../components/state/useNotify'
import { useChangeAdminUserRole } from '../adminQueries'
import type { AdminUser } from '../types'
import { ChangeRoleDialog } from './ChangeRoleDialog'

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: vi.fn(),
}))

vi.mock('../adminQueries', () => ({
  useChangeAdminUserRole: vi.fn(),
}))

afterEach(cleanup)

const user: AdminUser = {
  id: 'user-1',
  displayName: 'Goran Grgić',
  email: 'goran@example.com',
  role: 'ORGANIZER',
  status: 'ACTIVE',
  organizerApproval: 'PENDING',
  organizationName: null,
  createdAt: '2026-10-10T10:00:00Z',
  lastLoginAt: null,
}

describe('ChangeRoleDialog', () => {
  it.each(['ARTIST', 'ORGANIZER', 'ADMIN'] as const)(
    'za ulogu %s navodi da se korisnik odjavljuje',
    (role) => {
      vi.mocked(useNotify).mockReturnValue(vi.fn())
      vi.mocked(useChangeAdminUserRole).mockReturnValue({
        mutate: vi.fn(),
        reset: vi.fn(),
        isPending: false,
        error: null,
      } as unknown as ReturnType<typeof useChangeAdminUserRole>)

      render(
        <ThemeProvider theme={theme}>
          <ChangeRoleDialog
            open
            user={{ ...user, role }}
            trigger={null}
            onClose={vi.fn()}
          />
        </ThemeProvider>,
      )

      expect(
        screen.getByText('korisnik se odjavljuje sa svih uređaja.'),
      ).toBeInTheDocument()
    },
  )

  it.each([
    ['SAME_ROLE', 'Korisniku je već dodijeljena ta uloga.'],
    ['LAST_ADMIN', 'Ne možete ukloniti ulogu zadnjem administratoru.'],
    ['INVALID_STATUS_TRANSITION', 'Ulogu nije moguće promijeniti za taj status.'],
  ])('prikazuje API grešku %s u dijalogu', (code, message) => {
    vi.mocked(useNotify).mockReturnValue(vi.fn())
    vi.mocked(useChangeAdminUserRole).mockReturnValue({
      mutate: vi.fn(),
      reset: vi.fn(),
      isPending: false,
      error: new ApiError(409, {
        code,
        message,
      }),
    } as unknown as ReturnType<typeof useChangeAdminUserRole>)

    render(
      <ThemeProvider theme={theme}>
        <ChangeRoleDialog
          open
          user={{ ...user, role: 'ADMIN' }}
          trigger={null}
          onClose={vi.fn()}
        />
      </ThemeProvider>,
    )

    expect(screen.getByRole('alert')).toHaveTextContent(message)
    expect(screen.getByRole('button', { name: 'Zatvori' })).toBeInTheDocument()
  })

  it('šalje odabranu novu ulogu i zatvara dijalog nakon uspjeha', async () => {
    const notify = vi.fn()
    const mutate = vi.fn((_variables, callbacks) => callbacks?.onSuccess(user))
    vi.mocked(useNotify).mockReturnValue(notify)
    vi.mocked(useChangeAdminUserRole).mockReturnValue({
      mutate,
      reset: vi.fn(),
      isPending: false,
      error: null,
    } as unknown as ReturnType<typeof useChangeAdminUserRole>)

    function Harness() {
      const [open, setOpen] = useState(true)
      return (
        <ChangeRoleDialog
          open={open}
          user={user}
          trigger={null}
          onClose={() => setOpen(false)}
        />
      )
    }

    const userEventInstance = userEvent.setup()
    render(
      <ThemeProvider theme={theme}>
        <Harness />
      </ThemeProvider>,
    )

    await userEventInstance.click(
      screen.getByRole('combobox', { name: 'Nova uloga' }),
    )
    await userEventInstance.click(await screen.findByRole('option', { name: 'Umjetnik' }))
    await userEventInstance.click(
      screen.getByRole('button', { name: 'Promijeni ulogu' }),
    )

    expect(mutate).toHaveBeenCalledWith(
      { userId: user.id, role: 'ARTIST' },
      expect.objectContaining({ onSuccess: expect.any(Function) }),
    )
    expect(notify).toHaveBeenCalledWith('Uloga je promijenjena.')
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
  })

  it('vraća fokus na gumbe koji je otvorio dijalog nakon zatvaranja', async () => {
    vi.mocked(useNotify).mockReturnValue(vi.fn())
    vi.mocked(useChangeAdminUserRole).mockReturnValue({
      mutate: vi.fn(),
      reset: vi.fn(),
      isPending: false,
      error: null,
    } as unknown as ReturnType<typeof useChangeAdminUserRole>)

    const trigger = document.createElement('button')
    trigger.textContent = 'Uloga'
    document.body.appendChild(trigger)
    const onClose = vi.fn()

    function Harness() {
      const [open, setOpen] = useState(true)
      return (
        <ChangeRoleDialog
          open={open}
          user={user}
          trigger={trigger}
          onClose={() => {
            onClose()
            setOpen(false)
          }}
        />
      )
    }

    render(
      <ThemeProvider theme={theme}>
        <Harness />
      </ThemeProvider>,
    )

    await userEvent.setup().click(
      screen.getByRole('button', { name: 'Odustani' }),
    )

    await waitFor(() => expect(trigger).toHaveFocus())
    expect(onClose).toHaveBeenCalled()
    trigger.remove()
  })
})
