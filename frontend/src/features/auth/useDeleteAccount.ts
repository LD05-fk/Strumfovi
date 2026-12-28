import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { apiFetch } from '../../api/client'
import { useNotify } from '../../components/state/useNotify'
import { hr } from '../../i18n/hr'
import type { DeleteAccountFormValues } from './deleteAccountSchema'

export function useDeleteAccount() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const notify = useNotify()

  return useMutation({
    mutationFn: ({ confirmation }: DeleteAccountFormValues) =>
      apiFetch<void>('/me', {
        method: 'DELETE',
        headers: { 'X-Confirm-Delete': confirmation },
      }),
    onSuccess: () => {
      // clear() ne obavještava već prikazane komponente (zaglavlje, izbornik), pa im odjavu prvo javlja setQueryData.
      queryClient.setQueryData(['me'], null)
      queryClient.clear()
      queryClient.setQueryData(['me'], null)
      navigate('/')
      notify(hr.auth.deleteAccount.success)
    },
  })
}
