import DeleteOutlineIcon from '@mui/icons-material/DeleteOutlineOutlined'
import EditOutlinedIcon from '@mui/icons-material/EditOutlined'
import {
  Alert,
  Box,
  Button,
  Card,
  CardActions,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  Pagination,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useEffect, useRef, useState } from 'react'
import { ApiError } from '../../../api/client'
import { EmptyState } from '../../../components/state/EmptyState'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { useNotify } from '../../../components/state/useNotify'
import { hr } from '../../../i18n/hr'
import {
  adminCatalogQueryKey,
  useDeleteCatalogItem,
  useUpdateCatalogItem,
} from '../catalogQueries'
import type { CatalogItem, CatalogItemInput, CatalogKind } from '../catalogTypes'
import { CatalogItemDialog } from './CatalogItemDialog'
import { useQueryClient } from '@tanstack/react-query'

type CatalogEditorProps = {
  kind: CatalogKind
  items: CatalogItem[]
  total: number
  page: number
  isPending: boolean
  error: unknown
  onRetry: () => void
  onPageChange: (page: number) => void
}

function CatalogItemDeleteDialog({
  kind,
  item,
  onClose,
  onDeleted,
}: {
  kind: CatalogKind
  item: CatalogItem | null
  onClose: () => void
  onDeleted: () => void
}) {
  const notify = useNotify()
  const queryClient = useQueryClient()
  const remove = useDeleteCatalogItem(kind)
  const update = useUpdateCatalogItem(kind)
  const [inUse, setInUse] = useState(false)
  const [message, setMessage] = useState<string>()
  const inUseAlertRef = useRef<HTMLDivElement>(null)
  const busy = remove.isPending || update.isPending

  useEffect(() => {
    if (inUse) inUseAlertRef.current?.focus()
  }, [inUse])

  async function deleteItem() {
    if (!item) return
    setMessage(undefined)
    setInUse(false)
    try {
      await remove.mutateAsync(item.id)
      notify(hr.admin.catalogs.deleted)
      onDeleted()
    } catch (error) {
      if (error instanceof ApiError && error.code === 'IN_USE') {
        setInUse(true)
      } else if (error instanceof ApiError && error.code === 'NOT_FOUND') {
        await queryClient.invalidateQueries({
          queryKey: adminCatalogQueryKey(kind),
        })
        notify(hr.admin.catalogs.notFound, 'error')
        onDeleted()
      } else {
        setMessage(
          error instanceof ApiError ? error.message : hr.errors.generic,
        )
      }
    }
  }

  async function deactivate() {
    if (!item) return
    try {
      const input: CatalogItemInput = {
        code: item.code,
        name: item.name,
        position: item.position,
        active: false,
      }
      await update.mutateAsync({ id: item.id, input })
      notify(hr.admin.catalogs.deactivated)
      onDeleted()
    } catch (error) {
      if (error instanceof ApiError && error.code === 'NOT_FOUND') {
        await queryClient.invalidateQueries({
          queryKey: adminCatalogQueryKey(kind),
        })
        notify(hr.admin.catalogs.notFound, 'error')
        onDeleted()
      } else {
        setMessage(
          error instanceof ApiError ? error.message : hr.errors.generic,
        )
      }
    }
  }

  return (
    <Dialog
      open={item !== null}
      onClose={() => {
        if (!busy) onClose()
      }}
      fullWidth
      maxWidth="xs"
      aria-labelledby="catalog-delete-title"
    >
      <DialogTitle id="catalog-delete-title">
        {hr.admin.catalogs.deleteTitle}
      </DialogTitle>
      <DialogContent>
        <Typography sx={{ mb: 2 }}>{item?.name}</Typography>
        {inUse && (
          <Alert
            ref={inUseAlertRef}
            severity="warning"
            role="alert"
            tabIndex={-1}
          >
            {hr.admin.catalogs.inUse}
          </Alert>
        )}
        {message && (
          <Alert severity="error" role="alert">
            {message}
          </Alert>
        )}
        {!inUse && !message && (
          <Typography color="text.secondary">
            {hr.admin.catalogs.deleteDescription}
          </Typography>
        )}
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button
          variant="outlined"
          onClick={onClose}
          disabled={busy}
          sx={{ minWidth: 44, minHeight: 44 }}
        >
          {hr.admin.catalogs.cancel}
        </Button>
        {inUse ? (
          <Button
            variant="contained"
            onClick={() => void deactivate()}
            disabled={busy}
            sx={{ minWidth: 44, minHeight: 44 }}
          >
            {busy ? hr.common.loading : hr.admin.catalogs.deactivate}
          </Button>
        ) : (
          <Button
            variant="contained"
            color="error"
            onClick={() => void deleteItem()}
            disabled={busy}
            sx={{ minWidth: 44, minHeight: 44 }}
          >
            {busy ? hr.common.loading : hr.admin.catalogs.delete}
          </Button>
        )}
      </DialogActions>
    </Dialog>
  )
}

