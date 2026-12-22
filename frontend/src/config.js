/**
 * Central Brand Configuration for Algostreamz.
 * Single source of truth for site name, tagline, email, and repository URLs.
 */
export const SITE_NAME = 'Algostreamz'
export const TAGLINE = 'Watch algorithms think, one step at a time.'
export const CONTACT_EMAIL = 'hello@algostreamz.com'
export const GITHUB_URL = 'https://github.com/SudhangsuShekharBairagi/Algostreamz'
export const SITE_DESCRIPTION = 'Interactive data structures and algorithms visualization platform with editorial step-by-step tracing.'

export function resolveApiBase(hostname, productionApiBase) {
  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return 'http://localhost:8080/api'
  }
  return productionApiBase || '/api'
}

const hostname = typeof window === 'undefined' ? '' : window.location.hostname

// Configure VITE_API_BASE_URL in Vercel with the deployed Render API URL.
// The same-origin fallback keeps preview/test deployments configurable.
export const API_BASE = resolveApiBase(hostname, import.meta.env.VITE_API_BASE_URL)

export const config = {
  siteName: SITE_NAME,
  tagline: TAGLINE,
  contactEmail: CONTACT_EMAIL,
  githubUrl: GITHUB_URL,
  description: SITE_DESCRIPTION,
  apiBase: API_BASE,
}

export default config
