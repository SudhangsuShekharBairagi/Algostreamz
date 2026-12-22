// @vitest-environment jsdom
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import VerifyEmail from '../pages/VerifyEmail'

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    verifyEmail: vi.fn(),
    verifyLoginOtp: vi.fn(),
    resendVerification: vi.fn(),
    requestLoginOtp: vi.fn(),
  }),
}))

function RedirectDestination() {
  const location = useLocation()
  return <p>Login mode: {location.state?.mode || 'signin'}</p>
}

function renderVerify(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/verify-email" element={<VerifyEmail />} />
        <Route path="/login" element={<RedirectDestination />} />
      </Routes>
    </MemoryRouter>,
  )
}

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('VerifyEmail', () => {
  it('redirects to registration when email is missing', async () => {
    renderVerify('/verify-email')

    await waitFor(() => expect(screen.getByText('Login mode: signup')).toBeTruthy())
  })

  it('accepts an email query parameter as well as router state', () => {
    renderVerify('/verify-email?email=ada%40example.com')

    expect(screen.getByText(/ada@example\.com/)).toBeTruthy()
  })
})
