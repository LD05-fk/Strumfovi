import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import { apiFetch } from '../../api/client'
import type {
  RequirementsResponse,
  RequirementsUpdate,
  RequirementsUpdateResponse,
  ApplicationDto,
  ApplicationInput,
  ApplicationSummaryPage,
  OpportunityApplicationsParams,
  StoredApplicationFile,
  ApplicationStatus,
} from './types'
import { opportunityQueryKey } from '../opportunities/opportunityQueries'

export const requirementsQueryKey = (opportunityId: string) =>
  ['requirements', opportunityId] as const

export const applicationQueryKey = (applicationId: string) =>
  ['application', applicationId] as const

export const opportunityApplicationsQueryKey = (opportunityId: string) =>
  ['opportunityApplications', opportunityId] as const

export const myApplicationsQueryKey = ['myApplications'] as const

export function useOpportunityApplications(
  opportunityId: string,
  {
    status,
    sort = '-submittedAt',
    page = 1,
  }: OpportunityApplicationsParams = {},
) {
  const params = new URLSearchParams({
    sort,
    page: String(page),
  })

  if (status) params.set('status', status)

  return useQuery({
    queryKey: [
      ...opportunityApplicationsQueryKey(opportunityId),
      { status, sort, page },
    ],
    queryFn: () =>
      apiFetch<ApplicationSummaryPage>(
        `/opportunities/${encodeURIComponent(opportunityId)}/applications?${params.toString()}`,
      ),
    // filtar ostaje prikazan (i fokusiran) dok se dohvaća novi popis
    placeholderData: keepPreviousData,
    enabled: opportunityId.length > 0,
  })
}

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
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: requirementsQueryKey(opportunityId),
        }),
        queryClient.invalidateQueries({
          queryKey: opportunityApplicationsQueryKey(opportunityId),
        }),
        queryClient.invalidateQueries({
          queryKey: ['my-opportunities'],
        }),
      ])
    },
  })
}

export function useApplication(applicationId: string) {
  return useQuery({
    queryKey: applicationQueryKey(applicationId),
    queryFn: () =>
      apiFetch<ApplicationDto>(
        `/applications/${encodeURIComponent(applicationId)}`,
      ),
    enabled: applicationId.length > 0,
  })
}

export type MyApplicationsParams = {
  status?: ApplicationStatus
  page?: number
  pageSize?: number
}

export function useMyApplications({
  status,
  page = 1,
  pageSize = 20,
}: MyApplicationsParams = {}) {
  const params = new URLSearchParams({
    page: String(page),
    pageSize: String(pageSize),
  })

  if (status) params.set('status', status)

  return useQuery({
    queryKey: [...myApplicationsQueryKey, { status, page, pageSize }],
    queryFn: () =>
      apiFetch<ApplicationSummaryPage>(`/me/applications?${params.toString()}`),
  })
}

export type SubmitApplicationVariables = {
  opportunityId: string
  input: ApplicationInput
}

export function useSubmitApplication() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ opportunityId, input }: SubmitApplicationVariables) =>
      apiFetch<ApplicationDto>(
        `/opportunities/${encodeURIComponent(opportunityId)}/applications`,
        {
          method: 'POST',
          json: input,
        },
      ),
    onSuccess: async (application) => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: opportunityQueryKey(application.opportunity.id),
        }),
        queryClient.invalidateQueries({
          queryKey: myApplicationsQueryKey,
        }),
      ])
    },
  })
}

export function useUploadApplicationFile() {
  return useMutation({
    mutationFn: (file: File) => {
      const formData = new FormData()
      formData.append('file', file)

      return apiFetch<StoredApplicationFile>('/files', {
        method: 'POST',
        body: formData,
      })
    },
  })
}

export function useResubmitApplication(applicationId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (input: ApplicationInput) =>
      apiFetch<ApplicationDto>(
        `/applications/${encodeURIComponent(applicationId)}`,
        {
          method: 'PUT',
          json: input,
        },
      ),
    onSuccess: async (application) => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: applicationQueryKey(applicationId),
        }),
        queryClient.invalidateQueries({
          queryKey: myApplicationsQueryKey,
        }),
        queryClient.invalidateQueries({
          queryKey: opportunityQueryKey(application.opportunity.id),
        }),
      ])
    },
  })
}

export function useWithdrawApplication(applicationId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: () =>
      apiFetch<ApplicationDto>(
        `/applications/${encodeURIComponent(applicationId)}/withdraw`,
        { method: 'POST' },
      ),
    onSuccess: async (application) => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: applicationQueryKey(applicationId),
        }),
        queryClient.invalidateQueries({
          queryKey: myApplicationsQueryKey,
        }),
        queryClient.invalidateQueries({
          queryKey: opportunityQueryKey(application.opportunity.id),
        }),
      ])
    },
  })
}
