import { Box, Button, LinearProgress, Stack, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import { useRef, type ChangeEvent, type DragEvent } from 'react'
import { hr } from '../../../i18n/hr'
import type { RequirementType } from '../types'

type FileDropzoneProps = {
  type: Extract<RequirementType, 'IMAGES' | 'PDF'>
  maxBytes: number
  maxCount: number
  selectedCount: number
  isUploading?: boolean
  uploadingName?: string
  disabled?: boolean
  onFiles: (files: File[]) => void
  onReject: (message: string) => void
}

export function FileDropzone({
  type,
  maxBytes,
  maxCount,
  selectedCount,
  isUploading = false,
  uploadingName,
  disabled = false,
  onFiles,
  onReject,
}: FileDropzoneProps) {
  const inputRef = useRef<HTMLInputElement>(null)

  const validateAndSend = (files: File[]) => {
    if (disabled || isUploading) return

    if (selectedCount + files.length > maxCount) {
      onReject(hr.applications.apply.fileMaxCount(maxCount))
      return
    }

    for (const file of files) {
      const name = file.name.toLowerCase()
      const isImage = file.type === 'image/jpeg' || file.type === 'image/png'
      const isPdf = file.type === 'application/pdf' || name.endsWith('.pdf')

      if (
        (type === 'IMAGES' &&
          (!isImage ||
            (!name.endsWith('.jpg') &&
              !name.endsWith('.jpeg') &&
              !name.endsWith('.png')))) ||
        (type === 'PDF' && (!isPdf || !name.endsWith('.pdf')))
      ) {
        onReject(
          type === 'IMAGES'
            ? hr.applications.apply.unsupportedImage
            : hr.applications.apply.unsupportedPdf,
        )
        return
      }

      if (file.size > maxBytes) {
        onReject(
          hr.applications.apply.fileTooLarge(
            type === 'IMAGES'
              ? hr.applications.apply.image
              : hr.applications.apply.pdf,
          ),
        )
        return
      }
    }

    onFiles(files)
  }

  const handleInput = (event: ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(event.currentTarget.files ?? [])
    if (files.length > 0) validateAndSend(files)
    event.currentTarget.value = ''
  }

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault()
    validateAndSend(Array.from(event.dataTransfer.files))
  }

  const accept =
    type === 'IMAGES'
      ? '.jpg,.jpeg,.png,image/jpeg,image/png'
      : '.pdf,application/pdf'

  return (
    <Stack spacing={1}>
      <Box
        role="group"
        aria-label={hr.applications.apply.fileDropzone}
        onDragOver={(event) => event.preventDefault()}
        onDrop={handleDrop}
        sx={{
          p: 3,
          border: 1,
          borderStyle: 'dashed',
          borderColor: 'divider',
          borderRadius: 1,
          textAlign: 'center',
          bgcolor: 'background.paper',
        }}
      >
        <Typography color="text.secondary" sx={{ mb: 1 }}>
          {type === 'IMAGES'
            ? hr.applications.apply.imageHint
            : hr.applications.apply.pdfHint}
        </Typography>

        <input
          ref={inputRef}
          type="file"
          accept={accept}
          multiple={type === 'IMAGES'}
          hidden
          onChange={handleInput}
          disabled={disabled || isUploading}
          aria-label={hr.applications.apply.chooseFiles}
        />

        <Button
          type="button"
          variant="outlined"
          startIcon={<AddIcon />}
          disabled={disabled || isUploading}
          onClick={() => inputRef.current?.click()}
        >
          {hr.applications.apply.chooseFiles}
        </Button>
      </Box>

      {isUploading && (
        <Box aria-live="polite" role="status">
          <Typography variant="body2" sx={{ mb: 0.5 }}>
            {hr.applications.apply.uploading(uploadingName ?? '')}
          </Typography>
          <LinearProgress />
        </Box>
      )}
    </Stack>
  )
}
