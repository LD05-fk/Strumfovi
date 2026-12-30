import AddIcon from '@mui/icons-material/Add'
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutlined'
import {
  Alert,
  Box,
  Button,
  Card,
  CardMedia,
  Checkbox,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  Pagination,
  Stack,
  TextField,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useState } from 'react'
import {
  useController,
  useWatch,
  type Control,
  type FieldErrors,
  type UseFormGetValues,
  type UseFormSetValue,
} from 'react-hook-form'
import { ApiError } from '../../../api/client'
import { hr } from '../../../i18n/hr'
import { useArtistArtworks } from '../../portfolio/portfolioQueries'
import type { Artwork } from '../../portfolio/types'
import type { PublicSettings } from '../../settings/types'
import { useUploadApplicationFile } from '../applicationQueries'
import type {
  ApplicationFormValues,
  ApplicationRequirementFormValue,
  Requirement,
} from '../types'
import { FileDropzone } from './FileDropzone'

type RequirementFieldProps = {
  control: Control<ApplicationFormValues>
  setValue: UseFormSetValue<ApplicationFormValues>
  getValues: UseFormGetValues<ApplicationFormValues>
  errors: FieldErrors<ApplicationFormValues>
  requirement: Requirement
  index: number
  artistId: string
  publicSettings: PublicSettings
  initialArtworkLabels?: Record<string, string>
  isSubmitting?: boolean
  onUploadingChange?: (isUploading: boolean) => void
}

function getFieldError(field: unknown): string | undefined {
  if (!field || typeof field !== 'object') return undefined

  const record = field as Record<string, unknown>

  return typeof record.message === 'string' ? record.message : undefined
}

function getArrayFieldError(field: unknown, index: number): string | undefined {
  if (!field || typeof field !== 'object') return undefined

  const record = field as Record<string, unknown>

  return getFieldError(record[String(index)])
}

type ArtworkPickerProps = {
  open: boolean
  artistId: string
  requirement: Requirement
  selectedIds: string[]
  selectedLabels: Record<string, string>
  onConfirm: (artworkIds: string[], labels: Record<string, string>) => void
  onClose: () => void
}

