import AddIcon from '@mui/icons-material/Add'
import { Alert, Box, Button, Stack, Typography } from '@mui/material'
import {
  type Control,
  type FieldErrors,
  type UseFormRegister,
  useFieldArray,
  useWatch,
} from 'react-hook-form'
import { hr } from '../../../i18n/hr'
import type { OpportunityFormValues } from '../../opportunities/types'
import { REQUIREMENT_MAX_ITEMS, type RequirementFormValue } from '../types'
import { RequirementRow } from './RequirementRow'

type RequirementsBuilderProps = {
  control: Control<OpportunityFormValues>
  register: UseFormRegister<OpportunityFormValues>
  errors: FieldErrors<OpportunityFormValues>
  applicationMaxFiles: number
  disabled?: boolean
}

export function RequirementsBuilder({
  control,
  register,
  errors,
  applicationMaxFiles,
  disabled = false,
}: RequirementsBuilderProps) {
  const { fields, append, remove, move } = useFieldArray({
    control,
    name: 'requirements',
  })

  const requirements =
    useWatch({
      control,
      name: 'requirements',
    }) ?? []

  const fileCount = requirements.reduce(
    (total, requirement) =>
      requirement.type === 'IMAGES' || requirement.type === 'PDF'
        ? total + requirement.maxCount
        : total,
    0,
  )

  const requirementsError =
    typeof errors.requirements?.message === 'string'
      ? errors.requirements.message
      : undefined

  const addRequirement = () => {
    const requirement: RequirementFormValue = {
      label: '',
      type: 'TEXT',
      maxCount: 1,
      required: true,
    }

    append(requirement)
  }

  return (
    <Stack spacing={2}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1}
        sx={{ alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Typography component="h3" variant="h6">
          {hr.applications.requirements.title}
        </Typography>

        {fields.length > 0 && (
          <Typography
            component="span"
            role="status"
            variant="body2"
            color={
              fileCount > applicationMaxFiles ? 'error.main' : 'text.secondary'
            }
            sx={{ sm: { ml: 'auto' } }}
          >
            {hr.applications.requirements.files(fileCount, applicationMaxFiles)}
          </Typography>
        )}
      </Stack>

      {requirementsError && (
        <Alert severity="error" role="alert">
          {requirementsError}
        </Alert>
      )}

      <Typography variant="body2" color="text.secondary">
        {hr.applications.requirements.help}
      </Typography>

      {fileCount >= applicationMaxFiles && fields.length > 0 && (
        <Alert severity="info" role="status">
          {hr.applications.requirements.fileLimitReached(applicationMaxFiles)}
        </Alert>
      )}

      {fileCount > applicationMaxFiles && (
        <Alert severity="error" role="alert">
          {hr.applications.requirements.fileLimitExceeded(
            fileCount,
            applicationMaxFiles,
          )}
        </Alert>
      )}

      {fields.length === 0 ? (
        <Box
          sx={{
            p: 3,
            border: 1,
            borderColor: 'divider',
            borderRadius: 1,
            textAlign: 'center',
          }}
        >
          <Typography sx={{ mb: 0.5 }}>
            {hr.applications.requirements.emptyTitle}
          </Typography>
          <Typography variant="body2" color="text.secondary">
            {hr.applications.requirements.emptyDescription}
          </Typography>
        </Box>
      ) : (
        <Stack spacing={1}>
          {fields.map((field, index) => (
            <RequirementRow
              key={field.id}
              control={control}
              register={register}
              errors={errors}
              index={index}
              row={
                requirements[index] ?? {
                  id: field.id,
                  label: '',
                  type: 'TEXT',
                  maxCount: 1,
                  required: true,
                }
              }
              rowCount={fields.length}
              fileCount={fileCount}
              applicationMaxFiles={applicationMaxFiles}
              onMoveUp={() => move(index, index - 1)}
              onMoveDown={() => move(index, index + 1)}
              onRemove={() => remove(index)}
              disabled={disabled}
            />
          ))}
        </Stack>
      )}

      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1}
        sx={{ alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Button
          type="button"
          variant="outlined"
          startIcon={<AddIcon />}
          disabled={disabled || fields.length >= REQUIREMENT_MAX_ITEMS}
          onClick={addRequirement}
          sx={{ alignSelf: 'flex-start' }}
        >
          {hr.applications.requirements.add}
        </Button>

        {fields.length >= REQUIREMENT_MAX_ITEMS && (
          <Typography role="status" variant="caption">
            {hr.applications.requirements.addLimit(
              fields.length,
              REQUIREMENT_MAX_ITEMS,
            )}
          </Typography>
        )}
      </Stack>
    </Stack>
  )
}
