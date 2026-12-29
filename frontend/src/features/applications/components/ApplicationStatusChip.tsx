import { StatusChip } from '../../../components/state/StatusChip'
import type { ApplicationStatus } from '../types'

type ApplicationStatusChipProps = {
  status: ApplicationStatus
}

export function ApplicationStatusChip({ status }: ApplicationStatusChipProps) {
  return <StatusChip type="application" status={status} />
}
