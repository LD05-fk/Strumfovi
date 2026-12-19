import { MenuItem, TextField } from '@mui/material'
import { hr } from '../../../i18n/hr'
import { REQUIREMENT_TYPES, type RequirementType } from '../types'

type RequirementTypeSelectProps = {
  value: RequirementType
  onChange: (value: RequirementType) => void
  labelId: string
  error?: string
  disabled?: boolean
}

export function RequirementTypeSelect({
  value,
  onChange,
  labelId,
  error,
  disabled = false,
}: RequirementTypeSelectProps) {
  return (
    <TextField
      id={labelId}
      select
      fullWidth
      label={hr.applications.requirements.type}
      value={value}
      disabled={disabled}
      error={Boolean(error)}
      helperText={error}
      onChange={(event) => onChange(event.target.value as RequirementType)}
      slotProps={{
        htmlInput: {
          'aria-label': hr.applications.requirements.selectType,
          'aria-invalid': Boolean(error),
        },
      }}
    >
      {REQUIREMENT_TYPES.map((type) => (
        <MenuItem key={type} value={type}>
          {hr.applications.requirements.typeLabels[type]}
        </MenuItem>
      ))}
    </TextField>
  )
}
