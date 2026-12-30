import type { SxProps, Theme } from '@mui/material'
import { statusChip } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import type { UserRole } from '../types'

export function roleLabel(role: UserRole | null): string {
  return role === null ? '—' : hr.auth.roles[role]
}

export function statusLabel(status: string): string {
  const labels: Record<string, string> = hr.admin.statuses
  return labels[status] ?? status
}

export function approvalLabel(approval: string | null): string {
  if (approval === 'PENDING') return hr.admin.approvals.PENDING
  if (approval === 'APPROVED') return hr.admin.approvals.APPROVED
  return '—'
}

export function roleChipSx(role: UserRole | null): SxProps<Theme> {
  const token =
    role === 'ARTIST'
      ? statusChip.FINISHED
      : role === 'ORGANIZER'
        ? statusChip.SUBMITTED
        : statusChip.PREPARATION
  return { bgcolor: token.bg, color: token.fg }
}

export function statusChipSx(status: string): SxProps<Theme> {
  const token =
    status === 'ACTIVE'
      ? statusChip.ACCEPTED
      : status === 'BLOCKED' || status === 'DELETED'
        ? statusChip.REJECTED
        : status === 'ONBOARDING' || status === 'INVITED'
          ? statusChip.UNDER_REVIEW
          : statusChip.PREPARATION
  return { bgcolor: token.bg, color: token.fg }
}

export function approvalChipSx(approval: string): SxProps<Theme> {
  const token =
    approval === 'APPROVED' ? statusChip.ACCEPTED : statusChip.UNDER_REVIEW
  return { bgcolor: token.bg, color: token.fg }
}

export function canChangeRole(status: string): boolean {
  return status === 'ACTIVE' || status === 'BLOCKED'
}

export function formatAdminDate(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return new Intl.DateTimeFormat('hr-HR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(date)
}
