import { ThemeProvider } from '@mui/material'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { theme } from '../../../app/theme'
import { useNotify } from '../../../components/state/useNotify'
import {
  useBlockAdminUser,
  useUnblockAdminUser,
} from '../adminQueries'
import type { AdminUser } from '../types'
import { BlockUserDialog } from './BlockUserDialog'

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: vi.fn(),
}))

vi.mock('../adminQueries', () => ({
  useBlockAdminUser: vi.fn(),
  useUnblockAdminUser: vi.fn(),
}))

afterEach(cleanup)

const user: AdminUser = {
  id: 'user-1',
  displayName: 'Ana Umjetnica',
  email: 'ana@example.test',
  role: 'ARTIST',
  status: 'ACTIVE',
  organizerApproval: null,
  organizationName: null,
  createdAt: '2026-10-10T10:00:00Z',
  lastLoginAt: null,
}

function mockMutation(error: ApiError | null = null, mutate = vi.fn()) {
  vi.mocked(useBlockAdminUser).mockReturnValue({
    mutate,
    reset: vi.fn(),
    isPending: false,
    error,
  } as unknown as ReturnType<typeof useBlockAdminUser>)
  vi.mocked(useUnblockAdminUser).mockReturnValue({
    mutate: vi.fn(),
    reset: vi.fn(),
    isPending: false,
    error: null,
  } as unknown as ReturnType<typeof useUnblockAdminUser>)
}

describe('BlockUserDialog', () => {
  it.each([
    ['CANNOT_BLOCK_SELF', 'Ne možete blokirati vlastiti račun.'],
    ['INVALID_STATUS_TRANSITION', 'Blokiranje nije dopušteno za taj status.'],
  ])('prikazuje API grešku %s u dijalogu', (code, message) => {
    vi.mocked(useNotify).mockReturnValue(vi.fn())
    mockMutation(
      new ApiError(409, {
        code,
        message,
      }),
    )

    render(
      <ThemeProvider theme={theme}>
        <BlockUserDialog
          open
          user={user}
          trigger={null}
          onClose={vi.fn()}
        />
      </ThemeProvider>,
    )

    expect(screen.getByRole('alert')).toHaveTextContent(message)
    expect(screen.getByRole('button', { name: 'Zatvori' })).toBeInTheDocument()
  })

  it('za nepoznatu API grešku prikazuje globalni toast i zatvara dijalog', async () => {
    const notify = vi.fn()
    const error = new ApiError(500, {
      code: 'INTERNAL_ERROR',
      message: 'Došlo je do pogreške poslužitelja.',
    })
    const mutate = vi.fn((_userId, callbacks) => callbacks?.onError(error))
    vi.mocked(useNotify).mockReturnValue(notify)
    mockMutation(null, mutate)

    function Harness() {
      const [open, setOpen] = useState(true)
      return (
        <BlockUserDialog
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
      screen.getByRole('button', { name: 'Blokiraj' }),
    )

    expect(mutate).toHaveBeenCalledWith(
      user.id,
      expect.objectContaining({ onError: expect.any(Function) }),
    )
    expect(notify).toHaveBeenCalledWith(
      'Došlo je do pogreške poslužitelja.',
      'error',
    )
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
  })
})
