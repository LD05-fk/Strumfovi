import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { render } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { theme } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import { ApplyButton } from './ApplyButton'

function renderButton(
  props: Partial<React.ComponentProps<typeof ApplyButton>> = {},
) {
  const router = createMemoryRouter(
    [
      {
        path: '*',
        element: (
          <ApplyButton
            opportunityId="opportunity-1"
            status="OPEN"
            archived={false}
            deadline="2099-12-01T22:59:00Z"
            myApplicationId={null}
            role="ARTIST"
            {...props}
          />
        ),
      },
    ],
    { initialEntries: ['/opportunities/opportunity-1'] },
  )

  return render(
    <ThemeProvider theme={theme}>
      <RouterProvider router={router} />
    </ThemeProvider>,
  )
}

describe('ApplyButton', () => {
  it('prikazuje prijavu za umjetnika i link na obrazac', () => {
    renderButton()

    const button = screen.getByRole('link', {
      name: hr.applications.apply.submit,
    })
    expect(button).toHaveAttribute('href', '/opportunities/opportunity-1/apply')
  })

  it('prikazuje link na postojeću prijavu', () => {
    renderButton({ myApplicationId: 'application-1' })

    expect(
      screen.getByRole('link', {
        name: hr.applications.apply.viewApplication,
      }),
    ).toHaveAttribute('href', '/applications/application-1')
  })

  it('onemogućuje prijavu kad je rok istekao', () => {
    renderButton({ deadline: '2000-01-01T00:00:00Z' })

    expect(
      screen.getByRole('button', {
        name: hr.applications.apply.closed,
      }),
    ).toBeDisabled()
  })

  it('onemogućuje prijavu kad prilika nije OPEN', () => {
    renderButton({ status: 'CLOSED' })

    expect(
      screen.getByRole('button', {
        name: hr.applications.apply.closed,
      }),
    ).toBeDisabled()
  })

  it('ne prikazuje prijavni gumb organizatoru', () => {
    renderButton({ role: 'ORGANIZER' })

    expect(
      screen.queryByRole('link', {
        name: hr.applications.apply.submit,
      }),
    ).not.toBeInTheDocument()
  })

  it('prikazuje Google prijavu posjetitelju', () => {
    renderButton({ role: null })

    expect(
      screen.getByRole('link', {
        name: 'Prijava s Googleom',
      }),
    ).toHaveAttribute('href', '/oauth2/authorization/google')
  })
})
