import {
  Link as MuiLink,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
} from '@mui/material'
import { Link as RouterLink } from 'react-router'
import { hr } from '../../i18n/hr'
import type { ApplicationsByOpportunity } from './types'

type OpportunityStatsTableProps = {
  rows: ApplicationsByOpportunity[]
}

const numberFormatter = new Intl.NumberFormat('hr-HR')

export function OpportunityStatsTable({ rows }: OpportunityStatsTableProps) {
  return (
    <TableContainer component={Paper} sx={{ borderRadius: 2 }}>
      <Table
        sx={{
          '& caption': {
            captionSide: 'top',
            color: 'text.primary',
            font: 'inherit',
            fontWeight: (theme) => theme.typography.h6.fontWeight,
            px: 2,
            py: 2,
            textAlign: 'left',
          },
        }}
      >
        <caption>{hr.statistics.applicationsByOpportunity}</caption>
        <TableHead>
          <TableRow sx={{ bgcolor: 'action.hover' }}>
            <TableCell component="th" scope="col">
              {hr.statistics.opportunity}
            </TableCell>
            <TableCell component="th" scope="col" align="right">
              {hr.statistics.applications}
            </TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {rows.map(({ opportunityId, title, count }) => (
            <TableRow key={opportunityId}>
              <TableCell component="th" scope="row">
                <MuiLink
                  component={RouterLink}
                  to={`/organizer/opportunities/${opportunityId}/applications`}
                  sx={{
                    color: 'primary.main',
                    fontWeight: (theme) => theme.typography.h6.fontWeight,
                  }}
                >
                  {title}
                </MuiLink>
              </TableCell>
              <TableCell align="right">
                {numberFormatter.format(count)}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
