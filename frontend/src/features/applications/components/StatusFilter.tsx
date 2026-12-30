import { Button, Stack } from '@mui/material'
import { hr } from '../../../i18n/hr'
import {
  APPLICATION_STATUSES,
  type ApplicationStatus,
} from '../types'

type StatusFilterProps = {
  value: ApplicationStatus | undefined
  onChange: (status: ApplicationStatus | undefined) => void
}

export function StatusFilter({ value, onChange }: StatusFilterProps) {
  const filterLabels: Partial<Record<ApplicationStatus, string>> =
    hr.applications.organizer.statusFilterLabels

  return (
    <Stack
      role="group"
      aria-label={hr.applications.organizer.statusFilter}
      direction="row"
      spacing={1}
      useFlexGap
      sx={{ flexWrap: 'wrap' }}
    >
      <Button
        variant={value === undefined ? 'contained' : 'outlined'}
        aria-pressed={value === undefined}
        onClick={() => onChange(undefined)}
      >
        {hr.applications.organizer.allExceptWithdrawn}
      </Button>
      {APPLICATION_STATUSES.map((status) => (
        <Button
          key={status}
          variant={value === status ? 'contained' : 'outlined'}
          aria-pressed={value === status}
          onClick={() => onChange(status)}
        >
          {filterLabels[status] ??
            hr.applicationStatus[status]}
        </Button>
      ))}
    </Stack>
  )
}
