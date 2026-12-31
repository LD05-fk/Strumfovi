import {
  Box,
  Button,
  Chip,
  FormControl,
  InputLabel,
  MenuItem,
  Pagination,
  Select,
  Stack,
  Typography,
} from '@mui/material'
import { useEffect } from 'react'
import { Link as RouterLink, useParams, useSearchParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { statusChip } from '../../../app/theme'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { EmptyState } from '../../../components/state/EmptyState'
import { ErrorState } from '../../../components/state/ErrorState'
import { ForbiddenPage } from '../../../components/state/ForbiddenPage'
import { LoadingState } from '../../../components/state/LoadingState'
import { NotFoundPage } from '../../../components/state/NotFoundPage'
import { hr } from '../../../i18n/hr'
import { useOpportunity } from '../../opportunities/opportunityQueries'
import {
  APPLICATION_STATUSES,
  type ApplicationStatus,
} from '../types'
import { ApplicationSummaryCard } from '../components/ApplicationSummaryCard'
import { ApplicationsTable } from '../components/ApplicationsTable'
import { StatusFilter } from '../components/StatusFilter'
import { useOpportunityApplications } from '../applicationQueries'

function readPage(value: string | null): number {
  const page = Number(value)
  return Number.isSafeInteger(page) && page > 0 ? page : 1
}

function readStatus(value: string | null): ApplicationStatus | undefined {
  return APPLICATION_STATUSES.find((status) => status === value)
}

function readSort(value: string | null): 'submittedAt' | '-submittedAt' {
  return value === 'submittedAt' ? 'submittedAt' : '-submittedAt'
}

export function OpportunityApplicationsPage() {
  const { opportunityId = '' } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const status = readStatus(searchParams.get('status'))
  const sort = readSort(searchParams.get('sort'))
  const page = readPage(searchParams.get('page'))
  const opportunity = useOpportunity(opportunityId)
  const applications = useOpportunityApplications(opportunityId, {
    status,
    sort,
    page,
  })

  usePageTitle(
    opportunity.data
      ? hr.applications.organizer.pageTitle(opportunity.data.title)
      : hr.applications.organizer.pageTitleFallback,
  )

  function updateParams(updates: Record<string, string | null>) {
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
        if (pageCount > 1) next.set('page', String(pageCount))
        else next.delete('page')
        return next
      },
      { replace: true },
    )
  }, [isPastLastPage, pageCount, setSearchParams])

  if (opportunity.isPending || applications.isPending || isPastLastPage) {
    return <LoadingState lines={5} />
  }

  if (
    applications.error instanceof ApiError &&
    applications.error.status === 403
  ) {
    return <ForbiddenPage />
  }

  if (
    (opportunity.error instanceof ApiError &&
      opportunity.error.status === 404) ||
    (applications.error instanceof ApiError &&
      applications.error.status === 404)
  ) {
    return <NotFoundPage />
  }

  if (opportunity.isError || applications.isError) {
    return (
      <ErrorState
        error={
          applications.error instanceof ApiError
            ? applications.error
            : opportunity.error instanceof ApiError
              ? opportunity.error
              : undefined
        }
        onRetry={() => {
          void opportunity.refetch()
          void applications.refetch()
        }}
      />
    )
  }

  if (!opportunity.data || !applications.data) {
    return <ErrorState message={hr.errors.generic} />
  }

  const opportunityStatus = statusChip[opportunity.data.status]
  const isFiltered = status !== undefined

  return (
    <Stack spacing={2} sx={{ maxWidth: 1200, mx: 'auto' }}>
      <Button
        component={RouterLink}
        to="/my-opportunities"
        variant="text"
        sx={{ alignSelf: 'flex-start', px: 0 }}
      >
        {hr.applications.organizer.backToOpportunities}
      </Button>

      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1}
        sx={{ alignItems: { sm: 'center' } }}
      >
        <Typography component="h1" variant="h1">
          {hr.applications.organizer.pageTitle(opportunity.data.title)}
        </Typography>
        <Chip
          label={hr.opportunityStatus[opportunity.data.status]}
          sx={{
            bgcolor: opportunityStatus.bg,
            color: opportunityStatus.fg,
            alignSelf: 'flex-start',
          }}
        />
      </Stack>

      <StatusFilter
        value={status}
        onChange={(nextStatus) =>
          updateParams({ status: nextStatus ?? null, page: null })
        }
      />

      {applications.data.data.length === 0 ? (
        <EmptyState
          title={
            isFiltered
              ? hr.applications.organizer.emptyFiltered
              : hr.applications.organizer.empty
          }
          description={
            isFiltered
              ? undefined
              : hr.applications.organizer.emptyDescription
          }
        />
      ) : (
        <>
          {/* na md se sortira u zaglavlju tablice */}
          <FormControl sx={{ display: { md: 'none' }, maxWidth: { sm: 280 } }}>
            <InputLabel id="applications-sort-label">
              {hr.applications.organizer.sort}
            </InputLabel>
            <Select
              labelId="applications-sort-label"
              label={hr.applications.organizer.sort}
              value={sort}
              onChange={(event) =>
                updateParams({ sort: event.target.value, page: null })
              }
            >
              <MenuItem value="-submittedAt">
                {hr.applications.organizer.sortNewest}
              </MenuItem>
              <MenuItem value="submittedAt">
                {hr.applications.organizer.sortOldest}
              </MenuItem>
            </Select>
          </FormControl>
          <Box sx={{ display: { xs: 'grid', md: 'none' }, gap: 1.5 }}>
            {applications.data.data.map((application) => (
              <ApplicationSummaryCard
                key={application.id}
                application={application}
              />
            ))}
          </Box>
          <Box sx={{ display: { xs: 'none', md: 'block' } }}>
            <ApplicationsTable
              applications={applications.data.data}
              sort={sort}
              onSortChange={(nextSort) =>
                updateParams({ sort: nextSort, page: null })
              }
            />
          </Box>
          {pageCount > 1 && (
            <Stack sx={{ alignItems: 'center' }}>
              <Pagination
                count={pageCount}
                page={page}
                onChange={(_, nextPage) =>
                  updateParams({ page: String(nextPage) })
                }
              />
            </Stack>
          )}
        </>
      )}
    </Stack>
  )
}
