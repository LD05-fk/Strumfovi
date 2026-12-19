import { fireEvent, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import type { Requirement } from '../types'
import { RequirementsList } from './RequirementsList'

const { refetch, requirementsQuery } = vi.hoisted(() => ({
  refetch: vi.fn(),
  requirementsQuery: vi.fn(),
}))

vi.mock('../applicationQueries', () => ({
  useRequirements: () => requirementsQuery(),
}))

describe('RequirementsList', () => {
  beforeEach(() => {
    refetch.mockReset()
  })

  it('prikazuje učitavanje', () => {
    requirementsQuery.mockReturnValue({
      isPending: true,
      isError: false,
      data: undefined,
      refetch,
    })

    renderWithProviders(<RequirementsList opportunityId="opportunity-1" />)

    expect(
      screen.getByLabelText(hr.applications.requirements.loading),
    ).toBeInTheDocument()
  })

  it('prikazuje prazno stanje', () => {
    requirementsQuery.mockReturnValue({
      isPending: false,
      isError: false,
      data: { data: [] },
      refetch,
    })

    renderWithProviders(<RequirementsList opportunityId="opportunity-1" />)

    expect(
      screen.getByText(hr.applications.requirements.emptyDetail),
    ).toBeInTheDocument()
  })

  it('prikazuje sve vrste, obaveznost i maksimalni broj', () => {
    const requirements: Requirement[] = [
      {
        id: '00000000-0000-4000-8000-000000000001',
        label: 'Fotografije radova',
        type: 'IMAGES',
        maxCount: 3,
        required: true,
        position: 0,
      },
      {
        id: '00000000-0000-4000-8000-000000000002',
        label: 'PDF portfolio',
        type: 'PDF',
        maxCount: 1,
        required: true,
        position: 1,
      },
      {
        id: '00000000-0000-4000-8000-000000000003',
        label: 'Motivacijsko pismo',
        type: 'TEXT',
        maxCount: 1,
        required: false,
        position: 2,
      },
      {
        id: '00000000-0000-4000-8000-000000000004',
        label: 'Video',
        type: 'LINK',
        maxCount: 2,
        required: false,
        position: 3,
      },
      {
        id: '00000000-0000-4000-8000-000000000005',
        label: 'Izabrana djela',
        type: 'PORTFOLIO_WORKS',
        maxCount: 5,
        required: true,
        position: 4,
      },
    ]

    requirementsQuery.mockReturnValue({
      isPending: false,
      isError: false,
      data: { data: requirements },
      refetch,
    })

    renderWithProviders(<RequirementsList opportunityId="opportunity-1" />)

    expect(screen.getByRole('list')).toBeInTheDocument()
    expect(screen.getAllByRole('listitem')).toHaveLength(5)
    expect(
      Array.from(screen.getByRole('list').children).every(
        (child) => child.tagName === 'LI',
      ),
    ).toBe(true)

    expect(screen.getByText('Fotografije radova')).toBeInTheDocument()
    expect(screen.getByText('Slike (JPG/PNG)')).toBeInTheDocument()
    expect(screen.getByText('PDF dokument')).toBeInTheDocument()
    expect(screen.getByText('Tekst')).toBeInTheDocument()
    expect(screen.getByText('Poveznica')).toBeInTheDocument()
    expect(screen.getByText('Djela iz portfolija')).toBeInTheDocument()

    expect(screen.getAllByText(/najviše 1/)).toHaveLength(2)
    expect(screen.getByText(/najviše 2/)).toBeInTheDocument()
    expect(screen.getByText(/najviše 3/)).toBeInTheDocument()
    expect(screen.getByText(/najviše 5/)).toBeInTheDocument()

    expect(
      screen.getAllByText(hr.applications.requirements.required),
    ).toHaveLength(3)
    expect(
      screen.getAllByText(hr.applications.requirements.optional),
    ).toHaveLength(2)
  })

  it('prikazuje grešku i ponovni dohvat', async () => {
    requirementsQuery.mockReturnValue({
      isPending: false,
      isError: true,
      data: undefined,
      refetch,
    })

    renderWithProviders(<RequirementsList opportunityId="opportunity-1" />)

    expect(screen.getByRole('alert')).toHaveTextContent(
      hr.applications.requirements.loadError,
    )

    fireEvent.click(screen.getByRole('button', { name: hr.common.retry }))

    await waitFor(() => {
      expect(refetch).toHaveBeenCalledOnce()
    })
  })
})
