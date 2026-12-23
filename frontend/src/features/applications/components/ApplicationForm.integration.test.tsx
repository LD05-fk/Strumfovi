import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../../api/client'
import { theme } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import type { OpportunityDetail } from '../../opportunities/types'
import type { Requirement, RequirementType } from '../types'
import { ApplicationForm } from './ApplicationForm'

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }))

vi.mock('../../../api/client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../../../api/client')>()),
  apiFetch,
}))

vi.mock('../../../components/state/useNotify', () => ({
  useNotify: () => vi.fn(),
}))

const text = hr.applications.apply
const uuid = (n: number) => `00000000-0000-4000-8000-00000000000${n}`

const requirement = (
  n: number,
  type: RequirementType,
  overrides: Partial<Requirement> = {},
): Requirement => ({
  id: uuid(n),
  label: `Stavka ${n}`,
  type,
  maxCount: 3,
  required: false,
  position: n,
  ...overrides,
})

const storedFile = (n: number, originalName: string) => ({
  id: uuid(n),
  originalName,
  contentType: 'image/png',
  sizeBytes: 1024,
  url: `/api/v1/files/${uuid(n)}`,
})

const application = { id: 'application-1', opportunity: { id: uuid(9) } }

function renderForm(requirements: Requirement[], applicationMaxFiles = 10) {
  const router = createMemoryRouter([
    {
      path: '*',
      element: (
        <ApplicationForm
          opportunity={{ id: uuid(9) } as OpportunityDetail}
          requirements={requirements}
          publicSettings={{
            artworkMaxImageBytes: 5 * 1024 * 1024,
            artworkMaxImages: 3,
            applicationMaxImageBytes: 5 * 1024 * 1024,
            applicationMaxPdfBytes: 10 * 1024 * 1024,
            applicationMaxFiles,
          }}
          artistId="artist-1"
          onOpportunityRefresh={async () => undefined}
        />
      ),
    },
  ])

  render(
    <ThemeProvider theme={theme}>
      <QueryClientProvider client={new QueryClient()}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </ThemeProvider>,
  )
}

const card = (n: number) =>
  within(screen.getByRole('region', { name: `Stavka ${n}` }))
const submitButton = () =>
  screen.getByRole('button', { name: text.submitApplication })
const type = (name: string, value: string) =>
  fireEvent.change(screen.getByRole('textbox', { name }), { target: { value } })
const chooseFiles = (...names: string[]) =>
  fireEvent.change(
    screen.getByLabelText(text.chooseFiles, { selector: 'input' }),
    {
      target: {
        files: names.map(
          (name) => new File(['x'], name, { type: 'image/png' }),
        ),
      },
    },
  )
const submittedItems = () =>
  apiFetch.mock.calls.find(([path]) => path.endsWith('/applications'))?.[1].json
    .items

const rejectWith = (...details: { field: string; issue: string }[]) =>
  apiFetch.mockRejectedValue(
    new ApiError(400, {
      code: 'VALIDATION_ERROR',
      message: 'Prijava nije ispravna.',
      details,
    }),
  )

beforeEach(() => {
  apiFetch.mockReset()
})

