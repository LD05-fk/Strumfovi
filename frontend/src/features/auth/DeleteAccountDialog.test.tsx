import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AppLayout } from '../../components/layout/AppLayout'
import { NotifyProvider } from '../../components/state/NotifyProvider'
import { hr } from '../../i18n/hr'
import { renderWithProviders } from '../../test/renderWithProviders'
import type { CurrentUser } from './types'

const texts = hr.auth.deleteAccount

const artist: CurrentUser = {
  id: '123',
  displayName: 'Testni Korisnik',
  email: 'test@example.com',
  avatarUrl: null,
  role: 'ARTIST',
  status: 'ACTIVE',
  organizerApproval: null,
}

const fetchMock = vi.fn<typeof fetch>()
let user: CurrentUser | null
let respondToDelete: () => Promise<Response>

function errorResponse(status: number, code: string, message: string) {
  return Response.json({ error: { code, message } }, { status })
}

function deleteCalls() {
  return fetchMock.mock.calls.filter(([, init]) => init?.method === 'DELETE')
}

function renderApp(route = '/opportunities') {
  return renderWithProviders(
    <NotifyProvider>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="*" element={<h1>Stranica</h1>} />
        </Route>
      </Routes>
    </NotifyProvider>,
    { route },
  )
}

async function openDialog() {
  const actor = userEvent.setup()
  await actor.click(
    await screen.findByRole('button', { name: 'Korisnički izbornik' }),
  )
  await actor.click(await screen.findByRole('menuitem', { name: texts.action }))
  await screen.findByRole('dialog', { name: texts.title })
  return actor
}

const input = () => screen.getByLabelText(texts.confirmationLabel)
const submitButton = () => screen.getByRole('button', { name: texts.action })

beforeEach(() => {
  user = artist
  respondToDelete = async () => {
    user = null
    return new Response(null, { status: 204 })
  }
  fetchMock.mockReset()
  fetchMock.mockImplementation(async (_url, init) => {
    if (init?.method === 'DELETE') return respondToDelete()
    return user
      ? Response.json(user)
      : errorResponse(401, 'UNAUTHENTICATED', 'Prijavite se.')
  })
  vi.stubGlobal('fetch', fetchMock)
  document.cookie = 'XSRF-TOKEN=csrf-test'
})

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('DeleteAccountDialog', () => {
  it.each([
    ['ARTIST', 'ACTIVE', texts.consequences.ARTIST],
    ['ORGANIZER', 'ACTIVE', texts.consequences.ORGANIZER],
    ['ADMIN', 'ACTIVE', texts.consequences.ADMIN],
    [null, 'ONBOARDING', texts.consequences.ONBOARDING],
  ] as const)(
    'prikazuje posljedice za ulogu %s',
    async (role, status, consequences) => {
      user = { ...artist, role, status }
      renderApp()
      await openDialog()

      expect(screen.getByRole('dialog')).toHaveAccessibleDescription(
        consequences,
      )
    },
  )

  it('omogućuje brisanje samo za točno upisano OBRISI', async () => {
    renderApp()
    const actor = await openDialog()

    expect(submitButton()).toBeDisabled()

    for (const value of ['obrisi', 'OBRIŠI', 'OBRISI ']) {
      await actor.clear(input())
      await actor.type(input(), `${value}{Enter}`)
      expect(submitButton()).toBeDisabled()
    }
    expect(deleteCalls()).toHaveLength(0)

    await actor.clear(input())
    await actor.type(input(), 'OBRISI')
    await waitFor(() => expect(submitButton()).toBeEnabled())
  })

  it.each(['/', '/opportunities'])(
    'briše račun, čisti cache i odjavljuje korisnika s rute %s',
    async (route) => {
      const { queryClient, router } = renderApp(route)
      const actor = await openDialog()
      queryClient.setQueryData(['private-data'], { secret: 'test' })

      await actor.type(input(), 'OBRISI')
      await actor.click(submitButton())

      expect(await screen.findByText(texts.success)).toBeInTheDocument()
      expect(router.state.location.pathname).toBe('/')
      expect(queryClient.getQueryData(['me'])).toBeNull()
      expect(queryClient.getQueryData(['private-data'])).toBeUndefined()
      await waitFor(() =>
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
      )
      expect(
        screen.queryByRole('button', { name: 'Korisnički izbornik' }),
      ).not.toBeInTheDocument()
      expect(
        screen.queryByRole('link', { name: hr.navigation.artistPortfolio }),
      ).not.toBeInTheDocument()

      expect(deleteCalls()).toHaveLength(1)
      const [url, init] = deleteCalls()[0]
      const headers = new Headers(init?.headers)
      expect(url).toBe('/api/v1/me')
      expect(headers.get('X-Confirm-Delete')).toBe('OBRISI')
      expect(headers.get('X-XSRF-TOKEN')).toBe('csrf-test')
    },
  )

  it('tijekom slanja onemogućuje gumbe i zatvaranje dijaloga', async () => {
    let finish!: (response: Response) => void
    respondToDelete = () => new Promise((resolve) => (finish = resolve))
    renderApp()
    const actor = await openDialog()

    await actor.type(input(), 'OBRISI{Enter}')

    expect(
      await screen.findByRole('button', { name: texts.deleting }),
    ).toBeDisabled()
    expect(
      screen.getByRole('button', { name: hr.common.cancel }),
    ).toBeDisabled()
    await actor.click(input())
    await actor.keyboard('{Escape}{Enter}')
    expect(deleteCalls()).toHaveLength(1)

    finish(errorResponse(500, 'INTERNAL_ERROR', 'Greška.'))
    // Dijalog je ostao otvoren i nakon Esc.
    expect(await screen.findByText('Greška.')).toBeInTheDocument()
  })

  it('zadnjem administratoru prikazuje poruku i ostavlja dijalog otvoren', async () => {
    user = { ...artist, role: 'ADMIN' }
    respondToDelete = async () =>
      errorResponse(409, 'LAST_ADMIN', 'Poruka API-ja.')
    const { router } = renderApp()
    const actor = await openDialog()

    await actor.type(input(), 'OBRISI')
    await actor.click(submitButton())

    expect(await screen.findByRole('alert')).toHaveTextContent(texts.lastAdmin)
    expect(screen.getByRole('dialog')).toBeInTheDocument()
    expect(submitButton()).toBeEnabled()
    expect(router.state.location.pathname).toBe('/opportunities')
  })

  it('prikazuje poruku API-ja za grešku 400', async () => {
    respondToDelete = async () =>
      errorResponse(400, 'VALIDATION_ERROR', 'Brisanje računa nije potvrđeno.')
    renderApp()
    const actor = await openDialog()

    await actor.type(input(), 'OBRISI{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Brisanje računa nije potvrđeno.',
    )
  })

  it('prikazuje poruku za mrežnu grešku', async () => {
    respondToDelete = () => Promise.reject(new TypeError('Failed to fetch'))
    renderApp()
    const actor = await openDialog()

    await actor.type(input(), 'OBRISI{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Poslužitelj nije dostupan.',
    )
  })

  it('Esc zatvara dijalog, vraća fokus na izbornik i briše upisano', async () => {
    renderApp()
    const actor = await openDialog()
    expect(input()).toHaveFocus()
    await actor.type(input(), 'OBRISI')

    await actor.keyboard('{Escape}')

    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
    expect(
      screen.getByRole('button', { name: 'Korisnički izbornik' }),
    ).toHaveFocus()
    expect(deleteCalls()).toHaveLength(0)

    await openDialog()
    expect(input()).toHaveValue('')
    expect(submitButton()).toBeDisabled()
  })
})
