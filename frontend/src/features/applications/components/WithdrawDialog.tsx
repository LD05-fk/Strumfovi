import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { hr } from '../../../i18n/hr'

type WithdrawDialogProps = {
  open: boolean
  isPending: boolean
  onCancel: () => void
  onConfirm: () => void
}

export function WithdrawDialog({
  open,
  isPending,
  onCancel,
  onConfirm,
}: WithdrawDialogProps) {
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))

  return (
    <Dialog
      open={open}
      onClose={isPending ? undefined : onCancel}
      fullScreen={fullScreen}
      aria-labelledby="withdraw-dialog-title"
      aria-describedby="withdraw-dialog-description"
      sx={{
        '& .MuiDialog-paper': {
          width: { sm: 480 },
          maxWidth: '100%',
        },
      }}
    >
      <DialogTitle id="withdraw-dialog-title">
        {hr.applications.detail.withdrawTitle}
      </DialogTitle>

      <DialogContent>
        <DialogContentText id="withdraw-dialog-description">
          {hr.applications.detail.withdrawDescription}
        </DialogContentText>
      </DialogContent>

      <DialogActions sx={{ p: 2 }}>
        <Button onClick={onCancel} disabled={isPending} autoFocus>
          {hr.common.cancel}
        </Button>

        <Button
          color="error"
          variant="contained"
          onClick={onConfirm}
          disabled={isPending}
        >
          {isPending
            ? hr.applications.detail.withdrawing
            : hr.applications.detail.withdraw}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