export function CatalogEditor({
  kind,
  items,
  total,
  page,
  isPending,
  error,
  onRetry,
  onPageChange,
}: CatalogEditorProps) {
  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editItem, setEditItem] = useState<CatalogItem | null>(null)
  const [deleteItem, setDeleteItem] = useState<CatalogItem | null>(null)
  const pageSize = 20

  function openCreate() {
    setEditItem(null)
    setDialogOpen(true)
  }

  function openEdit(item: CatalogItem) {
    setEditItem(item)
    setDialogOpen(true)
  }

  function closeDelete() {
    setDeleteItem(null)
  }

  function deleteComplete() {
    const shouldGoBack = items.length === 1 && page > 1
    setDeleteItem(null)
    if (shouldGoBack) onPageChange(page - 1)
  }

  const loading = isPending && items.length === 0
  const apiError = error instanceof ApiError ? error : undefined

  return (
    <Stack spacing={2}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1}
        sx={{ alignItems: { sm: 'center' } }}
      >
        <Typography component="h2" variant="h5" sx={{ flex: 1 }}>
          {kind === 'art-fields'
            ? hr.admin.catalogs.artFields
            : hr.admin.catalogs.opportunityTypes}
        </Typography>
        <Button
          variant="contained"
          onClick={openCreate}
          sx={{ minHeight: 44, alignSelf: { xs: 'stretch', sm: 'auto' } }}
        >
          {hr.admin.catalogs.add}
        </Button>
      </Stack>

      {loading ? (
        <LoadingState lines={4} />
      ) : apiError || error ? (
        <ErrorState
          error={apiError}
          message={apiError?.message ?? hr.admin.catalogs.loadError}
          onRetry={onRetry}
        />
      ) : items.length === 0 ? (
        <EmptyState
          title={
            total > 0 ? hr.admin.catalogs.outOfRange : hr.admin.catalogs.empty
          }
          description={
            total > 0 ? undefined : hr.admin.catalogs.emptyDescription
          }
          action={
            total > 0 ? (
              <Button
                variant="outlined"
                onClick={() => onPageChange(1)}
                sx={{ minHeight: 44 }}
              >
                {hr.admin.catalogs.firstPage}
              </Button>
            ) : undefined
          }
        />
      ) : desktop ? (
        <Box sx={{ overflowX: 'auto' }}>
          <Table
            sx={{
              minWidth: 720,
              '& .MuiTableCell-root': { borderBottomColor: 'divider' },
              '& thead th': {
                bgcolor: 'action.hover',
                color: 'text.secondary',
                fontWeight: 700,
                textTransform: 'uppercase',
                whiteSpace: 'nowrap',
              },
            }}
            aria-label={hr.admin.catalogs.pageTitle}
          >
            <TableHead>
              <TableRow>
                <TableCell>{hr.admin.catalogs.code}</TableCell>
                <TableCell>{hr.admin.catalogs.name}</TableCell>
                <TableCell>{hr.admin.catalogs.active}</TableCell>
                <TableCell>{hr.admin.catalogs.position}</TableCell>
                <TableCell align="center" sx={{ width: 120 }}>
                  {hr.admin.catalogs.actions}
                </TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {items.map((item) => (
                <TableRow
                  key={item.id}
                  sx={{ color: item.active ? 'text.primary' : 'text.secondary' }}
                >
                  <TableCell component="th" scope="row">
                    <Box component="code">{item.code}</Box>
                  </TableCell>
                  <TableCell>{item.name}</TableCell>
                  <TableCell>
                    <Chip
                      size="small"
                      label={
                        item.active
                          ? hr.admin.catalogs.yes
                          : hr.admin.catalogs.no
                      }
                      color={item.active ? 'success' : 'default'}
                    />
                  </TableCell>
                  <TableCell>{item.position}</TableCell>
                  <TableCell align="center" sx={{ width: 120 }}>
                    <Stack
                      direction="row"
                      spacing={0.5}
                      sx={{ justifyContent: 'center' }}
                    >
                      <IconButton
                        aria-label={`${hr.common.edit}: ${item.name}`}
                        onClick={() => openEdit(item)}
                        sx={{ minWidth: 44, minHeight: 44, width: 44 }}
                      >
                        <EditOutlinedIcon />
                      </IconButton>
                      <IconButton
                        aria-label={`${hr.admin.catalogs.delete}: ${item.name}`}
                        onClick={() => setDeleteItem(item)}
                        color="error"
                        sx={{ minWidth: 44, minHeight: 44, width: 44 }}
                      >
                        <DeleteOutlineIcon />
                      </IconButton>
                    </Stack>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Box>
      ) : (
        <Stack spacing={1.5}>
          {items.map((item) => (
            <Card key={item.id} variant="outlined">
              <CardContent>
                <Stack spacing={0.75}>
                  <Typography variant="h6">{item.name}</Typography>
                  <Typography component="code" variant="body2">
                    {item.code}
                  </Typography>
                  <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                    <Chip
                      size="small"
                      label={
                        item.active
                          ? hr.admin.catalogs.yes
                          : hr.admin.catalogs.no
                      }
                      color={item.active ? 'success' : 'default'}
                    />
                    <Typography variant="body2">
                      {hr.admin.catalogs.position}: {item.position}
                    </Typography>
                  </Stack>
                </Stack>
              </CardContent>
              <CardActions sx={{ justifyContent: 'flex-end', px: 2, pb: 2 }}>
                <Button
                  aria-label={`${hr.common.edit}: ${item.name}`}
                  startIcon={<EditOutlinedIcon />}
                  onClick={() => openEdit(item)}
                  sx={{ minHeight: 44 }}
                >
                  {hr.common.edit}
                </Button>
                <Button
                  aria-label={`${hr.admin.catalogs.delete}: ${item.name}`}
                  color="error"
                  startIcon={<DeleteOutlineIcon />}
                  onClick={() => setDeleteItem(item)}
                  sx={{ minHeight: 44 }}
                >
                  {hr.admin.catalogs.delete}
                </Button>
              </CardActions>
            </Card>
          ))}
        </Stack>
      )}

      {!loading && !error && total > pageSize && (
        <Stack sx={{ alignItems: 'center' }}>
          <Pagination
            count={Math.ceil(total / pageSize)}
            page={page}
            onChange={(_event, nextPage) => onPageChange(nextPage)}
            color="primary"
            aria-label={hr.admin.catalogs.pagination}
          />
        </Stack>
      )}

      {dialogOpen && (
        <CatalogItemDialog
          key={`${kind}-${editItem?.id ?? 'new'}`}
          kind={kind}
          item={editItem}
          open={dialogOpen}
          onClose={() => setDialogOpen(false)}
        />
      )}
      <CatalogItemDeleteDialog
        key={deleteItem?.id ?? 'closed'}
        kind={kind}
        item={deleteItem}
        onClose={closeDelete}
        onDeleted={deleteComplete}
      />
    </Stack>
  )
}
