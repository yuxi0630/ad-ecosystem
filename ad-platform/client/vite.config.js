import react from '@vitejs/plugin-react'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'

const proxy = {
  '/api': { target: 'http://localhost:8082', changeOrigin: true },
}

export default defineConfig({cacheDir:".cache/vite",
  plugins: [react()],
  resolve: { dedupe: ['react', 'react-dom', 'react-router-dom'] },
  server: {
    port: 3002,
    strictPort: true,
    proxy,
    fs: { allow: [fileURLToPath(new URL('../../', import.meta.url))] },
  },
  preview: { port: 3002, strictPort: true, proxy },
})
