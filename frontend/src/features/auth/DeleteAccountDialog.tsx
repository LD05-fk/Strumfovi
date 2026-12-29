import { zodResolver } from '@hookform/resolvers/zod'
import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  TextField,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useId } from 'react'
import { useForm } from 'react-hook-form'
import { ApiError } from '../../api/client'
import { hr } from '../../i18n/hr'
import {
  deleteAccountSchema,
  type DeleteAccountFormValues,
} from './deleteAccountSchema'
import type { CurrentUser } from './types'
import { useDeleteAccount } from './useDeleteAccount'

type DeleteAccountDialogProps = {
  open: boolean
  role: CurrentUser['role']
  onClose: () => void
}

function getErrorMessage(error: Error) {
  if (!(error instanceof ApiError)) return hr.errors.generic

  return error.code === 'LAST_ADMIN'
    ? hr.auth.deleteAccount.lastAdmin
    : error.message
}

export function DeleteAccountDialog({
  open,
  role,
  onClose,
}: DeleteAccountDialogProps) {
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))
  const id = useId()
  const deleteAccount = useDeleteAccount()
  const { register, handleSubmit, reset, formState } =
    useForm<DeleteAccountFormValues>({
      resolver: zodResolver(deleteAccountSchema),
      mode: 'onChange',
    })
  const { isPending, error } = deleteAccount

  function handleClose() {
    if (isPending) return
    reset()
    deleteAccount.reset()
    onClose()
  }

  return (
    <Dialog
      open={open}
      onClose={handleClose}
      fullScreen={fullScreen}
      fullWidth
      maxWidth="xs"
      aria-labelledby={`${id}-title`}
      aria-describedby={`${id}-description`}
      slotProps={{
        paper: {
          component: 'form',
          onSubmit: handleSubmit((values) => deleteAccount.mutate(values)),
        },
      }}
    >
      <DialogTitle id={`${id}-title`}>
        {hr.auth.deleteAccount.title}
      </DialogTitle>
      <DialogContent>
        <DialogContentText id={`${id}-description`}>
          {hr.auth.deleteAccount.consequences[role ?? 'ONBOARDING']}
        </DialogContentText>
        {error && (
          <Alert severity="error" sx={{ mt: 2 }}>
            {getErrorMessage(error)}
          </Alert>
        )}
        <TextField
          {...register('confirmation')}
          label={hr.auth.deleteAccount.confirmationLabel}
          autoFocus
          fullWidth
          autoComplete="off"
          slotProps={{ htmlInput: { readOnly: isPending } }}
          sx={{ mt: 2 }}
        />
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button variant="outlined" onClick={handleClose} disabled={isPending}>
          {hr.common.cancel}
        </Button>
        <Button
          type="submit"
          color="error"
          variant="contained"
          disabled={!formState.isValid || isPending}
          aria-busy={isPending}
          startIcon={
            isPending ? (
              <CircularProgress color="inherit" size={18} />
            ) : undefined
          }
        >
          {isPending
            ? hr.auth.deleteAccount.deleting
            : hr.auth.deleteAccount.action}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
