import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const proxy = {
  '/api': { target: 'http://localhost:8082', changeOrigin: true },
}

export default defineConfig({cacheDir:".cache/vite",
  plugins: [react()],
  server: { port: 3002, strictPort: true, proxy },
  preview: { port: 3002, strictPort: true, proxy },
})
