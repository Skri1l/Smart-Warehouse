import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    // `npm run dev:api`: same routing as Caddy in production (deploy/Caddyfile), the backend
    // serves its API at the root, so /api/v1 is stripped on the way.
    proxy: {
      '/api/v1': {
        target: 'http://localhost:8080',
        rewrite: (path) => path.replace(/^\/api\/v1/, ''),
        headers: { 'X-Forwarded-Prefix': '/api/v1' },
      },
    },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{js,jsx}'], // e2e/ is Playwright's

    globals: true,
    setupFiles: ['./tests/setup.jsx'],
    css: { modules: { classNameStrategy: 'non-scoped' } },
  },
});
