import { zodResolver } from '@hookform/resolvers/zod'
import {
  Alert,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Stack,
  TextField,
} from '@mui/material'
import { useEffect, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { ApiError } from '../../../api/client'
import { useNotify } from '../../../components/state/useNotify'
import { hr } from '../../../i18n/hr'
import type { PublicSettings } from '../../settings/types'
import {
  refreshPublicSettings,
  useUpdateAdminSettings,
} from '../catalogQueries'
import {
  toUploadLimits,
  toUploadLimitsFormInput,
  uploadLimitsSchema,
  type UploadLimitsFormInput,
} from '../uploadLimitsSchema'
import { useQueryClient } from '@tanstack/react-query'

type UploadLimitsFormProps = {
  settings: PublicSettings
}

type LimitField = keyof UploadLimitsFormInput

const fields: {
  name: LimitField
  label: string
  hint: string
  unit: 'MB' | 'count'
}[] = [
  {
    name: 'artworkMaxImageBytes',
    label: hr.admin.settings.artworkMaxImageBytes,
    hint: hr.admin.settings.artworkMaxImageBytesHint,
    unit: 'MB',
  },
  {
    name: 'artworkMaxImages',
    label: hr.admin.settings.artworkMaxImages,
    hint: hr.admin.settings.artworkMaxImagesHint,
    unit: 'count',
  },
  {
    name: 'applicationMaxImageBytes',
    label: hr.admin.settings.applicationMaxImageBytes,
    hint: hr.admin.settings.applicationMaxImageBytesHint,
    unit: 'MB',
  },
  {
    name: 'applicationMaxPdfBytes',
    label: hr.admin.settings.applicationMaxPdfBytes,
    hint: hr.admin.settings.applicationMaxPdfBytesHint,
    unit: 'MB',
  },
  {
    name: 'applicationMaxFiles',
    label: hr.admin.settings.applicationMaxFiles,
    hint: hr.admin.settings.applicationMaxFilesHint,
    unit: 'count',
  },
]

export function UploadLimitsForm({ settings }: UploadLimitsFormProps) {
  const notify = useNotify()
  const queryClient = useQueryClient()
  const update = useUpdateAdminSettings()
  const [publicRefreshError, setPublicRefreshError] = useState<string>()
  const {
    control,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<UploadLimitsFormInput>({
    resolver: zodResolver(uploadLimitsSchema),
    defaultValues: toUploadLimitsFormInput(settings),
  })

  useEffect(() => {
    reset(toUploadLimitsFormInput(settings))
  }, [reset, settings])

  async function submit(values: UploadLimitsFormInput) {
    setPublicRefreshError(undefined)
    try {
      const saved = await update.mutateAsync(toUploadLimits(values))
      reset(toUploadLimitsFormInput(saved))
      notify(hr.admin.settings.saved)
      try {
        await refreshPublicSettings(queryClient)
      } catch (error) {
        const message =
          error instanceof ApiError
            ? `${hr.admin.settings.publicRefreshError} ${error.message}`
            : hr.admin.settings.publicRefreshError
        setPublicRefreshError(message)
      }
    } catch (error) {
      if (error instanceof ApiError && error.code === 'VALIDATION_ERROR') {
        let mapped = false
        for (const detail of error.details) {
          if (fields.some((field) => field.name === detail.field)) {
            setError(detail.field as LimitField, {
              type: 'server',
              message: detail.issue,
            })
            mapped = true
          }
        }
        if (mapped) return
      }
      notify(
        error instanceof ApiError ? error.message : hr.errors.generic,
        'error',
      )
    }
  }

  return (
    <Card sx={{ width: '100%' }}>
      <CardContent>
        <Stack
          component="form"
          noValidate
          spacing={2}
          onSubmit={handleSubmit(submit)}
        >
          {publicRefreshError && (
            <Alert severity="warning" role="alert">
              {publicRefreshError}
            </Alert>
          )}
          {update.isError && !(update.error instanceof ApiError) && (
            <Alert severity="error" role="alert">
              {hr.errors.generic}
            </Alert>
          )}
          {fields.map(({ name, label, hint, unit }) => {
            const fieldError = errors[name]?.message
            const id = `upload-limits-${name}`
            return (
              <Controller
                key={name}
                name={name}
                control={control}
                render={({ field }) => (
                  <TextField
                    {...field}
                    id={id}
                    label={label}
                    fullWidth
                    required
                    error={Boolean(fieldError)}
                    helperText={fieldError ?? hint}
                    slotProps={{
                      htmlInput: {
                        inputMode: unit === 'MB' ? 'decimal' : 'numeric',
                        'aria-describedby': `${id}-help`,
                      },
                      formHelperText: { id: `${id}-help` },
                    }}
                  />
                )}
              />
            )
          })}
          <Button
            type="submit"
            variant="contained"
            disabled={update.isPending}
            sx={{ alignSelf: { xs: 'stretch', sm: 'flex-start' }, minHeight: 44 }}
            startIcon={
              update.isPending ? (
                <CircularProgress color="inherit" size={18} />
              ) : undefined
            }
          >
            {update.isPending ? hr.common.loading : hr.admin.settings.save}
          </Button>
        </Stack>
      </CardContent>
    </Card>
  )
}
