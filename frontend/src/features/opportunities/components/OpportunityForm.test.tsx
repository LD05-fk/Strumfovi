import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { OpportunityForm } from './OpportunityForm'
import type { Dayjs } from 'dayjs'
import {
  toOpportunityFormValues,
  type OpportunityDetail,
  type OpportunityStatus,
} from '../types'
import { createOpportunitySchema } from './opportunitySchema'
import { hr } from '../../../i18n/hr'

const {
  mutateAsync,
  replaceRequirementsMutateAsync,
  searchMutateAsync,
  notify,
} = vi.hoisted(() => ({
  mutateAsync: vi.fn(),
  replaceRequirementsMutateAsync: vi.fn(),
  searchMutateAsync: vi.fn(),
  notify: vi.fn(),
}))

vi.mock('../../applications/applicationQueries', () => ({
  useReplaceRequirements: () => ({
    mutateAsync: replaceRequirementsMutateAsync,
    isPending: false,
  }),
}))

vi.mock('../opportunityQueries', () => ({
  useSaveOpportunity: () => ({ mutateAsync }),
  useSearchGeocoding: () => ({
    mutateAsync: searchMutateAsync,
    isPending: false,
  }),
}))

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: () => notify,
}))

vi.mock('@mui/x-date-pickers/DateTimePicker', async () => {
  const { dayjs, OPPORTUNITY_TIME_ZONE } = await import('../../../app/dayjs')

  return {
    DateTimePicker: ({
      label,
      onChange,
    }: {
      label: string
      onChange: (value: Dayjs | null) => void
    }) => (
      <button
        type="button"
        aria-label={`Odaberi ${label}`}
        onClick={() =>
          onChange(dayjs.tz('2099-01-10 23:00', OPPORTUNITY_TIME_ZONE))
        }
      >
        {label}
      </button>
    ),
  }
})

const typeId = '00000000-0000-4000-8000-000000000001'
const artFieldId = '00000000-0000-4000-8000-000000000002'

const existingOpportunityId = '00000000-0000-4000-8000-000000000003'

/** Bez statusa prikazuje obrazac nove prilike, a sa statusom uređivanje postojeće. */
function renderForm(status?: OpportunityStatus) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })

  const router = createMemoryRouter(
    [
      {
        path: '*',
        element: (
          <OpportunityForm
            applicationMaxFiles={10}
            isCreating={status === undefined}
            opportunityId={status && existingOpportunityId}
            status={status}
            initialValues={{
              title: 'Prilika za umjetnike',
              description: 'Opis prilike.',
              typeId,
              artFieldIds: [artFieldId],
              deadline: '2099-01-10T23:00:00+01:00',
              criteria: '',
              prize: '',
              eventStart: '',
              eventEnd: '',
              location: {
                type: 'PHYSICAL',
                streetAddress: 'Ilica 1',
                city: 'Zagreb',
                postalCode: '10000',
                latitude: '45.813',
                longitude: '15.977',
                onlineUrl: '',
              },
              requirements: [],
            }}
            artFields={[
              {
                id: artFieldId,
                code: 'slikarstvo',
                name: 'Slikarstvo',
                active: true,
                position: 1,
              },
            ]}
            opportunityTypes={[
              {
                id: typeId,
                code: 'natjecaj',
                name: 'Natječaj',
                active: true,
                position: 1,
              },
            ]}
          />
        ),
      },
    ],
    { initialEntries: ['/organizer/opportunities/new'] },
  )

  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )

  return router
}

