// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('../services/authApi', () => ({
  default: {
    logout: vi.fn(),
    me: vi.fn(),
  },
}))

vi.mock('../services/api', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

import authApi from '../services/authApi'
import { AuthProvider, useAuth } from '../context/AuthContext'
import progressApi from '../services/progressApi'
import tokenStore from '../services/tokenStore'

function SessionControls() {
  const { signOut } = useAuth()
  return (
    <>
      <button type="button" onClick={() => void signOut()}>Sign out</button>
      <button
        type="button"
        onClick={() => window.dispatchEvent(new CustomEvent('auth:expired'))}
      >
        Expire session
      </button>
    </>
  )
}

describe('AuthContext progress cleanup', () => {
  beforeEach(() => {
    localStorage.clear()
    tokenStore.clear()
    vi.clearAllMocks()
    authApi.logout.mockResolvedValue({ status: 204 })
  })

  afterEach(() => {
    cleanup()
    localStorage.clear()
    tokenStore.clear()
  })

  it('clears guest progress and token identity on logout', async () => {
    await progressApi.completeVisualizer('bubble-sort')
    render(
      <AuthProvider>
        <SessionControls />
      </AuthProvider>,
    )
    tokenStore.set('test-token', 7)

    fireEvent.click(screen.getByRole('button', { name: 'Sign out' }))

    await waitFor(() => {
      expect(tokenStore.get()).toBeNull()
      expect(localStorage.getItem('dsaviz.user-id')).toBeNull()
      expect(localStorage.getItem('algostreamz.progress.guest.v1')).toBeNull()
    })
  })

  it('clears local state when the logout request is already unauthorized', async () => {
    await progressApi.completeVisualizer('bubble-sort')
    render(
      <AuthProvider>
        <SessionControls />
      </AuthProvider>,
    )
    tokenStore.set('test-token', 7)
    authApi.logout.mockRejectedValue({ response: { status: 401 } })

    fireEvent.click(screen.getByRole('button', { name: 'Sign out' }))

    await waitFor(() => {
      expect(tokenStore.get()).toBeNull()
      expect(localStorage.getItem('algostreamz.progress.guest.v1')).toBeNull()
    })
  })

  it('clears guest progress and token identity when the session expires', async () => {
    await progressApi.completeVisualizer('bubble-sort')
    render(
      <AuthProvider>
        <SessionControls />
      </AuthProvider>,
    )
    tokenStore.set('test-token', 7)

    fireEvent.click(screen.getByRole('button', { name: 'Expire session' }))

    await waitFor(() => {
      expect(tokenStore.get()).toBeNull()
      expect(localStorage.getItem('dsaviz.user-id')).toBeNull()
      expect(localStorage.getItem('algostreamz.progress.guest.v1')).toBeNull()
    })
  })
})
