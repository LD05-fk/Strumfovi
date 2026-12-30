import { cleanup, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { Route, Routes } from 'react-router'
import { ApiError } from '../../../api/client'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import type { ApplicationSummary, ApplicationSummaryPage } from '../types'
import { OpportunityApplicationsPage } from './OpportunityApplicationsPage'

const mocks = vi.hoisted(() => ({
  useOpportunity: vi.fn(),
  useOpportunityApplications: vi.fn(),
}))

vi.mock('../../opportunities/opportunityQueries', () => ({
  useOpportunity: mocks.useOpportunity,
}))

vi.mock('../applicationQueries', () => ({
  useOpportunityApplications: mocks.useOpportunityApplications,
}))

function makeApplication(
  overrides: Partial<ApplicationSummary> = {},
): ApplicationSummary {
  return {
    id: 'application-1',
    status: 'SUBMITTED',
    statusMessage: null,
    submittedAt: '2026-11-02T10:00:00Z',
    decidedAt: null,
    opportunity: {
      id: 'opportunity-1',
      title: 'Prilika za umjetnike',
      status: 'OPEN',
      eventStart: null,
    },
    artist: {
      id: 'artist-1',
      displayName: 'Testni Umjetnik',
      avatarUrl: null,
      deleted: false,
    },
    ...overrides,
  }
}

function makePage(
  data = [makeApplication()],
  total = data.length,
): ApplicationSummaryPage {
  return { data, meta: { page: 1, pageSize: 20, total } }
}

function setSuccessfulQueries(data = makePage()) {
  mocks.useOpportunity.mockReturnValue({
    data: {
      id: 'opportunity-1',
      title: 'Prilika za umjetnike',
      status: 'OPEN',
    },
    isPending: false,
    isError: false,
    error: null,
    refetch: vi.fn(),
  })
  mocks.useOpportunityApplications.mockReturnValue({
    data,
    isPending: false,
    isError: false,
    isSuccess: true,
    error: null,
    refetch: vi.fn(),
  })
}

function renderPage(
  route = '/organizer/opportunities/opportunity-1/applications',
) {
  return renderWithProviders(
    <Routes>
      <Route
        path="organizer/opportunities/:opportunityId/applications"
        element={<OpportunityApplicationsPage />}
      />
    </Routes>,
    { route },
  )
}

beforeEach(() => {
  setSuccessfulQueries()
})

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('OpportunityApplicationsPage', () => {
  it('filtrira povučene prijave', async () => {
    const user = userEvent.setup()
    setSuccessfulQueries(makePage([makeApplication()], 45))
    const { router } = renderPage(
      '/organizer/opportunities/opportunity-1/applications?page=2',
    )

    expect(
      screen
        .getAllByRole('link', { name: 'Testni Umjetnik' })
        .some((link) => link.getAttribute('href') === '/artists/artist-1'),
    ).toBe(true)

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.organizer.statusFilterLabels.WITHDRAWN,
      }),
    )

    await waitFor(() => {
      expect(router.state.location.search).toContain('status=WITHDRAWN')
      expect(router.state.location.search).not.toContain('page=')
      expect(mocks.useOpportunityApplications).toHaveBeenLastCalledWith(
        'opportunity-1',
        expect.objectContaining({ status: 'WITHDRAWN' }),
      )
    })
  })

  it('sprema sortiranje u URL-u', async () => {
    const user = userEvent.setup()
    const { router } = renderPage()

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.organizer.submitted,
      }),
    )

    await waitFor(() => {
      expect(router.state.location.search).toContain('sort=submittedAt')
      expect(mocks.useOpportunityApplications).toHaveBeenLastCalledWith(
        'opportunity-1',
        expect.objectContaining({ sort: 'submittedAt' }),
      )
    })
  })

  it('na karticama nudi sortiranje i vraća na prvu stranicu', async () => {
    const user = userEvent.setup()
    setSuccessfulQueries(makePage([makeApplication()], 45))
    const { router } = renderPage(
      '/organizer/opportunities/opportunity-1/applications?page=2',
    )

    await user.click(
      screen.getByRole('combobox', { name: hr.applications.organizer.sort }),
    )
    await user.click(
      screen.getByRole('option', {
        name: hr.applications.organizer.sortOldest,
      }),
    )

    await waitFor(() => {
      expect(router.state.location.search).toBe('?sort=submittedAt')
    })
  })

  it('označava skupinu filtra statusa', () => {
    renderPage()

    expect(
      screen.getByRole('group', {
        name: hr.applications.organizer.statusFilter,
      }),
    ).toBeInTheDocument()
  })

  it('ne vraća na zadnju stranicu dok prikazuje prethodni popis', () => {
    mocks.useOpportunityApplications.mockReturnValue({
      data: makePage([], 0),
      isPending: false,
      isError: false,
      isSuccess: true,
      isPlaceholderData: true,
      error: null,
      refetch: vi.fn(),
    })
    const { router } = renderPage(
      '/organizer/opportunities/opportunity-1/applications?page=2',
    )

    expect(router.state.location.search).toBe('?page=2')
  })

  it('čuva filtar i sortiranje u URL-u pri promjeni stranice', async () => {
    const user = userEvent.setup()
    setSuccessfulQueries(makePage([makeApplication()], 45))
    const { router } = renderPage(
      '/organizer/opportunities/opportunity-1/applications?status=WITHDRAWN&sort=submittedAt',
    )

    await user.click(screen.getByRole('button', { name: 'Idi na stranicu 2' }))

    await waitFor(() => {
      expect(router.state.location.search).toContain('status=WITHDRAWN')
      expect(router.state.location.search).toContain('sort=submittedAt')
      expect(router.state.location.search).toContain('page=2')
      expect(mocks.useOpportunityApplications).toHaveBeenLastCalledWith(
        'opportunity-1',
        expect.objectContaining({
          status: 'WITHDRAWN',
          sort: 'submittedAt',
          page: 2,
        }),
      )
    })
  })

  it('prikazuje obrisanog umjetnika bez poveznice na profil', () => {
    setSuccessfulQueries(
      makePage([
        makeApplication({
          artist: {
            id: 'deleted-artist',
            displayName: 'Obrisani korisnik',
            avatarUrl: null,
            deleted: true,
          },
        }),
      ]),
    )

    renderPage()

    expect(
      screen.getAllByText(hr.applications.organizer.deletedArtist),
    ).toHaveLength(2)
    expect(
      screen.queryByRole('link', {
        name: hr.applications.organizer.deletedArtist,
      }),
    ).not.toBeInTheDocument()
  })

  it('prikazuje 403 za priliku drugog organizatora', () => {
    mocks.useOpportunityApplications.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      isSuccess: false,
      error: new ApiError(403, {
        code: 'FORBIDDEN',
        message: 'Nemate pristup ovoj prilici.',
      }),
      refetch: vi.fn(),
    })

    renderPage()

    expect(
      screen.getByRole('heading', { name: hr.errors.forbidden }),
    ).toBeInTheDocument()
  })

  it('prikazuje 404 kada prilika ne postoji', () => {
    mocks.useOpportunity.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      error: new ApiError(404, {
        code: 'NOT_FOUND',
        message: 'Prilika nije pronađena.',
      }),
      refetch: vi.fn(),
    })
    mocks.useOpportunityApplications.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      isSuccess: false,
      error: new ApiError(404, {
        code: 'NOT_FOUND',
        message: 'Prilika nije pronađena.',
      }),
      refetch: vi.fn(),
    })

    renderPage()

    expect(
      screen.getByRole('heading', { name: hr.errors.notFound }),
    ).toBeInTheDocument()
  })
})
