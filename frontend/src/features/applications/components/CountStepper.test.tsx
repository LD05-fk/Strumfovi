import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { CountStepper } from './CountStepper'
import { hr } from '../../../i18n/hr'

describe('CountStepper', () => {
  it('onemogućava minus pri vrijednosti 1', () => {
    render(
      <CountStepper value={1} onChange={vi.fn()} labelId="requirement-count" />,
    )

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.decrease,
      }),
    ).toBeDisabled()
  })

  it('onemogućava plus pri vrijednosti 10', () => {
    render(
      <CountStepper
        value={10}
        onChange={vi.fn()}
        labelId="requirement-count"
      />,
    )

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.increase,
      }),
    ).toBeDisabled()
  })

  it('povećava i smanjuje vrijednost', () => {
    const onChange = vi.fn()

    const { rerender } = render(
      <CountStepper
        value={3}
        onChange={onChange}
        labelId="requirement-count"
      />,
    )

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.increase,
      }),
    )
    expect(onChange).toHaveBeenLastCalledWith(4)

    rerender(
      <CountStepper
        value={3}
        onChange={onChange}
        labelId="requirement-count"
      />,
    )

    fireEvent.click(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.decrease,
      }),
    )
    expect(onChange).toHaveBeenLastCalledWith(2)
  })

  it('poštuje vanjska ograničenja plus i minus gumba', () => {
    render(
      <CountStepper
        value={5}
        onChange={vi.fn()}
        labelId="requirement-count"
        incrementDisabled
        decrementDisabled
      />,
    )

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.increase,
      }),
    ).toBeDisabled()

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.decrease,
      }),
    ).toBeDisabled()
  })

  it('onemogućava sve kontrole kad je proslijeđen disabled', () => {
    render(
      <CountStepper
        value={5}
        onChange={vi.fn()}
        labelId="requirement-count"
        disabled
      />,
    )

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.increase,
      }),
    ).toBeDisabled()

    expect(
      screen.getByRole('button', {
        name: hr.applications.requirements.countStepper.decrease,
      }),
    ).toBeDisabled()
  })
})
