import {
  Alert,
  Box,
  Button,
  Chip,
  Skeleton,
  Stack,
  Typography,
} from '@mui/material'
import { hr } from '../../../i18n/hr'
import { useRequirements } from '../applicationQueries'
import { RequirementTypeIcon } from './RequirementTypeIcon'

type RequirementsListProps = {
  opportunityId: string
}

export function RequirementsList({ opportunityId }: RequirementsListProps) {
  const requirements = useRequirements(opportunityId)

  if (requirements.isPending) {
    return (
      <Stack spacing={1} aria-label={hr.applications.requirements.loading}>
        <Skeleton height={56} />
        <Skeleton height={56} />
      </Stack>
    )
  }

  if (requirements.isError) {
    return (
      <Alert
        severity="error"
        action={
          <Button
            color="inherit"
            size="small"
            onClick={() => void requirements.refetch()}
          >
            {hr.common.retry}
          </Button>
        }
      >
        {hr.applications.requirements.loadError}
      </Alert>
    )
  }

  if (requirements.data.data.length === 0) {
    return (
      <Typography color="text.secondary">
        {hr.applications.requirements.emptyDetail}
      </Typography>
    )
  }

  return (
    <Box component="ul" sx={{ listStyle: 'none', m: 0, p: 0 }}>
      <Stack spacing={1}>
        {requirements.data.data.map((requirement) => (
          <Box
            component="li"
            key={requirement.id}
            sx={{
              display: 'grid',
              gridTemplateColumns: {
                xs: '1fr',
                sm: 'minmax(180px, 1fr) auto',
              },
              gap: 1,
              alignItems: 'center',
              p: 1.5,
              border: 1,
              borderColor: 'divider',
              borderRadius: 1,
            }}
          >
            <Stack spacing={0.5}>
              <Typography variant="h4" sx={{ fontWeight: 600 }}>
                {requirement.label}
              </Typography>

              <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <RequirementTypeIcon type={requirement.type} />
                <Typography
                  component="span"
                  variant="body2"
                  color="text.secondary"
                >
                  · najviše {requirement.maxCount}
                </Typography>
              </Stack>
            </Stack>

            <Chip
              label={
                requirement.required
                  ? hr.applications.requirements.required
                  : hr.applications.requirements.optional
              }
              color={requirement.required ? 'primary' : 'default'}
              variant={requirement.required ? 'filled' : 'outlined'}
              sx={{ justifySelf: { xs: 'start', sm: 'end' } }}
            />
          </Box>
        ))}
      </Stack>
    </Box>
  )
}
