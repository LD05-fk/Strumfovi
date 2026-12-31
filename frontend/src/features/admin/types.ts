import type { UserRole } from '../../components/layout/navigation'

export type { UserRole }

export type UserStatus =
  | 'INVITED'
  | 'ONBOARDING'
  | 'ACTIVE'
  | 'BLOCKED'
  | 'DELETED'

export type OrganizerApproval = 'PENDING' | 'APPROVED'

export type AdminUser = {
  id: string
  displayName: string
  email: string | null
  role: UserRole | null
  status: UserStatus
  organizerApproval: OrganizerApproval | null
  organizationName: string | null
  createdAt: string
  lastLoginAt: string | null
}

export type AdminUsersPage = {
  data: AdminUser[]
  meta: {
    page: number
    pageSize: number
    total: number
  }
}

export type AdminUsersParams = {
  q: string
  role: UserRole | null
  status: UserStatus | null
  organizerApproval: OrganizerApproval | null
  page: number
}
