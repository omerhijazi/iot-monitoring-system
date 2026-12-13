import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    // forward /api calls to the Spring Boot backend, so the browser sees one origin (no CORS setup needed in dev)
    proxy: { '/api': 'http://localhost:8080' },
  },
})