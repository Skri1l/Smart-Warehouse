# Reverse proxy + web UI in one image: Caddy serves the React build and proxies /api/v1 to the backend.
# Build context is the repository root:  docker build -f deploy/web/Dockerfile .

FROM node:20.18-alpine AS build
WORKDIR /src/Frontend
COPY Frontend/package.json Frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY Frontend/ ./
# Production build talks to the real backend (VITE_API_MOCK is not set).
RUN npm run build

FROM caddy:2.8.4-alpine
COPY deploy/Caddyfile /etc/caddy/Caddyfile
COPY --from=build /src/Frontend/dist /srv
RUN caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
