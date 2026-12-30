import { act, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { apiFetch } from '../../../api/client'
import { NotifyProvider } from '../../../components/state/NotifyProvider'
import { renderWithProviders } from '../../../test/renderWithProviders'
import type { AdminUser } from '../types'
import { UsersPage } from './UsersPage'

vi.mock('../../../api/client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../../../api/client')>()),
  apiFetch: vi.fn(),
}))

const blockedUser: AdminUser = {
  id: 'artist-1',
  displayName: 'Ivo Babić',
  email: 'ivo@example.test',
  role: 'ARTIST',
  status: 'BLOCKED',
  organizerApproval: null,
  organizationName: null,
  createdAt: '2026-10-10T10:00:00Z',
  lastLoginAt: null,
}

let currentRow: AdminUser

function listRequests() {
  return vi
    .mocked(apiFetch)
    .mock.calls.map(([path]) => path)
    .filter((path) => path.startsWith('/admin/users?'))
}

function renderPage(route = '/admin/users') {
  return renderWithProviders(
    <NotifyProvider>
      <UsersPage />
    </NotifyProvider>,
    { route },
  )
}

beforeEach(() => {
  currentRow = blockedUser
  vi.mocked(apiFetch).mockImplementation(async (path) => {
    if (path === '/me') return { id: 'admin-1', role: 'ADMIN' }
    if (path.endsWith('/unblock')) {
      currentRow = { ...blockedUser, status: 'ACTIVE' }
      return currentRow
    }
    return {
      data: [currentRow],
      meta: { page: 1, pageSize: 20, total: 1 },
    }
  })
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('UsersPage s upitima', () => {
  it('pretragu šalje jednom, zadržava popis i dodaje jedan zapis u povijest', async () => {
    const { router } = renderPage()
    await screen.findByText('Ivo Babić')

    await userEvent
      .setup()
      .type(screen.getByRole('textbox', { name: 'Pretraga' }), 'marta')

    expect(screen.getByText('Ivo Babić')).toBeInTheDocument()
    await waitFor(() => expect(router.state.location.search).toBe('?q=marta'))
    expect(screen.getByText('Ivo Babić')).toBeInTheDocument()
    await waitFor(() =>
      expect(listRequests()).toEqual([
        '/admin/users?pageSize=20',
        '/admin/users?q=marta&pageSize=20',
      ]),
    )

    await act(() => router.navigate(-1))

    expect(router.state.location.search).toBe('')
    expect(screen.getByRole('textbox', { name: 'Pretraga' })).toHaveValue('')
  })

  it('predugu pretragu označava u polju i ne šalje je', async () => {
    const { router } = renderPage()
    await screen.findByText('Ivo Babić')
    const userEventInstance = userEvent.setup()

    await userEventInstance.click(
      screen.getByRole('textbox', { name: 'Pretraga' }),
    )
    await userEventInstance.paste('a'.repeat(101))

    expect(
      screen.getByText('Pretraga smije imati najviše 100 znakova.'),
    ).toBeInTheDocument()
    await act(() => new Promise((resolve) => setTimeout(resolve, 500)))
    expect(router.state.location.search).toBe('')
    expect(listRequests()).toHaveLength(1)
  })

  it('prikazuje zadane vrijednosti filtara', async () => {
    renderPage()
    await screen.findByText('Ivo Babić')

    expect(screen.getByRole('combobox', { name: 'Uloga' })).toHaveTextContent(
      'Sve',
    )
    expect(screen.getByRole('combobox', { name: 'Status' })).toHaveTextContent(
      'Svi',
    )
    expect(
      screen.getByRole('combobox', { name: 'Odobrenje' }),
    ).toHaveTextContent('Sva')
  })

  it('ne mijenja sadržaj dijaloga dok se zatvara nakon odblokiranja', async () => {
    renderPage()
    const userEventInstance = userEvent.setup()
    await userEventInstance.click(
      await screen.findByRole('button', { name: 'Odblokiraj' }),
    )

    const dialogTexts: string[] = []
    const observer = new MutationObserver(() => {
      const dialog = document.querySelector('[role="dialog"]')
      if (dialog) dialogTexts.push(dialog.textContent)
    })
    observer.observe(document.body, {
      subtree: true,
      childList: true,
      characterData: true,
      attributes: true,
    })

    await userEventInstance.click(
      screen.getByRole('button', { name: 'Odblokiraj' }),
    )
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
    observer.disconnect()

    expect(dialogTexts.length).toBeGreaterThan(0)
    for (const text of dialogTexts) {
      expect(text).toContain('Odblokirati korisnika?')
      expect(text).not.toContain('undefined')
    }
    expect(screen.getByText('Aktivan')).toBeInTheDocument()
  })
})
