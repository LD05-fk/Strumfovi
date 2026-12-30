import {
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material'
import { Link as RouterLink } from 'react-router'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'
import { hr } from '../../../i18n/hr'
import type { ApplicationSummary } from '../types'
import { ApplicationStatusChip } from './ApplicationStatusChip'

type ApplicationSummaryCardProps = {
  application: ApplicationSummary
}

function formatDateTime(value: string | null) {
  if (!value) return null
  return dayjs(value).tz(OPPORTUNITY_TIME_ZONE).format('DD.MM.YYYY. HH:mm')
}

export function ApplicationSummaryCard({
  application,
}: ApplicationSummaryCardProps) {
  const submittedAt = formatDateTime(application.submittedAt)
  const decidedAt = formatDateTime(application.decidedAt)
  const eventStart = formatDateTime(application.opportunity.eventStart)

  return (
    <Card component="li">
      <CardContent>
        <Stack spacing={1.5}>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={1.5}
            sx={{
              justifyContent: 'space-between',
              alignItems: { xs: 'flex-start', sm: 'center' },
            }}
          >
            <Button
              component={RouterLink}
              to={`/applications/${application.id}`}
              variant="text"
              sx={{
                px: 0,
                justifyContent: 'flex-start',
                textAlign: 'left',
                fontSize: '2rem',
                fontWeight: 600,
              }}
            >
              {application.opportunity.title}
            </Button>

            <ApplicationStatusChip status={application.status} />
          </Stack>

          {application.status === 'NEEDS_INFO' && (
            <Chip
              label={hr.applications.my.needsInfoHighlight}
              color="warning"
              variant="outlined"
            />
          )}

          {submittedAt && (
            <Typography color="text.secondary">
              {hr.applications.my.submittedAt(submittedAt)}
            </Typography>
          )}

          {decidedAt ? (
            <Typography color="text.secondary">
              {hr.applications.my.decidedAt(decidedAt)}
            </Typography>
          ) : (
            <Typography color="text.secondary">
              {hr.applications.my.decidedAt('―')}
            </Typography>
          )}

          {eventStart && (
            <Typography color="text.secondary">
              {hr.applications.my.eventStart(eventStart)}
            </Typography>
          )}
        </Stack>
      </CardContent>
    </Card>
  )
}
