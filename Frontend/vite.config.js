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
      // Planning (cd Planning && mvn spring-boot:run), like the /planning-api route in Caddy.
      '/planning-api': {
        target: 'http://localhost:8081',
        rewrite: (path) => path.replace(/^\/planning-api/, ''),
      },
    },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{js,jsx}'], // e2e/ is Playwright's

    globals: true,
    testTimeout: 15000, // a whole flow; each findBy* waits up to 5 s (tests/setup.jsx)
    setupFiles: ['./tests/setup.jsx'],
    css: { modules: { classNameStrategy: 'non-scoped' } },
  },
});
