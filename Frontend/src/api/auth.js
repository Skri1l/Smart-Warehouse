import { http } from './http.js';

/*
 * The session is the HttpOnly cookie SW_SESSION set by the backend (ADR-0012, Documentation/KEYCLOAK.md);
 * the UI never sees or stores a token. The mock (src/mocks/) implements the same contract.
 *
 *   POST /auth/login  { username, password }  -> 200 CurrentUser (+ accessToken, ignored) + Set-Cookie | 401
 *   GET  /auth/me                             -> 200 CurrentUser | 401
 *   POST /auth/logout                         -> 204, clears the cookie
 */

/**
 * @param {string} username
 * @param {string} password
 * @returns {Promise<import('./types.js').CurrentUser>}
 */
export function login(username, password) {
  return http.post('/auth/login', { username, password });
}

/**
 * @param {{ signal?: AbortSignal }} [options]
 * @returns {Promise<import('./types.js').CurrentUser>}
 */
export function fetchCurrentUser(options) {
  return http.get('/auth/me', options);
}

/** @returns {Promise<void>} */
export function logout() {
  return http.post('/auth/logout');
}
