import { cleanup, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import type { ApplicationSummaryPage } from '../types'
import { MyApplicationsPage } from './MyApplicationsPage'

const mocks = vi.hoisted(() => ({
  useMyApplications: vi.fn(),
  refetch: vi.fn(),
}))

vi.mock('../applicationQueries', () => ({
  useMyApplications: mocks.useMyApplications,
}))

function makePage(
  status: ApplicationSummaryPage['data'][number]['status'] = 'SUBMITTED',
): ApplicationSummaryPage {
  return {
    data: [
      {
        id: 'application-1',
        status,
        statusMessage: null,
        submittedAt: '2026-10-20T14:32:11Z',
        decidedAt: null,
        opportunity: {
          id: 'opportunity-1',
          title: 'Zimski salon',
          status: 'OPEN',
          eventStart: '2026-12-20T18:00:00Z',
        },
        artist: {
          id: 'artist-1',
          displayName: 'Testni umjetnik',
          avatarUrl: null,
          deleted: false,
        },
      },
    ],
    meta: {
      page: 1,
      pageSize: 20,
      total: 1,
    },
  }
}

function setSuccessfulQuery(data = makePage()) {
  mocks.useMyApplications.mockReturnValue({
    data,
    isPending: false,
    isError: false,
    isSuccess: true,
    isPlaceholderData: false,
    error: null,
    refetch: mocks.refetch,
  })
}

function renderPage(route = '/applications') {
  return renderWithProviders(<MyApplicationsPage />, { route })
}

beforeEach(() => {
  mocks.refetch.mockReset()
  setSuccessfulQuery()
})

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('MyApplicationsPage', () => {
  it('čita status i stranicu iz URL-a i prosljeđuje ih hooku', () => {
    renderPage('/applications?status=NEEDS_INFO&page=2')

    expect(mocks.useMyApplications).toHaveBeenLastCalledWith({
      status: 'NEEDS_INFO',
      page: 2,
      pageSize: 20,
    })
  })

  it('promjena filtra postavlja status u URL i vraća se na prvu stranicu', async () => {
    const user = userEvent.setup()
    const { router } = renderPage('/applications?page=3')

    await user.click(
      screen.getByRole('combobox', {
        name: hr.applications.my.statusFilter,
      }),
    )

    await user.click(
      await screen.findByRole('option', {
        name: hr.applicationStatus.NEEDS_INFO,
      }),
    )

    await waitFor(() => {
      expect(router.state.location.search).toContain('status=NEEDS_INFO')
      expect(router.state.location.search).not.toContain('page=')
    })
  })

  it('prikazuje status i poveznicu na detalj', () => {
    setSuccessfulQuery(makePage('NEEDS_INFO'))
    renderPage()

    expect(
      screen.getAllByText(hr.applicationStatus.NEEDS_INFO).length,
    ).toBeGreaterThan(0)
    expect(
      screen.getAllByText(hr.applications.my.needsInfoHighlight).length,
    ).toBeGreaterThan(0)
    expect(screen.getByRole('link', { name: 'Zimski salon' })).toHaveAttribute(
      'href',
      '/applications/application-1',
    )
  })

  it('prikazuje prazno stanje bez filtra i poveznicu na prilike', () => {
    setSuccessfulQuery({
      data: [],
      meta: { page: 1, pageSize: 20, total: 0 },
    })

    renderPage()

    expect(
      screen.getByText(hr.applications.my.emptyNoFilterTitle),
    ).toBeInTheDocument()

    expect(
      screen.getByRole('link', {
        name: hr.applications.my.browseOpportunities,
      }),
    ).toHaveAttribute('href', '/opportunities')
  })

  it('prikazuje prazno stanje s filtrom', () => {
    setSuccessfulQuery({
      data: [],
      meta: { page: 1, pageSize: 20, total: 0 },
    })

    renderPage('/applications?status=REJECTED')

    expect(
      screen.getByText(hr.applications.my.emptyFilteredTitle),
    ).toBeInTheDocument()
  })

  it('prikazuje stanje pogreške i ponovno dohvaća podatke', async () => {
    const user = userEvent.setup()

    mocks.useMyApplications.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      isSuccess: false,
      isPlaceholderData: false,
      error: new ApiError(500, {
        code: 'INTERNAL_ERROR',
        message: hr.errors.generic,
      }),
      refetch: mocks.refetch,
    })

    renderPage()

    expect(screen.getByRole('alert')).toHaveTextContent(hr.errors.generic)

    await user.click(screen.getByRole('button', { name: hr.common.retry }))

    expect(mocks.refetch).toHaveBeenCalled()
  })

  it('straničenje mijenja page parametar', async () => {
    const user = userEvent.setup()
    setSuccessfulQuery({
      data: [makePage().data[0]],
      meta: { page: 1, pageSize: 1, total: 3 },
    })

    const { router } = renderPage('/applications')

    await user.click(
      await screen.findByRole('button', { name: 'Idi na stranicu 2' }),
    )

    await waitFor(() => {
      expect(router.state.location.search).toContain('page=2')
    })
  })
})
