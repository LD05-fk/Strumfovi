import { zodResolver } from '@hookform/resolvers/zod'
import {
  Alert,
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
import type { OpportunityDetail } from '../../opportunities/types'
import type { Requirement } from '../types'
import {
  emptyApplicationFormValues,
  toApplicationInput,
  type ApplicationFormValues,
} from '../types'
import { createApplicationSchema } from '../applicationSchema'
import { useSubmitApplication } from '../applicationQueries'
import { RequirementField } from './RequirementField'

type ApplicationFormProps = {
  opportunity: OpportunityDetail
  requirements: Requirement[]
  publicSettings: PublicSettings
  artistId: string
  onOpportunityRefresh: () => Promise<OpportunityDetail | undefined>
}

export function ApplicationForm({
  opportunity,
  requirements,
  publicSettings,
  artistId,
  onOpportunityRefresh,
}: ApplicationFormProps) {
  const [submissionAlert, setSubmissionAlert] = useState<string>()
  const [alreadyAppliedId, setAlreadyAppliedId] = useState<string>()

  const {
    control,
    setValue,
    setError,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isDirty, isSubmitting },
  } = useForm<ApplicationFormValues>({
    resolver: zodResolver(
      createApplicationSchema(requirements, publicSettings),
    ),
    defaultValues: emptyApplicationFormValues(requirements),
  })

  const submitApplication = useSubmitApplication()
  const navigate = useNavigate()
  const notify = useNotify()
  const allowNavigationRef = useRef(false)
  const blocker = useBlocker(() => isDirty && !allowNavigationRef.current)
  const formValues = watch()

  useEffect(() => {
    if (!isDirty) return

    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      event.returnValue = ''
    }

    window.addEventListener('beforeunload', handleBeforeUnload)
    return () => window.removeEventListener('beforeunload', handleBeforeUnload)
  }, [isDirty])

  const submitForm = async (values: ApplicationFormValues) => {
    setSubmissionAlert(undefined)

    try {
      const application = await submitApplication.mutateAsync({
        opportunityId: opportunity.id,
        input: toApplicationInput(values),
      })

      allowNavigationRef.current = true
      reset(values)
      notify(hr.applications.apply.submitted, 'success')
      navigate(`/applications/${application.id}`)
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        if (error.code === 'ALREADY_APPLIED') {
          const refreshed = await onOpportunityRefresh()
          if (refreshed?.myApplicationId) {
            setAlreadyAppliedId(refreshed.myApplicationId)
          }
        } else if (
          error.code === 'OPPORTUNITY_NOT_OPEN' ||
          error.code === 'DEADLINE_PASSED'
        ) {
          setSubmissionAlert(error.message)
          await onOpportunityRefresh()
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
        let mapped = false

        for (const detail of error.details) {
          const requirementLabelMatch =
            /^items\[(\d+)\]\.(textValue|urlValue|fileId|artworkId|requirementId)$/.exec(
              detail.field,
            )

          if (requirementLabelMatch) {
            const index = Number(requirementLabelMatch[1])
            const property = requirementLabelMatch[2]

            if (property === 'textValue') {
              setError(`items.${index}.textValues.0`, {
                type: 'server',
                message: detail.issue,
              })
            } else if (property === 'urlValue') {
              setError(`items.${index}.urlValues.0`, {
                type: 'server',
                message: detail.issue,
              })
            } else if (property === 'fileId') {
              setError(`items.${index}.fileIds`, {
                type: 'server',
                message: detail.issue,
              })
            } else if (property === 'artworkId') {
              setError(`items.${index}.artworkIds`, {
                type: 'server',
                message: detail.issue,
              })
            } else {
              setError(`items.${index}.requirementId`, {
                type: 'server',
                message: detail.issue,
              })
            }

            mapped = true
            continue
          }

          if (detail.field.startsWith('requirements.')) {
            const requirementId = detail.field.slice('requirements.'.length)

            const index = requirements.findIndex(
              (requirement) => requirement.id === requirementId,
            )

            if (index >= 0) {
              setError(`items.${index}`, {
                type: 'server',
                message: detail.issue,
              })
              mapped = true
            }
            continue
          }

          if (detail.field === 'items') {
            setError('items', {
              type: 'server',
              message: detail.issue,
            })
            mapped = true
          }
        }

        if (mapped) return
      }

      setSubmissionAlert(
        error instanceof Error ? error.message : hr.errors.generic,
      )
    }
  }

  const busy = isSubmitting || submitApplication.isPending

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
      <Card component="form" noValidate onSubmit={handleSubmit(submitForm)}>
        <Stack spacing={2}>
          {submissionAlert && (
            <Alert severity="error" role="alert">
              {submissionAlert}
            </Alert>
          )}
          {errors.items?.message && (
            <Alert severity="error" role="alert">
              {errors.items.message}
            </Alert>
          )}

          {alreadyAppliedId ? (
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
          ) : (
            <Typography>
              {hr.applications.apply.summaryFiles(
                fileCount(formValues),
                publicSettings.applicationMaxFiles,
              )}
            </Typography>
          )}

          {requirements.map((requirement, index) => (
            <RequirementField
              key={requirement.id}
              control={control}
              setValue={setValue}
              errors={errors}
              requirement={requirement}
              index={index}
              artistId={artistId}
              publicSettings={publicSettings}
              isSubmitting={busy}
            />
          ))}

          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
            <Button
              type="submit"
              variant="contained"
              disabled={busy || fileLimitExceeded}
            >
              {busy
                ? hr.applications.apply.submitting
                : hr.applications.apply.submitApplication}
            </Button>

            <Button
              type="button"
              variant="outlined"
              disabled={busy}
              component={RouterLink}
              to={`/opportunities/${opportunity.id}`}
            >
              {hr.applications.apply.cancel}
            </Button>
          </Stack>
        </Stack>
      </Card>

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
