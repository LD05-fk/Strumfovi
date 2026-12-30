import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../../test/renderWithProviders'
import { hr } from '../../../i18n/hr'
import { WithdrawDialog } from './WithdrawDialog'

describe('WithdrawDialog', () => {
  it('hvata fokus na Odustani i zatvara dijalog', async () => {
    const user = userEvent.setup()
    const onCancel = vi.fn()

    renderWithProviders(
      <WithdrawDialog
        open
        isPending={false}
        onCancel={onCancel}
        onConfirm={vi.fn()}
      />,
    )

    expect(await screen.findByRole('dialog')).toBeInTheDocument()

    expect(screen.getByRole('button', { name: hr.common.cancel })).toHaveFocus()

    await user.click(screen.getByRole('button', { name: hr.common.cancel }))

    expect(onCancel).toHaveBeenCalled()
  })

  it('poziva potvrdu povlačenja', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn()

    renderWithProviders(
      <WithdrawDialog
        open
        isPending={false}
        onCancel={vi.fn()}
        onConfirm={onConfirm}
      />,
    )

    await user.click(
      screen.getByRole('button', {
        name: hr.applications.detail.withdraw,
      }),
    )

    expect(onConfirm).toHaveBeenCalled()
  })

  it('onemogućuje radnje tijekom povlačenja', () => {
    renderWithProviders(
      <WithdrawDialog open isPending onCancel={vi.fn()} onConfirm={vi.fn()} />,
    )

    expect(
      screen.getByRole('button', { name: hr.common.cancel }),
    ).toBeDisabled()
    expect(
      screen.getByRole('button', {
        name: hr.applications.detail.withdrawing,
      }),
    ).toBeDisabled()
  })
})
