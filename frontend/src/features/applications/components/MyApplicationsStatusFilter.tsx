import {
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  type SelectChangeEvent,
} from '@mui/material'
import { hr } from '../../../i18n/hr'
import type { ApplicationStatus } from '../types'

const statuses: ApplicationStatus[] = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'NEEDS_INFO',
  'ACCEPTED',
  'REJECTED',
  'WITHDRAWN',
]

type MyApplicationsStatusFilterProps = {
  value?: ApplicationStatus
  onChange: (status?: ApplicationStatus) => void
}

export function MyApplicationsStatusFilter({ value, onChange }: MyApplicationsStatusFilterProps) {
  const handleChange = (event: SelectChangeEvent<string>) => {
    const nextValue = event.target.value
    onChange(nextValue === '' ? undefined : (nextValue as ApplicationStatus))
  }

  return (
    <FormControl sx={{ width: { xs: '100%', sm: 280 } }}>
      <InputLabel id="application-status-filter-label">
        {hr.applications.my.statusFilter}
      </InputLabel>
      <Select
        labelId="application-status-filter-label"
        label={hr.applications.my.statusFilter}
        value={value ?? ''}
        onChange={handleChange}
      >
        <MenuItem value="">{hr.applications.my.allStatuses}</MenuItem>

        {statuses.map((status) => (
          <MenuItem key={status} value={status}>
            {hr.applicationStatus[status]}
          </MenuItem>
        ))}
      </Select>
    </FormControl>
  )
}
