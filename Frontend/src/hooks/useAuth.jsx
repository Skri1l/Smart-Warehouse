import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import * as authApi from '../api/auth.js';
import { onUnauthorized } from '../api/http.js';

/** @typedef {import('../api/types.js').CurrentUser} CurrentUser */
/** @typedef {import('../api/types.js').UserRole} UserRole */

const AuthContext = createContext(null);

/**
 * Holds the signed-in user. The session itself is an HttpOnly cookie; here we only keep
 * who the user is and their role, for navigation (the backend enforces permissions).
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(/** @type {CurrentUser | null} */ (null));
  const [status, setStatus] = useState(/** @type {'loading' | 'ready'} */ ('loading'));

  // The start-up session check can answer after a sign-in that happened meanwhile (the login
  // form is usable at once). Its late answer, a 401 included, must not sign the user out again.
  const checkInFlight = useRef(true);
  const signedInDuringCheck = useRef(false);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    checkInFlight.current = true;
    (async () => {
      try {
        const current = await authApi.fetchCurrentUser({ signal: controller.signal });
        if (active && !signedInDuringCheck.current) setUser(current);
      } catch {
        if (active && !signedInDuringCheck.current) setUser(null);
      } finally {
        if (active) {
          checkInFlight.current = false;
          setStatus('ready');
        }
      }
    })();
    // The check's own 401 is handled above; any later 401 means the session has ended.
    const unsubscribe = onUnauthorized(() => {
      if (!checkInFlight.current) setUser(null);
    });
    return () => {
      active = false;
      controller.abort();
      unsubscribe();
    };
  }, []);

  const login = useCallback(async (username, password) => {
    const current = await authApi.login(username, password);
    if (checkInFlight.current) signedInDuringCheck.current = true;
    setUser(current);
    return current;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const value = useMemo(() => ({ user, status, login, logout }), [user, status, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

/**
 * @returns {{ user: CurrentUser | null, status: 'loading' | 'ready',
 *   login: (username: string, password: string) => Promise<CurrentUser>,
 *   logout: () => Promise<void> }}
 */
export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}

/**
 * @param {CurrentUser | null} user
 * @param {UserRole[] | undefined} roles
 * @returns {boolean} Whether the user may see something restricted to `roles`.
 */
export function hasRole(user, roles) {
  if (!roles) return Boolean(user);
  return Boolean(user && roles.includes(user.role));
}
