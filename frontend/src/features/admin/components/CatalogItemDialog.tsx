import { zodResolver } from '@hookform/resolvers/zod'
import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormHelperText,
  FormControlLabel,
  Switch,
  TextField,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useId } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../../../api/client'
import { useNotify } from '../../../components/state/useNotify'
import { hr } from '../../../i18n/hr'
import {
  adminCatalogQueryKey,
  useCreateCatalogItem,
  useUpdateCatalogItem,
} from '../catalogQueries'
import {
  catalogItemDefaults,
  catalogItemSchema,
  type CatalogItemFormInput,
  type CatalogItemFormOutput,
} from '../catalogSchemas'
import type { CatalogItem, CatalogKind } from '../catalogTypes'

type CatalogItemDialogProps = {
  kind: CatalogKind
  item: CatalogItem | null
  open: boolean
  onClose: () => void
}

export function CatalogItemDialog({
  kind,
  item,
  open,
  onClose,
}: CatalogItemDialogProps) {
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))
  const id = useId()
  const notify = useNotify()
  const queryClient = useQueryClient()
  const create = useCreateCatalogItem(kind)
  const update = useUpdateCatalogItem(kind)
  const mutation = item ? update : create
  const {
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<CatalogItemFormInput, unknown, CatalogItemFormOutput>({
    resolver: zodResolver(catalogItemSchema),
    defaultValues: item
      ? {
          code: item.code,
          name: item.name,
          position: String(item.position),
          active: item.active,
        }
      : catalogItemDefaults,
  })

  function close() {
    if (mutation.isPending) return
    onClose()
  }

  async function submit(values: CatalogItemFormOutput) {
    const input = {
      ...values,
      position: Number(values.position),
    }
    try {
      if (item) {
        await update.mutateAsync({ id: item.id, input })
      } else {
        await create.mutateAsync(input)
      }
      notify(hr.admin.catalogs.saved)
      onClose()
    } catch (error) {
      if (error instanceof ApiError && error.code === 'NOT_FOUND') {
        await queryClient.invalidateQueries({
          queryKey: adminCatalogQueryKey(kind),
        })
        notify(hr.admin.catalogs.notFound, 'error')
        onClose()
        return
      }
      if (error instanceof ApiError && error.code === 'VALIDATION_ERROR') {
        let mapped = false
        for (const detail of error.details) {
          if (
            detail.field === 'code' ||
            detail.field === 'name' ||
            detail.field === 'position' ||
            detail.field === 'active'
          ) {
            setError(detail.field, { type: 'server', message: detail.issue })
            mapped = true
          }
        }
        if (mapped) return
      }
      if (error instanceof ApiError && error.code === 'DUPLICATE_CODE') {
        const message = error.message || hr.admin.catalogs.duplicate
        setError('code', { type: 'server', message })
        setError('name', { type: 'server', message })
        return
      }
      notify(
        error instanceof ApiError ? error.message : hr.errors.generic,
        'error',
      )
    }
  }

  const codeError = errors.code?.message
  const nameError = errors.name?.message
  const positionError = errors.position?.message

  return (
    <Dialog
      open={open}
      onClose={close}
      fullScreen={fullScreen}
      fullWidth
      maxWidth="sm"
      aria-labelledby={`${id}-title`}
    >
      <DialogTitle id={`${id}-title`}>
        {item ? hr.admin.catalogs.editTitle : hr.admin.catalogs.addTitle}
      </DialogTitle>
      <form noValidate onSubmit={handleSubmit(submit)}>
        <DialogContent>
          {mutation.isError && !(mutation.error instanceof ApiError) && (
            <Alert severity="error" role="alert" sx={{ mb: 2 }}>
              {hr.errors.generic}
            </Alert>
          )}
          <Controller
            name="code"
            control={control}
            render={({ field }) => (
              <TextField
                {...field}
                id={`${id}-code`}
                label={hr.admin.catalogs.code}
                fullWidth
                required
                margin="normal"
                error={Boolean(codeError)}
                helperText={codeError ?? hr.admin.catalogs.codeHint}
                slotProps={{
                  htmlInput: { 'aria-describedby': `${id}-code-help` },
                  formHelperText: { id: `${id}-code-help` },
                }}
              />
            )}
          />
          <Controller
            name="name"
            control={control}
            render={({ field }) => (
              <TextField
                {...field}
                id={`${id}-name`}
                label={hr.admin.catalogs.name}
                fullWidth
                required
                margin="normal"
                error={Boolean(nameError)}
                helperText={nameError ?? hr.admin.catalogs.nameHint}
                slotProps={{
                  htmlInput: { 'aria-describedby': `${id}-name-help` },
                  formHelperText: { id: `${id}-name-help` },
                }}
              />
            )}
          />
          <Controller
            name="position"
            control={control}
            render={({ field }) => (
              <TextField
                {...field}
                id={`${id}-position`}
                label={hr.admin.catalogs.position}
                type="number"
                fullWidth
                required
                margin="normal"
                error={Boolean(positionError)}
                helperText={positionError ?? hr.admin.catalogs.positionHint}
                slotProps={{
                  htmlInput: {
                    min: 0,
                    max: 999,
                    step: 1,
                    'aria-describedby': `${id}-position-help`,
                  },
                  formHelperText: { id: `${id}-position-help` },
                }}
              />
            )}
          />
          <Controller
            name="active"
            control={control}
            render={({ field, fieldState }) => (
              <>
                <FormControlLabel
                  control={
                    <Switch
                      checked={field.value}
                      onChange={(_, checked) => field.onChange(checked)}
                      slotProps={{
                        input: {
                          'aria-label': hr.admin.catalogs.active,
                          'aria-describedby': `${id}-active-help`,
                        },
                      }}
                    />
                  }
                  label={hr.admin.catalogs.active}
                />
                <FormHelperText
                  id={`${id}-active-help`}
                  error={fieldState.invalid}
                >
                  {fieldState.error?.message ?? hr.admin.catalogs.activeHint}
                </FormHelperText>
              </>
            )}
          />
        </DialogContent>
        <DialogActions sx={{ p: 2 }}>
          <Button
            variant="outlined"
            onClick={close}
            disabled={mutation.isPending}
          >
            {hr.admin.catalogs.cancel}
          </Button>
          <Button
            type="submit"
            variant="contained"
            disabled={mutation.isPending}
            startIcon={
              mutation.isPending ? (
                <CircularProgress color="inherit" size={18} />
              ) : undefined
            }
          >
            {mutation.isPending ? hr.common.loading : hr.admin.catalogs.save}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
