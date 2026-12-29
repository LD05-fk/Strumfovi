import {
  Box,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  TextField,
} from '@mui/material'
import { useEffect, useRef, useState } from 'react'
import { hr } from '../../../i18n/hr'
import { adminUserQuerySchema } from '../adminSearchParams'
import type {
  AdminUsersParams,
  OrganizerApproval,
  UserRole,
  UserStatus,
} from '../types'

const SEARCH_DEBOUNCE_MS = 400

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
  const [draftQ, setDraftQ] = useState(params.q)
  const [urlQ, setUrlQ] = useState(params.q)
  const latestChange = useRef(onChange)
  const commitTimer = useRef<ReturnType<typeof setTimeout>>(undefined)

  // Greška iz URL-a ili API-ja vrijedi samo dok polje prikazuje istu vrijednost.
  const draftError = adminUserQuerySchema.shape.q.safeParse(draftQ).error
    ?.issues[0]?.message
  const searchError =
    draftError ?? (draftQ.trim() === params.q ? queryError : undefined)

  // Odgođeni upis uvijek koristi zadnji `onChange`, pa ne poništava druge filtre.
  useEffect(() => {
    latestChange.current = onChange
  })

  useEffect(() => () => clearTimeout(commitTimer.current), [])

  // Vanjska promjena URL-a (npr. „Očisti filtre” ili „Natrag”) prenosi se u polje.
  if (urlQ !== params.q) {
    setUrlQ(params.q)
    if (draftQ.trim() !== params.q) setDraftQ(params.q)
  }

  function handleSearchChange(value: string) {
    setDraftQ(value)
    clearTimeout(commitTimer.current)

    // Neispravna vrijednost ostaje u polju uz poruku, ali se ne šalje.
    if (!adminUserQuerySchema.shape.q.safeParse(value).success) return
    if (value.trim() === params.q) return

    commitTimer.current = setTimeout(() => {
      latestChange.current({ q: value.trim() })
    }, SEARCH_DEBOUNCE_MS)
  }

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
        value={draftQ}
        onChange={(event) => handleSearchChange(event.target.value)}
        error={searchError !== undefined}
        helperText={searchError}
        autoComplete="off"
        slotProps={{ htmlInput: { maxLength: 101 } }}
        fullWidth
      />

      <FormControl fullWidth>
        <InputLabel id="admin-user-role-label" shrink>
          {hr.admin.roleLabel}
        </InputLabel>
        <Select<UserRole | ''>
          labelId="admin-user-role-label"
          displayEmpty
          notched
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
        <InputLabel id="admin-user-status-label" shrink>
          {hr.admin.statusLabel}
        </InputLabel>
        <Select<UserStatus | ''>
          labelId="admin-user-status-label"
          displayEmpty
          notched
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
        <InputLabel id="admin-user-approval-label" shrink>
          {hr.admin.approvalLabel}
        </InputLabel>
        <Select<OrganizerApproval | ''>
          labelId="admin-user-approval-label"
          displayEmpty
          notched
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
