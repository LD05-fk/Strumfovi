import { cleanup, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { ApplicationDetailPage } from './ApplicationDetailPage'

const mocks = vi.hoisted(() => ({
  useApplication: vi.fn(),
  useCurrentUser: vi.fn(),
}))

vi.mock('../applicationQueries', () => ({
  useApplication: mocks.useApplication,
}))

vi.mock('../../auth/useCurrentUser', () => ({
  useCurrentUser: mocks.useCurrentUser,
}))

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('ApplicationDetailPage', () => {
  it.each([
    ['ARTIST', hr.applications.detail.myApplications, '/applications'],
    ['ORGANIZER', hr.opportunities.my.title, '/my-opportunities'],
  ])(
    'za nepostojeću prijavu korisniku %s nudi povratak na „%s”',
    (role, name, href) => {
      mocks.useCurrentUser.mockReturnValue({ data: { role } })
      mocks.useApplication.mockReturnValue({
        isPending: false,
        isError: true,
        error: new ApiError(404, {
          code: 'NOT_FOUND',
          message: 'Prijava nije pronađena.',
        }),
      })

      renderWithProviders(<ApplicationDetailPage />)

      expect(screen.getByRole('link', { name })).toHaveAttribute('href', href)
    },
  )
})
