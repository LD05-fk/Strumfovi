import { cleanup, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import type { ApplicationDto } from '../types'
import { ApplicationDetailPage } from './ApplicationDetailPage'

const mocks = vi.hoisted(() => ({
  useApplication: vi.fn(),
  useWithdrawApplication: vi.fn(),
  refetch: vi.fn(),
  withdraw: vi.fn(),
  notify: vi.fn(),
  useCurrentUser: vi.fn(),
  usePublicSettings: vi.fn(),
}))

vi.mock('../applicationQueries', () => ({
  useApplication: mocks.useApplication,
  useWithdrawApplication: mocks.useWithdrawApplication,
}))

vi.mock('../../auth/useCurrentUser', () => ({
  useCurrentUser: mocks.useCurrentUser,
}))

vi.mock('../../settings/publicSettingsQueries', () => ({
  usePublicSettings: mocks.usePublicSettings,
}))

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: () => mocks.notify,
}))

vi.mock('../components/ApplicationForm', () => ({
  ApplicationForm: () => (
    <button type="button">{hr.applications.detail.resubmit}</button>
  ),
}))

function makeApplication(
  overrides: Partial<ApplicationDto> = {},
): ApplicationDto {
  return {
    id: 'application-1',
    status: 'NEEDS_INFO',
    statusMessage: 'Dodajte poveznicu na web stranicu.',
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
      {
        id: 'item-1',
        requirementId: 'requirement-1',
        textValue: null,
        urlValue: null,
        file: null,
        artwork: null,
      },
    ],
    requirements: [
      {
        id: 'requirement-1',
        label: 'Web stranica',
        type: 'LINK',
        maxCount: 1,
        required: true,
        position: 0,
      },
    ],
    missingRequirementIds: ['requirement-1'],
    history: [
      {
        fromStatus: 'SUBMITTED',
        toStatus: 'NEEDS_INFO',
        message: 'Dodajte poveznicu.',
        changedAt: '2026-10-22T09:15:00Z',
        bySystem: true,
      },
    ],
    ...overrides,
  }
}

function setApplication(application: ApplicationDto) {
  mocks.useApplication.mockReturnValue({
    data: application,
    isPending: false,
    isError: false,
    isSuccess: true,
    error: null,
    refetch: mocks.refetch,
  })
}

function setDependencies() {
  mocks.useCurrentUser.mockReturnValue({
    data: { id: 'artist-1', role: 'ARTIST' },
    isPending: false,
    isError: false,
    refetch: vi.fn(),
  })

  mocks.usePublicSettings.mockReturnValue({
    data: {
      artworkMaxImageBytes: 5242880,
      artworkMaxImages: 3,
      applicationMaxImageBytes: 5242880,
      applicationMaxPdfBytes: 10485760,
      applicationMaxFiles: 10,
    },
    isPending: false,
    isError: false,
    refetch: vi.fn(),
  })

  mocks.useWithdrawApplication.mockReturnValue({
    mutateAsync: mocks.withdraw,
    isPending: false,
  })
}

beforeEach(() => {
  mocks.refetch.mockReset()
  mocks.withdraw.mockReset()
  mocks.notify.mockReset()
  setDependencies()
  setApplication(makeApplication())
})

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('ApplicationDetailPage', () => {
  it('prikazuje poruku i akcije za NEEDS_INFO', () => {
    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    expect(
      screen.getByText(hr.applications.detail.needsInfoTitle),
    ).toBeInTheDocument()
    expect(
      screen.getByText('Dodajte poveznicu na web stranicu.'),
    ).toBeInTheDocument()
    expect(screen.getAllByText('Web stranica').length).toBeGreaterThan(0)
    expect(
      screen.getByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    ).toBeInTheDocument()
  })

  it('prikazuje povijest i oznaku Automatski sustav', () => {
    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    expect(
      screen.getByText(hr.applications.detail.historySystem),
    ).toBeInTheDocument()
    expect(screen.getByText('Dodajte poveznicu.')).toBeInTheDocument()
  })

  it('prikazuje REJECTED poruku i ne prikazuje dopunu ni povlačenje', () => {
    setApplication(
      makeApplication({
        status: 'REJECTED',
        statusMessage: 'Prijava ne odgovara uvjetima.',
        missingRequirementIds: [],
        history: [
          {
            fromStatus: 'SUBMITTED',
            toStatus: 'REJECTED',
            message: 'Prijava ne odgovara uvjetima.',
            changedAt: '2026-10-22T09:15:00Z',
            bySystem: false,
          },
        ],
      }),
    )

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    expect(
      screen.getByText(hr.applications.detail.rejectedTitle),
    ).toBeInTheDocument()
    expect(
      screen.getAllByText('Prijava ne odgovara uvjetima.').length,
    ).toBeGreaterThanOrEqual(2)
    expect(
      screen.queryByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    ).not.toBeInTheDocument()
  })

  it('WITHDRAWN ne nudi dopunu ni povlačenje', () => {
    setApplication(
      makeApplication({
        status: 'WITHDRAWN',
        statusMessage: null,
        missingRequirementIds: [],
      }),
    )

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    expect(
      screen.queryByRole('button', {
        name: hr.applications.detail.resubmit,
      }),
    ).not.toBeInTheDocument()
    expect(
      screen.queryByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    ).not.toBeInTheDocument()
  })

  it('otvara dijalog povlačenja i povlači prijavu nakon potvrde', async () => {
    const user = userEvent.setup()
    mocks.withdraw.mockResolvedValue(makeApplication({ status: 'WITHDRAWN' }))

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    )

    expect(
      await screen.findByRole('dialog', {
        name: hr.applications.detail.withdrawTitle,
      }),
    ).toBeInTheDocument()

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    )

    await waitFor(() => {
      expect(mocks.withdraw).toHaveBeenCalled()
      expect(mocks.notify).toHaveBeenCalledWith(
        hr.applications.detail.withdrawn,
        'success',
      )
    })
  })

  it('prikazuje 409 poruku i ponovno dohvaća prijavu', async () => {
    const user = userEvent.setup()
    mocks.withdraw.mockRejectedValue(
      new ApiError(409, {
        code: 'INVALID_STATUS_TRANSITION',
        message: 'Nevaljan prijelaz.',
      }),
    )

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    )

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    )

    expect(
      await screen.findByText(hr.applications.detail.changedInBetween),
    ).toBeInTheDocument()

    expect(mocks.refetch).toHaveBeenCalled()
  })

  it('prikazuje zajedničku 404 stranicu', () => {
    mocks.useApplication.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      isSuccess: false,
      error: new ApiError(404, {
        code: 'NOT_FOUND',
        message: 'Prijava nije pronađena.',
      }),
      refetch: mocks.refetch,
    })

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/nepoznata',
    })

    expect(screen.getByText('404')).toBeInTheDocument()
  })

  it('prikazuje zajedničku 403 stranicu', () => {
    mocks.useApplication.mockReturnValue({
      data: undefined,
      isPending: false,
      isError: true,
      isSuccess: false,
      error: new ApiError(403, {
        code: 'FORBIDDEN',
        message: 'Pristup nije dopušten.',
      }),
      refetch: mocks.refetch,
    })

    renderWithProviders(<ApplicationDetailPage />, {
      route: '/applications/application-1',
    })

    expect(screen.getByText('403')).toBeInTheDocument()
  })
})
