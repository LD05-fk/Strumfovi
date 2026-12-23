import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch } from '../../api/client'
import { renderWithProviders } from '../../test/renderWithProviders'
import type { OrganizerStatistics } from './types'
import { OrganizerStatisticsPage } from './OrganizerStatisticsPage'

vi.mock('../../api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../api/client')>()
  return { ...actual, apiFetch: vi.fn() }
})

const statisticsResponse: OrganizerStatistics = {
  applicationsByArtField: [
    {
      artField: {
        id: 'art-field-1',
        code: 'slikarstvo',
        name: 'Slikarstvo',
      },
      count: 42,
    },
    {
      artField: { id: 'art-field-2', code: 'grafika', name: 'Grafika' },
      count: 25,
    },
  ],
  acceptedArtists: 1234,
  applicationsByOpportunity: [
    {
      opportunityId: 'opportunity-1',
      title: 'Natječaj za mural „Grad”',
      count: 41,
    },
    {
      opportunityId: 'opportunity-2',
      title: 'Pop-up izložba',
      count: 0,
    },
  ],
}

function renderPage() {
  return renderWithProviders(<OrganizerStatisticsPage />, {
    route: '/organizer/statistics',
  })
}

afterEach(() => {
  vi.clearAllMocks()
})

describe('OrganizerStatisticsPage', () => {
  it('prikazuje kostur dok čeka odgovor API-ja', async () => {
    let resolveResponse: (response: OrganizerStatistics) => void = () => {}
    vi.mocked(apiFetch).mockReturnValue(
      new Promise<OrganizerStatistics>((resolve) => {
        resolveResponse = resolve
      }),
    )

    renderPage()

    expect(screen.getByRole('status', { name: 'Učitavanje…' })).toHaveAttribute(
      'aria-busy',
      'true',
    )

    await act(async () => {
      resolveResponse(statisticsResponse)
    })
    expect(await screen.findByText('1.234')).toBeInTheDocument()
  })

  it('prikazuje broj prihvaćenih umjetnika, obje tablice i poveznice na prijave prilike', async () => {
    vi.mocked(apiFetch).mockResolvedValue(statisticsResponse)

    renderPage()

    expect(
      await screen.findByRole('heading', { name: 'Statistika' }),
    ).toBeInTheDocument()
    expect(await screen.findByText('1.234')).toBeInTheDocument()
    expect(
      screen.getByRole('table', {
        name: 'Prijave po području umjetnosti',
      }),
    ).toHaveTextContent('Slikarstvo')
    expect(
      screen.getByRole('table', { name: 'Prijave po prilici' }),
    ).toHaveTextContent('Pop-up izložba')
    expect(
      screen.getByRole('link', { name: 'Natječaj za mural „Grad”' }),
    ).toHaveAttribute(
      'href',
      '/organizer/opportunities/opportunity-1/applications',
    )
    expect(apiFetch).toHaveBeenCalledWith('/me/statistics')
  })

  it('prikazuje prazno stanje i poveznicu za novu priliku kada nema prilika', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      applicationsByArtField: [],
      acceptedArtists: 0,
      applicationsByOpportunity: [],
    })

    renderPage()

    expect(
      await screen.findByText('Još nema prijava na tvoje prilike.'),
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Nova prilika' })).toHaveAttribute(
      'href',
      '/organizer/opportunities/new',
    )
    expect(
      screen.queryByRole('table', { name: 'Prijave po prilici' }),
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('table', {
        name: 'Prijave po području umjetnosti',
      }),
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('group', { name: 'Prihvaćeni umjetnici' }),
    ).not.toBeInTheDocument()
  })

  it('kad postoje prilike bez prijava kartica prikazuje 0, tablica područja prikazuje redak „Nema prijava.”, tablica prilika sve prilike 0', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      applicationsByArtField: [],
      acceptedArtists: 0,
      applicationsByOpportunity: [
        {
          opportunityId: 'opportunity-1',
          title: 'Prva prilika',
          count: 0,
        },
        {
          opportunityId: 'opportunity-2',
          title: 'Druga prilika',
          count: 0,
        },
      ],
    })

    renderPage()

    const artFieldTable = await screen.findByRole('table', {
      name: 'Prijave po području umjetnosti',
    })
    const acceptedArtistsCard = screen.getByRole('group', {
      name: 'Prihvaćeni umjetnici',
    })
    expect(within(acceptedArtistsCard).getByText('0')).toBeInTheDocument()
    expect(within(artFieldTable).getAllByRole('row')).toHaveLength(2)
    expect(
      within(artFieldTable).getByRole('cell', { name: 'Nema prijava.' }),
    ).toBeInTheDocument()

    const opportunityTable = await screen.findByRole('table', {
      name: 'Prijave po prilici',
    })
    expect(
      within(opportunityTable).getAllByRole('cell', { name: '0' }),
    ).toHaveLength(2)
  })

  it('prikazuje grešku i omogućuje ponovni pokušaj dohvaćanja', async () => {
    vi.mocked(apiFetch)
      .mockRejectedValueOnce(
        new ApiError(503, {
          code: 'INTERNAL_ERROR',
          message: 'Statistika se nije mogla učitati.',
        }),
      )
      .mockResolvedValueOnce(statisticsResponse)
    const user = userEvent.setup()

    renderPage()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Statistika se nije mogla učitati.',
    )
    await user.click(screen.getByRole('button', { name: 'Pokušaj ponovno' }))

    await waitFor(() => {
      expect(screen.getByText('1.234')).toBeInTheDocument()
    })
    expect(apiFetch).toHaveBeenCalledTimes(2)
  })
})
