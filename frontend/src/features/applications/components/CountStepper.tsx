import { IconButton, Stack, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import RemoveIcon from '@mui/icons-material/Remove'
import { hr } from '../../../i18n/hr'
import { REQUIREMENT_MAX_COUNT } from '../types'

type CountStepperProps = {
  value: number
  onChange: (value: number) => void
  labelId: string
  incrementDisabled?: boolean
  decrementDisabled?: boolean
  disabled?: boolean
}

export function CountStepper({
  value,
  onChange,
  labelId,
  incrementDisabled = false,
  decrementDisabled = false,
  disabled = false,
}: CountStepperProps) {
  const decreaseDisabled = disabled || decrementDisabled || value <= 1

  const increaseDisabled =
    disabled || incrementDisabled || value >= REQUIREMENT_MAX_COUNT

  return (
    <Stack spacing={0.5}>
      <Typography
        id={labelId}
        component="span"
        variant="body2"
        color="text.secondary"
      >
        {hr.applications.requirements.countStepper.label}
      </Typography>

      <Stack
        direction="row"
        spacing={0.5}
        role="group"
        aria-labelledby={labelId}
        sx={{ alignItems: 'center' }}
      >
        <IconButton
          type="button"
          size="small"
          aria-label={hr.applications.requirements.countStepper.decrease}
          disabled={decreaseDisabled}
          onClick={() => onChange(Math.max(1, value - 1))}
          sx={{ border: 1, borderColor: 'divider', borderRadius: 1 }}
        >
          <RemoveIcon />
        </IconButton>

        <Typography
          component="span"
          aria-live="polite"
          sx={{ minWidth: 32, textAlign: 'center', fontWeight: 600 }}
        >
          {value}
        </Typography>

        <IconButton
          type="button"
          size="small"
          aria-label={hr.applications.requirements.countStepper.increase}
          disabled={increaseDisabled}
          onClick={() => onChange(Math.min(REQUIREMENT_MAX_COUNT, value + 1))}
          sx={{ border: 1, borderColor: 'divider', borderRadius: 1 }}
        >
          <AddIcon />
        </IconButton>
      </Stack>
    </Stack>
  )
}
