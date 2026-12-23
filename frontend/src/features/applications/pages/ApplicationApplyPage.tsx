import { Alert, Box, Button, Stack, Typography } from '@mui/material'
import { Link as RouterLink, useParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { useCurrentUser } from '../../auth/useCurrentUser'
import { useOpportunity } from '../../opportunities/opportunityQueries'
import { usePublicSettings } from '../../settings/publicSettingsQueries'
import { useRequirements } from '../applicationQueries'
import { ApplicationForm } from '../components/ApplicationForm'
import { hr } from '../../../i18n/hr'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'

export function ApplicationApplyPage() {
  const { opportunityId } = useParams()
  const opportunity = useOpportunity(opportunityId ?? '')
  const requirements = useRequirements(opportunityId ?? '')
  const publicSettings = usePublicSettings()
  const currentUser = useCurrentUser()

  usePageTitle(hr.applications.apply.pageTitle)

  if (
    opportunity.isPending ||
    requirements.isPending ||
    publicSettings.isPending ||
    currentUser.isPending
  ) {
    return <LoadingState lines={5} />
  }

  const dependencyError =
    opportunity.error ??
    requirements.error ??
    publicSettings.error ??
    currentUser.error

  if (dependencyError) {
    return (
      <ErrorState
        error={
          dependencyError instanceof ApiError ? dependencyError : undefined
        }
        onRetry={() => {
          void opportunity.refetch()
          void requirements.refetch()
          void publicSettings.refetch()
          void currentUser.refetch()
        }}
      />
    )
  }

  if (
    !opportunity.data ||
    !requirements.data ||
    !publicSettings.data ||
    !currentUser.data
  ) {
    return <ErrorState message={hr.errors.generic} />
  }

  const detail = opportunity.data
  const deadlinePassed = !dayjs(detail.deadline).isAfter(dayjs())

  if (detail.status !== 'OPEN' || detail.archived || deadlinePassed) {
    return (
      <Stack spacing={2} sx={{ maxWidth: 800, mx: 'auto' }}>
        <Typography component="h1" variant="h2">
          {hr.applications.apply.notOpenTitle}
        </Typography>

        <Alert severity="warning" role="alert">
          {hr.applications.apply.notOpenDescription}
        </Alert>

        <Button
          component={RouterLink}
          to={`/opportunities/${detail.id}`}
          variant="outlined"
          sx={{ alignSelf: 'flex-start' }}
        >
          {hr.applications.apply.backToOpportunity}
        </Button>
      </Stack>
    )
  }

  if (detail.myApplicationId) {
    return (
      <Stack spacing={2} sx={{ maxWidth: 800, mx: 'auto' }}>
        <Alert
          severity="info"
          action={
            <Button
              component={RouterLink}
              to={`/applications/${detail.myApplicationId}`}
              color="inherit"
              size="small"
            >
              {hr.applications.apply.viewApplication}
            </Button>
          }
        >
          {hr.applications.apply.alreadyApplied}
        </Alert>
      </Stack>
    )
  }

  return (
    <Box sx={{ width: '100%', maxWidth: 1100, mx: 'auto' }}>
      <Button
        component={RouterLink}
        to={`/opportunities/${detail.id}`}
        variant="text"
        sx={{ px: 0, mb: 1 }}
      >
        {hr.applications.apply.backToOpportunity}
      </Button>

      <Typography component="h1" variant="h2" sx={{ mb: 1 }}>
        {hr.applications.apply.title(detail.title)}
      </Typography>

      <Typography color="text.secondary" sx={{ mb: 3 }}>
        {hr.applications.apply.deadline(
          dayjs(detail.deadline)
            .tz(OPPORTUNITY_TIME_ZONE)
            .format('DD.MM.YYYY. HH:mm'),
        )}
      </Typography>

      <ApplicationForm
        opportunity={detail}
        requirements={requirements.data.data}
        publicSettings={publicSettings.data}
        artistId={currentUser.data.id}
        onOpportunityRefresh={() =>
          opportunity.refetch().then((result) => result.data)
        }
      />
    </Box>
  )
}
