import api from './api'
import tokenStore from './tokenStore'

const GUEST_STORAGE_KEY = 'algostreamz.progress.guest.v1'
const LEGACY_STORAGE_KEY = 'algostreamz.progress.v1'
const PENDING_STORAGE_PREFIX = 'algostreamz.progress.pending.v1.'

const emptyProgress = () => ({
  completedVisualizers: [],
  masteredChallenges: [],
})

const completionTypes = [
  ['completedVisualizers', (itemId) => `/progress/visualizer/${encodeURIComponent(itemId)}`],
  ['masteredChallenges', () => '/progress/challenge'],
]

function unique(values) {
  return [...new Set(values)]
}

function readProgress(storageKey) {
  const stored = localStorage.getItem(storageKey)
  if (!stored) return emptyProgress()

  const progress = JSON.parse(stored)
  if (
    !progress ||
    !Array.isArray(progress.completedVisualizers) ||
    !Array.isArray(progress.masteredChallenges)
  ) {
    throw new Error('Saved progress data is invalid.')
  }

  return {
    completedVisualizers: unique(progress.completedVisualizers),
    masteredChallenges: unique(progress.masteredChallenges),
  }
}

function writeProgress(storageKey, progress) {
  const normalized = {
    completedVisualizers: unique(progress.completedVisualizers),
    masteredChallenges: unique(progress.masteredChallenges),
  }
  if (!normalized.completedVisualizers.length && !normalized.masteredChallenges.length) {
    localStorage.removeItem(storageKey)
    return
  }
  localStorage.setItem(storageKey, JSON.stringify(normalized))
}

function addItem(storageKey, key, itemId) {
  const progress = readProgress(storageKey)
  progress[key] = unique([...progress[key], itemId])
  writeProgress(storageKey, progress)
}

function removeItem(storageKey, key, itemId) {
  const progress = readProgress(storageKey)
  progress[key] = progress[key].filter((savedItemId) => savedItemId !== itemId)
  writeProgress(storageKey, progress)
}

function pendingStorageKey(userId) {
  return `${PENDING_STORAGE_PREFIX}${userId}`
}

function isCurrentUser(userId) {
  return Boolean(tokenStore.get() && tokenStore.getUserId() === String(userId))
}

async function postCompletion(key, itemId) {
  const endpoint = completionTypes.find(([completionKey]) => completionKey === key)
  const [, getPath] = endpoint
  const payload = key === 'masteredChallenges' ? { challengeId: itemId } : undefined
  return payload ? api.post(getPath(itemId), payload) : api.post(getPath(itemId))
}

async function syncPendingProgress(userId) {
  if (!isCurrentUser(userId)) return

  const storageKey = pendingStorageKey(userId)
  const pending = readProgress(storageKey)
  let firstError

  for (const [key] of completionTypes) {
    for (const itemId of pending[key]) {
      try {
        await postCompletion(key, itemId)
        removeItem(storageKey, key, itemId)
      } catch (error) {
        firstError ||= error
      }
    }
  }

  if (firstError) throw firstError
}

async function mergeGuestProgress(userId) {
  if (!isCurrentUser(userId)) return

  const guestProgress = readProgress(GUEST_STORAGE_KEY)
  let firstError

  for (const [key] of completionTypes) {
    for (const itemId of guestProgress[key]) {
      try {
        await postCompletion(key, itemId)
      } catch (error) {
        addItem(pendingStorageKey(userId), key, itemId)
        firstError ||= error
      }
    }
  }

  localStorage.removeItem(GUEST_STORAGE_KEY)
  if (firstError) throw firstError
}

const syncsByUser = new Map()

function syncForUser(userId) {
  const normalizedUserId = String(userId)
  const activeSync = syncsByUser.get(normalizedUserId)
  if (activeSync) return activeSync

  const sync = (async () => {
    let firstError
    try {
      await syncPendingProgress(normalizedUserId)
    } catch (error) {
      firstError = error
    }
    try {
      await mergeGuestProgress(normalizedUserId)
    } catch (error) {
      firstError ||= error
    }
    if (firstError) throw firstError
  })().finally(() => {
    syncsByUser.delete(normalizedUserId)
  })

  syncsByUser.set(normalizedUserId, sync)
  return sync
}

export const progressApi = {
  getLocalProgress() {
    return readProgress(GUEST_STORAGE_KEY)
  },

  initialize() {
    const legacy = localStorage.getItem(LEGACY_STORAGE_KEY)
    if (legacy === null) return

    if (!tokenStore.get()) {
      const oldProgress = readProgress(LEGACY_STORAGE_KEY)
      const guestProgress = readProgress(GUEST_STORAGE_KEY)
      writeProgress(GUEST_STORAGE_KEY, {
        completedVisualizers: [...guestProgress.completedVisualizers, ...oldProgress.completedVisualizers],
        masteredChallenges: [...guestProgress.masteredChallenges, ...oldProgress.masteredChallenges],
      })
    }

    localStorage.removeItem(LEGACY_STORAGE_KEY)
  },

  clearGuestProgress() {
    localStorage.removeItem(GUEST_STORAGE_KEY)
  },

  async syncPendingProgress(userId) {
    await syncPendingProgress(userId)
  },

  async onAuthenticated(userId) {
    await syncForUser(userId)
  },

  async getProgress() {
    if (!tokenStore.get()) return readProgress(GUEST_STORAGE_KEY)

    const userId = tokenStore.getUserId()
    if (userId) {
      try {
        await syncForUser(userId)
      } catch (error) {
        console.error('Unable to sync pending progress.', error)
      }
    }

    const { data } = await api.get('/progress')
    if (
      !data ||
      !Array.isArray(data.completedVisualizers) ||
      !Array.isArray(data.masteredChallenges)
    ) {
      throw new Error('The progress service returned an invalid response.')
    }
    return {
      completedVisualizers: unique(data.completedVisualizers),
      masteredChallenges: unique(data.masteredChallenges),
    }
  },

  async completeVisualizer(algorithmId) {
    if (!tokenStore.get()) {
      addItem(GUEST_STORAGE_KEY, 'completedVisualizers', algorithmId)
      return
    }

    const userId = tokenStore.getUserId()
    try {
      await postCompletion('completedVisualizers', algorithmId)
      if (userId) removeItem(pendingStorageKey(userId), 'completedVisualizers', algorithmId)
    } catch (error) {
      if (userId) addItem(pendingStorageKey(userId), 'completedVisualizers', algorithmId)
      throw error
    }
  },

  async completeChallenge(challengeId) {
    if (!tokenStore.get()) {
      addItem(GUEST_STORAGE_KEY, 'masteredChallenges', challengeId)
      return
    }

    const userId = tokenStore.getUserId()
    try {
      await postCompletion('masteredChallenges', challengeId)
      if (userId) removeItem(pendingStorageKey(userId), 'masteredChallenges', challengeId)
    } catch (error) {
      if (userId) addItem(pendingStorageKey(userId), 'masteredChallenges', challengeId)
      throw error
    }
  },
}

export default progressApi
