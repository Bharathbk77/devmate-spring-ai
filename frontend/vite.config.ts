import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  server: {
    // While coding, API calls go from Vite (5173) to Spring Boot (8080)
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: { environment: 'jsdom' },
})
