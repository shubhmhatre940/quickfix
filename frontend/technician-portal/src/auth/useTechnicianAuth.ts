import { createContext, useContext } from 'react';
import type { TechnicianPrincipalResponse } from '../api/client';

export interface TechnicianAuthContextValue {
  principal: TechnicianPrincipalResponse | null;
  loading: boolean;
  login: (phoneE164: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

export const TechnicianAuthContext = createContext<TechnicianAuthContextValue | null>(null);

export function useTechnicianAuth(): TechnicianAuthContextValue {
  const ctx = useContext(TechnicianAuthContext);
  if (!ctx) {
    throw new Error('useTechnicianAuth must be used inside TechnicianAuthProvider');
  }
  return ctx;
}
