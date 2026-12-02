import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Built into the backend, so one server hosts both: no CORS, and cookies just work.
export default defineConfig({
  plugins: [react()],
  build: { outDir: '../backend/src/main/resources/static', emptyOutDir: true },
  server: {
    host: '127.0.0.1', // not localhost: cookies are shared with the backend on 127.0.0.1
    port: 5173,
    strictPort: true,
    proxy: { '/api': 'http://127.0.0.1:8080', '/auth': 'http://127.0.0.1:8080' },
  },
})
