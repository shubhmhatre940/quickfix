import { useCallback, useEffect, useState, type ReactNode } from 'react';
import {
  resetTechnicianCsrfCache,
  technicianApi,
  TechnicianApiError,
  type TechnicianPrincipalResponse,
} from '../api/client';
import { TechnicianAuthContext } from './useTechnicianAuth';

export function TechnicianAuthProvider({ children }: { children: ReactNode }) {
  const [principal, setPrincipal] = useState<TechnicianPrincipalResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const verify = async () => {
      try {
        const me = await technicianApi.me();
        if (active) setPrincipal(me);
      } catch (error) {
        if (error instanceof TechnicianApiError && error.status === 401) {
          try {
            const refreshed = await technicianApi.refresh();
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
    void verify();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (phoneE164: string, password: string) => {
    const authenticated = await technicianApi.login({ phoneE164, password });
    setPrincipal(authenticated);
  }, []);

  const logout = useCallback(async () => {
    try {
      await technicianApi.logout();
    } finally {
      resetTechnicianCsrfCache();
      setPrincipal(null);
    }
  }, []);

  return (
    <TechnicianAuthContext.Provider value={{ principal, loading, login, logout }}>
      {children}
    </TechnicianAuthContext.Provider>
  );
}
