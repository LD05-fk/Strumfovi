import {
  Box,
  Card,
  CardActionArea,
  CardContent,
  Chip,
  Link as MuiLink,
  Stack,
  Typography,
} from '@mui/material'
import { Link as RouterLink } from 'react-router'
import { statusChip } from '../../../app/theme'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'
import { hr } from '../../../i18n/hr'
import type { ApplicationSummary } from '../types'

type ApplicationSummaryCardProps = {
  application: ApplicationSummary
}

function formatDate(value: string | null) {
  return value
    ? dayjs(value).tz(OPPORTUNITY_TIME_ZONE).format('DD.MM.YYYY.')
    : hr.applications.organizer.noDecision
}

export function ApplicationSummaryCard({
  application,
}: ApplicationSummaryCardProps) {
  const status = statusChip[application.status]

  return (
    <Card>
      <CardContent>
        <Stack spacing={1}>
          {application.artist.deleted ? (
            <Typography>
              {hr.applications.organizer.deletedArtist}
            </Typography>
          ) : (
            <MuiLink
              component={RouterLink}
              to={`/artists/${application.artist.id}`}
            >
              {application.artist.displayName}
            </MuiLink>
          )}
          <CardActionArea
            component={RouterLink}
            to={`/applications/${application.id}`}
            sx={{ p: 0.5 }}
          >
            <Stack spacing={1}>
              <Chip
                label={
                  hr.applications.organizer.statusLabels[application.status]
                }
                sx={{
                  bgcolor: status.bg,
                  color: status.fg,
                  alignSelf: 'flex-start',
                }}
              />
              <Box
                sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 1 }}
              >
                <Typography color="text.secondary">
                  {hr.applications.organizer.submitted}
                  <br />
                  {formatDate(application.submittedAt)}
                </Typography>
                <Typography color="text.secondary">
                  {hr.applications.organizer.decided}
                  <br />
                  {application.decidedAt
                    ? formatDate(application.decidedAt)
                    : hr.applications.organizer.noDecision}
                </Typography>
              </Box>
            </Stack>
          </CardActionArea>
        </Stack>
      </CardContent>
    </Card>
  )
}
