import { useCallback, useEffect, useState, type ReactNode } from 'react';
import {
  adminApi,
  ApiClientError,
  resetCsrfCache,
  type AdminPrincipalResponse,
} from '../api/client';
import { AuthContext } from './useAdminAuth';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [principal, setPrincipal] = useState<AdminPrincipalResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const verifySession = async () => {
      try {
        const me = await adminApi.me();
        if (active) setPrincipal(me);
      } catch (error) {
        if (error instanceof ApiClientError && error.status === 401) {
          try {
            const refreshed = await adminApi.refresh();
            if (active) setPrincipal(refreshed);
          } catch {
            if (active) setPrincipal(null);
          }
        } else if (active) {
          setPrincipal(null);
        }
      } finally {
        if (active) setLoading(false);
      }
    };
    void verifySession();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (email: string, password: string, totpCode: string) => {
    const authenticated = await adminApi.login({ email, password, totpCode });
    setPrincipal(authenticated);
  }, []);

  const logout = useCallback(async () => {
    try {
      await adminApi.logout();
    } finally {
      resetCsrfCache();
      setPrincipal(null);
    }
  }, []);

  return (
    <AuthContext.Provider value={{ principal, loading, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}
