import { Box, Button, Pagination, Stack, Typography } from '@mui/material'
import { useEffect } from 'react'
import { Link as RouterLink, useSearchParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { EmptyState } from '../../../components/state/EmptyState'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { hr } from '../../../i18n/hr'
import { useMyApplications } from '../applicationQueries'
import type { ApplicationStatus } from '../types'
import { MyApplicationCard } from '../components/MyApplicationCard'
import { MyApplicationsStatusFilter } from '../components/MyApplicationsStatusFilter'

const statuses: ApplicationStatus[] = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'NEEDS_INFO',
  'ACCEPTED',
  'REJECTED',
  'WITHDRAWN',
]

function readPage(value: string | null) {
  const page = Number(value)
  return Number.isSafeInteger(page) && page > 0 ? page : 1
}

function readStatus(value: string | null): ApplicationStatus | undefined {
  return statuses.find((status) => status === value)
}

export function MyApplicationsPage() {
  usePageTitle(hr.applications.my.pageTitle)

  const [searchParams, setSearchParams] = useSearchParams()
  const page = readPage(searchParams.get('page'))
  const status = readStatus(searchParams.get('status'))

  const applications = useMyApplications({
    status,
    page,
    pageSize: 20,
  })

  const updateParams = (updates: Record<string, string | null>) => {
    setSearchParams((current) => {
      const next = new URLSearchParams(current)

      for (const [key, value] of Object.entries(updates)) {
        if (value === null) next.delete(key)
        else next.set(key, value)
      }

      return next
    })
  }

  const pageCount = applications.data
    ? Math.ceil(applications.data.meta.total / applications.data.meta.pageSize)
    : 0

  const isPastLastPage =
    applications.isSuccess &&
    !applications.isPlaceholderData &&
    applications.data.data.length === 0 &&
    page > 1

  useEffect(() => {
    if (!isPastLastPage) return

    setSearchParams(
      (current) => {
        const next = new URLSearchParams(current)

        if (pageCount > 1) {
          next.set('page', String(pageCount))
        } else {
          next.delete('page')
        }

        return next
      },
      { replace: true },
    )
  }, [isPastLastPage, pageCount, setSearchParams])

  return (
    <Stack spacing={2} sx={{ maxWidth: 1200, mx: 'auto' }}>
      <Typography component="h1" variant="h1">
        {hr.applications.my.title}
      </Typography>

      <MyApplicationsStatusFilter
        value={status}
        onChange={(nextStatus) =>
          updateParams({
            status: nextStatus ?? null,
            page: null,
          })
        }
      />

      {applications.isPending || isPastLastPage ? (
        <LoadingState lines={5} />
      ) : applications.isError ? (
        <ErrorState
          error={
            applications.error instanceof ApiError
              ? applications.error
              : undefined
          }
          onRetry={() => void applications.refetch()}
        />
      ) : applications.data.data.length === 0 && status ? (
        <EmptyState
          title={hr.applications.my.emptyFilteredTitle}
          description={hr.applications.my.emptyFilteredDescription}
        />
      ) : applications.data.data.length === 0 ? (
        <EmptyState
          title={hr.applications.my.emptyNoFilterTitle}
          description={hr.applications.my.emptyNoFilterDescription}
          action={
            <Button
              component={RouterLink}
              to="/opportunities"
              variant="contained"
            >
              {hr.applications.my.browseOpportunities}
            </Button>
          }
        />
      ) : (
        <>
          <Box
            component="ul"
            sx={{
              listStyle: 'none',
              p: 0,
              m: 0,
              display: 'grid',
              gap: 1.5,
            }}
          >
            {applications.data.data.map((application) => (
              <MyApplicationCard
                key={application.id}
                application={application}
              />
            ))}
          </Box>

          {pageCount > 1 && (
            <Stack sx={{ alignItems: 'center' }}>
              <Pagination
                count={pageCount}
                page={page}
                onChange={(_, nextPage) =>
                  updateParams({ page: String(nextPage) })
                }
                aria-label={hr.applications.my.pagination}
              />
            </Stack>
          )}
        </>
      )}
    </Stack>
  )
}
