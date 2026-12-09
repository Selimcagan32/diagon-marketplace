import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    // /api istekleri backend'e aktarılır; tarayıcı tek adres gördüğü için CORS gerekmez.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
