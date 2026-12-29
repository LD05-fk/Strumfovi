import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useId, useState } from 'react'
import { ApiError } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import { useNotify } from '../../../components/state/useNotify'
import { useChangeAdminUserRole } from '../adminQueries'
import type { AdminUser, UserRole } from '../types'

type ChangeRoleDialogProps = {
  open: boolean
  user: AdminUser | null
  trigger: HTMLElement | null
  onClose: () => void
}

const knownRoleErrors = new Set([
  'SAME_ROLE',
  'LAST_ADMIN',
  'INVALID_STATUS_TRANSITION',
])

export function ChangeRoleDialog({
  open,
  user,
  trigger,
  onClose,
}: ChangeRoleDialogProps) {
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))
  const id = useId()
  const notify = useNotify()
  const mutation = useChangeAdminUserRole()
  const [role, setRole] = useState<UserRole | ''>(user?.role ?? '')

  function closeAndRestoreFocus() {
    mutation.reset()
    onClose()
    window.setTimeout(() => trigger?.focus(), 0)
  }

  function handleClose() {
    if (mutation.isPending) return
    closeAndRestoreFocus()
  }

  function handleSubmit() {
    if (!user || role === '' || role === user.role) return
    mutation.mutate(
      { userId: user.id, role },
      {
        onSuccess: () => {
          notify(hr.admin.roleSuccess)
          closeAndRestoreFocus()
        },
        onError: (error) => {
          if (
            error instanceof ApiError &&
            knownRoleErrors.has(error.code)
          ) {
            return
          }
          notify(error instanceof ApiError ? error.message : hr.errors.generic, 'error')
          closeAndRestoreFocus()
        },
      },
    )
  }

  const error =
    mutation.error instanceof ApiError &&
    knownRoleErrors.has(mutation.error.code)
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
      <DialogTitle id={`${id}-title`}>{hr.admin.changeRoleTitle}</DialogTitle>
      <DialogContent>
        {error ? (
          <Alert severity="error" sx={{ mt: 1 }}>
            {error.message}
          </Alert>
        ) : (
          <>
            <Typography id={`${id}-description`} sx={{ mb: 2 }}>
              <strong>{hr.admin.currentRole}:</strong> {user?.displayName}{' '}
              ({user?.role === 'ARTIST'
                ? 'Umjetnik'
                : user?.role === 'ORGANIZER'
                  ? 'Organizator'
                  : 'Administrator'})
            </Typography>
            <FormControl fullWidth>
              <InputLabel id={`${id}-role-label`}>{hr.admin.newRole}</InputLabel>
              <Select<UserRole>
                labelId={`${id}-role-label`}
                label={hr.admin.newRole}
                value={role}
                onChange={(event) => setRole(event.target.value as UserRole)}
                autoFocus
                disabled={mutation.isPending}
              >
                <MenuItem value="ARTIST">Umjetnik</MenuItem>
                <MenuItem value="ORGANIZER">Organizator</MenuItem>
                <MenuItem value="ADMIN">Administrator</MenuItem>
              </Select>
            </FormControl>

            {user?.role === 'ORGANIZER' && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                <strong>{hr.admin.roleConsequencesOrganizer}</strong>
                <ul style={{ marginBottom: 0 }}>
                  {hr.admin.roleOrganizerBullets.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Alert>
            )}
            {user?.role === 'ARTIST' && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                <strong>{hr.admin.roleConsequencesArtist}</strong>
                <ul style={{ marginBottom: 0 }}>
                  {hr.admin.roleArtistBullets.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Alert>
            )}
            {user?.role !== 'ORGANIZER' && user?.role !== 'ARTIST' && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                <strong>{hr.admin.roleConsequences}</strong>
                <ul style={{ marginBottom: 0 }}>
                  {hr.admin.roleBullets.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Alert>
            )}
            {role === 'ORGANIZER' && user?.role !== 'ORGANIZER' && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                {hr.admin.roleConsequencesTargetOrganizer}
              </Alert>
            )}
            {role === 'ARTIST' && user?.role !== 'ARTIST' && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                {hr.admin.roleConsequencesTargetArtist}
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
              onClick={handleSubmit}
              disabled={role === '' || role === user?.role || mutation.isPending}
              startIcon={
                mutation.isPending ? (
                  <CircularProgress color="inherit" size={18} />
                ) : undefined
              }
            >
              {mutation.isPending ? hr.common.loading : hr.admin.changeRoleTitle}
            </Button>
          </>
        )}
      </DialogActions>
    </Dialog>
  )
}
