import { fireEvent, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { render } from '@testing-library/react'
import { useForm } from 'react-hook-form'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { theme } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import type { PublicSettings } from '../../settings/types'
import type { ApplicationFormValues, Requirement } from '../types'
import { RequirementField } from './RequirementField'

const { uploadMutateAsync, artworksData } = vi.hoisted(() => ({
  uploadMutateAsync: vi.fn(),
  artworksData: {
    data: [],
    meta: { page: 1, pageSize: 24, total: 0 },
  },
}))

vi.mock('../applicationQueries', () => ({
  useUploadApplicationFile: () => ({
    mutateAsync: uploadMutateAsync,
    isPending: false,
  }),
}))

vi.mock('../../portfolio/portfolioQueries', () => ({
  useArtistArtworks: () => ({
    isPending: false,
    isError: false,
    data: artworksData,
  }),
}))

const publicSettings: PublicSettings = {
  artworkMaxImageBytes: 5 * 1024 * 1024,
  artworkMaxImages: 3,
  applicationMaxImageBytes: 5 * 1024 * 1024,
  applicationMaxPdfBytes: 10 * 1024 * 1024,
  applicationMaxFiles: 10,
}

function makeRequirement(
  type: Requirement['type'],
  overrides: Partial<Requirement> = {},
): Requirement {
  return {
    id: '00000000-0000-4000-8000-000000000001',
    label: 'Testna stavka',
    type,
    maxCount: 2,
    required: true,
    position: 0,
    ...overrides,
  }
}

function renderRequirement(requirement: Requirement) {
  function Harness() {
    const form = useForm<ApplicationFormValues>({
      defaultValues: {
        items: [
          {
            requirementId: requirement.id,
            type: requirement.type,
            maxCount: requirement.maxCount,
            required: requirement.required,
            textValues: [],
            urlValues: [],
            fileIds: [],
            artworkIds: [],
          },
        ],
      },
    })

    return (
      <ThemeProvider theme={theme}>
        <RequirementField
          control={form.control}
          setValue={form.setValue}
          getValues={form.getValues}
          errors={form.formState.errors}
          requirement={requirement}
          index={0}
          artistId="artist-1"
          publicSettings={publicSettings}
        />
      </ThemeProvider>
    )
  }

  render(<Harness />)
}

beforeEach(() => {
  uploadMutateAsync.mockReset()
})

describe('RequirementField', () => {
  it('prikazuje tekstualno polje za TEXT', () => {
    renderRequirement(makeRequirement('TEXT'))

    expect(
      screen.getByRole('textbox', { name: 'Testna stavka 1' }),
    ).toBeInTheDocument()
  })

  it('dodaje i uklanja tekstualni redak do maxCount', async () => {
    renderRequirement(makeRequirement('TEXT', { maxCount: 2 }))

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.addText,
      }),
    )

    await waitFor(() => {
      expect(
        screen.getByRole('textbox', { name: 'Testna stavka 1' }),
      ).toBeInTheDocument()
      expect(
        screen.getByRole('textbox', { name: 'Testna stavka 2' }),
      ).toBeInTheDocument()
    })

    fireEvent.click(
      screen.getAllByRole('button', {
        name: hr.applications.apply.removeText,
      })[1],
    )

    await waitFor(() => {
      expect(
        screen.queryByRole('textbox', { name: 'Testna stavka 2' }),
      ).not.toBeInTheDocument()
    })
  })

  it('dodaje LINK redak', () => {
    renderRequirement(makeRequirement('LINK', { maxCount: 2 }))

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.addLink,
      }),
    )

    expect(
      screen.getByRole('textbox', { name: 'Poveznica 1' }),
    ).toBeInTheDocument()
  })

  it('prikazuje FileDropzone za IMAGES', () => {
    renderRequirement(makeRequirement('IMAGES', { maxCount: 3 }))

    expect(
      screen.getByLabelText(hr.applications.apply.chooseFiles),
    ).toBeInTheDocument()
  })

  it('prikazuje FileDropzone za PDF', () => {
    renderRequirement(makeRequirement('PDF', { maxCount: 2 }))

    expect(
      screen.getByLabelText(hr.applications.apply.chooseFiles),
    ).toBeInTheDocument()
  })

  it('prikazuje gumb za odabir djela', () => {
    renderRequirement(makeRequirement('PORTFOLIO_WORKS', { maxCount: 2 }))

    expect(
      screen.getByRole('button', {
        name: hr.applications.apply.pickArtworks,
      }),
    ).toBeInTheDocument()
  })

  it('otvara dijalog djela i omogućuje odustajanje', async () => {
    renderRequirement(makeRequirement('PORTFOLIO_WORKS', { maxCount: 2 }))

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.pickArtworks,
      }),
    )

    expect(
      await screen.findByRole('dialog', {
        name: hr.applications.apply.pickArtworks,
      }),
    ).toBeInTheDocument()

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.apply.cancelSelection,
      }),
    )

    await waitFor(() => {
      expect(
        screen.queryByRole('dialog', {
          name: hr.applications.apply.pickArtworks,
        }),
      ).not.toBeInTheDocument()
    })
  })
})
