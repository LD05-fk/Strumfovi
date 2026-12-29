import {
  Box,
  Button,
  Pagination,
  Stack,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { EmptyState } from '../../../components/state/EmptyState'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { useCurrentUser } from '../../auth/useCurrentUser'
import { hr } from '../../../i18n/hr'
import { useAdminUsers } from '../adminQueries'
import {
  adminUserQuerySchema,
  hasActiveAdminFilters,
  parseAdminUsersParams,
  toAdminUsersQuery,
} from '../adminSearchParams'
import { BlockUserDialog } from '../components/BlockUserDialog'
import { ChangeRoleDialog } from '../components/ChangeRoleDialog'
import { UserCard } from '../components/UserCard'
import { UserFilters } from '../components/UserFilters'
import { UsersTable } from '../components/UsersTable'
import type { AdminUser, AdminUsersParams } from '../types'

export function UsersPage() {
  usePageTitle(hr.admin.pageTitle)

  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))
  const [searchParams, setSearchParams] = useSearchParams()
  const params = parseAdminUsersParams(searchParams)
  const activeFilters = hasActiveAdminFilters(params)
  const qValidation = adminUserQuerySchema.shape.q.safeParse(params.q)
  const queryError = qValidation.success
    ? undefined
    : qValidation.error.issues[0]?.message
  const users = useAdminUsers(params, { enabled: queryError === undefined })
  const currentUser = useCurrentUser()

  const [roleDialog, setRoleDialog] = useState<{
    user: AdminUser
    trigger: HTMLElement
  } | null>(null)
  // Korisnik ostaje zapamćen i nakon zatvaranja, da se sadržaj ne promijeni tijekom animacije.
  const [blockDialogOpen, setBlockDialogOpen] = useState(false)
  const [blockDialog, setBlockDialog] = useState<{
    user: AdminUser
    trigger: HTMLElement
  } | null>(null)

  function setParams(change: Partial<AdminUsersParams>) {
    const next: AdminUsersParams = {
      ...params,
      ...change,
      page: 'page' in change ? (change.page ?? 1) : 1,
    }
    setSearchParams(toAdminUsersQuery(next))
  }

  function openBlockDialog(user: AdminUser, trigger: HTMLElement) {
    setBlockDialog({ user, trigger })
    setBlockDialogOpen(true)
  }

  function clearFilters() {
    setSearchParams(new URLSearchParams())
  }

  const apiError =
    users.error instanceof ApiError ? users.error : undefined
  const qApiError =
    apiError?.details.find((detail) => detail.field === 'q')?.issue ??
    queryError

  function renderBody() {
    if (queryError !== undefined) {
      return null
    }

    if (users.isPending) return <LoadingState lines={6} />

    if (users.isError) {
      if (qApiError !== undefined) return null
      return (
        <ErrorState
          error={apiError}
          onRetry={() => void users.refetch()}
        />
      )
    }

    const { data, meta } = users.data

    if (data.length === 0) {
      const outOfRange = meta.total > 0
      return (
        <EmptyState
          title={
            outOfRange
              ? hr.admin.outOfRange
              : activeFilters
                ? hr.admin.emptyFiltered
                : hr.admin.empty
          }
          action={
            outOfRange ? (
              <Button variant="contained" onClick={() => setParams({ page: 1 })}>
                {hr.admin.firstPage}
              </Button>
            ) : activeFilters ? (
              <Button variant="outlined" onClick={clearFilters}>
                {hr.admin.clearFilters}
              </Button>
            ) : undefined
          }
        />
      )
    }

    return (
      <Stack spacing={3}>
        {desktop ? (
          <Box sx={{ overflowX: 'auto' }}>
            <UsersTable
              users={data}
              currentUserId={currentUser.data?.id}
              onChangeRole={(user, trigger) =>
                setRoleDialog({ user, trigger })
              }
              onBlockToggle={openBlockDialog}
            />
          </Box>
        ) : (
          <UserCard
            users={data}
            currentUserId={currentUser.data?.id}
            onChangeRole={(user, trigger) =>
              setRoleDialog({ user, trigger })
            }
            onBlockToggle={openBlockDialog}
          />
        )}

        {meta.total > meta.pageSize && (
          <Stack sx={{ alignItems: 'center' }}>
            <Pagination
              count={Math.max(1, Math.ceil(meta.total / meta.pageSize))}
              page={params.page}
              onChange={(_event, page) => setParams({ page })}
              color="primary"
              aria-label={hr.admin.pagination}
            />
          </Stack>
        )}
      </Stack>
    )
  }

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h1">
        {hr.admin.pageTitle}
      </Typography>

      <UserFilters
        params={params}
        queryError={qApiError}
        onChange={setParams}
      />

      {renderBody()}

      <ChangeRoleDialog
        key={roleDialog?.user.id ?? 'closed-role'}
        open={roleDialog !== null}
        user={roleDialog?.user ?? null}
        trigger={roleDialog?.trigger ?? null}
        onClose={() => setRoleDialog(null)}
      />
      <BlockUserDialog
        open={blockDialogOpen}
        user={blockDialog?.user ?? null}
        trigger={blockDialog?.trigger ?? null}
        onClose={() => setBlockDialogOpen(false)}
      />
    </Stack>
  )
}
