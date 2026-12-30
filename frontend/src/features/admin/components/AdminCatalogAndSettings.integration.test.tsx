import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch } from '../../../api/client'
import { NotifyProvider } from '../../../components/state/NotifyProvider'
import { renderWithProviders } from '../../../test/renderWithProviders'
import type { PublicSettings } from '../../settings/types'
import type { CatalogItem } from '../catalogTypes'
import { bytesToMb } from '../uploadLimitsSchema'
import { CatalogsPage } from '../pages/CatalogsPage'
import { UploadLimitsForm } from './UploadLimitsForm'

vi.mock('../../../api/client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../../../api/client')>()),
  apiFetch: vi.fn(),
}))

let catalogItem: CatalogItem
let secondCatalogItem: CatalogItem
let deleteMode: 'in-use' | 'not-found' | 'success'
let createMode: 'validation' | 'duplicate' | 'success' | 'pending'
let settingsValidationError: boolean
let resolvePendingCreate: ((item: CatalogItem) => void) | undefined
const initialSettings: PublicSettings = {
  artworkMaxImageBytes: 5 * 1024 * 1024,
  artworkMaxImages: 3,
  applicationMaxImageBytes: 5 * 1024 * 1024,
  applicationMaxPdfBytes: 10 * 1024 * 1024,
  applicationMaxFiles: 10,
}

