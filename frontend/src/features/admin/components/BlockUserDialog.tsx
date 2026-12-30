import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useId } from 'react'
import { ApiError } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import { useNotify } from '../../../components/state/useNotify'
import {
  useBlockAdminUser,
  useUnblockAdminUser,
} from '../adminQueries'
import type { AdminUser } from '../types'

type BlockUserDialogProps = {
  open: boolean
  user: AdminUser | null
  trigger: HTMLElement | null
  onClose: () => void
}

const knownBlockErrors = new Set([
  'CANNOT_BLOCK_SELF',
  'INVALID_STATUS_TRANSITION',
])

export function BlockUserDialog({
  open,
  user,
  trigger,
  onClose,
}: BlockUserDialogProps) {
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))
  const id = useId()
  const notify = useNotify()
  const block = useBlockAdminUser()
  const unblock = useUnblockAdminUser()
  const mutation = user?.status === 'BLOCKED' ? unblock : block
  const isBlocking = user?.status !== 'BLOCKED'

  function closeAndRestoreFocus() {
    block.reset()
    unblock.reset()
    onClose()
    window.setTimeout(() => trigger?.focus(), 0)
  }

  function handleClose() {
    if (mutation.isPending) return
    closeAndRestoreFocus()
  }

  function handleSubmit() {
    if (!user) return
    mutation.mutate(user.id, {
      onSuccess: () => {
        notify(isBlocking ? hr.admin.blockSuccess : hr.admin.unblockSuccess)
        closeAndRestoreFocus()
      },
      onError: (error) => {
        if (
          error instanceof ApiError &&
          knownBlockErrors.has(error.code)
        ) {
          return
        }
        notify(error instanceof ApiError ? error.message : hr.errors.generic, 'error')
        closeAndRestoreFocus()
      },
    })
  }

  const error =
    mutation.error instanceof ApiError &&
    knownBlockErrors.has(mutation.error.code)
      ? mutation.error
      : undefined

  return (
    <Dialog
      open={open}
      onClose={handleClose}
      fullScreen={fullScreen}
      fullWidth
      maxWidth="xs"
      aria-labelledby={`${id}-title`}
      aria-describedby={`${id}-description`}
    >
      <DialogTitle id={`${id}-title`}>
        {isBlocking ? hr.admin.blockTitle : hr.admin.unblockTitle}
      </DialogTitle>
      <DialogContent>
        {error ? (
          <Alert severity="error" sx={{ mt: 1 }}>
            {error.message}
          </Alert>
        ) : (
          <>
            <Typography id={`${id}-description`} sx={{ mb: isBlocking ? 2 : 0 }}>
              {isBlocking
                ? `${user?.displayName}${user?.email ? ` (${user.email})` : ''}`
                : hr.admin.unblockDescription}
            </Typography>
            {isBlocking && (
              <Alert severity="warning">
                <strong>{hr.admin.blockDescription}</strong>
                <ul style={{ marginBottom: 0 }}>
                  {hr.admin.blockBullets.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Alert>
            )}
          </>
        )}
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        {error ? (
          <Button variant="outlined" onClick={handleClose}>
            {hr.common.close}
          </Button>
        ) : (
          <>
            <Button variant="outlined" onClick={handleClose} disabled={mutation.isPending}>
              {hr.common.cancel}
            </Button>
            <Button
              variant="contained"
              color={isBlocking ? 'error' : 'primary'}
              onClick={handleSubmit}
              disabled={mutation.isPending}
              startIcon={
                mutation.isPending ? (
                  <CircularProgress color="inherit" size={18} />
                ) : undefined
              }
            >
              {mutation.isPending
                ? hr.common.loading
                : isBlocking
                  ? hr.admin.block
                  : hr.admin.unblock}
            </Button>
          </>
        )}
      </DialogActions>
    </Dialog>
  )
}
