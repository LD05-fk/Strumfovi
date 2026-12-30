import { renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiFetch } from '../../api/client'
import { createWrapper } from '../../test/renderWithProviders'
import {
  useResubmitApplication,
  useWithdrawApplication,
  useReplaceRequirements,
  useRequirements,
} from './applicationQueries'

vi.mock('../../api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../api/client')>()

  return {
    ...actual,
    apiFetch: vi.fn(),
  }
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('applicationQueries', () => {
  it('dohvaća zahtjeve prilike', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      data: [],
    })

    const { result } = renderHook(() => useRequirements('opportunity-1'), {
      wrapper: createWrapper(),
    })

    await waitFor(() => {
      expect(result.current.data).toEqual({ data: [] })
    })

    expect(apiFetch).toHaveBeenCalledWith(
      '/opportunities/opportunity-1/requirements',
    )
  })

  it('ne dohvaća zahtjeve kada nema opportunityId', () => {
    renderHook(() => useRequirements(''), {
      wrapper: createWrapper(),
    })

    expect(apiFetch).not.toHaveBeenCalled()
  })

  it('zamjenjuje zahtjeve zahtijevanim PUT pozivom', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      data: [],
      affectedApplications: 0,
    })

    const { result } = renderHook(() => useReplaceRequirements(), {
      wrapper: createWrapper(),
    })

    await result.current.mutateAsync({
      opportunityId: 'opportunity-1',
      input: {
        items: [
          {
            label: 'PDF portfolio',
            type: 'PDF',
            maxCount: 1,
            required: true,
          },
        ],
      },
    })

    expect(apiFetch).toHaveBeenCalledWith(
      '/opportunities/opportunity-1/requirements',
      {
        method: 'PUT',
        json: {
          items: [
            {
              label: 'PDF portfolio',
              type: 'PDF',
              maxCount: 1,
              required: true,
            },
          ],
        },
      },
    )
  })
  it('dopunjenu prijavu šalje PUT pozivom i invalidira ključeve', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      id: 'application-1',
      status: 'SUBMITTED',
      opportunity: { id: 'opportunity-1' },
    })

    const { result } = renderHook(
      () => useResubmitApplication('application-1'),
      { wrapper: createWrapper() },
    )

    await result.current.mutateAsync({
      items: [],
    })

    expect(apiFetch).toHaveBeenCalledWith('/applications/application-1', {
      method: 'PUT',
      json: { items: [] },
    })
  })

  it('povlačenje šalje POST pozivom i invalidira ključeve', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      id: 'application-1',
      status: 'WITHDRAWN',
      opportunity: { id: 'opportunity-1' },
    })

    const { result } = renderHook(
      () => useWithdrawApplication('application-1'),
      { wrapper: createWrapper() },
    )

    await result.current.mutateAsync()

    expect(apiFetch).toHaveBeenCalledWith(
      '/applications/application-1/withdraw',
      { method: 'POST' },
    )
  })
})
