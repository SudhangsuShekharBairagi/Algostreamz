const TOKEN_KEY = 'dsaviz.token'
const USER_ID_KEY = 'dsaviz.user-id'

/**
 * Centralised so switching to httpOnly cookies later is a change to this file only.
 *
 * localStorage is readable by any script on the page, so an XSS bug becomes a session
 * theft bug. That trade-off buys instant revocation-free reloads; revisit it if the app
 * ever renders untrusted HTML.
 */
export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  getUserId: () => localStorage.getItem(USER_ID_KEY),
  set: (token, userId) => {
    localStorage.setItem(TOKEN_KEY, token)
    if (userId === undefined || userId === null) {
      localStorage.removeItem(USER_ID_KEY)
    } else {
      localStorage.setItem(USER_ID_KEY, String(userId))
    }
  },
  clear: () => {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_ID_KEY)
  },
}

export default tokenStore
