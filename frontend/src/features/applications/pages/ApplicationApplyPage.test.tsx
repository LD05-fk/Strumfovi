import { screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import { ApplicationApplyPage } from './ApplicationApplyPage'

vi.mock('../../auth/useCurrentUser', () => ({
  useCurrentUser: () => ({
    isPending: false,
    error: null,
    data: {
      id: 'artist-1',
      role: 'ARTIST',
    },
  }),
}))

vi.mock('../../opportunities/opportunityQueries', () => ({
  useOpportunity: () => ({
    isPending: false,
    error: null,
    data: {
      id: 'opportunity-1',
      title: 'Natječaj',
      status: 'OPEN',
      archived: false,
      deadline: '2099-12-01T22:59:00Z',
      myApplicationId: null,
    },
    refetch: vi.fn(),
  }),
}))

vi.mock('../../settings/publicSettingsQueries', () => ({
  usePublicSettings: () => ({
    isPending: false,
    error: null,
    data: {
      artworkMaxImageBytes: 5242880,
      artworkMaxImages: 3,
      applicationMaxImageBytes: 5242880,
      applicationMaxPdfBytes: 10485760,
      applicationMaxFiles: 10,
    },
  }),
}))

vi.mock('../applicationQueries', () => ({
  useRequirements: () => ({
    isPending: false,
    error: null,
    data: { data: [] },
  }),
}))

vi.mock('../components/ApplicationForm', () => ({
  ApplicationForm: () => <div>{hr.applications.apply.submitApplication}</div>,
}))

describe('ApplicationApplyPage', () => {
  it('prikazuje obrazac za otvorenu priliku', () => {
    renderWithProviders(<ApplicationApplyPage />, {
      route: '/opportunities/opportunity-1/apply',
    })

    expect(
      screen.getByRole('heading', {
        name: 'Prijava: Natječaj',
      }),
    ).toBeInTheDocument()

    expect(
      screen.getByText(hr.applications.apply.submitApplication),
    ).toBeInTheDocument()
  })
})
