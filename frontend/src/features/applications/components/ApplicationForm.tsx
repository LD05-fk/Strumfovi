import { zodResolver } from '@hookform/resolvers/zod'
import {
  Alert,
  Box,
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  Typography,
} from '@mui/material'
import { useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link as RouterLink, useBlocker, useNavigate } from 'react-router'
import { ApiError } from '../../../api/client'
import { useNotify } from '../../../components/state/useNotify'
import { hr } from '../../../i18n/hr'
import type { PublicSettings } from '../../settings/types'
import {
  emptyApplicationFormValues,
  toApplicationItemEntries,
  type ApplicationFormValues,
  type Requirement,
  type ApplicationDto,
} from '../types'
import { createApplicationSchema } from '../applicationSchema'
import {
  useResubmitApplication,
  useSubmitApplication,
} from '../applicationQueries'
import { RequirementField } from './RequirementField'
import type { OpportunityDetail } from '../../opportunities/types'

type ApplicationFormProps = {
  opportunity: {
    id: string
  }
  requirements: Requirement[]
  publicSettings: PublicSettings
  artistId: string
  onOpportunityRefresh?: () => Promise<OpportunityDetail | undefined>
  mode?: 'submit' | 'resubmit'
  applicationId?: string
  initialValues?: ApplicationFormValues
  initialArtworkLabels?: Record<string, string>
  onResubmitSuccess?: (application: ApplicationDto) => void
  onResubmitConflict?: () => void
  onCancel?: () => void
}