function ArtworkPicker({
  open,
  artistId,
  requirement,
  selectedIds,
  selectedLabels,
  onConfirm,
  onClose,
}: ArtworkPickerProps) {
  const [page, setPage] = useState(1)
  const [draftIds, setDraftIds] = useState(selectedIds)
  const [draftLabels, setDraftLabels] = useState(selectedLabels)
  const theme = useTheme()
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'))

  const artworks = useArtistArtworks(artistId, page, 24)

  const openWithSelection = () => {
    setDraftIds(selectedIds)
    setDraftLabels(selectedLabels)
  }

  const toggleArtwork = (artwork: Artwork) => {
    const isSelected = draftIds.includes(artwork.id)

    if (isSelected) {
      setDraftIds((current) => current.filter((id) => id !== artwork.id))
      return
    }

    if (draftIds.length >= requirement.maxCount) {
      return
    }

    setDraftIds((current) => [...current, artwork.id])

    setDraftLabels((labels) => ({
      ...labels,
      [artwork.id]: artwork.title,
    }))
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      onTransitionEnter={openWithSelection}
      fullScreen={fullScreen}
      maxWidth="md"
      fullWidth
      aria-labelledby={`artwork-picker-title-${requirement.id}`}
    >
      <DialogTitle id={`artwork-picker-title-${requirement.id}`}>
        {hr.applications.apply.pickArtworks}
      </DialogTitle>

      <DialogContent>
        <Alert severity="info" sx={{ mb: 2 }}>
          {hr.applications.apply.privateArtworkHint}
        </Alert>

        {artworks.isPending && (
          <Typography color="text.secondary">
            {hr.applications.apply.loadingArtworks}
          </Typography>
        )}

        {artworks.isError && (
          <Alert severity="error" role="alert">
            {hr.applications.apply.loadArtworksError}
          </Alert>
        )}

        {artworks.data?.data && (
          <Stack spacing={1}>
            <Typography variant="body2" color="text.secondary">
              {hr.applications.apply.selectedCount(
                draftIds.length,
                requirement.maxCount,
              )}
            </Typography>

            <Box
              sx={{
                display: 'grid',
                gridTemplateColumns: {
                  xs: 'minmax(0, 1fr)',
                  sm: 'repeat(2, minmax(0, 1fr))',
                  md: 'repeat(3, minmax(0, 1fr))',
                },
                gap: 2,
              }}
            >
              {artworks.data.data
                .filter((artwork) => !artwork.hiddenByAdmin)
                .map((artwork) => {
                  const checked = draftIds.includes(artwork.id)
                  const disabled =
                    !checked && draftIds.length >= requirement.maxCount

                  return (
                    <Card key={artwork.id} variant="outlined">
                      {artwork.images[0] && (
                        <CardMedia
                          component="img"
                          image={artwork.images[0].file.url}
                          alt={
                            artwork.images[0].altText?.trim() || artwork.title
                          }
                          sx={{ aspectRatio: '4 / 3', objectFit: 'cover' }}
                        />
                      )}
                      <Box
                        component="label"
                        sx={{
                          p: 1.5,
                          display: 'flex',
                          alignItems: 'center',
                          gap: 1,
                          cursor: disabled ? 'not-allowed' : 'pointer',
                        }}
                      >
                        <Checkbox
                          checked={checked}
                          disabled={disabled}
                          onChange={() => toggleArtwork(artwork)}
                          slotProps={{
                            input: {
                              'aria-label': artwork.title,
                            },
                          }}
                        />

                        <Stack spacing={0.25} sx={{ minWidth: 0 }}>
                          <Typography sx={{ fontWeight: 600 }}>
                            {artwork.title}
                          </Typography>
                          <Typography variant="body2" color="text.secondary">
                            {artwork.year}
                            {artwork.visibility === 'PRIVATE'
                              ? ` · ${hr.applications.apply.privateArtwork}`
                              : ''}
                          </Typography>
                        </Stack>
                      </Box>
                    </Card>
                  )
                })}
            </Box>

            {artworks.data.meta.total > 24 && (
              <Box sx={{ display: 'flex', justifyContent: 'center' }}>
                <Pagination
                  count={Math.ceil(artworks.data.meta.total / 24)}
                  page={page}
                  onChange={(_, nextPage) => setPage(nextPage)}
                />
              </Box>
            )}
          </Stack>
        )}
      </DialogContent>

      <DialogActions>
        <Button type="button" variant="outlined" onClick={onClose}>
          {hr.applications.apply.cancelSelection}
        </Button>
        <Button
          type="button"
          variant="contained"
          onClick={() => onConfirm(draftIds, draftLabels)}
        >
          {hr.applications.apply.confirmSelection}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

export function RequirementField({
  control,
  setValue,
  getValues,
  errors,
  requirement,
  index,
  artistId,
  publicSettings,
  initialArtworkLabels = {},
  isSubmitting = false,
  onUploadingChange,
}: RequirementFieldProps) {
  const { field } = useController({
    control,
    name: `items.${index}`,
  })

  const watchedItem = useWatch({
    control,
    name: `items.${index}`,
  })

  const item = (watchedItem ?? field.value) as
    ApplicationRequirementFormValue | undefined
  const uploadFile = useUploadApplicationFile()
  const [uploadError, setUploadError] = useState<string>()
  const [uploadingName, setUploadingName] = useState<string>()
  const [pickerOpen, setPickerOpen] = useState(false)
  const [artworkLabels, setArtworkLabels] =
    useState<Record<string, string>>(initialArtworkLabels)

  if (!item) return null

  const itemErrors = errors.items?.[index]
  const itemError = getFieldError(itemErrors)

  const textValuesError =
    getArrayFieldError(itemErrors?.textValues, 0) ??
    getFieldError(itemErrors?.textValues)

  const urlValuesError =
    getArrayFieldError(itemErrors?.urlValues, 0) ??
    getFieldError(itemErrors?.urlValues)

  const fileIdsError = getFieldError(itemErrors?.fileIds)
  const artworkIdsError = getFieldError(itemErrors?.artworkIds)
  const itemCount =
    item.type === 'TEXT'
      ? item.textValues.filter((text) => text.trim()).length
      : item.type === 'LINK'
        ? item.urlValues.filter((url) => url.trim()).length
        : item.type === 'PORTFOLIO_WORKS'
          ? item.artworkIds.length
          : item.fileIds.length

  const setTextValues = (values: string[]) => {
    setValue(`items.${index}.textValues`, values, {
      shouldDirty: true,
      shouldValidate: true,
    })
  }

  const setUrlValues = (values: string[]) => {
    setValue(`items.${index}.urlValues`, values, {
      shouldDirty: true,
      shouldValidate: true,
    })
  }

  const setFileIds = (fileIds: ApplicationRequirementFormValue['fileIds']) => {
    setValue(`items.${index}.fileIds`, fileIds, {
      shouldDirty: true,
      shouldValidate: true,
    })
  }

  const setArtworkIds = (artworkIds: string[]) => {
    setValue(`items.${index}.artworkIds`, artworkIds, {
      shouldDirty: true,
      shouldValidate: true,
    })
  }

  const uploadFiles = async (files: File[]) => {
    setUploadError(undefined)
    onUploadingChange?.(true)

    // popis se čita iznova jer korisnik smije ukloniti datoteku dok se druga učitava
    const currentFiles = () => getValues(`items.${index}.fileIds`)

    for (const file of files) {
      if (currentFiles().length >= requirement.maxCount) break

      setUploadingName(file.name)

      try {
        const uploaded = await uploadFile.mutateAsync(file)
        setFileIds([...currentFiles(), uploaded])
      } catch (error) {
        if (error instanceof ApiError) {
          setUploadError(error.message)
        } else {
          setUploadError(hr.errors.generic)
        }
        break
      }
    }

    setUploadingName(undefined)
    onUploadingChange?.(false)
  }

  return (
    <Card
      component="section"
      aria-label={requirement.label}
      sx={{ p: { xs: 2, sm: 2.5 } }}
    >
      <Stack spacing={2}>
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={1}
          sx={{ alignItems: { xs: 'stretch', sm: 'center' } }}
        >
          <Typography component="h3" variant="h6" sx={{ flexGrow: 1 }}>
            {requirement.label}
          </Typography>

          <Chip
            label={
              requirement.required
                ? hr.applications.requirements.required
                : hr.applications.requirements.optional
            }
            color={requirement.required ? 'primary' : 'default'}
            variant={requirement.required ? 'filled' : 'outlined'}
          />

          <Typography role="status" variant="body2" color="text.secondary">
            {`${itemCount} / ${requirement.maxCount}`}
          </Typography>
        </Stack>
        {itemError && (
          <Alert severity="error" role="alert">
            {itemError}
          </Alert>
        )}

        {requirement.type === 'TEXT' && (
          <Stack spacing={1}>
            {(item.textValues.length === 0 ? [''] : item.textValues).map(
              (text, textIndex) => (
                <Stack
                  key={textIndex}
                  direction="row"
                  spacing={1}
                  sx={{ alignItems: 'flex-start' }}
                >
                  <TextField
                    fullWidth
                    multiline
                    minRows={4}
                    label={requirement.label}
                    value={text}
                    disabled={isSubmitting}
                    error={Boolean(
                      getArrayFieldError(itemErrors?.textValues, textIndex) ??
                      (textIndex === 0 ? textValuesError : undefined),
                    )}
                    helperText={
                      getArrayFieldError(itemErrors?.textValues, textIndex) ??
                      (textIndex === 0 ? textValuesError : undefined)
                    }
                    slotProps={{
                      htmlInput: {
                        maxLength: 5000,
                        'aria-label': `${requirement.label} ${textIndex + 1}`,
                      },
                    }}
                    onChange={(event) => {
                      const next = [
                        ...(item.textValues.length === 0
                          ? ['']
                          : item.textValues),
                      ]
                      next[textIndex] = event.target.value
                      setTextValues(next)
                    }}
                  />

                  {item.textValues.length > 1 && (
                    <IconButton
                      type="button"
                      aria-label={hr.applications.apply.removeText}
                      disabled={isSubmitting}
                      onClick={() =>
                        setTextValues(
                          item.textValues.filter(
                            (_, currentIndex) => currentIndex !== textIndex,
                          ),
                        )
                      }
                      sx={{ color: 'error.main' }}
                    >
                      <DeleteOutlineIcon />
                    </IconButton>
                  )}
                </Stack>
              ),
            )}

            {item.textValues.length < requirement.maxCount && (
              <Button
                type="button"
                variant="outlined"
                startIcon={<AddIcon />}
                disabled={isSubmitting}
                onClick={() =>
                  setTextValues(
                    item.textValues.length === 0
                      ? ['', '']
                      : [...item.textValues, ''],
                  )
                }
                sx={{ alignSelf: 'flex-start' }}
              >
                {hr.applications.apply.addText}
              </Button>
            )}
          </Stack>
        )}

        {requirement.type === 'LINK' && (
          <Stack spacing={1}>
            {(item.urlValues.length === 0 ? [''] : item.urlValues).map(
              (url, urlIndex) => (
                <Stack
                  key={urlIndex}
                  direction={{ xs: 'column', sm: 'row' }}
                  spacing={1}
                  sx={{ alignItems: 'flex-start' }}
                >
                  <TextField
                    fullWidth
                    type="url"
                    label={hr.applications.apply.linkLabel(urlIndex + 1)}
                    placeholder="https://example.com"
                    value={url}
                    disabled={isSubmitting}
                    error={Boolean(
                      getArrayFieldError(itemErrors?.urlValues, urlIndex) ??
                      (urlIndex === 0 ? urlValuesError : undefined),
                    )}
                    helperText={
                      getArrayFieldError(itemErrors?.urlValues, urlIndex) ??
                      (urlIndex === 0 ? urlValuesError : undefined)
                    }
                    slotProps={{
                      htmlInput: {
                        maxLength: 1024,
                        'aria-label': hr.applications.apply.linkLabel(
                          urlIndex + 1,
                        ),
                      },
                    }}
                    onChange={(event) => {
                      const next = [
                        ...(item.urlValues.length === 0
                          ? ['']
                          : item.urlValues),
                      ]
                      next[urlIndex] = event.target.value
                      setUrlValues(next)
                    }}
                  />

                  {item.urlValues.length > 1 && (
                    <IconButton
                      type="button"
                      aria-label={hr.applications.apply.removeLink}
                      disabled={isSubmitting}
                      onClick={() =>
                        setUrlValues(
                          item.urlValues.filter(
                            (_, currentIndex) => currentIndex !== urlIndex,
                          ),
                        )
                      }
                      sx={{ color: 'error.main' }}
                    >
                      <DeleteOutlineIcon />
                    </IconButton>
                  )}
                </Stack>
              ),
            )}

            {item.urlValues.length < requirement.maxCount && (
              <Button
                type="button"
                variant="outlined"
                startIcon={<AddIcon />}
                disabled={isSubmitting}
                onClick={() =>
                  setUrlValues(
                    item.urlValues.length === 0
                      ? ['', '']
                      : [...item.urlValues, ''],
                  )
                }
                sx={{ alignSelf: 'flex-start' }}
              >
                {hr.applications.apply.addLink}
              </Button>
            )}
          </Stack>
        )}

        {(requirement.type === 'IMAGES' || requirement.type === 'PDF') && (
          <Stack spacing={1}>
            <FileDropzone
              type={requirement.type}
              maxBytes={
                requirement.type === 'IMAGES'
                  ? publicSettings.applicationMaxImageBytes
                  : publicSettings.applicationMaxPdfBytes
              }
              maxCount={requirement.maxCount}
              selectedCount={item.fileIds.length}
              isUploading={uploadingName !== undefined}
              uploadingName={uploadingName}
              disabled={isSubmitting}
              onFiles={(files) => void uploadFiles(files)}
              onReject={setUploadError}
            />
            {fileIdsError && (
              <Alert severity="error" role="alert">
                {fileIdsError}
              </Alert>
            )}

            {uploadError && (
              <Alert severity="error" role="alert">
                {uploadError}
              </Alert>
            )}

            {item.fileIds.map((file) => (
              <Stack
                key={file.id}
                direction="row"
                spacing={1}
                sx={{ alignItems: 'center' }}
              >
                {requirement.type === 'IMAGES' && (
                  <Box
                    component="img"
                    src={file.url}
                    alt={file.originalName}
                    sx={{
                      width: 112,
                      aspectRatio: '4 / 3',
                      objectFit: 'cover',
                      borderRadius: 1,
                      flexShrink: 0,
                    }}
                  />
                )}

                <Box sx={{ flexGrow: 1, minWidth: 0 }}>
                  <Typography sx={{ fontWeight: 600 }} noWrap>
                    {file.originalName}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    {(file.sizeBytes / 1024 / 1024).toFixed(2)} MB
                  </Typography>
                </Box>

                <IconButton
                  type="button"
                  aria-label={hr.applications.apply.removeFile}
                  disabled={isSubmitting}
                  onClick={() =>
                    setFileIds(
                      item.fileIds.filter((current) => current.id !== file.id),
                    )
                  }
                  sx={{ color: 'error.main' }}
                >
                  <DeleteOutlineIcon />
                </IconButton>
              </Stack>
            ))}
          </Stack>
        )}

        {requirement.type === 'PORTFOLIO_WORKS' && (
          <Stack spacing={1}>
            <Button
              type="button"
              variant="outlined"
              disabled={
                isSubmitting || item.artworkIds.length >= requirement.maxCount
              }
              onClick={() => setPickerOpen(true)}
              sx={{ alignSelf: 'flex-start' }}
            >
              {hr.applications.apply.pickArtworks}
            </Button>

            {item.artworkIds.map((artworkId) => (
              <Chip
                key={artworkId}
                label={
                  artworkLabels[artworkId] ??
                  hr.applications.apply.loadingArtwork
                }
                sx={{ alignSelf: 'flex-start' }}
                onDelete={
                  isSubmitting
                    ? undefined
                    : () => {
                        setArtworkIds(
                          item.artworkIds.filter(
                            (currentId) => currentId !== artworkId,
                          ),
                        )

                        setArtworkLabels((labels) => {
                          const next = { ...labels }
                          delete next[artworkId]
                          return next
                        })
                      }
                }
              />
            ))}
            {artworkIdsError && (
              <Alert severity="error" role="alert">
                {artworkIdsError}
              </Alert>
            )}

            <ArtworkPicker
              open={pickerOpen}
              artistId={artistId}
              requirement={requirement}
              selectedIds={item.artworkIds}
              selectedLabels={artworkLabels}
              onClose={() => setPickerOpen(false)}
              onConfirm={(artworkIds, labels) => {
                setArtworkIds(artworkIds)
                setArtworkLabels(labels)
                setPickerOpen(false)
              }}
            />
          </Stack>
        )}
      </Stack>
    </Card>
  )
}
