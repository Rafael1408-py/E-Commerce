import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// VITE_PROXY_TARGET permite apontar o proxy para outra porta quando a 8080 já está em uso.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_PROXY_TARGET || 'http://localhost:8080'

  return {
    plugins: [react()],
    server: {
      proxy: {
        '/api': target,
        '/uploads': target,
        '/actuator': target,
      },
    },
  }
})
