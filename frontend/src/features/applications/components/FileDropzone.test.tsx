import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ThemeProvider } from '@mui/material'
import { theme } from '../../../app/theme'
import { hr } from '../../../i18n/hr'
import { FileDropzone } from './FileDropzone'

function renderDropzone(
  props: Partial<React.ComponentProps<typeof FileDropzone>> = {},
) {
  const onFiles = vi.fn()
  const onReject = vi.fn()

  render(
    <ThemeProvider theme={theme}>
      <FileDropzone
        type="IMAGES"
        maxBytes={5 * 1024 * 1024}
        maxCount={3}
        selectedCount={0}
        onFiles={onFiles}
        onReject={onReject}
        {...props}
      />
    </ThemeProvider>,
  )

  return { onFiles, onReject }
}

describe('FileDropzone', () => {
  it('prihvaća JPG ili PNG i poziva onFiles', () => {
    const { onFiles, onReject } = renderDropzone()

    const input = screen.getByLabelText(hr.applications.apply.chooseFiles)

    fireEvent.change(input, {
      target: {
        files: [new File(['image'], 'rad.jpg', { type: 'image/jpeg' })],
      },
    })

    expect(onFiles).toHaveBeenCalledOnce()
    expect(onReject).not.toHaveBeenCalled()
  })

  it('odbija GIF datoteku', () => {
    const { onFiles, onReject } = renderDropzone()

    const input = screen.getByLabelText(hr.applications.apply.chooseFiles)

    fireEvent.change(input, {
      target: {
        files: [new File(['gif'], 'rad.gif', { type: 'image/gif' })],
      },
    })

    expect(onFiles).not.toHaveBeenCalled()
    expect(onReject).toHaveBeenCalledWith(
      hr.applications.apply.unsupportedImage,
    )
  })

  it('odbija datoteku iznad veličinske granice', () => {
    const { onFiles, onReject } = renderDropzone({
      maxBytes: 10,
    })

    const input = screen.getByLabelText(hr.applications.apply.chooseFiles)

    fireEvent.change(input, {
      target: {
        files: [
          new File(['12345678901'], 'rad.png', {
            type: 'image/png',
          }),
        ],
      },
    })

    expect(onFiles).not.toHaveBeenCalled()
    expect(onReject).toHaveBeenCalled()
  })

  it('odbija više datoteka od maxCount', () => {
    const { onFiles, onReject } = renderDropzone({
      selectedCount: 2,
      maxCount: 3,
    })

    const input = screen.getByLabelText(hr.applications.apply.chooseFiles)

    fireEvent.change(input, {
      target: {
        files: [
          new File(['1'], '1.jpg', { type: 'image/jpeg' }),
          new File(['2'], '2.jpg', { type: 'image/jpeg' }),
        ],
      },
    })

    expect(onFiles).not.toHaveBeenCalled()
    expect(onReject).toHaveBeenCalledWith(hr.applications.apply.fileMaxCount(3))
  })

  it('prihvaća PDF samo za PDF tip', () => {
    const { onFiles, onReject } = renderDropzone({
      type: 'PDF',
    })

    const input = screen.getByLabelText(hr.applications.apply.chooseFiles)

    fireEvent.change(input, {
      target: {
        files: [
          new File(['pdf'], 'portfolio.pdf', {
            type: 'application/pdf',
          }),
        ],
      },
    })

    expect(onFiles).toHaveBeenCalledOnce()
    expect(onReject).not.toHaveBeenCalled()
  })
})
