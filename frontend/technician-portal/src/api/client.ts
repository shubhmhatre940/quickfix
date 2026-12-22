import type { components } from './generated';

export type TechnicianLoginRequest = components['schemas']['TechnicianLoginRequest'];
export type TechnicianPrincipalResponse = components['schemas']['TechnicianPrincipalResponse'];
export type CsrfTokenResponse = components['schemas']['CsrfTokenResponse'];
export type RuntimeStatusDto = components['schemas']['RuntimeStatusDto'];

export type TechnicianProfileResponse = components['schemas']['TechnicianProfileResponse'];
export type TechnicianEligibilityDto = components['schemas']['TechnicianEligibilityDto'];
export type TechnicianSkillResponse = components['schemas']['TechnicianSkillResponse'];
export type TechnicianAreaResponse = components['schemas']['TechnicianAreaResponse'];
export type TechnicianDocumentResponse = components['schemas']['TechnicianDocumentResponse'];
export type TermsAcceptanceResponse = components['schemas']['TermsAcceptanceResponse'];
export type TechnicianSkillInput = components['schemas']['TechnicianSkillInput'];
export type TechnicianAreaInput = components['schemas']['TechnicianAreaInput'];
export type UpdateTechnicianProfileRequest =
  components['schemas']['UpdateTechnicianProfileRequest'];
export type AcceptTermsRequest = components['schemas']['AcceptTermsRequest'];
export type TechnicianCatalogOptionsResponse =
  components['schemas']['TechnicianCatalogOptionsResponse'];
export type ServiceOptionDto = components['schemas']['ServiceOptionDto'];
export type AreaOptionDto = components['schemas']['AreaOptionDto'];
export type SupportTicketResponse = components['schemas']['SupportTicketResponse'];
export type CreateSupportTicketRequest = components['schemas']['CreateSupportTicketRequest'];

export type PresenceSessionView = components['schemas']['PresenceSessionView'];
export type GoOnlineRequest = components['schemas']['GoOnlineRequest'];
export type UpdateLocationModeRequest = components['schemas']['UpdateLocationModeRequest'];
export type LocationUpdateRequest = components['schemas']['LocationUpdateRequest'];
export type LocationIngestionResultDto = components['schemas']['LocationIngestionResultDto'];
export type LocationIssueRequest = components['schemas']['LocationIssueRequest'];

export type TechnicianOfferDto = components['schemas']['TechnicianOfferDto'];
export type TechnicianJobDto = components['schemas']['TechnicianJobDto'];
export type OfferDeclineRequest = components['schemas']['OfferDeclineRequest'];
export type JobStatusUpdateRequest = components['schemas']['JobStatusUpdateRequest'];
export type TechnicianJobCancelRequest = components['schemas']['TechnicianJobCancelRequest'];
export type TechnicianCancellationResultDto =
  components['schemas']['TechnicianCancellationResultDto'];

export type TechnicianDocumentType = NonNullable<TechnicianDocumentResponse['documentType']>;
export type LocationMode = NonNullable<PresenceSessionView['locationMode']>;

export interface ApiErrorResponse {
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

export class TechnicianApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: Record<string, string> = {}
  ) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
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
  const isFormData = typeof FormData !== 'undefined' && init.body instanceof FormData;
  if (init.body && !isFormData && !headers.has('Content-Type')) {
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
    let fieldErrors: Record<string, string> = {};
    try {
      const err = (await response.json()) as Partial<ApiErrorResponse>;
      if (err.code) code = err.code;
      if (err.message) message = err.message;
      if (err.fieldErrors) fieldErrors = err.fieldErrors;
    } catch {
      // Non-JSON error body
    }
    throw new TechnicianApiError(response.status, code, message, fieldErrors);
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

  getProfile: () => request<TechnicianProfileResponse>('/technician/me/profile'),
  updateProfile: (payload: UpdateTechnicianProfileRequest) =>
    request<TechnicianProfileResponse>('/technician/me/profile', {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  acceptTerms: (payload: AcceptTermsRequest) =>
    request<TermsAcceptanceResponse>('/technician/me/terms/accept', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  uploadDocument: (documentType: TechnicianDocumentType, file: File) => {
    const formData = new FormData();
    formData.append('documentType', documentType);
    formData.append('file', file);
    return request<TechnicianDocumentResponse>('/technician/me/documents', {
      method: 'POST',
      body: formData,
    });
  },
  listDocuments: () => request<TechnicianDocumentResponse[]>('/technician/me/documents'),
  getCatalogOptions: () => request<TechnicianCatalogOptionsResponse>('/technician/catalog/options'),
  listSupportTickets: () => request<SupportTicketResponse[]>('/technician/me/support'),
  submitSupportTicket: (payload: CreateSupportTicketRequest) =>
    request<SupportTicketResponse>('/technician/me/support', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getPresence: () => request<PresenceSessionView>('/technician/me/presence'),
  goOnline: (payload: GoOnlineRequest) =>
    request<PresenceSessionView>('/technician/me/online', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  renewOnlineSession: () =>
    request<PresenceSessionView>('/technician/me/online/renew', { method: 'POST' }),
  pausePresence: () => request<PresenceSessionView>('/technician/me/pause', { method: 'POST' }),
  resumePresence: () => request<PresenceSessionView>('/technician/me/resume', { method: 'POST' }),
  goOffline: () => request<PresenceSessionView>('/technician/me/offline', { method: 'POST' }),
  updateLocationMode: (payload: UpdateLocationModeRequest) =>
    request<PresenceSessionView>('/technician/me/location-mode', {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),

  sendLocation: (payload: LocationUpdateRequest) =>
    request<LocationIngestionResultDto>('/technician/me/location', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  reportLocationIssue: (payload: LocationIssueRequest) =>
    request<PresenceSessionView>('/technician/me/location/status', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  // Phase 5: Dispatch Offers & Active Travel Jobs
  listMyOffers: () => request<TechnicianOfferDto[]>('/technician/me/offers'),
  acceptOffer: (offerId: string) =>
    request<TechnicianJobDto>(`/offers/${offerId}/accept`, {
      method: 'POST',
    }),
  declineOffer: (offerId: string, payload?: OfferDeclineRequest) =>
    request<void>(`/offers/${offerId}/decline`, {
      method: 'POST',
      body: payload ? JSON.stringify(payload) : undefined,
    }),
  listMyJobs: () => request<TechnicianJobDto[]>('/technician/me/jobs'),
  updateJobStatus: (jobId: string, payload: JobStatusUpdateRequest) =>
    request<TechnicianJobDto>(`/jobs/${jobId}/status`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  cancelAssignedJob: (jobId: string, payload: TechnicianJobCancelRequest) =>
    request<TechnicianCancellationResultDto>(`/jobs/${jobId}/cancel`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
