import type { components } from './generated';

export type TechnicianLoginRequest = components['schemas']['TechnicianLoginRequest'];
export type TechnicianPrincipalResponse = components['schemas']['TechnicianPrincipalResponse'];
export type CsrfTokenResponse = components['schemas']['CsrfTokenResponse'];
export type RuntimeStatusDto = components['schemas']['RuntimeStatusDto'];

export interface ApiErrorResponse {
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

export class TechnicianApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

let cachedCsrfToken: string | null = null;

async function ensureCsrfToken(): Promise<string> {
  if (cachedCsrfToken) {
    return cachedCsrfToken;
  }
  const response = await fetch(`${API_BASE_URL}/technician/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
  });
  if (!response.ok) {
    throw new TechnicianApiError(
      response.status,
      'CSRF_BOOTSTRAP_FAILED',
      'Unable to initialize security token'
    );
  }
  const data = (await response.json()) as CsrfTokenResponse;
  cachedCsrfToken = data.token ?? '';
  return cachedCsrfToken;
}

export function resetTechnicianCsrfCache(): void {
  cachedCsrfToken = null;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase();
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
    const token = await ensureCsrfToken();
    headers.set('X-XSRF-TOKEN', token);
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    method,
    headers,
    credentials: 'include',
  });

  if (!response.ok) {
    if (response.status === 403) {
      cachedCsrfToken = null;
    }
    let code = 'REQUEST_FAILED';
    let message = `Request failed (${response.status})`;
    try {
      const err = (await response.json()) as Partial<ApiErrorResponse>;
      if (err.code) code = err.code;
      if (err.message) message = err.message;
    } catch {
      // Non-JSON error body
    }
    throw new TechnicianApiError(response.status, code, message);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export const technicianApi = {
  getRuntimeStatus: () => request<RuntimeStatusDto>('/public/runtime-status'),
  login: (payload: TechnicianLoginRequest) =>
    request<TechnicianPrincipalResponse>('/technician/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  refresh: () =>
    request<TechnicianPrincipalResponse>('/technician/auth/refresh', { method: 'POST' }),
  logout: () => request<void>('/technician/auth/logout', { method: 'POST' }),
  me: () => request<TechnicianPrincipalResponse>('/technician/me'),
};
