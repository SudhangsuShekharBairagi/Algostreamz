import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

<<<<<<< HEAD
// The API client points directly at localhost:8080 during local development.
export default defineConfig({
  plugins: [react()],
})
=======
export default defineConfig({
  plugins: [
    react(),
    {
      name: 'remove-dev-csp',
      apply: 'serve',
      transformIndexHtml(html) {
        return html.replace(
          /<meta\b(?=[^>]*\bhttp-equiv=["']Content-Security-Policy["'])[^>]*>/i,
          '',
        )
      },
    },
  ],
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
