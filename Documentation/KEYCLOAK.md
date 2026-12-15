# Keycloak

Authentication and roles are handled by Keycloak (realm `smart-warehouse`). The Backend is an OAuth2 resource server: it validates Keycloak access tokens and no longer signs tokens itself.

| Part | How it works |
|---|---|
| Users and roles | Keycloak realm roles `ADMIN`, `MANAGER`, `WORKER`. `POST /auth/register` assigns `WORKER` explicitly: after a JSON import the realm's default roles do not contain it. A signed-in user with none of the three roles is treated as `WORKER`, which matches what the backend already allows any signed-in user |
| `POST /auth/login` | The Backend exchanges username and password for a Keycloak token (password grant, client `smart-warehouse-backend`). It returns the user (`id`, `username`, `email`, `role`) with the token as `accessToken`, and puts the same token into the HttpOnly cookie `SW_SESSION` (SameSite=Strict, Secure over HTTPS, lives as long as the token) |
| Web UI session | The browser sends `SW_SESSION` by itself, so the UI never handles the token (ADR-0012). The Backend reads the token from `Authorization: Bearer` first, then from the cookie. `GET /auth/me` returns the signed-in user, `POST /auth/logout` expires the cookie |
| Token validation | Signature via the realm JWKS, issuer from `KEYCLOAK_ISSUER_URI`, roles from `realm_access.roles` |
| Planning service | Client `smart-warehouse-planning` with a service account that has the `MANAGER` role (client credentials grant) |
| Blocked users | `POST /auth/login` still rejects users with status `BLOCKED` in the local `users` table. Disable the user in Keycloak to block direct tokens too |

## Local run

```bash
cd Backend
cp .env.example .env
docker compose up -d --build
```

Keycloak admin console: http://localhost:8180 (`KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`). The realm is imported from [`Backend/keycloak/smart-warehouse-realm.json`](../Backend/keycloak/smart-warehouse-realm.json) with the dev users `worker`, `manager`, `admin` (password equals the user name).

## Configuration

| Variable | Service | Meaning |
|---|---|---|
| `KEYCLOAK_SERVER_URL` | Backend | URL the Backend uses to reach Keycloak (JWKS, token endpoint) |
| `KEYCLOAK_ISSUER_URI` | Backend | Public issuer, must equal the `iss` claim (`KC_HOSTNAME` on the Keycloak side) |
| `KEYCLOAK_CLIENT_ID`, `KEYCLOAK_CLIENT_SECRET` | Backend | Client used for the login proxy |
| `KEYCLOAK_TOKEN_URI`, `BACKEND_CLIENT_ID`, `BACKEND_CLIENT_SECRET` | Planning | Client credentials for calls to the Backend |

The dev secrets in the realm file and `.env.example` are for local use only.
