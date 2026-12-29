import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material'
import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { ApiError } from '../../../api/client'
import { dayjs, OPPORTUNITY_TIME_ZONE } from '../../../app/dayjs'
import { usePageTitle } from '../../../components/layout/usePageTitle'
import { ForbiddenPage } from '../../../components/state/ForbiddenPage'
import { NotFoundPage } from '../../../components/state/NotFoundPage'
import { ErrorState } from '../../../components/state/ErrorState'
import { LoadingState } from '../../../components/state/LoadingState'
import { useNotify } from '../../../components/state/useNotify'
import { hr } from '../../../i18n/hr'
import { useCurrentUser } from '../../auth/useCurrentUser'
import { usePublicSettings } from '../../settings/publicSettingsQueries'
import {
  applicationFormValuesFromDto,
  type ApplicationItemDto,
  type ApplicationStatus,
  type Requirement,
} from '../types'
import { useApplication, useWithdrawApplication } from '../applicationQueries'
import { ApplicationForm } from '../components/ApplicationForm'
import { ApplicationStatusChip } from '../components/ApplicationStatusChip'
import { WithdrawDialog } from '../components/WithdrawDialog'

function formatDateTime(value: string | null) {
  if (!value) return null

  return dayjs(value).tz(OPPORTUNITY_TIME_ZONE).format('DD.MM.YYYY. HH:mm')
}

function AttachmentValue({ item }: { item: ApplicationItemDto }) {
  if (item.textValue !== null) {
    return (
      <Typography sx={{ whiteSpace: 'pre-line' }}>{item.textValue}</Typography>
    )
  }

  if (item.urlValue !== null) {
    return (
      <Typography
        component="a"
        href={item.urlValue}
        target="_blank"
        rel="noopener noreferrer"
        color="primary"
      >
        {item.urlValue}
      </Typography>
    )
  }

  if (item.file !== null) {
    if (item.file.contentType.startsWith('image/')) {
      return (
        <Box
          component="img"
          src={item.file.url}
          alt={item.file.originalName}
          sx={{
            display: 'block',
            maxWidth: '100%',
            maxHeight: 360,
            borderRadius: 1,
            objectFit: 'contain',
          }}
        />
      )
    }

    if (item.file.contentType === 'application/pdf') {
      return (
        <Typography
          component="a"
          href={item.file.url}
          target="_blank"
          rel="noopener noreferrer"
          color="primary"
        >
          {hr.applications.detail.pdfLink}: {item.file.originalName}
        </Typography>
      )
    }

    return (
      <Typography
        component="a"
        href={item.file.url}
        target="_blank"
        rel="noopener noreferrer"
        color="primary"
      >
        {item.file.originalName}
      </Typography>
    )
  }

  if (item.artwork !== null) {
    const firstImage = item.artwork.images[0]

    return (
      <Stack spacing={1}>
        <Typography sx={{ fontWeight: 600 }}>{item.artwork.title}</Typography>

        {firstImage && (
          <Box
            component="img"
            src={firstImage.file.url}
            alt={firstImage.altText ?? item.artwork.title}
            sx={{
              display: 'block',
              maxWidth: '100%',
              maxHeight: 360,
              borderRadius: 1,
              objectFit: 'contain',
            }}
          />
        )}
      </Stack>
    )
  }

  return (
    <Typography color="text.secondary">
      {hr.applications.detail.unavailable}
    </Typography>
  )
}

function StatusHistory({
  history,
}: {
  history: Array<{
    fromStatus: ApplicationStatus | null
    toStatus: ApplicationStatus
    message: string | null
    changedAt: string
    bySystem: boolean
  }>
}) {
  return (
    <Stack component="ol" spacing={1} sx={{ listStyle: 'none', p: 0, m: 0 }}>
      {history.map((entry, index) => (
        <Card
          component="li"
          key={`${entry.changedAt}-${index}`}
          variant="outlined"
        >
          <CardContent sx={{ py: 1.5, '&:last-child': { pb: 1.5 } }}>
            <Stack spacing={0.5}>
              <Typography sx={{ fontWeight: 600 }}>
                {entry.fromStatus
                  ? `${hr.applicationStatus[entry.fromStatus]} → ${hr.applicationStatus[entry.toStatus]}`
                  : hr.applicationStatus[entry.toStatus]}
              </Typography>

              {entry.bySystem && (
                <Chip
                  label={hr.applications.detail.historySystem}
                  size="small"
                  variant="outlined"
                />
              )}

              {entry.message && (
                <Typography sx={{ whiteSpace: 'pre-line' }}>
                  {entry.message}
                </Typography>
              )}

              <Typography
                component="time"
                variant="caption"
                color="text.secondary"
              >
                {formatDateTime(entry.changedAt)}
              </Typography>
            </Stack>
          </CardContent>
        </Card>
      ))}
    </Stack>
  )
}

