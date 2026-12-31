import { fireEvent, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { render } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { theme } from '../../../app/theme'
import { ApiError } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import type { OpportunityDetail } from '../../opportunities/types'
import type { PublicSettings } from '../../settings/types'
import { ApplicationForm } from './ApplicationForm'

const { submitApplication, resubmitApplication, notify } = vi.hoisted(() => ({
  submitApplication: vi.fn(),
  resubmitApplication: vi.fn(),
  notify: vi.fn(),
}))

vi.mock('../applicationQueries', () => ({
  useSubmitApplication: () => ({
    mutateAsync: submitApplication,
    isPending: false,
  }),
  useResubmitApplication: () => ({
    mutateAsync: resubmitApplication,
    isPending: false,
  }),
}))

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: () => notify,
}))

vi.mock('./RequirementField', () => ({
  RequirementField: () => null,
}))

const publicSettings: PublicSettings = {
  artworkMaxImageBytes: 5 * 1024 * 1024,
  artworkMaxImages: 3,
  applicationMaxImageBytes: 5 * 1024 * 1024,
  applicationMaxPdfBytes: 10 * 1024 * 1024,
  applicationMaxFiles: 10,
}

const opportunity: OpportunityDetail = {
  id: '00000000-0000-4000-8000-000000000001',
  title: 'Natječaj',
  description: 'Opis',
  type: { id: 'type-1', code: 'natjecaj', name: 'Natječaj' },
  artFields: [],
  deadline: '2099-12-01T22:59:00Z',
  criteria: null,
  prize: null,
  location: {
    type: 'ONLINE',
    streetAddress: null,
    city: null,
    postalCode: null,
    latitude: null,
    longitude: null,
    onlineUrl: 'https://example.com',
  },
  eventStart: null,
  eventEnd: null,
  status: 'OPEN',
  archived: false,
  hiddenByAdmin: false,
  organizer: {
    id: 'organizer-1',
    displayName: 'Organizator',
    organizationName: null,
  },
  publishedAt: null,
  createdAt: '2098-01-01T00:00:00Z',
  updatedAt: '2098-01-01T00:00:00Z',
  hasResults: false,
  myApplicationId: null,
}

function renderForm(
  onOpportunityRefresh: () => Promise<
    OpportunityDetail | undefined
  > = async () => opportunity,
  mode: 'submit' | 'resubmit' = 'submit',
  applicationId?: string,
) {
  const router = createMemoryRouter(
    [
      {
        path: '*',
        element: (
          <ApplicationForm
            opportunity={opportunity}
            requirements={[]}
            publicSettings={publicSettings}
            artistId="artist-1"
            onOpportunityRefresh={onOpportunityRefresh}
            mode={mode}
            applicationId={applicationId}
          />
        ),
      },
    ],
    { initialEntries: ['/opportunities/opportunity-1/apply'] },
  )

  return {
    router,
    ...render(
      <ThemeProvider theme={theme}>
        <RouterProvider router={router} />
      </ThemeProvider>,
    ),
  }
}

describe('ApplicationForm', () => {
  it('prikazuje spremanje i vodi na detalj prijave nakon uspjeha', async () => {
    submitApplication.mockResolvedValue({
      id: 'application-1',
      opportunity: { id: opportunity.id },
    })

    const { router } = renderForm()

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.submitApplication,
      }),
    )

    await waitFor(() => {
      expect(submitApplication).toHaveBeenCalledWith({
        opportunityId: opportunity.id,
        input: { items: [] },
      })
    })

    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/applications/application-1')
    })

    expect(notify).toHaveBeenCalledWith(
      hr.applications.apply.submitted,
      'success',
    )
  })

  it('prikazuje OPPORTUNITY_NOT_OPEN 409 grešku', async () => {
    submitApplication.mockRejectedValue(
      new ApiError(409, {
        code: 'OPPORTUNITY_NOT_OPEN',
        message: 'Prijave na ovu priliku nisu otvorene.',
        details: [],
      }),
    )

    renderForm()

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.submitApplication,
      }),
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Prijave na ovu priliku nisu otvorene.',
    )
  })

  it('prikazuje DEADLINE_PASSED 409 grešku', async () => {
    submitApplication.mockRejectedValue(
      new ApiError(409, {
        code: 'DEADLINE_PASSED',
        message: 'Rok za prijavu je prošao.',
        details: [],
      }),
    )

    renderForm()

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.submitApplication,
      }),
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Rok za prijavu je prošao.',
    )
  })

  it('prikazuje ALREADY_APPLIED grešku i poveznicu', async () => {
    submitApplication.mockRejectedValue(
      new ApiError(409, {
        code: 'ALREADY_APPLIED',
        message: 'Već imate prijavu.',
        details: [],
      }),
    )

    renderForm(async () => ({
      ...opportunity,
      myApplicationId: 'application-1',
    }))

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.submitApplication,
      }),
    )

    expect(
      await screen.findByText(hr.applications.apply.alreadyApplied),
    ).toBeInTheDocument()

    expect(
      screen.getByRole('link', {
        name: hr.applications.apply.viewApplication,
      }),
    ).toHaveAttribute('href', '/applications/application-1')
  })
  it('dopunjuje prijavu PUT pozivom', async () => {
    resubmitApplication.mockResolvedValue({
      id: 'application-1',
      status: 'SUBMITTED',
      opportunity: { id: opportunity.id },
    })

    renderForm(async () => opportunity, 'resubmit', 'application-1')

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    )

    await waitFor(() => {
      expect(resubmitApplication).toHaveBeenCalledWith({
        items: [],
      })
    })

    expect(notify).toHaveBeenCalledWith(
      hr.applications.detail.resubmitted,
      'success',
    )
  })
})
