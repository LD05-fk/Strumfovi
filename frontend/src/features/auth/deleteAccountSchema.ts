import { z } from 'zod'

export const deleteAccountSchema = z.object({
  confirmation: z.literal('OBRISI'),
})

export type DeleteAccountFormValues = z.infer<typeof deleteAccountSchema>