export function ApplicationDetailPage() {
  const { applicationId } = useParams()
  const application = useApplication(applicationId ?? '')
  const currentUser = useCurrentUser()
  const publicSettings = usePublicSettings()
  const withdraw = useWithdrawApplication(applicationId ?? '')
  const notify = useNotify()

  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [resubmitOpen, setResubmitOpen] = useState(false)
  const [transitionAlert, setTransitionAlert] = useState<string>()

  usePageTitle(hr.applications.detail.pageTitle)

  if (application.isPending) {
    return <LoadingState lines={6} />
  }

  if (application.isError) {
    if (
      application.error instanceof ApiError &&
      application.error.status === 403
    ) {
      return <ForbiddenPage />
    }

    if (
      application.error instanceof ApiError &&
      application.error.status === 404
    ) {
      return <NotFoundPage />
    }

    return (
      <ErrorState
        error={
          application.error instanceof ApiError ? application.error : undefined
        }
        onRetry={() => void application.refetch()}
      />
    )
  }

  if (!application.data) {
    return <ErrorState message={hr.errors.generic} />
  }
  if (currentUser.isPending || publicSettings.isPending) {
    return <LoadingState lines={5} />
  }
  if (currentUser.isError || publicSettings.isError) {
    return (
      <ErrorState
        onRetry={() => {
          void currentUser.refetch()
          void publicSettings.refetch()
        }}
      />
    )
  }

  const detail = application.data
  const submittedAt = formatDateTime(detail.submittedAt)
  const decidedAt = formatDateTime(detail.decidedAt)
  const eventStart = formatDateTime(detail.opportunity.eventStart)

  const missingRequirements = detail.requirements.filter((requirement) =>
    detail.missingRequirementIds.includes(requirement.id),
  )

  const canWithdraw =
    detail.status === 'SUBMITTED' ||
    detail.status === 'UNDER_REVIEW' ||
    detail.status === 'NEEDS_INFO'

  const handleWithdraw = async () => {
    setTransitionAlert(undefined)

    try {
      await withdraw.mutateAsync()
      setWithdrawOpen(false)
      notify(hr.applications.detail.withdrawn, 'success')
    } catch (error) {
      if (
        error instanceof ApiError &&
        error.status === 409 &&
        error.code === 'INVALID_STATUS_TRANSITION'
      ) {
        setWithdrawOpen(false)
        setTransitionAlert(hr.applications.detail.changedInBetween)
        await application.refetch()
        return
      }

      setWithdrawOpen(false)
      setTransitionAlert(
        error instanceof Error ? error.message : hr.errors.generic,
      )
    }
  }

  const handleResubmitConflict = async () => {
    await application.refetch()
  }

  return (
    <Stack spacing={2} sx={{ maxWidth: 900, mx: 'auto' }}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1}
        sx={{ alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Button
          component={RouterLink}
          to="/applications"
          variant="text"
          sx={{ alignSelf: 'flex-start', px: 0 }}
        >
          {hr.applications.detail.backToApplications}
        </Button>

        <Button
          component={RouterLink}
          to={`/opportunities/${detail.opportunity.id}`}
          variant="outlined"
          sx={{ alignSelf: 'flex-start' }}
        >
          {hr.applications.detail.backToOpportunity}
        </Button>
      </Stack>

      {transitionAlert && (
        <Alert
          severity="error"
          role="alert"
          action={
            <Button
              color="inherit"
              size="small"
              onClick={() => void application.refetch()}
            >
              {hr.common.retry}
            </Button>
          }
        >
          {transitionAlert}
        </Alert>
      )}

      <Card>
        <CardContent>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={1}
            sx={{
              justifyContent: 'space-between',
              alignItems: { xs: 'flex-start', sm: 'center' },
            }}
          >
            <Typography component="h1" variant="h2">
              {detail.opportunity.title}
            </Typography>

            <ApplicationStatusChip status={detail.status} />
          </Stack>

          {submittedAt && (
            <Typography color="text.secondary" sx={{ mt: 2 }}>
              {hr.applications.detail.submittedAt(submittedAt)}
            </Typography>
          )}

          {decidedAt && (
            <Typography color="text.secondary">
              {hr.applications.detail.decidedAt(decidedAt)}
            </Typography>
          )}

          {eventStart && (
            <Typography color="text.secondary">
              {hr.applications.detail.eventStart(eventStart)}
            </Typography>
          )}

          {detail.status === 'NEEDS_INFO' && (
            <Alert severity="warning" sx={{ mt: 2 }}>
              <Typography sx={{ fontWeight: 700 }}>
                {hr.applications.detail.needsInfoTitle}
              </Typography>
              {detail.statusMessage && (
                <Typography sx={{ mt: 0.5, whiteSpace: 'pre-line' }}>
                  {detail.statusMessage}
                </Typography>
              )}
            </Alert>
          )}

          {detail.status === 'REJECTED' && (
            <Alert severity="error" sx={{ mt: 2 }}>
              <Typography sx={{ fontWeight: 700 }}>
                {hr.applications.detail.rejectedTitle}
              </Typography>
              {detail.statusMessage && (
                <Typography sx={{ mt: 0.5, whiteSpace: 'pre-line' }}>
                  {detail.statusMessage}
                </Typography>
              )}
            </Alert>
          )}

          {detail.statusMessage &&
            detail.status !== 'NEEDS_INFO' &&
            detail.status !== 'REJECTED' && (
              <Alert severity="info" sx={{ mt: 2 }}>
                {detail.statusMessage}
              </Alert>
            )}

          {missingRequirements.length > 0 && (
            <Box sx={{ mt: 2 }}>
              <Typography sx={{ fontWeight: 700 }}>
                {hr.applications.detail.missingRequirements}
              </Typography>
              <Box component="ul" sx={{ mt: 0.5 }}>
                {missingRequirements.map((requirement) => (
                  <li key={requirement.id}>{requirement.label}</li>
                ))}
              </Box>
            </Box>
          )}

          {detail.status === 'NEEDS_INFO' &&
            detail.requirements.some(
              (requirement) =>
                !detail.missingRequirementIds.includes(requirement.id),
            ) &&
            missingRequirements.length === 0 && (
              <Typography color="text.secondary" sx={{ mt: 1 }}>
                {hr.applications.detail.missingRequirementUnavailable}
              </Typography>
            )}
        </CardContent>
      </Card>

      <Card>
        <CardContent>
          <Typography component="h2" variant="h5" sx={{ mb: 2 }}>
            {hr.applications.detail.items}
          </Typography>

          {detail.requirements.length === 0 ? (
            <Typography color="text.secondary">
              {hr.applications.detail.emptyItems}
            </Typography>
          ) : (
            <Stack spacing={2}>
              {detail.requirements.map((requirement: Requirement) => {
                const items = detail.items.filter(
                  (item) => item.requirementId === requirement.id,
                )

                return (
                  <Card key={requirement.id} variant="outlined">
                    <CardContent>
                      <Typography sx={{ fontWeight: 700, mb: 1 }}>
                        {requirement.label}
                      </Typography>

                      {items.length === 0 ? (
                        <Typography color="text.secondary">
                          {hr.applications.detail.unavailable}
                        </Typography>
                      ) : (
                        <Stack spacing={1}>
                          {items.map((item) => (
                            <AttachmentValue key={item.id} item={item} />
                          ))}
                        </Stack>
                      )}
                    </CardContent>
                  </Card>
                )
              })}
            </Stack>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardContent>
          <Typography component="h2" variant="h5" sx={{ mb: 2 }}>
            {hr.applications.detail.history}
          </Typography>

          {detail.history.length === 0 ? (
            <Typography color="text.secondary">{hr.common.empty}</Typography>
          ) : (
            <StatusHistory history={detail.history} />
          )}
        </CardContent>
      </Card>

      {(detail.status === 'NEEDS_INFO' || canWithdraw) && (
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={1}
          sx={{ alignItems: { xs: 'stretch', sm: 'flex-start' } }}
        >
          {detail.status === 'NEEDS_INFO' && (
            <Button
              variant="contained"
              onClick={() => setResubmitOpen((open) => !open)}
            >
              {hr.applications.detail.resubmit}
            </Button>
          )}

          {canWithdraw && (
            <Button
              variant="outlined"
              color="error"
              onClick={() => setWithdrawOpen(true)}
            >
              {hr.applications.detail.withdraw}
            </Button>
          )}
        </Stack>
      )}

      {resubmitOpen &&
        detail.status === 'NEEDS_INFO' &&
        currentUser.data &&
        publicSettings.data && (
          <Card>
            <CardContent>
              <ApplicationForm
                opportunity={{ id: detail.opportunity.id }}
                requirements={detail.requirements}
                publicSettings={publicSettings.data}
                artistId={currentUser.data.id}
                mode="resubmit"
                applicationId={detail.id}
                initialValues={applicationFormValuesFromDto(detail)}
                onResubmitConflict={() => void handleResubmitConflict()}
                onResubmitSuccess={() => setResubmitOpen(false)}
              />
            </CardContent>
          </Card>
        )}

      <WithdrawDialog
        open={withdrawOpen}
        isPending={withdraw.isPending}
        onCancel={() => setWithdrawOpen(false)}
        onConfirm={() => void handleWithdraw()}
      />
    </Stack>
  )
}
