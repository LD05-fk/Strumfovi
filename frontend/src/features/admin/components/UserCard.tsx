import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material'
import { hr } from '../../../i18n/hr'
import type { AdminUser } from '../types'
import {
  approvalLabel,
  approvalChipSx,
  canChangeRole,
  formatAdminDate,
  roleChipSx,
  roleLabel,
  statusChipSx,
  statusLabel,
} from './adminUserUi'

type UserCardProps = {
  users: AdminUser[]
  currentUserId: string | undefined
  onChangeRole: (user: AdminUser, trigger: HTMLElement) => void
  onBlockToggle: (user: AdminUser, trigger: HTMLElement) => void
}

export function UserCard({
  users,
  currentUserId,
  onChangeRole,
  onBlockToggle,
}: UserCardProps) {
  return (
    <Stack component="ul" spacing={2} sx={{ listStyle: 'none', m: 0, p: 0 }}>
      {users.map((user) => (
        <Box component="li" key={user.id}>
          <Card>
            <CardContent>
              <Typography variant="h6" sx={{ mb: 0.5 }}>
                {user.displayName}
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                {user.email ?? '—'}
              </Typography>
              <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', mb: 2 }}>
                <Chip
                  label={roleLabel(user.role)}
                  size="small"
                  sx={roleChipSx(user.role)}
                />
                <Chip
                  label={statusLabel(user.status)}
                  size="small"
                  sx={statusChipSx(user.status)}
                />
                {user.organizerApproval !== null && (
                  <Chip
                    label={approvalLabel(user.organizerApproval)}
                    size="small"
                    sx={approvalChipSx(user.organizerApproval)}
                  />
                )}
              </Stack>
              <Typography variant="caption" color="text.secondary">
                Registriran: {formatAdminDate(user.createdAt)}
              </Typography>
              <Stack direction="row" spacing={1} sx={{ mt: 2 }}>
                {canChangeRole(user.status) && (
                  <Button
                    key={`role-${user.id}`}
                    variant="text"
                    onClick={(event) =>
                      onChangeRole(user, event.currentTarget)
                    }
                  >
                    {hr.admin.changeRole}
                  </Button>
                )}
                {user.id !== currentUserId &&
                  (user.status === 'ACTIVE' ||
                    user.status === 'ONBOARDING' ||
                    user.status === 'BLOCKED') && (
                    <Button
                      key={`block-${user.id}`}
                      color={user.status === 'BLOCKED' ? 'primary' : 'error'}
                      onClick={(event) =>
                        onBlockToggle(user, event.currentTarget)
                      }
                    >
                      {user.status === 'BLOCKED'
                        ? hr.admin.unblock
                        : hr.admin.block}
                    </Button>
                  )}
              </Stack>
            </CardContent>
          </Card>
        </Box>
      ))}
    </Stack>
  )
}
