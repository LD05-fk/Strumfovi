import {
  Box,
  Button,
  Card,
  Skeleton,
  Stack,
  Typography,
  useMediaQuery,
} from '@mui/material'
import { useTheme } from '@mui/material/styles'
import { Link as RouterLink } from 'react-router'
import { usePageTitle } from '../../components/layout/usePageTitle'
import { EmptyState } from '../../components/state/EmptyState'
import { ErrorState } from '../../components/state/ErrorState'
import { hr } from '../../i18n/hr'
import { ArtFieldStatsTable } from './ArtFieldStatsTable'
import { OpportunityStatsTable } from './OpportunityStatsTable'
import { StatCard } from './StatCard'
import { useOrganizerStatistics } from './statisticsQueries'

function StatisticsLoadingState() {
  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))
  const skeletonLineHeight = theme.spacing(2)

  return (
    <Stack
      role="status"
      aria-label={hr.common.loading}
      aria-busy="true"
      spacing={3}
    >
      <Card sx={{ p: 2 }}>
        <Stack spacing={1}>
          <Skeleton variant="rounded" height={skeletonLineHeight} width="90%" />
          <Skeleton variant="rounded" height={skeletonLineHeight} width="75%" />
        </Stack>
      </Card>
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: desktop ? 'repeat(2, minmax(0, 1fr))' : '1fr',
          gap: 2,
          alignItems: 'start',
        }}
      >
        {[0, 1].map((table) => (
          <Card key={table} sx={{ p: 2 }}>
            <Stack spacing={1}>
              {[90, 78, 66, 54, 42].map((width) => (
                <Skeleton
                  key={width}
                  variant="rounded"
                  height={skeletonLineHeight}
                  width={`${width}%`}
                />
              ))}
            </Stack>
          </Card>
        ))}
      </Box>
    </Stack>
  )
}

export function OrganizerStatisticsPage() {
  usePageTitle(hr.statistics.pageTitle)
  const statistics = useOrganizerStatistics()

  if (statistics.isPending) {
    return (
      <Stack spacing={3}>
        <Typography component="h1" variant="h1">
          {hr.statistics.pageTitle}
        </Typography>
        <StatisticsLoadingState />
      </Stack>
    )
  }

  if (statistics.isError) {
    return (
      <Stack spacing={3}>
        <Typography component="h1" variant="h1">
          {hr.statistics.pageTitle}
        </Typography>
        <Box sx={{ width: '100%' }}>
          <ErrorState
            message={
              statistics.error instanceof Error
                ? statistics.error.message
                : hr.errors.generic
            }
            onRetry={() => void statistics.refetch()}
          />
        </Box>
      </Stack>
    )
  }

  if (statistics.data.applicationsByOpportunity.length === 0) {
    return (
      <Stack spacing={3}>
        <Typography component="h1" variant="h1">
          {hr.statistics.pageTitle}
        </Typography>
        <EmptyState
          title={
            <>
              <span aria-hidden="true">📊</span>
              <br />
              {hr.statistics.noOpportunitiesTitle}
            </>
          }
          description={hr.statistics.noOpportunitiesDescription}
          action={
            <Button
              component={RouterLink}
              to="/organizer/opportunities/new"
              variant="contained"
            >
              {hr.statistics.createOpportunity}
            </Button>
          }
        />
      </Stack>
    )
  }

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h1">
        {hr.statistics.pageTitle}
      </Typography>
      <StatCard
        label={hr.statistics.acceptedArtists}
        value={statistics.data.acceptedArtists}
        helperText={hr.statistics.acceptedArtistsHelper}
      />
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: {
            xs: 'minmax(0, 1fr)',
            md: 'repeat(2, minmax(0, 1fr))',
          },
          gap: 2,
          alignItems: 'start',
        }}
      >
        <ArtFieldStatsTable rows={statistics.data.applicationsByArtField} />
        <OpportunityStatsTable
          rows={statistics.data.applicationsByOpportunity}
        />
      </Box>
      <Typography variant="caption" sx={{ color: 'text.secondary' }}>
        {hr.statistics.withdrawnApplicationsNote}
      </Typography>
    </Stack>
  )
}
