import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import type {
  RequirementsResponse,
  RequirementsUpdate,
  RequirementsUpdateResponse,
} from './types'

export const requirementsQueryKey = (opportunityId: string) =>
  ['requirements', opportunityId] as const

export function useRequirements(opportunityId: string) {
  return useQuery({
    queryKey: requirementsQueryKey(opportunityId),
    queryFn: () =>
      apiFetch<RequirementsResponse>(
        `/opportunities/${opportunityId}/requirements`,
      ),
    enabled: opportunityId.length > 0,
  })
}

type ReplaceRequirementsVariables = {
  opportunityId: string
  input: RequirementsUpdate
}

export function useReplaceRequirements() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ opportunityId, input }: ReplaceRequirementsVariables) =>
      apiFetch<RequirementsUpdateResponse>(
        `/opportunities/${opportunityId}/requirements`,
        {
          method: 'PUT',
          json: input,
        },
      ),
    onSuccess: async (_response, { opportunityId }) => {
      await queryClient.invalidateQueries({
        queryKey: requirementsQueryKey(opportunityId),
      })
    },
  })
}
