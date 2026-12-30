import { describe, expect, it } from 'vitest'
import { getNavigationItems } from './navigation'

describe('getNavigationItems', () => {
  it('prikazuje Administraciju samo administratoru i vodi na popis korisnika', () => {
    expect(
      getNavigationItems('ADMIN').find(
        ({ label }) => label === 'Administracija',
      )?.to,
    ).toBe('/admin/users')
    expect(
      getNavigationItems('ARTIST').some(
        ({ label }) => label === 'Administracija',
      ),
    ).toBe(false)
    expect(
      getNavigationItems('ORGANIZER').some(
        ({ label }) => label === 'Administracija',
      ),
    ).toBe(false)
  })

  it('prikazuje stavku „Statistika” samo organizatoru na postojećoj ruti', () => {
    expect(
      getNavigationItems('ORGANIZER').find(({ label }) => label === 'Statistika')
        ?.to,
    ).toBe('/organizer/statistics')
    expect(
      getNavigationItems('ARTIST').some(({ label }) => label === 'Statistika'),
    ).toBe(false)
    expect(
      getNavigationItems('ADMIN').some(({ label }) => label === 'Statistika'),
    ).toBe(false)
  })
})
