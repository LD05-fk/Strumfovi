import { useQuery } from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import type { OrganizerStatistics } from './types'

export const organizerStatisticsQueryKey = ['me', 'statistics'] as const

export function useOrganizerStatistics() {
  return useQuery({
    queryKey: organizerStatisticsQueryKey,
    queryFn: () => apiFetch<OrganizerStatistics>('/me/statistics'),
    staleTime: 0,
  })
}
