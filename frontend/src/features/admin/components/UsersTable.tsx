import {
  Box,
  Button,
  Chip,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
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

type UsersTableProps = {
  users: AdminUser[]
  currentUserId: string | undefined
  onChangeRole: (user: AdminUser, trigger: HTMLElement) => void
  onBlockToggle: (user: AdminUser, trigger: HTMLElement) => void
}

export function UsersTable({
  users,
  currentUserId,
  onChangeRole,
  onBlockToggle,
}: UsersTableProps) {
  return (
    <Table
      sx={{
        minWidth: 860,
        '& .MuiTableCell-root': { borderBottomColor: 'divider' },
        '& thead th': {
          bgcolor: 'action.hover',
          color: 'text.secondary',
          fontWeight: 700,
          textTransform: 'uppercase',
          whiteSpace: 'nowrap',
        },
      }}
      aria-label={hr.admin.tableTitle}
    >
      <TableHead>
        <TableRow>
          <TableCell sx={{ width: 150 }}>{hr.admin.name}</TableCell>
          <TableCell sx={{ width: 220 }}>{hr.admin.email}</TableCell>
          <TableCell>{hr.admin.role}</TableCell>
          <TableCell>{hr.admin.status}</TableCell>
          <TableCell>{hr.admin.approval}</TableCell>
          <TableCell>{hr.admin.registered}</TableCell>
          <TableCell align="center" sx={{ width: 200 }}>
            {hr.admin.actions}
          </TableCell>
        </TableRow>
      </TableHead>
      <TableBody>
        {users.map((user) => (
          <TableRow key={user.id} hover>
            <TableCell>
              <Typography variant="body2" sx={{ fontWeight: 700 }}>
                {user.displayName}
              </Typography>
            </TableCell>
            <TableCell>{user.email ?? '—'}</TableCell>
            <TableCell>
              <Chip
                label={roleLabel(user.role)}
                size="small"
                sx={roleChipSx(user.role)}
              />
            </TableCell>
            <TableCell>
              <Chip
                label={statusLabel(user.status)}
                size="small"
                sx={statusChipSx(user.status)}
              />
            </TableCell>
            <TableCell>
              {user.organizerApproval === null ? (
                '—'
              ) : (
                <Chip
                  label={approvalLabel(user.organizerApproval)}
                  size="small"
                  sx={approvalChipSx(user.organizerApproval)}
                />
              )}
            </TableCell>
            <TableCell>{formatAdminDate(user.createdAt)}</TableCell>
            <TableCell align="center" sx={{ width: 200 }}>
              <Box
                sx={{
                  display: 'flex',
                  justifyContent: 'center',
                  alignItems: 'center',
                  gap: 0.5,
                  whiteSpace: 'nowrap',
                }}
              >
                {canChangeRole(user.status) && (
                  <Button
                    key={`role-${user.id}`}
                    size="small"
                    onClick={(event) => onChangeRole(user, event.currentTarget)}
                  >
                    {hr.admin.changeRole}
                  </Button>
                )}
                {user.id !== currentUserId &&
                  (user.status === 'ACTIVE' || user.status === 'ONBOARDING' ||
                    user.status === 'BLOCKED') && (
                    <Button
                      key={`block-${user.id}`}
                      size="small"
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
              </Box>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}
