# Keycloak

Authentication, roles and companies are handled by Keycloak (realm `smart-warehouse`). The Backend is an OAuth2 resource server: it validates Keycloak access tokens and no longer signs tokens itself.

| Part | How it works |
|---|---|
| Companies | Keycloak Organizations. One organization per company; its alias (`mcdonalds`, `kfc`) is the company id stored in every business table as `company_alias` |
| Users and roles | Keycloak realm roles `ADMIN`, `MANAGER`, `WORKER`. A user only gets roles in the Backend when the token has exactly one organization |
| `POST /auth/login` | The Backend exchanges username and password for a Keycloak token (password grant, client `smart-warehouse-backend`) and returns it as `accessToken`. The Frontend contract is unchanged |
| `POST /auth/register` | Takes `companyAlias`. The user joins that organization with no role and gets `403` everywhere until the company admin assigns a role |
| `/company/members` | Company admin lists the members of their own organization and assigns or removes roles (`PUT` / `DELETE /company/members/{userId}/role`). Users of other companies answer `404` |
| Token validation | Signature via the realm JWKS, issuer from `KEYCLOAK_ISSUER_URI`, roles from `realm_access.roles`, company from the `organization` claim |
| Planning service | `POST /planning` needs the user's own token (`Authorization: Bearer ...`, `MANAGER` or `ADMIN`); Planning forwards it to the Backend, so the plan uses that user's company |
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
