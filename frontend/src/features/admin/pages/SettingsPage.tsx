import { Box, Stack, Typography } from '@mui/material'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { hr } from '../../../i18n/hr'
import { useAdminSettings } from '../catalogQueries'
import { UploadLimitsForm } from '../components/UploadLimitsForm'

export function SettingsPage() {
  usePageTitle(hr.admin.settings.pageTitle)
  const settings = useAdminSettings()

  return (
    <Stack spacing={3} sx={{ alignItems: 'center' }}>
      <Typography
        component="h1"
        variant="h1"
        sx={{ textAlign: 'center', width: '100%' }}
      >
        {hr.admin.settings.pageTitle}
      </Typography>
      {settings.isPending ? (
        <LoadingState lines={5} />
      ) : settings.isError ? (
        <ErrorState
          message={
            settings.error instanceof Error
              ? settings.error.message
              : hr.admin.settings.loadError
          }
          onRetry={() => void settings.refetch()}
        />
      ) : (
        <Box sx={{ width: '100%', maxWidth: 640 }}>
          <UploadLimitsForm settings={settings.data} />
        </Box>
      )}
    </Stack>
  )
}
