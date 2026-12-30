import {
  Chip,
  Link as MuiLink,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TableSortLabel,
} from '@mui/material'
import { Link as RouterLink, useNavigate } from 'react-router'
import { statusChip } from '../../../app/theme'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'
import { hr } from '../../../i18n/hr'
import type { ApplicationSummary } from '../types'

type ApplicationsTableProps = {
  applications: ApplicationSummary[]
  sort: 'submittedAt' | '-submittedAt'
  onSortChange: (sort: 'submittedAt' | '-submittedAt') => void
}

function formatDate(value: string | null) {
  return value
    ? dayjs(value).tz(OPPORTUNITY_TIME_ZONE).format('DD.MM.YYYY.')
    : hr.applications.organizer.noDecision
}

export function ApplicationsTable({
  applications,
  sort,
  onSortChange,
}: ApplicationsTableProps) {
  const navigate = useNavigate()

  return (
    <TableContainer component={Paper} sx={{ borderRadius: 2 }}>
      <Table>
        <TableHead>
          <TableRow sx={{ bgcolor: 'action.hover' }}>
            <TableCell component="th" scope="col">
              {hr.applications.organizer.artist}
            </TableCell>
            <TableCell component="th" scope="col">
              {hr.applications.organizer.status}
            </TableCell>
            <TableCell component="th" scope="col">
              <TableSortLabel
                active
                direction={sort === '-submittedAt' ? 'desc' : 'asc'}
                onClick={() =>
                  onSortChange(
                    sort === '-submittedAt' ? 'submittedAt' : '-submittedAt',
                  )
                }
              >
                {hr.applications.organizer.submitted}
              </TableSortLabel>
            </TableCell>
            <TableCell component="th" scope="col">
              {hr.applications.organizer.decided}
            </TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {applications.map((application) => {
            const status = statusChip[application.status]
            const statusLabel =
              hr.applications.organizer.statusLabels[application.status]
            const artistName = application.artist.deleted
              ? hr.applications.organizer.deletedArtist
              : application.artist.displayName

            return (
              <TableRow
                key={application.id}
                hover
                onClick={() =>
                  navigate(`/applications/${application.id}`)
                }
                sx={{ cursor: 'pointer' }}
              >
                <TableCell component="th" scope="row">
                  {application.artist.deleted ? (
                    artistName
                  ) : (
                    <MuiLink
                      component={RouterLink}
                      to={`/artists/${application.artist.id}`}
                      onClick={(event) => event.stopPropagation()}
                    >
                      {artistName}
                    </MuiLink>
                  )}
                </TableCell>
                <TableCell>
                  <MuiLink
                    component={RouterLink}
                    to={`/applications/${application.id}`}
                    aria-label={`${artistName}, ${statusLabel}`}
                    onClick={(event) => event.stopPropagation()}
                    sx={{ display: 'inline-flex', textDecoration: 'none' }}
                  >
                    <Chip
                      size="small"
                      label={statusLabel}
                      sx={{ bgcolor: status.bg, color: status.fg }}
                    />
                  </MuiLink>
                </TableCell>
                <TableCell>
                  <time dateTime={application.submittedAt}>
                    {formatDate(application.submittedAt)}
                  </time>
                </TableCell>
                <TableCell>
                  {application.decidedAt ? (
                    <time dateTime={application.decidedAt}>
                      {formatDate(application.decidedAt)}
                    </time>
                  ) : (
                    hr.applications.organizer.noDecision
                  )}
                </TableCell>
              </TableRow>
            )
          })}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
