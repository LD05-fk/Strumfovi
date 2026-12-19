import ImageOutlinedIcon from '@mui/icons-material/ImageOutlined'
import PictureAsPdfOutlinedIcon from '@mui/icons-material/PictureAsPdfOutlined'
import LinkOutlinedIcon from '@mui/icons-material/LinkOutlined'
import TextSnippetOutlinedIcon from '@mui/icons-material/TextSnippetOutlined'
import PaletteOutlinedIcon from '@mui/icons-material/PaletteOutlined'
import { Stack, Typography } from '@mui/material'
import { hr } from '../../../i18n/hr'
import type { RequirementType } from '../types'

type RequirementTypeIconProps = {
  type: RequirementType
  iconOnly?: boolean
}

export function RequirementTypeIcon({
  type,
  iconOnly = false,
}: RequirementTypeIconProps) {
  const icon = {
    IMAGES: <ImageOutlinedIcon aria-hidden />,
    PDF: <PictureAsPdfOutlinedIcon aria-hidden />,
    TEXT: <TextSnippetOutlinedIcon aria-hidden />,
    LINK: <LinkOutlinedIcon aria-hidden />,
    PORTFOLIO_WORKS: <PaletteOutlinedIcon aria-hidden />,
  }[type]

  const label = hr.applications.requirements.typeLabels[type]

  return (
    <Stack
      component="span"
      direction="row"
      spacing={1}
      sx={{ alignItems: 'center', minWidth: 0 }}
    >
      {icon}
      {!iconOnly && (
        <Typography component="span" variant="body2">
          {label}
        </Typography>
      )}
    </Stack>
  )
}
