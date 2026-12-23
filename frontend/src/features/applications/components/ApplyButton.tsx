import { Button, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router'
import { dayjs } from '../../../app/dayjs'
import { GoogleSignInButton } from '../../../components/GoogleSignInButton'
import { hr } from '../../../i18n/hr'
import type { UserRole } from '../../../components/layout/navigation'

type ApplyButtonProps = {
  opportunityId: string
  status: 'PREPARATION' | 'OPEN' | 'CLOSED' | 'SELECTION' | 'FINISHED'
  archived: boolean
  deadline: string
  myApplicationId: string | null
  role: UserRole | null
  fullWidth?: boolean
}

export function ApplyButton({
  opportunityId,
  status,
  archived,
  deadline,
  myApplicationId,
  role,
  fullWidth = true,
}: ApplyButtonProps) {
  if (role === null) {
    return <GoogleSignInButton />
  }

  if (role !== 'ARTIST') {
    return null
  }

  if (myApplicationId) {
    return (
      <Stack spacing={1}>
        <Button
          component={RouterLink}
          to={`/applications/${myApplicationId}`}
          variant="outlined"
          fullWidth={fullWidth}
        >
          {hr.applications.apply.viewApplication}
        </Button>
      </Stack>
    )
  }

  const deadlinePassed = !dayjs(deadline).isAfter(dayjs())
  const applicationsClosed = archived || status !== 'OPEN' || deadlinePassed

  if (applicationsClosed) {
    return (
      <Stack spacing={0.5}>
        <Button variant="contained" fullWidth={fullWidth} disabled>
          {hr.applications.apply.closed}
        </Button>

        {deadlinePassed && (
          <Typography variant="caption" color="text.secondary">
            {hr.applications.apply.deadlinePassed}
          </Typography>
        )}
      </Stack>
    )
  }

  return (
    <Button
      component={RouterLink}
      to={`/opportunities/${encodeURIComponent(opportunityId)}/apply`}
      variant="contained"
      fullWidth={fullWidth}
    >
      {hr.applications.apply.submit}
    </Button>
  )
}
