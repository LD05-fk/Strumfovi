import { z } from 'zod'
import { hr } from '../../i18n/hr'

export const catalogItemSchema = z.object({
  code: z
    .string()
    .min(2, hr.admin.catalogs.codeInvalid)
    .max(40, hr.admin.catalogs.codeInvalid)
    .regex(/^[a-z0-9-]+$/, hr.admin.catalogs.codeInvalid),
  name: z
    .string()
    .trim()
    .min(2, hr.admin.catalogs.nameInvalid)
    .max(80, hr.admin.catalogs.nameInvalid),
  position: z
    .string()
    .regex(/^\d+$/, hr.admin.catalogs.positionInvalid)
    .refine(
      (value) => Number(value) >= 0 && Number(value) <= 999,
      hr.admin.catalogs.positionInvalid,
    ),
  active: z.boolean(),
})

export type CatalogItemFormInput = z.input<typeof catalogItemSchema>
export type CatalogItemFormOutput = z.output<typeof catalogItemSchema>

export const catalogItemDefaults: CatalogItemFormInput = {
  code: '',
  name: '',
  position: '0',
  active: true,
}
