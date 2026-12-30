import {
  Alert,
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material'
import { Link as RouterLink, useParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { hr } from '../../../i18n/hr'
import { useCurrentUser } from '../../auth/useCurrentUser'
import { useApplication } from '../applicationQueries'
import { statusChip } from '../../../app/theme'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'

export function ApplicationDetailPage() {
  const { applicationId } = useParams()
  const application = useApplication(applicationId ?? '')
  const { data: user } = useCurrentUser()

  usePageTitle(hr.applications.detail.pageTitle)

  if (application.isPending) {
    return <LoadingState lines={5} />
  }

  if (application.isError) {
    if (
      application.error instanceof ApiError &&
      application.error.status === 404
    ) {
      const isOrganizer = user?.role === 'ORGANIZER'

      return (
        <Stack spacing={2} sx={{ alignItems: 'flex-start' }}>
          <Alert severity="error" role="alert">
            {hr.applications.detail.notFound}
          </Alert>
          <Button
            component={RouterLink}
            to={isOrganizer ? '/my-opportunities' : '/applications'}
            variant="outlined"
          >
            {isOrganizer
              ? hr.opportunities.my.title
              : hr.applications.detail.myApplications}
          </Button>
        </Stack>
      )
    }

    return (
      <ErrorState
        error={
          application.error instanceof ApiError ? application.error : undefined
        }
        onRetry={() => void application.refetch()}
      />
    )
  }

  if (!application.data) {
    return <ErrorState message={hr.errors.generic} />
  }

  const detail = application.data
  const status = statusChip[detail.status]

  return (
    <Stack spacing={2} sx={{ maxWidth: 900, mx: 'auto' }}>
      <Button
        component={RouterLink}
        to={`/opportunities/${detail.opportunity.id}`}
        variant="text"
        sx={{ alignSelf: 'flex-start', px: 0 }}
      >
        {hr.applications.detail.backToOpportunity}
      </Button>

      <Card>
        <CardContent>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={1}
            sx={{ alignItems: { xs: 'flex-start', sm: 'center' } }}
          >
            <Typography component="h1" variant="h2" sx={{ flexGrow: 1 }}>
              {detail.opportunity.title}
            </Typography>

            <Chip
              label={hr.applicationStatus[detail.status]}
              sx={{ bgcolor: status.bg, color: status.fg }}
            />
          </Stack>

          {detail.statusMessage && (
            <Alert severity="info" sx={{ mt: 2 }}>
              {detail.statusMessage}
            </Alert>
          )}

          <Typography color="text.secondary" sx={{ mt: 2 }}>
            {hr.applications.detail.submittedAt(
              dayjs(detail.submittedAt)
                .tz(OPPORTUNITY_TIME_ZONE)
                .format('DD.MM.YYYY. HH:mm'),
            )}
          </Typography>

          <Typography component="h2" variant="h5" sx={{ mt: 3, mb: 1 }}>
            {hr.applications.detail.items}
          </Typography>

          {detail.items.length === 0 ? (
            <Typography color="text.secondary">
              {hr.applications.detail.emptyItems}
            </Typography>
          ) : (
            <Stack spacing={1}>
              {detail.items.map((item) => (
                <Card key={item.id} variant="outlined">
                  <CardContent>
                    {item.textValue && (
                      <Typography sx={{ whiteSpace: 'pre-line' }}>
                        {item.textValue}
                      </Typography>
                    )}

                    {item.urlValue && (
                      <Typography
                        component="a"
                        href={item.urlValue}
                        target="_blank"
                        rel="noopener noreferrer"
                        color="primary"
                      >
                        {item.urlValue}
                      </Typography>
                    )}

                    {item.file && (
                      <Typography>{item.file.originalName}</Typography>
                    )}

                    {item.artwork && (
                      <Typography sx={{ fontWeight: 600 }}>
                        {item.artwork.title}
                      </Typography>
                    )}
                  </CardContent>
                </Card>
              ))}
            </Stack>
          )}
        </CardContent>
      </Card>
    </Stack>
  )
}
