import { Chip, Stack } from '@mui/material'
import { statusChip } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import type { ApplicationStatus } from '../types'
import type { MyOpportunitySummary } from '../../opportunities/types'

type ApplicationCounts = MyOpportunitySummary['applicationCounts']

const countStatuses: Array<{
  status: Exclude<ApplicationStatus, 'WITHDRAWN'>
  count: keyof Omit<ApplicationCounts, 'total'>
}> = [
  { status: 'SUBMITTED', count: 'submitted' },
  { status: 'UNDER_REVIEW', count: 'underReview' },
  { status: 'NEEDS_INFO', count: 'needsInfo' },
  { status: 'ACCEPTED', count: 'accepted' },
  { status: 'REJECTED', count: 'rejected' },
]

type ApplicationCountsChipsProps = {
  counts: ApplicationCounts
}

export function ApplicationCountsChips({
  counts,
}: ApplicationCountsChipsProps) {
  return (
    <Stack direction="row" spacing={0.5} useFlexGap sx={{ flexWrap: 'wrap' }}>
      {countStatuses.map(({ status, count }) =>
        counts[count] > 0 ? (
          <Chip
            key={status}
            size="small"
            label={`${hr.applications.organizer.statusLabels[status]} ${counts[count]}`}
            sx={{
              bgcolor: statusChip[status].bg,
              color: statusChip[status].fg,
            }}
          />
        ) : null,
      )}
    </Stack>
  )
}
