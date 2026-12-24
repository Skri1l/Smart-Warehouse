# Frontend

Responsive browser UI for Smart Warehouse: React 18 + Vite, plain JavaScript with JSDoc. Runs on phones, tablets and desktops. Decisions: [ADR-0012](../Documentation/adr/0012-browser-ui-javascript.md); conventions: [CODE_STYLE_FRONTEND.md](../Documentation/CODE_STYLE_FRONTEND.md).

**Architecture, user flows, tech stack and tests:** [ARCHITECTURE.md](ARCHITECTURE.md). **Design system and adaptive layout:** [DESIGN_SYSTEM.md](../Documentation/design/DESIGN_SYSTEM.md). **Live demo:** https://skri1l.github.io/Smart-Warehouse/app/

## Run

Node.js 20+.

```bash
cd Frontend
npm ci
npm run dev        # http://localhost:5173, the whole backend is mocked in the browser
npm run dev:api    # real backend on :8080 and Planning on :8081, proxied by Vite
```

For `dev:api` start the server side with `docker compose up -d --build` in `Backend/` and sign in with a user from [KEYCLOAK.md](../Documentation/KEYCLOAK.md#local-run), for example `admin` / `admin`.

In mock mode sign in as `worker`, `manager` or `admin`; the password is the same word. Roles see different navigation (Purchasing for manager/admin, Devices for admin only).

| Command                           | What it does                                                              |
| --------------------------------- | ------------------------------------------------------------------------- |
| `npm run lint`                    | ESLint (react, hooks, jsx-a11y)                                           |
| `npm run format` / `format:check` | Prettier                                                                  |
| `npm test`                        | Vitest + React Testing Library, against the same mock handlers            |
| `npm run build`                   | Production build into `dist/` (no mock code included)                     |
| `npm run build:demo`              | Static demo with the mocked backend (deployed to GitHub Pages `/app/`)    |
| `npm run test:e2e`                | Playwright end-to-end and adaptive-layout tests (own dev server on :5174) |
| `npm run licenses`                | Fails on any non-permissive runtime dependency                            |

## Screens

| Route                        | Screen                                                                                  | Requirement         |
| ---------------------------- | --------------------------------------------------------------------------------------- | ------------------- |
| `/login`                     | Sign-in                                                                                 | FR-01               |
| `/`                          | Dashboard: KPIs, 7-day movement chart, low stock, recent movements, new recommendations | FR-17               |
| `/shelves`                   | Racks and shelves: product, fill level, camera status; add a shelf, connect a camera    | FR-02, FR-04        |
| `/products`, `/products/:id` | Catalogue with stock, search and filters; product locations and history                 | FR-03, FR-09, FR-10 |
| `/review`                    | Uncertain recognitions. With the real backend the page is empty, see the note below     | –                   |
| `/movements`                 | Stock history filtered by type and source                                               | FR-09               |
| `/recommendations`           | Upload an order file and plan purchases; approve, reject or modify (manager, admin)     | FR-12 – FR-16       |
| `/devices`                   | Register shelf cameras, activate / deactivate (admin)                                   | FR-04               |

Data views poll every 15 s while the tab is visible.

**Review page.** The mocked backend holds back recognitions with a confidence below 60%. The real backend applies every count, because manual review was removed from the scope (FR-08 in [PROJECT_DOCUMENTATION.md](../Documentation/PROJECT_DOCUMENTATION.md#5-functional-requirements)).

There is no screen for members of the company. An administrator assigns roles through the API: `PUT /company/members/{userId}/role` in Swagger UI.

## Mocked backend

`npm run dev` runs a mock of the whole REST protocol inside the browser with [MSW](https://mswjs.io/) (`VITE_API_MOCK=true` in `.env.development`). The UI code is identical in both modes: `src/api/` calls `fetch('/api/v1/...')` and MSW answers instead of the network.

- `src/mocks/handlers.js` — one handler per Spring controller method the UI uses: same path, verb, status code and response body as the `*Controller.java` / `*ResponseDto.java` in `Backend/`. List endpoints return plain arrays, as the backend does today. Errors use `{ status, error, message }`.
- `src/mocks/db.js` — in-memory seed data (one warehouse, 3 racks, 9 shelves with one product each, 8 products, devices, movements, recognitions, recommendations). Mutations work and reset on reload. Every 15 s a simulated camera "uploads" a photo: confident results change stock, uncertain ones land in the review queue.
- Tests (`tests/server.js`) use the same handlers via `msw/node`.

### Differences between the UI and the backend

1. **Prefix.** The UI calls `/api/v1/...` and `/planning-api/...`. Controllers are mapped at the root, so Vite (`dev:api`) and Caddy (production) remove the prefix.
2. **Error code.** `ErrorResponse` has only `status` and `message`; the UI also reads the stable `error` code from API_GUIDELINES.md when present.
3. **No pagination.** Lists are paged on the client (`DataTable`).
4. **"Low stock"** is a UI constant in `src/core/stock.js` (below 15 pcs); the backend has no minimum per product.
5. **Camera images** are not served to the browser.
6. **One product per shelf.** The camera only counts items, so it cannot tell products apart. The UI treats a shelf as one product. If the backend returns several products for a shelf, the shelf card and the dashboard flag it as a setup problem instead of summing the counts.
7. **Expiration dates** are stored and used by Planning, but the UI has no expiry screens or warnings.

## Layout

See the target structure in [CODE_STYLE_FRONTEND.md](../Documentation/CODE_STYLE_FRONTEND.md#project-structure): `src/features/*` per business area (page + data hook + CSS module), `src/components/` for domain-free UI, `src/api/` as the only place that knows REST paths, `src/core/` for pure logic, `src/mocks/` for the mocked backend.
