import { createContext, useContext } from 'react';
import type { AdminPrincipalResponse } from '../api/client';

export interface AuthContextValue {
  principal: AdminPrincipalResponse | null;
  loading: boolean;
  login: (email: string, password: string, totpCode: string) => Promise<void>;
  logout: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAdminAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAdminAuth must be used inside AuthProvider');
  }
  return ctx;
}
