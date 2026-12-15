# Keycloak

Authentication, roles and companies are handled by Keycloak (realm `smart-warehouse`). The Backend is an OAuth2 resource server: it validates Keycloak access tokens and no longer signs tokens itself.

| Part | How it works |
|---|---|
| Users and roles | Keycloak realm roles `ADMIN`, `MANAGER`, `WORKER`. `POST /auth/register` assigns `WORKER` explicitly: after a JSON import the realm's default roles do not contain it. A signed-in user with none of the three roles is treated as `WORKER`, which matches what the backend already allows any signed-in user |
| `POST /auth/login` | The Backend exchanges username and password for a Keycloak token (password grant, client `smart-warehouse-backend`). It returns the user (`id`, `username`, `email`, `role`) with the token as `accessToken`, and puts the same token into the HttpOnly cookie `SW_SESSION` (SameSite=Strict, Secure over HTTPS, lives as long as the token) |
| Web UI session | The browser sends `SW_SESSION` by itself, so the UI never handles the token (ADR-0012). The Backend reads the token from `Authorization: Bearer` first, then from the cookie. `GET /auth/me` returns the signed-in user, `POST /auth/logout` expires the cookie |
| Token validation | Signature via the realm JWKS, issuer from `KEYCLOAK_ISSUER_URI`, roles from `realm_access.roles` |
| Planning service | Client `smart-warehouse-planning` with a service account that has the `MANAGER` role (client credentials grant) |
| Blocked users | `POST /auth/login` still rejects users with status `BLOCKED` in the local `users` table. Disable the user in Keycloak to block direct tokens too |

## Company isolation

Every business entity has a `company_alias` column marked with Hibernate `@TenantId`. `CompanyTenantResolver` reads the company from the token, and Hibernate adds `company_alias = ?` to every JPQL query and fills the column on insert. Data of another company is never loaded: reading it by id answers `404`, lists leave it out. Native SQL is not filtered by Hibernate, so native queries take the company as a parameter.

A token without an organization, or with several, gets no roles and no data.

## Local run

```bash
cd Backend
cp .env.example .env
docker compose up -d --build
```

Keycloak admin console: http://localhost:8180 (`KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`). The realm is imported from [`Backend/keycloak/smart-warehouse-realm.json`](../Backend/keycloak/smart-warehouse-realm.json) when the container starts and the realm does not exist yet. Keycloak keeps no volume, so recreating the container (`docker compose up -d --force-recreate keycloak`) imports the file again and drops changes made in the admin console.

Dev users (password equals the user name):

| User | Company | Role |
|---|---|---|
| `admin` | `mcdonalds` | `ADMIN` |
| `manager` | `mcdonalds` | `MANAGER` |
| `worker` | `mcdonalds` | `WORKER` |
| `kfc_admin` | `kfc` | `ADMIN` |

The Backend service account needs the `realm-management` roles `manage-users`, `view-users`, `view-realm` and `manage-organizations`, and the client needs the default client scopes `organization` (company claim) and `kc-admin-api` (Keycloak 26.8.2+ accepts Admin API calls only with it).

## Configuration

| Variable | Service | Meaning |
|---|---|---|
| `KEYCLOAK_SERVER_URL` | Backend | URL the Backend uses to reach Keycloak (JWKS, token endpoint, Admin API) |
| `KEYCLOAK_ISSUER_URI` | Backend | Public issuer, must equal the `iss` claim (`KC_HOSTNAME` on the Keycloak side) |
| `KEYCLOAK_CLIENT_ID`, `KEYCLOAK_CLIENT_SECRET` | Backend | Client used for the login proxy and the Admin API |
| `BACKEND_BASE_URL` | Planning | Backend address; Planning needs no Keycloak credentials of its own |

The dev secrets in the realm file and `.env.example` are for local use only. In the cloud set your own `KEYCLOAK_ADMIN_PASSWORD` and `KEYCLOAK_CLIENT_SECRET`.
