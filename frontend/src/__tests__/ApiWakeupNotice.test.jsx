// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { act } from 'react'
import { afterEach, describe, expect, it } from 'vitest'
import ApiWakeupNotice from '../components/common/ApiWakeupNotice'

afterEach(cleanup)

describe('ApiWakeupNotice', () => {
  it('shows a status notice only while a slow API request is pending', () => {
    render(<ApiWakeupNotice />)

    act(() => {
      window.dispatchEvent(new CustomEvent('api:wakeup', { detail: { active: true } }))
    })
    expect(screen.getByRole('status').textContent)
      .toBe('Waking up server, this can take up to a minute...')

    act(() => {
      window.dispatchEvent(new CustomEvent('api:wakeup', { detail: { active: false } }))
    })
    expect(screen.queryByRole('status')).toBeNull()
  })
})
