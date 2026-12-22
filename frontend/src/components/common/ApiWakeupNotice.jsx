import { useEffect, useState } from 'react'

export default function ApiWakeupNotice() {
  const [visible, setVisible] = useState(false)

  useEffect(() => {
    const handleWakeup = (event) => setVisible(event.detail?.active === true)
    window.addEventListener('api:wakeup', handleWakeup)
    return () => window.removeEventListener('api:wakeup', handleWakeup)
  }, [])

  if (!visible) return null

  return (
    <div
      className="fixed inset-x-0 top-0 z-50 bg-ink px-4 py-2 text-center text-caption text-white"
      role="status"
      aria-live="polite"
    >
      Waking up server, this can take up to a minute...
    </div>
  )
}