describe('ApplicationForm s pravim poljima', () => {
  it('grešku items[i] prikazuje uz zahtjev i redak iz kojeg je stavka poslana', async () => {
    rejectWith({ field: 'items[2].urlValue', issue: 'Neispravna poveznica.' })
    renderForm([requirement(1, 'TEXT'), requirement(2, 'LINK')])

    fireEvent.click(screen.getByRole('button', { name: text.addText }))
    type('Stavka 1 1', 'prvi')
    type('Stavka 1 2', 'drugi')
    type('Poveznica 1', 'https://example.com/moj rad')
    fireEvent.click(submitButton())

    expect(
      await card(2).findByText('Neispravna poveznica.'),
    ).toBeInTheDocument()
    expect(card(1).queryByText('Neispravna poveznica.')).toBeNull()
  })

  it('greške requirements.<id> i items prikazuje na kartici i uz pokazatelj datoteka', async () => {
    rejectWith(
      { field: `requirements.${uuid(2)}`, issue: 'Obavezno priložiti.' },
      { field: 'items', issue: 'Previše datoteka.' },
    )
    renderForm([requirement(1, 'TEXT'), requirement(2, 'LINK')])
    fireEvent.click(submitButton())

    expect(await card(2).findByText('Obavezno priložiti.')).toBeInTheDocument()
    expect(screen.getByText('Previše datoteka.')).toBeInTheDocument()
  })

  it('grešku koju ne može smjestiti prikazuje u Alertu', async () => {
    rejectWith({ field: 'items[7].textValue', issue: 'Nepoznato.' })
    renderForm([requirement(1, 'TEXT')])
    fireEvent.click(submitButton())

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Prijava nije ispravna.',
    )
  })

  it('obrisani neobavezni tekst i poveznica ne blokiraju predaju', async () => {
    apiFetch.mockResolvedValue(application)
    renderForm([requirement(1, 'TEXT'), requirement(2, 'LINK')])

    type('Stavka 1 1', 'a')
    type('Stavka 1 1', '')
    type('Poveznica 1', 'a')
    type('Poveznica 1', '')
    fireEvent.click(submitButton())

    await waitFor(() => expect(submittedItems()).toEqual([]))
  })

  it('prazna obavezna poveznica javlja da je obavezna', async () => {
    renderForm([requirement(1, 'LINK', { required: true })])
    fireEvent.click(submitButton())

    expect(
      await screen.findByText(
        hr.applications.requirements.validation.urlRequired,
      ),
    ).toBeInTheDocument()
    expect(apiFetch).not.toHaveBeenCalled()
  })

  it('tijekom učitavanja ne dopušta predaju i ne vraća uklonjenu datoteku', async () => {
    let finishUpload = () => {}
    apiFetch.mockResolvedValueOnce(storedFile(3, 'a.png'))
    apiFetch.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          finishUpload = () => resolve(storedFile(4, 'b.png'))
        }),
    )
    renderForm([requirement(1, 'IMAGES')])

    chooseFiles('a.png', 'b.png')
    expect(await screen.findByRole('img', { name: 'a.png' })).toHaveAttribute(
      'src',
      storedFile(3, 'a.png').url,
    )
    await screen.findByText(text.uploading('b.png'))
    expect(submitButton()).toBeDisabled()

    fireEvent.click(screen.getByRole('button', { name: text.removeFile }))
    finishUpload()

    expect(await screen.findByRole('img', { name: 'b.png' })).toBeVisible()
    expect(screen.queryByRole('img', { name: 'a.png' })).toBeNull()
    await waitFor(() => expect(submitButton()).toBeEnabled())
  })

  it('objašnjava zašto je predaja onemogućena kad je datoteka previše', async () => {
    apiFetch.mockResolvedValueOnce(storedFile(3, 'a.png'))
    apiFetch.mockResolvedValueOnce(storedFile(4, 'b.png'))
    renderForm([requirement(1, 'IMAGES')], 1)

    chooseFiles('a.png', 'b.png')

    expect(
      await screen.findByText(
        hr.applications.requirements.validation.fileCountMax(1),
      ),
    ).toBeInTheDocument()
    expect(submitButton()).toBeDisabled()
  })

  it('odustajanje u dijalogu djela ne mijenja odabir ni naziv djela', async () => {
    apiFetch.mockResolvedValue({
      data: [
        {
          id: uuid(5),
          title: 'Plavi horizont',
          year: 2025,
          visibility: 'PUBLIC',
          hiddenByAdmin: false,
          images: [
            { id: uuid(6), file: storedFile(6, 'plavi.png'), altText: null },
          ],
        },
      ],
      meta: { page: 1, pageSize: 24, total: 1 },
    })
    renderForm([requirement(1, 'PORTFOLIO_WORKS')])

    const openPicker = async () => {
      fireEvent.click(
        await screen.findByRole('button', { name: text.pickArtworks }),
      )
      return screen.findByRole('checkbox', { name: 'Plavi horizont' })
    }

    fireEvent.click(await openPicker())
    expect(screen.getByRole('img', { name: 'Plavi horizont' })).toBeVisible()
    fireEvent.click(screen.getByRole('button', { name: text.confirmSelection }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(card(1).getByText('Plavi horizont')).toBeInTheDocument()

    fireEvent.click(await openPicker())
    fireEvent.click(screen.getByRole('button', { name: text.cancelSelection }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(card(1).getByText('Plavi horizont')).toBeInTheDocument()
  })
})