beforeEach(() => {
  catalogItem = {
    id: 'field-1',
    code: 'keramika',
    name: 'Keramika',
    active: true,
    position: 4,
  }
  secondCatalogItem = {
    id: 'field-2',
    code: 'fotografija',
    name: 'Fotografija',
    active: true,
    position: 5,
  }
  deleteMode = 'in-use'
  createMode = 'validation'
  settingsValidationError = false
  resolvePendingCreate = undefined
  vi.mocked(apiFetch).mockImplementation(async (path, options) => {
    if (path === '/admin/art-fields?page=1&pageSize=20') {
      return {
        data: [catalogItem, secondCatalogItem],
        meta: { page: 1, pageSize: 20, total: 21 },
      }
    }
    if (path === '/admin/art-fields?page=2&pageSize=20') {
      return { data: [catalogItem], meta: { page: 2, pageSize: 20, total: 21 } }
    }
    if (path === '/admin/opportunity-types?page=1&pageSize=20') {
      return { data: [catalogItem], meta: { page: 1, pageSize: 20, total: 1 } }
    }
    if (path === '/admin/art-fields' && options?.method === 'POST') {
      if (createMode === 'pending') {
        return new Promise<CatalogItem>((resolve) => {
          resolvePendingCreate = resolve
        })
      }
      if (createMode === 'success') {
        return {
          id: 'field-new',
          ...(options.json as Omit<CatalogItem, 'id'>),
        }
      }
      if (createMode === 'duplicate') {
        throw new ApiError(409, {
          code: 'DUPLICATE_CODE',
          message: 'Šifra ili naziv već postoji.',
        })
      }
      throw new ApiError(400, {
        code: 'VALIDATION_ERROR',
        message: 'Neispravan kod.',
        details: [{ field: 'code', issue: 'Kod je zauzet.' }],
      })
    }
    if (path === '/admin/art-fields/field-1' && options?.method === 'DELETE') {
      if (deleteMode === 'not-found') {
        throw new ApiError(404, {
          code: 'NOT_FOUND',
          message: 'Stavka ne postoji.',
        })
      }
      if (deleteMode === 'in-use') {
        throw new ApiError(409, {
          code: 'IN_USE',
          message: 'Stavka se koristi.',
        })
      }
      return undefined
    }
    if (
      path === '/admin/art-fields/field-2' &&
      options?.method === 'DELETE'
    ) {
      return undefined
    }
    if (path === '/admin/art-fields/field-1' && options?.method === 'PUT') {
      catalogItem = { ...catalogItem, ...(options.json as CatalogItem) }
      return catalogItem
    }
    if (path === '/admin/settings' && options?.method === 'PUT') {
      if (settingsValidationError) {
        throw new ApiError(400, {
          code: 'VALIDATION_ERROR',
          message: 'Postavke nisu valjane.',
          details: [
            {
              field: 'artworkMaxImageBytes',
              issue: 'Server: veličina nije dopuštena.',
            },
          ],
        })
      }
      return options.json
    }
    if (path === '/settings/public') return initialSettings
    throw new Error(`Unexpected API request: ${path}`)
  })
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('CatalogsPage', () => {
  it('shows loading and then the empty catalog state', async () => {
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path === '/admin/art-fields?page=1&pageSize=20') {
        await new Promise((resolve) => setTimeout(resolve, 50))
        return { data: [], meta: { page: 1, pageSize: 20, total: 0 } }
      }
      throw new Error(`Unexpected API request: ${path}`)
    })
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )

    expect(screen.getByRole('status', { name: 'Učitavanje…' })).toHaveAttribute(
      'aria-busy',
      'true',
    )
    expect(await screen.findByText('Šifrarnik je prazan')).toBeInTheDocument()
  })

  it('shows a fetch error and retries into the empty state', async () => {
    let attempts = 0
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path === '/admin/art-fields?page=1&pageSize=20') {
        attempts += 1
        if (attempts === 1) {
          throw new ApiError(500, {
            code: 'INTERNAL_ERROR',
            message: 'Popis nije dostupan.',
          })
        }
        return { data: [], meta: { page: 1, pageSize: 20, total: 0 } }
      }
      throw new Error(`Unexpected API request: ${path}`)
    })
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()

    expect(await screen.findByText('Popis nije dostupan.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Pokušaj ponovno' }))
    expect(await screen.findByText('Šifrarnik je prazan')).toBeInTheDocument()
    expect(attempts).toBe(2)
  })

  it('falls back to art fields for an unknown tab and deactivates an in-use item', async () => {
    const { router } = renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=unknown' },
    )
    const user = userEvent.setup()

    await screen.findByText('Keramika')
    await waitFor(() =>
      expect(router.state.location.search).toBe('?tab=art-fields'),
    )
    await user.click(screen.getByRole('button', { name: 'Obriši: Keramika' }))
    await user.click(screen.getByRole('button', { name: 'Obriši' }))

    const inUseAlert = await screen.findByRole('alert')
    expect(inUseAlert).toHaveTextContent('Stavka se koristi')
    await waitFor(() => expect(inUseAlert).toHaveFocus())
    await user.click(screen.getByRole('button', { name: 'Deaktiviraj' }))

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/art-fields/field-1',
        expect.objectContaining({
          method: 'PUT',
          json: {
            code: 'keramika',
            name: 'Keramika',
            position: 4,
            active: false,
          },
        }),
      ),
    )
    expect(await screen.findByText('Stavka je deaktivirana.')).toBeInTheDocument()

    await user.click(
      screen.getByRole('button', { name: 'Obriši: Fotografija' }),
    )
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Obriši' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Odustani' }))
  })

  it('resets pagination before loading the newly selected catalog tab', async () => {
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')

    const pagination = screen.getByRole('navigation', {
      name: 'Straničenje šifrarnika',
    })
    await user.click(within(pagination).getByRole('button', { name: /2/ }))
    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/art-fields?page=2&pageSize=20',
      ),
    )

    await user.click(
      screen.getByRole('tab', { name: 'Kartica vrsta prilika' }),
    )
    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/opportunity-types?page=1&pageSize=20',
      ),
    )
    expect(apiFetch).not.toHaveBeenCalledWith(
      '/admin/opportunity-types?page=2&pageSize=20',
    )
  })

  it('maps server validation details to an accessible field error', async () => {
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    await user.click(screen.getByRole('button', { name: 'Dodaj stavku' }))
    await user.type(screen.getByRole('textbox', { name: 'Šifra' }), 'test-code')
    await user.type(screen.getByRole('textbox', { name: 'Naziv' }), 'Test naziv')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))

    const code = screen.getByRole('textbox', { name: 'Šifra' })
    expect(await screen.findByText('Kod je zauzet.')).toBeInTheDocument()
    expect(code).toHaveAttribute('aria-invalid', 'true')
    const describedBy = code.getAttribute('aria-describedby')
    expect(describedBy).toBeTruthy()
    expect(document.getElementById(describedBy ?? '')).toHaveTextContent(
      'Kod je zauzet.',
    )
    expect(screen.getByRole('dialog')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Odustani' }))
    await user.click(screen.getByRole('button', { name: 'Dodaj stavku' }))
    expect(screen.getByRole('textbox', { name: 'Šifra' })).toHaveValue('')
    expect(screen.getByRole('textbox', { name: 'Naziv' })).toHaveValue('')
    expect(screen.getByRole('spinbutton', { name: 'Poredak' })).toHaveValue(0)
    expect(screen.queryByText('Kod je zauzet.')).not.toBeInTheDocument()
  })

  it('maps DUPLICATE_CODE to the code and name fields', async () => {
    createMode = 'duplicate'
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    await user.click(screen.getByRole('button', { name: 'Dodaj stavku' }))
    await user.type(screen.getByRole('textbox', { name: 'Šifra' }), 'new-code')
    await user.type(screen.getByRole('textbox', { name: 'Naziv' }), 'Novi naziv')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))

    expect(
      await screen.findAllByText('Šifra ili naziv već postoji.'),
    ).toHaveLength(2)
    for (const label of ['Šifra', 'Naziv']) {
      const field = screen.getByRole('textbox', { name: label })
      const describedBy = field.getAttribute('aria-describedby')
      expect(describedBy).toBeTruthy()
      expect(document.getElementById(describedBy ?? '')).toHaveTextContent(
        'Šifra ili naziv već postoji.',
      )
    }
  })

  it('creates and edits catalog items using the API input shape', async () => {
    createMode = 'success'
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    await user.click(screen.getByRole('button', { name: 'Dodaj stavku' }))
    await user.type(screen.getByRole('textbox', { name: 'Šifra' }), 'new-code')
    await user.type(screen.getByRole('textbox', { name: 'Naziv' }), 'Novi naziv')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/art-fields',
        expect.objectContaining({
          method: 'POST',
          json: {
            code: 'new-code',
            name: 'Novi naziv',
            position: 0,
            active: true,
          },
        }),
      ),
    )
    expect(await screen.findByText('Stavka je spremljena.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Uredi: Keramika' }))
    const name = screen.getByRole('textbox', { name: 'Naziv' })
    await user.clear(name)
    await user.type(name, 'Keramika uređena')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/art-fields/field-1',
        expect.objectContaining({
          method: 'PUT',
          json: {
            code: 'keramika',
            name: 'Keramika uređena',
            position: 4,
            active: true,
          },
        }),
      ),
    )
    expect(await screen.findByText('Stavka je spremljena.')).toBeInTheDocument()
  })

  it('deletes an unused catalog item', async () => {
    deleteMode = 'success'
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    await user.click(screen.getByRole('button', { name: 'Obriši: Keramika' }))
    await user.click(screen.getByRole('button', { name: 'Obriši' }))

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/art-fields/field-1',
        expect.objectContaining({ method: 'DELETE' }),
      ),
    )
    expect(await screen.findByText('Stavka je obrisana.')).toBeInTheDocument()
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
  })

  it('closes and refreshes the list after NOT_FOUND on delete', async () => {
    deleteMode = 'not-found'
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    await user.click(screen.getByRole('button', { name: 'Obriši: Keramika' }))
    await user.click(screen.getByRole('button', { name: 'Obriši' }))

    expect(
      await screen.findByText(
        'Stavka šifrarnika više ne postoji. Popis je osvježen.',
      ),
    ).toBeInTheDocument()
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
    expect(apiFetch).toHaveBeenCalledWith('/admin/art-fields?page=1&pageSize=20')
  })

  it('blocks Escape while saving and restores focus after the dialog closes', async () => {
    createMode = 'pending'
    renderWithProviders(
      <NotifyProvider>
        <CatalogsPage />
      </NotifyProvider>,
      { route: '/admin/catalogs?tab=art-fields' },
    )
    const user = userEvent.setup()
    await screen.findByText('Keramika')
    const addButton = screen.getByRole('button', { name: 'Dodaj stavku' })
    await user.click(addButton)
    await user.type(screen.getByRole('textbox', { name: 'Šifra' }), 'new-code')
    await user.type(screen.getByRole('textbox', { name: 'Naziv' }), 'Novi naziv')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))
    await waitFor(() => expect(resolvePendingCreate).toBeTypeOf('function'))

    await user.keyboard('{Escape}')
    expect(screen.getByRole('dialog')).toBeInTheDocument()

    await act(async () => {
      resolvePendingCreate?.({
        id: 'field-new',
        code: 'new-code',
        name: 'Novi naziv',
        active: true,
        position: 0,
      })
    })
    await waitFor(() =>
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument(),
    )
    await waitFor(() => expect(addButton).toHaveFocus())
  })
})