export function ApplicationForm({
  opportunity,
  requirements,
  publicSettings,
  artistId,
  onOpportunityRefresh,
  mode = 'submit',
  applicationId,
  initialValues,
  initialArtworkLabels,
  onResubmitSuccess,
  onResubmitConflict,
  onCancel,
}: ApplicationFormProps) {
  const [submissionAlert, setSubmissionAlert] = useState<string>()
  const [alreadyAppliedId, setAlreadyAppliedId] = useState<string>()

  const {
    control,
    setValue,
    getValues,
    setError,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isDirty, isSubmitting },
  } = useForm<ApplicationFormValues>({
    resolver: zodResolver(
      createApplicationSchema(requirements, publicSettings),
    ),
    defaultValues: initialValues ?? emptyApplicationFormValues(requirements),
  })
  const resubmitApplication = useResubmitApplication(applicationId ?? '')
  const submitApplication = useSubmitApplication()
  const navigate = useNavigate()
  const notify = useNotify()
  const allowNavigationRef = useRef(false)
  const [activeUploads, setActiveUploads] = useState(0)
  const uploading = activeUploads > 0
  const hasUnsavedChanges = isDirty || uploading
  const blocker = useBlocker(
    () => hasUnsavedChanges && !allowNavigationRef.current,
  )
  const formValues = watch()

  useEffect(() => {
    if (!hasUnsavedChanges) return

    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      event.returnValue = ''
    }

    window.addEventListener('beforeunload', handleBeforeUnload)
    return () => window.removeEventListener('beforeunload', handleBeforeUnload)
  }, [hasUnsavedChanges])

  const submitForm = async (values: ApplicationFormValues) => {
    setSubmissionAlert(undefined)
    const entries = toApplicationItemEntries(values)

    try {
      const input = {
        items: entries.map((entry) => entry.input),
      }

      const application =
        mode === 'resubmit'
          ? await resubmitApplication.mutateAsync(input)
          : await submitApplication.mutateAsync({
              opportunityId: opportunity.id,
              input,
            })

      if (mode === 'resubmit') {
        reset(values)
        notify(hr.applications.detail.resubmitted, 'success')
        onResubmitSuccess?.(application)
        return
      }

      allowNavigationRef.current = true
      reset(values)
      notify(hr.applications.apply.submitted, 'success')
      navigate(`/applications/${application.id}`)
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        if (mode === 'resubmit' && error.code === 'INVALID_STATUS_TRANSITION') {
          // stranica prikazuje poruku jer se obrazac uklanja čim stigne novi status
          if (onResubmitConflict) onResubmitConflict()
          else setSubmissionAlert(hr.applications.detail.changedInBetween)
          return
        }

        if (error.code === 'ALREADY_APPLIED') {
          const refreshed = await onOpportunityRefresh?.()
          if (refreshed?.myApplicationId) {
            setAlreadyAppliedId(refreshed.myApplicationId)
          }
        } else if (
          error.code === 'OPPORTUNITY_NOT_OPEN' ||
          error.code === 'DEADLINE_PASSED'
        ) {
          setSubmissionAlert(error.message)
          await onOpportunityRefresh?.()
        } else {
          setSubmissionAlert(error.message)
        }
        return
      }

      if (
        error instanceof ApiError &&
        error.status === 400 &&
        error.code === 'VALIDATION_ERROR'
      ) {
        let allMapped = error.details.length > 0

        for (const detail of error.details) {
          const serverError = { type: 'server', message: detail.issue }
          const itemMatch =
            /^items\[(\d+)\]\.(textValue|urlValue|fileId|artworkId|requirementId)$/.exec(
              detail.field,
            )
          const entry = itemMatch ? entries[Number(itemMatch[1])] : undefined

          if (itemMatch && entry) {
            const { requirementIndex, valueIndex } = entry

            switch (itemMatch[2]) {
              case 'textValue':
                setError(
                  `items.${requirementIndex}.textValues.${valueIndex}`,
                  serverError,
                )
                break
              case 'urlValue':
                setError(
                  `items.${requirementIndex}.urlValues.${valueIndex}`,
                  serverError,
                )
                break
              case 'fileId':
                setError(`items.${requirementIndex}.fileIds`, serverError)
                break
              case 'artworkId':
                setError(`items.${requirementIndex}.artworkIds`, serverError)
                break
              default:
                setError(`items.${requirementIndex}`, serverError)
            }
            continue
          }

          const requirementIndex = requirements.findIndex(
            (requirement) => detail.field === `requirements.${requirement.id}`,
          )

          if (requirementIndex >= 0) {
            setError(`items.${requirementIndex}`, serverError)
          } else if (detail.field === 'items') {
            setError('items', serverError)
          } else {
            allMapped = false
          }
        }

        if (allMapped) return
      }

      setSubmissionAlert(
        error instanceof Error ? error.message : hr.errors.generic,
      )
    }
  }

  const busy =
    isSubmitting || submitApplication.isPending || resubmitApplication.isPending

  const handleUploadingChange = (isUploading: boolean) =>
    setActiveUploads((count) => count + (isUploading ? 1 : -1))

  const fileCount = (formValues: ApplicationFormValues) =>
    formValues.items.reduce(
      (total, item) =>
        total +
        (item.type === 'IMAGES' || item.type === 'PDF'
          ? item.fileIds.length
          : 0),
      0,
    )
  const fileLimitExceeded =
    fileCount(formValues) > publicSettings.applicationMaxFiles

  return (
    <>
      <Box
        component="form"
        noValidate
        onSubmit={handleSubmit(submitForm)}
        sx={{
          display: 'grid',
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: '2fr 1fr' },
          gap: 2,
          alignItems: 'start',
        }}
      >
        <Stack spacing={2} sx={{ minWidth: 0 }}>
          {submissionAlert && (
            <Alert severity="error" role="alert">
              {submissionAlert}
            </Alert>
          )}

          {alreadyAppliedId && (
            <Alert
              severity="info"
              action={
                <Button
                  component={RouterLink}
                  to={`/applications/${alreadyAppliedId}`}
                  color="inherit"
                  size="small"
                >
                  {hr.applications.apply.viewApplication}
                </Button>
              }
            >
              {hr.applications.apply.alreadyApplied}
            </Alert>
          )}

          {requirements.map((requirement, index) => (
            <RequirementField
              key={requirement.id}
              control={control}
              setValue={setValue}
              getValues={getValues}
              errors={errors}
              requirement={requirement}
              index={index}
              artistId={artistId}
              initialArtworkLabels={initialArtworkLabels}
              publicSettings={publicSettings}
              isSubmitting={busy}
              onUploadingChange={handleUploadingChange}
            />
          ))}
        </Stack>

        <Card
          sx={{
            p: { xs: 2, sm: 2.5 },
            position: { md: 'sticky' },
            top: { md: 16 },
          }}
        >
          <Stack spacing={2}>
            <Typography component="h2" variant="h6">
              {hr.applications.apply.summary}
            </Typography>

            <Typography>
              {hr.applications.apply.summaryFiles(
                fileCount(formValues),
                publicSettings.applicationMaxFiles,
              )}
            </Typography>

            {(fileLimitExceeded || errors.items?.message) && (
              <Alert severity="error" role="alert">
                {fileLimitExceeded
                  ? hr.applications.requirements.validation.fileCountMax(
                      publicSettings.applicationMaxFiles,
                    )
                  : errors.items?.message}
              </Alert>
            )}

            <Button
              type="submit"
              variant="contained"
              fullWidth
              disabled={busy || uploading || fileLimitExceeded}
            >
              {busy
                ? mode === 'resubmit'
                  ? hr.applications.detail.resubmitting
                  : hr.applications.apply.submitting
                : mode === 'resubmit'
                  ? hr.applications.detail.resubmit
                  : hr.applications.apply.submitApplication}
            </Button>

            <Button
              type="button"
              variant="outlined"
              fullWidth
              disabled={busy}
              {...(onCancel
                ? { onClick: onCancel }
                : {
                    component: RouterLink,
                    to: `/opportunities/${opportunity.id}`,
                  })}
            >
              {hr.applications.apply.cancel}
            </Button>
          </Stack>
        </Card>
      </Box>

      <Dialog
        open={blocker.state === 'blocked'}
        onClose={() => blocker.reset?.()}
        aria-labelledby="application-leave-title"
        aria-describedby="application-leave-description"
      >
        <DialogTitle id="application-leave-title">
          {hr.applications.apply.leaveTitle}
        </DialogTitle>

        <DialogContent>
          <Typography id="application-leave-description">
            {hr.applications.apply.leaveDescription}
          </Typography>
        </DialogContent>

        <DialogActions>
          <Button variant="outlined" onClick={() => blocker.reset?.()}>
            {hr.applications.apply.stay}
          </Button>
          <Button
            variant="contained"
            onClick={() => {
              allowNavigationRef.current = true
              blocker.proceed?.()
            }}
          >
            {hr.applications.apply.leave}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  )
}
