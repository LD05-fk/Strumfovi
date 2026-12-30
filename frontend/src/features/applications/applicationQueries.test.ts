import { useQueryClient } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiFetch } from '../../api/client'
import { createWrapper } from '../../test/renderWithProviders'
import { useReplaceRequirements, useRequirements } from './applicationQueries'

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

  it('nakon zamjene zahtjeva osvježava zahtjeve, prijave prilike i „Moje prilike”', async () => {
    vi.mocked(apiFetch).mockResolvedValue({
      data: [],
      affectedApplications: 2,
    })

    const { result } = renderHook(
      () => ({
        replace: useReplaceRequirements(),
        queryClient: useQueryClient(),
      }),
      { wrapper: createWrapper() },
    )

    const { queryClient } = result.current
    const affectedKeys = [
      ['requirements', 'opportunity-1'],
      ['opportunityApplications', 'opportunity-1'],
      ['my-opportunities', { archived: false, page: 1 }],
    ]
    const otherKey = ['requirements', 'opportunity-2']
    for (const key of [...affectedKeys, otherKey]) {
      queryClient.setQueryData(key, { data: [] })
    }

    await result.current.replace.mutateAsync({
      opportunityId: 'opportunity-1',
      input: { items: [] },
    })

    for (const key of affectedKeys) {
      expect(queryClient.getQueryState(key)?.isInvalidated).toBe(true)
    }
    expect(queryClient.getQueryState(otherKey)?.isInvalidated).toBe(false)
  })
})
