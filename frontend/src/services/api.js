import axios from 'axios'
import tokenStore from './tokenStore'
import { API_BASE } from '../config'

const api = axios.create({
  baseURL: API_BASE,
})

const pendingWakeups = new Map()
const slowRequests = new Set()
let nextRequestId = 0

function dispatchWakeupState() {
  window.dispatchEvent(new CustomEvent('api:wakeup', {
    detail: { active: slowRequests.size > 0 },
  }))
}

function finishRequest(config) {
  const requestId = config?._apiRequestId
  if (requestId === undefined) return

  const pending = pendingWakeups.get(requestId)
  if (!pending) return

  clearTimeout(pending.timeoutId)
  pendingWakeups.delete(requestId)
  if (slowRequests.delete(requestId)) dispatchWakeupState()
}

api.interceptors.request.use((config) => {
  const token = tokenStore.get()
  if (token) config.headers.Authorization = `Bearer ${token}`

  const requestId = ++nextRequestId
  config._apiRequestId = requestId
  const timeoutId = setTimeout(() => {
    slowRequests.add(requestId)
    dispatchWakeupState()
  }, 2000)
  pendingWakeups.set(requestId, { timeoutId })
  return config
})

api.interceptors.response.use(
  (response) => {
    finishRequest(response.config)
    return response
  },
  (error) => {
    finishRequest(error.config)
    const status = error.response?.status
    const isAuthCall = error.config?.url?.startsWith('/auth/')

    if (status === 401 && !isAuthCall) {
      tokenStore.clear()
      window.dispatchEvent(new CustomEvent('auth:expired'))
    }
    return Promise.reject(error)
  },
)

/** Pulls the human-readable reason out of the backend's single error envelope. */
export function errorMessage(error, fallback = 'Something went wrong. Please try again.') {
  return error?.response?.data?.message || error?.message || fallback
}

/** Per-field messages from a 400, for form-level display. */
export function fieldErrors(error) {
  return error?.response?.data?.fieldErrors ?? null
}

export default api