describe('OpportunityForm', () => {
  beforeEach(() => {
    mutateAsync.mockReset()
    searchMutateAsync.mockReset()
    notify.mockReset()
    replaceRequirementsMutateAsync.mockReset()
    replaceRequirementsMutateAsync.mockResolvedValue({
      data: [],
      affectedApplications: 0,
    })
  })

  it('prikazuje API 400 grešku uz polje na koje se odnosi', async () => {
    mutateAsync.mockRejectedValue(
      new ApiError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Podaci nisu ispravni.',
        details: [{ field: 'title', issue: 'Naslov je već zauzet.' }],
      }),
    )

    renderForm()

    fireEvent.click(screen.getByRole('button', { name: 'Spremi' }))

    expect(await screen.findByText('Naslov je već zauzet.')).toBeInTheDocument()
    expect(mutateAsync).toHaveBeenCalledOnce()
    expect(replaceRequirementsMutateAsync).not.toHaveBeenCalled()
    expect(notify).not.toHaveBeenCalled()
  })
  it('šalje odabrano zagrebačko vrijeme s ISO-8601 pomakom', async () => {
    mutateAsync.mockResolvedValue({
      id: '00000000-0000-4000-8000-000000000003',
      title: 'Prilika za umjetnike',
      description: 'Opis prilike.',
      type: {
        id: typeId,
        code: 'natjecaj',
        name: 'Natječaj',
      },
      artFields: [
        {
          id: artFieldId,
          code: 'slikarstvo',
          name: 'Slikarstvo',
        },
      ],
      deadline: '2099-01-10T23:00:00+01:00',
      criteria: null,
      prize: null,
      location: {
        type: 'PHYSICAL',
        streetAddress: 'Ilica 1',
        city: 'Zagreb',
        postalCode: '10000',
        latitude: 45.813,
        longitude: 15.977,
        onlineUrl: null,
      },
      eventStart: null,
      eventEnd: null,
      status: 'PREPARATION',
      archived: false,
      hiddenByAdmin: false,
      organizer: {
        id: '00000000-0000-4000-8000-000000000004',
        displayName: 'Organizator',
        organizationName: null,
      },
      publishedAt: null,
      createdAt: '2098-01-01T12:00:00+01:00',
      updatedAt: '2098-01-01T12:00:00+01:00',
      hasResults: false,
      myApplicationId: null,
    })

    renderForm()

    fireEvent.click(screen.getByRole('button', { name: 'Odaberi Rok prijave' }))
    fireEvent.click(screen.getByRole('button', { name: 'Spremi' }))

    await waitFor(() => {
      expect(mutateAsync).toHaveBeenCalledWith(
        expect.objectContaining({
          kind: 'create',
          input: expect.objectContaining({
            deadline: '2099-01-10T23:00:00+01:00',
          }),
        }),
      )
    })
  })
  it('normalizira API datume u zagrebačko vrijeme pri uređivanju', () => {
    const opportunity: OpportunityDetail = {
      id: '00000000-0000-4000-8000-000000000003',
      title: 'Prilika za umjetnike',
      description: 'Opis prilike.',
      type: {
        id: typeId,
        code: 'natjecaj',
        name: 'Natječaj',
      },
      artFields: [
        {
          id: artFieldId,
          code: 'slikarstvo',
          name: 'Slikarstvo',
        },
      ],
      deadline: '2099-01-10T22:00:00.123Z',
      criteria: null,
      prize: null,
      location: {
        type: 'PHYSICAL',
        streetAddress: 'Ilica 1',
        city: 'Zagreb',
        postalCode: '10000',
        latitude: 45.813,
        longitude: 15.977,
        onlineUrl: null,
      },
      eventStart: '2099-07-10T21:00:00.123Z',
      eventEnd: '2099-07-10T22:00:00.456Z',
      status: 'PREPARATION',
      archived: false,
      hiddenByAdmin: false,
      organizer: {
        id: '00000000-0000-4000-8000-000000000004',
        displayName: 'Organizator',
        organizationName: null,
      },
      publishedAt: null,
      createdAt: '2098-01-01T12:00:00+01:00',
      updatedAt: '2098-01-01T12:00:00+01:00',
      hasResults: false,
      myApplicationId: null,
    }

    const values = toOpportunityFormValues(opportunity, [])

    expect(values.deadline).toBe('2099-01-10T23:00:00+01:00')
    expect(values.eventStart).toBe('2099-07-10T23:00:00+02:00')
    expect(values.eventEnd).toBe('2099-07-11T00:00:00+02:00')
    expect(createOpportunitySchema(false, 10).safeParse(values).success).toBe(
      true,
    )
  })
  it('nakon neuspjelog spremanja zahtjeva vodi na uređivanje bez ponovnog stvaranja', async () => {
    const savedId = '00000000-0000-4000-8000-000000000003'
    mutateAsync.mockResolvedValue({ id: savedId })

    replaceRequirementsMutateAsync.mockRejectedValue(
      new ApiError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Zahtjevi nisu ispravni.',
        details: [
          {
            field: 'items[0].label',
            issue: 'Naziv stavke je obavezan.',
          },
        ],
      }),
    )

    const router = renderForm()

    fireEvent.change(screen.getByLabelText(hr.opportunities.form.title), {
      target: { value: 'Izmijenjena prilika' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Spremi' }))

    await waitFor(() => {
      expect(router.state.location.pathname).toBe(
        `/organizer/opportunities/${savedId}/edit`,
      )
    })

    expect(mutateAsync).toHaveBeenCalledOnce()
    expect(replaceRequirementsMutateAsync).toHaveBeenCalledOnce()
    expect(
      screen.queryByText(hr.opportunities.form.leaveTitle),
    ).not.toBeInTheDocument()
    expect(notify).toHaveBeenCalledWith(
      hr.applications.requirements.saveError,
      'error',
    )
  })

  describe('izmjena zahtjeva nakon prijava', () => {
    it.each<OpportunityStatus>(['OPEN', 'CLOSED', 'SELECTION', 'FINISHED'])(
      'upozorava prije spremanja kad je status prilike %s',
      (status) => {
        renderForm(status)

        expect(
          screen.getByText(hr.applications.requirements.changeWarning),
        ).toBeInTheDocument()
        expect(
          screen.getByRole('button', { name: 'Spremi' }),
        ).toHaveAccessibleDescription(
          hr.applications.requirements.changeWarning,
        )
      },
    )

    it.each([
      ['novu priliku', undefined],
      ['priliku u pripremi', 'PREPARATION' as const],
    ])('ne prikazuje upozorenje za %s', (_opis, status) => {
      renderForm(status)

      expect(
        screen.queryByText(hr.applications.requirements.changeWarning),
      ).not.toBeInTheDocument()
    })

    it.each([
      [0, 'Zahtjevi spremljeni.'],
      [1, 'Zahtjevi spremljeni. 1 prijava prebačena u „Potrebna dopuna”.'],
      [3, 'Zahtjevi spremljeni. 3 prijave prebačene u „Potrebna dopuna”.'],
      [5, 'Zahtjevi spremljeni. 5 prijava prebačeno u „Potrebna dopuna”.'],
      [12, 'Zahtjevi spremljeni. 12 prijava prebačeno u „Potrebna dopuna”.'],
    ])(
      'nakon spremanja s %i pogođenih prijava javlja „%s”',
      async (affectedApplications, message) => {
        mutateAsync.mockResolvedValue({
          id: existingOpportunityId,
          type: { id: typeId },
          artFields: [{ id: artFieldId }],
          location: { type: 'ONLINE' },
        })
        replaceRequirementsMutateAsync.mockResolvedValue({
          data: [],
          affectedApplications,
        })

        const router = renderForm('OPEN')
        fireEvent.click(screen.getByRole('button', { name: 'Spremi' }))

        await waitFor(() => {
          expect(notify).toHaveBeenCalledWith(message, 'success')
        })
        expect(notify).toHaveBeenCalledOnce()
        expect(router.state.location.pathname).toBe(
          `/opportunities/${existingOpportunityId}`,
        )
      },
    )

    it('kad spremanje zahtjeva ne uspije, javlja grešku i ostaje na obrascu', async () => {
      mutateAsync.mockResolvedValue({ id: existingOpportunityId })
      replaceRequirementsMutateAsync.mockRejectedValue(
        new ApiError(500, {
          code: 'INTERNAL_ERROR',
          message: 'Došlo je do greške.',
        }),
      )

      const router = renderForm('OPEN')
      const initialPath = router.state.location.pathname
      fireEvent.click(screen.getByRole('button', { name: 'Spremi' }))

      await waitFor(() => {
        expect(notify).toHaveBeenCalledWith('Došlo je do greške.', 'error')
      })
      expect(notify).toHaveBeenCalledOnce()
      expect(router.state.location.pathname).toBe(initialPath)
    })
  })
})
