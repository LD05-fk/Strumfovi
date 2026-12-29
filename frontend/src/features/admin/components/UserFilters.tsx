import {
  Box,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  TextField,
} from '@mui/material'
import { hr } from '../../../i18n/hr'
import type {
  AdminUsersParams,
  OrganizerApproval,
  UserRole,
  UserStatus,
} from '../types'

type UserFiltersProps = {
  params: AdminUsersParams
  queryError?: string
  onChange: (change: Partial<AdminUsersParams>) => void
}

export function UserFilters({
  params,
  queryError,
  onChange,
}: UserFiltersProps) {
  return (
    <Box
      component="form"
      onSubmit={(event) => event.preventDefault()}
      sx={{
        display: 'grid',
        gap: 2,
        gridTemplateColumns: {
          xs: '1fr',
          sm: 'repeat(2, minmax(0, 1fr))',
          md: 'repeat(4, minmax(0, 1fr))',
        },
      }}
    >
      <TextField
        label={hr.admin.searchLabel}
        placeholder={hr.admin.searchPlaceholder}
        value={params.q}
        onChange={(event) => onChange({ q: event.target.value })}
        error={queryError !== undefined}
        helperText={queryError}
        autoComplete="off"
        slotProps={{ htmlInput: { maxLength: 101 } }}
        fullWidth
      />

      <FormControl fullWidth>
        <InputLabel id="admin-user-role-label">{hr.admin.roleLabel}</InputLabel>
        <Select<UserRole | ''>
          labelId="admin-user-role-label"
          label={hr.admin.roleLabel}
          value={params.role ?? ''}
          onChange={(event) =>
            onChange({
              role: event.target.value === '' ? null : (event.target.value as UserRole),
            })
          }
        >
          <MenuItem value="">{hr.admin.all}</MenuItem>
          <MenuItem value="ARTIST">{hr.auth.roles.ARTIST}</MenuItem>
          <MenuItem value="ORGANIZER">{hr.auth.roles.ORGANIZER}</MenuItem>
          <MenuItem value="ADMIN">{hr.auth.roles.ADMIN}</MenuItem>
        </Select>
      </FormControl>

      <FormControl fullWidth>
        <InputLabel id="admin-user-status-label">{hr.admin.statusLabel}</InputLabel>
        <Select<UserStatus | ''>
          labelId="admin-user-status-label"
          label={hr.admin.statusLabel}
          value={params.status ?? ''}
          onChange={(event) =>
            onChange({
              status:
                event.target.value === ''
                  ? null
                  : (event.target.value as UserStatus),
            })
          }
        >
          <MenuItem value="">{hr.admin.allStatus}</MenuItem>
          <MenuItem value="INVITED">{hr.admin.statuses.INVITED}</MenuItem>
          <MenuItem value="ONBOARDING">{hr.admin.statuses.ONBOARDING}</MenuItem>
          <MenuItem value="ACTIVE">{hr.admin.statuses.ACTIVE}</MenuItem>
          <MenuItem value="BLOCKED">{hr.admin.statuses.BLOCKED}</MenuItem>
          <MenuItem value="DELETED">{hr.admin.statuses.DELETED}</MenuItem>
        </Select>
      </FormControl>

      <FormControl fullWidth>
        <InputLabel id="admin-user-approval-label">
          {hr.admin.approvalLabel}
        </InputLabel>
        <Select<OrganizerApproval | ''>
          labelId="admin-user-approval-label"
          label={hr.admin.approvalLabel}
          value={params.organizerApproval ?? ''}
          onChange={(event) =>
            onChange({
              organizerApproval:
                event.target.value === ''
                  ? null
                  : (event.target.value as OrganizerApproval),
            })
          }
        >
          <MenuItem value="">{hr.admin.allApproval}</MenuItem>
          <MenuItem value="PENDING">{hr.admin.approvals.PENDING}</MenuItem>
          <MenuItem value="APPROVED">{hr.admin.approvals.APPROVED}</MenuItem>
        </Select>
      </FormControl>
    </Box>
  )
}
