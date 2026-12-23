import {
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
} from '@mui/material'
import { hr } from '../../i18n/hr'
import type { ApplicationsByArtField } from './types'

type ArtFieldStatsTableProps = {
  rows: ApplicationsByArtField[]
}

const numberFormatter = new Intl.NumberFormat('hr-HR')

export function ArtFieldStatsTable({ rows }: ArtFieldStatsTableProps) {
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
        <caption>{hr.statistics.applicationsByArtField}</caption>
        <TableHead>
          <TableRow sx={{ bgcolor: 'action.hover' }}>
            <TableCell component="th" scope="col">
              {hr.statistics.artField}
            </TableCell>
            <TableCell component="th" scope="col" align="right">
              {hr.statistics.applications}
            </TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {rows.length === 0 ? (
            <TableRow>
              <TableCell colSpan={2}>{hr.statistics.noApplications}</TableCell>
            </TableRow>
          ) : (
            rows.map(({ artField, count }) => (
              <TableRow key={artField.id}>
                <TableCell component="th" scope="row">
                  {artField.name}
                </TableCell>
                <TableCell align="right">
                  {numberFormatter.format(count)}
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
