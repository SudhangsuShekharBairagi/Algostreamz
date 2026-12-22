import { describe, expect, it } from 'vitest'
import { resolveApiBase } from '../config'

describe('API base URL', () => {
  it('uses the local backend for localhost and loopback addresses', () => {
    expect(resolveApiBase('localhost')).toBe('http://localhost:8080/api')
    expect(resolveApiBase('127.0.0.1')).toBe('http://localhost:8080/api')
  })

  it('uses the configured Render URL for deployed frontends', () => {
    expect(resolveApiBase('algostreamz.vercel.app', 'https://api.example.onrender.com/api'))
      .toBe('https://api.example.onrender.com/api')
  })

  it('retains the same-origin fallback when no deployment URL is configured', () => {
    expect(resolveApiBase('preview.example.com')).toBe('/api')
  })
})
