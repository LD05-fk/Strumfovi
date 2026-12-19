import {
  Box,
  IconButton,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material'
import ArrowDownwardIcon from '@mui/icons-material/ArrowDownward'
import ArrowUpwardIcon from '@mui/icons-material/ArrowUpward'
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutlineOutlined'
import type { Control, FieldErrors, UseFormRegister } from 'react-hook-form'
import { Controller } from 'react-hook-form'
import { hr } from '../../../i18n/hr'
import type { OpportunityFormValues } from '../../opportunities/types'
import type { RequirementFormValue } from '../types'
import { CountStepper } from './CountStepper'
import { RequirementTypeSelect } from './RequirementTypeSelect'

type RequirementRowProps = {
  control: Control<OpportunityFormValues>
  register: UseFormRegister<OpportunityFormValues>
  errors: FieldErrors<OpportunityFormValues>
  index: number
  row: RequirementFormValue
  rowCount: number
  fileCount: number
  applicationMaxFiles: number
  onMoveUp: () => void
  onMoveDown: () => void
  onRemove: () => void
  disabled?: boolean
}

export function RequirementRow({
  control,
  register,
  errors,
  index,
  row,
  rowCount,
  fileCount,
  applicationMaxFiles,
  onMoveUp,
  onMoveDown,
  onRemove,
  disabled = false,
}: RequirementRowProps) {
  const labelError = errors.requirements?.[index]?.label?.message
  const typeError = errors.requirements?.[index]?.type?.message
  const labelId = `requirement-${index}-label`
  const typeId = `requirement-${index}-type`
  const countId = `requirement-${index}-count`

  const isFileType = row.type === 'IMAGES' || row.type === 'PDF'

  const remainingFileCount = applicationMaxFiles - (fileCount - row.maxCount)

  const incrementDisabled = isFileType && row.maxCount >= remainingFileCount

  return (
    <Box
      sx={{
        p: 2,
        border: 1,
        borderColor: 'divider',
        borderRadius: 1,
      }}
    >
      <Stack spacing={2}>
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={2}
          sx={{ alignItems: { xs: 'stretch', sm: 'flex-start' } }}
        >
          <TextField
            {...register(`requirements.${index}.label`)}
            id={labelId}
            label={hr.applications.requirements.label}
            placeholder={hr.applications.requirements.labelPlaceholder}
            disabled={disabled}
            error={Boolean(labelError)}
            helperText={labelError}
            slotProps={{
              htmlInput: {
                maxLength: 200,
                'aria-describedby': labelError
                  ? `${labelId}-helper-text`
                  : undefined,
                'aria-invalid': Boolean(labelError),
              },
              formHelperText: {
                id: `${labelId}-helper-text`,
              },
            }}
            sx={{ flex: 2, minWidth: 0 }}
          />

          <Box sx={{ flex: 1.5, minWidth: 0 }}>
            <Controller
              control={control}
              name={`requirements.${index}.type`}
              render={({ field }) => (
                <RequirementTypeSelect
                  value={field.value}
                  onChange={field.onChange}
                  labelId={typeId}
                  error={typeError}
                  disabled={disabled}
                />
              )}
            />
          </Box>
        </Stack>
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={1}
          sx={{
            alignItems: { xs: 'stretch', sm: 'center' },
          }}
        >
          <Controller
            control={control}
            name={`requirements.${index}.maxCount`}
            render={({ field }) => (
              <CountStepper
                value={field.value}
                onChange={field.onChange}
                labelId={countId}
                incrementDisabled={incrementDisabled}
                disabled={disabled}
              />
            )}
          />

          <Controller
            control={control}
            name={`requirements.${index}.required`}
            render={({ field }) => (
              <Stack
                direction="row"
                spacing={1}
                sx={{ alignItems: 'center', minHeight: 44 }}
              >
                <Switch
                  checked={field.value}
                  onChange={(_, checked) => field.onChange(checked)}
                  disabled={disabled}
                  slotProps={{
                    input: {
                      'aria-label': hr.applications.requirements.required,
                    },
                  }}
                />
                <Typography variant="body2">
                  {field.value
                    ? hr.applications.requirements.required
                    : hr.applications.requirements.optional}
                </Typography>
              </Stack>
            )}
          />

          <Stack direction="row" spacing={0.5}>
            <IconButton
              type="button"
              aria-label={hr.applications.requirements.moveUp}
              disabled={disabled || index === 0}
              onClick={onMoveUp}
            >
              <ArrowUpwardIcon />
            </IconButton>

            <IconButton
              type="button"
              aria-label={hr.applications.requirements.moveDown}
              disabled={disabled || index === rowCount - 1}
              onClick={onMoveDown}
            >
              <ArrowDownwardIcon />
            </IconButton>

            <IconButton
              type="button"
              aria-label={hr.applications.requirements.remove}
              disabled={disabled}
              onClick={onRemove}
              sx={{ color: 'error.main' }}
            >
              <DeleteOutlineIcon />
            </IconButton>
          </Stack>
        </Stack>
      </Stack>
    </Box>
  )
}
