# 0015. Use Keycloak for identity, companies and roles

Status: Accepted
Date: 2026-12-09 (recorded on 2026-12-24)

## Context

The first version of the backend issued tokens itself and stored password hashes in its own table. That was sufficient for one company on a local computer. A public service for several companies also needs the management of accounts, membership in a company, protected storage of passwords and short-lived tokens that several services can verify. An error in our own code for these functions would affect all customers.

## Decision

We will use Keycloak 26 as the identity provider.

- The backend is an OAuth 2.0 resource server. It does not sign tokens; it checks the signature, the issuer and the period of validity. A token is valid for 15 minutes.
- Roles are the realm roles `WORKER`, `MANAGER` and `ADMIN`. A company is a Keycloak organization. A role takes effect only if the token contains exactly one organization.
- The web UI keeps its own sign-in form. The backend exchanges the credentials for a token and puts it into the cookie `SW_SESSION` (`HttpOnly`, `SameSite=Strict`, `Secure` over HTTPS). Programs and devices send the token in the `Authorization` header.
- Planning has no account of its own: it calls the backend with the token of the user.

## Alternatives considered

- **Keep our own token issuing:** role assignment, organizations and key rotation would have to be developed.
- **Cloud identity service:** no component to operate, but it ties the system to one provider and makes local development harder.
- **Token in browser storage:** simpler, but any injected script could read it.

## Consequences

- Accounts and roles are managed in one place, and backend and Planning trust the same tokens.
- Sign-in depends on the availability of Keycloak. It needs about 1 GB of memory and its own database.
- The backend sees the password for a moment. Redirecting the user to Keycloak would avoid this.
- The local `users` table is kept from the first version. It holds the status of an account; its password hash is not used for sign-in.
- Within a company, permissions are divided by area: planning, users and members are protected by role, ordinary operations are open to every role.
- The same version of Keycloak has to run locally and on the server, because the realm file uses the role `manage-organizations` and the scope `kc-admin-api` of recent versions.