describe('UploadLimitsForm', () => {
  it('saves decimal-comma MB as bytes and immediately fetches public settings', async () => {
    renderWithProviders(
      <NotifyProvider>
        <UploadLimitsForm settings={initialSettings} />
      </NotifyProvider>,
    )
    const user = userEvent.setup()
    const artworkSize = screen.getByRole('textbox', {
      name: 'Najveća slika djela (MB)',
    })
    expect(artworkSize).toHaveAttribute('inputmode', 'decimal')
    expect(artworkSize).toHaveAttribute('type', 'text')

    await user.clear(artworkSize)
    await user.type(artworkSize, '1,2')
    await user.click(screen.getByRole('button', { name: 'Spremi' }))

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/admin/settings',
        expect.objectContaining({
          method: 'PUT',
          json: expect.objectContaining({
            artworkMaxImageBytes: 1_258_291,
          }),
        }),
      ),
    )
    await waitFor(() =>
      expect(
        vi.mocked(apiFetch).mock.calls.some(([path]) => path === '/settings/public'),
      ).toBe(true),
    )
    expect(artworkSize).toHaveValue(String(bytesToMb(1_258_291)))
    expect(await screen.findByText('Postavke spremljene')).toBeInTheDocument()
  })

  it('keeps the save confirmation when the public settings refresh fails', async () => {
    vi.mocked(apiFetch).mockImplementation(async (path, options) => {
      if (path === '/admin/settings' && options?.method === 'PUT') {
        return options.json
      }
      if (path === '/settings/public') {
        throw new ApiError(500, {
          code: 'INTERNAL_ERROR',
          message: 'Javno dohvaćanje nije uspjelo.',
        })
      }
      throw new Error(`Unexpected API request: ${path}`)
    })
    renderWithProviders(
      <NotifyProvider>
        <UploadLimitsForm settings={initialSettings} />
      </NotifyProvider>,
    )
    await userEvent.setup().click(screen.getByRole('button', { name: 'Spremi' }))

    expect(await screen.findByText('Postavke spremljene')).toBeInTheDocument()
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Postavke su spremljene, ali javna ograničenja nisu osvježena.',
    )
  })

  it('maps backend validation details to the matching settings field', async () => {
    settingsValidationError = true
    renderWithProviders(
      <NotifyProvider>
        <UploadLimitsForm settings={initialSettings} />
      </NotifyProvider>,
    )
    await userEvent.setup().click(screen.getByRole('button', { name: 'Spremi' }))

    const artworkSize = screen.getByRole('textbox', {
      name: 'Najveća slika djela (MB)',
    })
    expect(
      await screen.findByText('Server: veličina nije dopuštena.'),
    ).toBeInTheDocument()
    const describedBy = artworkSize.getAttribute('aria-describedby')
    expect(describedBy).toBeTruthy()
    expect(document.getElementById(describedBy ?? '')).toHaveTextContent(
      'Server: veličina nije dopuštena.',
    )
  })
})
