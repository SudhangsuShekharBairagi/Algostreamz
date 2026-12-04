// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import tokenStore from '../services/tokenStore'

vi.mock('../services/api', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

import api from '../services/api'
import progressApi from '../services/progressApi'

const GUEST_KEY = 'algostreamz.progress.guest.v1'
const LEGACY_KEY = 'algostreamz.progress.v1'

describe('progressApi', () => {
  beforeEach(() => {
    localStorage.clear()
    tokenStore.clear()
    vi.clearAllMocks()
  })

  afterEach(() => {
    vi.restoreAllMocks()
    localStorage.clear()
    tokenStore.clear()
  })

  it('keeps anonymous completions in the guest key without calling the API', async () => {
    await progressApi.completeVisualizer('bubble-sort')

    expect(await progressApi.getProgress()).toEqual({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    })
    expect(JSON.parse(localStorage.getItem(GUEST_KEY))).toEqual({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    })
    expect(api.post).not.toHaveBeenCalled()
  })

  it('writes authenticated completions to the API without caching them as progress', async () => {
    tokenStore.set('test-token', 7)
    api.post.mockResolvedValue({ status: 204 })

    await progressApi.completeVisualizer('bubble-sort')

    expect(api.post).toHaveBeenCalledWith('/progress/visualizer/bubble-sort')
    expect(localStorage.getItem(GUEST_KEY)).toBeNull()
    expect(localStorage.getItem('algostreamz.progress.pending.v1.7')).toBeNull()
  })

  it('keeps failed writes in a retry queue that another user cannot flush or see', async () => {
    tokenStore.set('token-a', 7)
    api.post.mockRejectedValueOnce(new Error('offline'))

    await expect(progressApi.completeVisualizer('bubble-sort')).rejects.toThrow('offline')
    expect(JSON.parse(localStorage.getItem('algostreamz.progress.pending.v1.7'))).toEqual({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    })

    tokenStore.set('token-b', 9)
    api.get.mockResolvedValue({
      data: { completedVisualizers: ['merge-sort'], masteredChallenges: [] },
    })

    await expect(progressApi.getProgress()).resolves.toEqual({
      completedVisualizers: ['merge-sort'],
      masteredChallenges: [],
    })
    expect(api.post).toHaveBeenCalledTimes(1)
  })

  it('still reads server progress when retrying an account queue fails', async () => {
    tokenStore.set('token-a', 7)
    localStorage.setItem('algostreamz.progress.pending.v1.7', JSON.stringify({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    }))
    api.post.mockRejectedValue(new Error('offline'))
    api.get.mockResolvedValue({
      data: { completedVisualizers: ['merge-sort'], masteredChallenges: [] },
    })
    vi.spyOn(console, 'error').mockImplementation(() => {})

    await expect(progressApi.getProgress()).resolves.toEqual({
      completedVisualizers: ['merge-sort'],
      masteredChallenges: [],
    })
    expect(api.get).toHaveBeenCalledWith('/progress')
    expect(JSON.parse(localStorage.getItem('algostreamz.progress.pending.v1.7')).completedVisualizers)
      .toEqual(['bubble-sort'])
  })

  it('merges guest progress once for the signed-in user and removes the guest key', async () => {
    await progressApi.completeVisualizer('bubble-sort')
    await progressApi.completeChallenge('merge-step-1')
    tokenStore.set('test-token', 7)
    api.post.mockResolvedValue({ status: 204 })

    await progressApi.onAuthenticated(7)
    await progressApi.onAuthenticated(7)

    expect(api.post).toHaveBeenCalledTimes(2)
    expect(api.post).toHaveBeenCalledWith('/progress/visualizer/bubble-sort')
    expect(api.post).toHaveBeenCalledWith('/progress/challenge', { challengeId: 'merge-step-1' })
    expect(localStorage.getItem(GUEST_KEY)).toBeNull()
  })

  it('keeps failed guest merges in the signed-in user retry queue before clearing guest data', async () => {
    await progressApi.completeVisualizer('bubble-sort')
    tokenStore.set('test-token', 7)
    api.post.mockRejectedValue(new Error('offline'))

    await expect(progressApi.onAuthenticated(7)).rejects.toThrow('offline')

    expect(localStorage.getItem(GUEST_KEY)).toBeNull()
    expect(JSON.parse(localStorage.getItem('algostreamz.progress.pending.v1.7'))).toEqual({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    })
  })

  it('migrates the legacy key to guest storage only when signed out', () => {
    localStorage.setItem(LEGACY_KEY, JSON.stringify({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    }))

    progressApi.initialize()

    expect(localStorage.getItem(LEGACY_KEY)).toBeNull()
    expect(JSON.parse(localStorage.getItem(GUEST_KEY)).completedVisualizers).toEqual(['bubble-sort'])
  })

  it('discards the legacy global key instead of assigning it to a signed-in account', () => {
    tokenStore.set('test-token', 7)
    localStorage.setItem(LEGACY_KEY, JSON.stringify({
      completedVisualizers: ['bubble-sort'],
      masteredChallenges: [],
    }))

    progressApi.initialize()

    expect(localStorage.getItem(LEGACY_KEY)).toBeNull()
    expect(localStorage.getItem(GUEST_KEY)).toBeNull()
  })
})
