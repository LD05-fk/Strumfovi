import { cleanup, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import { renderWithProviders } from '../../../test/renderWithProviders'
import type { ApplicationDto } from '../types'
import { ApplicationDetailPage } from './ApplicationDetailPage'

const mocks = vi.hoisted(() => ({ useCurrentUser: vi.fn(), notify: vi.fn() }))

vi.mock('../../../api/client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../../../api/client')>()),
  apiFetch: vi.fn(),
}))

vi.mock('../../auth/useCurrentUser', () => ({
  useCurrentUser: mocks.useCurrentUser,
}))

vi.mock('../../settings/publicSettingsQueries', () => ({
  usePublicSettings: () => ({
    data: {
      applicationMaxFiles: 10,
      applicationMaxImageBytes: 5242880,
      applicationMaxPdfBytes: 10485760,
    },
    isPending: false,
    isError: false,
  }),
}))

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: () => mocks.notify,
}))

const textId = '00000000-0000-4000-8000-000000000001'
const linkId = '00000000-0000-4000-8000-000000000002'
const worksId = '00000000-0000-4000-8000-000000000003'
const artworkId = '00000000-0000-4000-8000-000000000009'
const emptyItem = { textValue: null, urlValue: null, file: null, artwork: null }

// sve obavezne stavke su priložene, a dopunu je zatražio organizator
const needsInfo: ApplicationDto = {
  id: 'application-1',
  status: 'NEEDS_INFO',
  statusMessage: 'Priložite noviji tekst.',
  submittedAt: '2026-10-20T14:32:11Z',
  decidedAt: null,
  opportunity: {
    id: 'opportunity-1',
    title: 'Zimski salon',
    status: 'OPEN',
    eventStart: null,
  },
  artist: {
    id: 'artist-1',
    displayName: 'Testni umjetnik',
    avatarUrl: null,
    deleted: false,
  },
  items: [
    { ...emptyItem, id: 'item-1', requirementId: textId, textValue: 'Tekst' },
    {
      ...emptyItem,
      id: 'item-2',
      requirementId: worksId,
      artwork: {
        id: artworkId,
        artistId: 'artist-1',
        title: 'Plavi horizont',
        year: 2025,
        technique: null,
        dimensions: null,
        description: null,
        visibility: 'PUBLIC',
        hiddenByAdmin: false,
        images: [],
        createdAt: '2025-09-14T10:05:00Z',
      } as unknown as ApplicationDto['items'][number]['artwork'],
    },
  ],
  requirements: [
    {
      id: textId,
      label: 'Pismo',
      type: 'TEXT',
      maxCount: 1,
      required: true,
      position: 0,
    },
    {
      id: linkId,
      label: 'Web stranica',
      type: 'LINK',
      maxCount: 1,
      required: false,
      position: 1,
    },
    {
      id: worksId,
      label: 'Djela',
      type: 'PORTFOLIO_WORKS',
      maxCount: 2,
      required: false,
      position: 2,
    },
  ],
  missingRequirementIds: [],
  history: [],
}

let current: ApplicationDto
let onChange: (method: string) => ApplicationDto

async function renderPage() {
  renderWithProviders(
    <Routes>
      <Route
        path="/applications/:applicationId"
        element={<ApplicationDetailPage />}
      />
    </Routes>,
    { route: '/applications/application-1' },
  )
  await screen.findByRole('heading', { name: 'Zimski salon' })
}

function setUser(id: string, role: string) {
  mocks.useCurrentUser.mockReturnValue({
    data: { id, role },
    isPending: false,
    isError: false,
  })
}

async function openForm() {
  await userEvent.click(
    screen.getByRole('button', { name: hr.applications.detail.resubmit }),
  )
  return document.querySelector('form') as HTMLFormElement
}

beforeEach(() => {
  current = needsInfo
  setUser('artist-1', 'ARTIST')
  vi.mocked(apiFetch).mockImplementation((async (
    path: string,
    init?: { method?: string },
  ) => {
    if (init?.method) return onChange(init.method)
    if (path.startsWith('/applications/')) return current
    return { data: [], meta: { page: 1, pageSize: 24, total: 0 } }
  }) as typeof apiFetch)
})

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('ApplicationDetailPage s pravim obrascem', () => {
  it.each(['ORGANIZER', 'ADMIN'])(
    'korisniku %s ne nudi akcije umjetnika',
    async (role) => {
      setUser('drugi-korisnik', role)
      await renderPage()

      expect(screen.queryAllByRole('button')).toHaveLength(0)
      expect(
        screen.queryByRole('link', {
          name: hr.applications.detail.backToApplications,
        }),
      ).not.toBeInTheDocument()
    },
  )

  it('razlikuje stavku koja nije priložena od obrisanog priloga', async () => {
    current = {
      ...needsInfo,
      items: [{ ...emptyItem, id: 'item-1', requirementId: worksId }],
    }
    await renderPage()

    expect(
      screen.getAllByText(hr.applications.detail.notAttached),
    ).toHaveLength(2)
    expect(
      screen.getAllByText(hr.applications.detail.unavailable),
    ).toHaveLength(1)
  })

  it('u dopuni prikazuje naslov priloženog djela, a „Odustani” zatvara obrazac', async () => {
    await renderPage()
    const form = await openForm()

    expect(within(form).getByText('Plavi horizont')).toBeInTheDocument()

    await userEvent.click(
      within(form).getByRole('button', { name: hr.applications.apply.cancel }),
    )

    expect(document.querySelector('form')).toBeNull()
    expect(
      screen.getByRole('heading', { name: 'Zimski salon' }),
    ).toBeInTheDocument()
  })

  it('dopuna ponovno predaje prijavu i prikazuje novi zapis povijesti', async () => {
    onChange = () => {
      current = {
        ...needsInfo,
        status: 'SUBMITTED',
        statusMessage: null,
        history: [
          {
            fromStatus: 'NEEDS_INFO',
            toStatus: 'SUBMITTED',
            message: null,
            changedAt: '2026-10-23T10:00:00Z',
            bySystem: false,
          },
        ],
      }
      return current
    }
    await renderPage()
    const form = await openForm()
    await userEvent.click(
      within(form).getByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    )

    expect(
      await screen.findByText('Potrebna dopuna → Predana'),
    ).toBeInTheDocument()
    expect(apiFetch).toHaveBeenCalledWith('/applications/application-1', {
      method: 'PUT',
      json: {
        items: [
          { requirementId: textId, textValue: 'Tekst' },
          { requirementId: worksId, artworkId },
        ],
      },
    })
    await waitFor(() =>
      expect(mocks.notify).toHaveBeenCalledWith(
        hr.applications.detail.resubmitted,
        'success',
      ),
    )
  })

  it('poruka o promjeni statusa ostaje i nakon što 409 ukloni obrazac', async () => {
    onChange = () => {
      current = { ...needsInfo, status: 'REJECTED' }
      throw new ApiError(409, {
        code: 'INVALID_STATUS_TRANSITION',
        message: 'Nevaljan prijelaz.',
      })
    }
    await renderPage()
    const form = await openForm()
    await userEvent.click(
      within(form).getByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    )

    await screen.findByText(hr.applications.detail.rejectedTitle)
    expect(document.querySelector('form')).toBeNull()
    expect(
      screen.getByText(hr.applications.detail.changedInBetween),
    ).toBeInTheDocument()
  })
})
