import type { components } from './generated';

export type AdminLoginRequest = components['schemas']['AdminLoginRequest'];
export type AdminPrincipalResponse = components['schemas']['AdminPrincipalResponse'];
export type AdminOverviewResponse = components['schemas']['AdminOverviewResponse'];
export type CsrfTokenResponse = components['schemas']['CsrfTokenResponse'];
export type RuntimeStatusDto = components['schemas']['RuntimeStatusDto'];

export type LocalisedLabelInput = components['schemas']['LocalisedLabelInput'];
export type LocalisedLabelResponse = components['schemas']['LocalisedLabelResponse'];
export type CategoryResponse = components['schemas']['CategoryResponse'];
export type CreateCategoryRequest = components['schemas']['CreateCategoryRequest'];
export type UpdateCategoryRequest = components['schemas']['UpdateCategoryRequest'];
export type ServiceResponse = components['schemas']['ServiceResponse'];
export type CreateServiceRequest = components['schemas']['CreateServiceRequest'];
export type UpdateServiceRequest = components['schemas']['UpdateServiceRequest'];
export type IssueTypeResponse = components['schemas']['IssueTypeResponse'];
export type CreateIssueTypeRequest = components['schemas']['CreateIssueTypeRequest'];
export type UpdateIssueTypeRequest = components['schemas']['UpdateIssueTypeRequest'];
export type UpdateTranslationReviewRequest =
  components['schemas']['UpdateTranslationReviewRequest'];
export type ServiceAreaResponse = components['schemas']['ServiceAreaResponse'];
export type CreateServiceAreaRequest = components['schemas']['CreateServiceAreaRequest'];
export type UpdateServiceAreaRequest = components['schemas']['UpdateServiceAreaRequest'];
export type CatalogueActionResponse = components['schemas']['CatalogueActionResponse'];
export type BotCataloguePageDto = components['schemas']['BotCataloguePageDto'];

export type VisitFeeConfigResponse = components['schemas']['VisitFeeConfigResponse'];
export type UpsertVisitFeeRequest = components['schemas']['UpsertVisitFeeRequest'];
export type CommissionRuleResponse = components['schemas']['CommissionRuleResponse'];
export type CreateCommissionRuleRequest = components['schemas']['CreateCommissionRuleRequest'];
export type CancellationPolicyResponse = components['schemas']['CancellationPolicyResponse'];
export type CreateCancellationPolicyRequest =
  components['schemas']['CreateCancellationPolicyRequest'];
export type ApprovePolicyRequest = components['schemas']['ApprovePolicyRequest'];
export type ResolvedCommercialSnapshot = components['schemas']['ResolvedCommercialSnapshot'];

export type DispatchWaveDto = components['schemas']['DispatchWaveDto'];
export type DispatchPolicyView = components['schemas']['DispatchPolicyView'];
export type CreateDispatchPolicyRequest = components['schemas']['CreateDispatchPolicyRequest'];
export type WarrantyPolicyView = components['schemas']['WarrantyPolicyView'];
export type CreateWarrantyPolicyRequest = components['schemas']['CreateWarrantyPolicyRequest'];
export type WeeklyRemittancePolicyView = components['schemas']['WeeklyRemittancePolicyView'];
export type CreateWeeklyRemittancePolicyRequest =
  components['schemas']['CreateWeeklyRemittancePolicyRequest'];
export type ApproveOperationalPolicyRequest =
  components['schemas']['ApproveOperationalPolicyRequest'];

export type AdminTechnicianSummaryResponse =
  components['schemas']['AdminTechnicianSummaryResponse'];
export type TechnicianProfileResponse = components['schemas']['TechnicianProfileResponse'];
export type CreateTechnicianAccountRequest =
  components['schemas']['CreateTechnicianAccountRequest'];
export type UpdateTechnicianVerificationRequest =
  components['schemas']['UpdateTechnicianVerificationRequest'];
export type VerifySkillRequest = components['schemas']['VerifySkillRequest'];
export type ReviewDocumentRequest = components['schemas']['ReviewDocumentRequest'];
export type TechnicianSkillResponse = components['schemas']['TechnicianSkillResponse'];
export type TechnicianDocumentResponse = components['schemas']['TechnicianDocumentResponse'];
export type AdminTechnicianPresenceView = components['schemas']['AdminTechnicianPresenceView'];
export type TrackingPresencePolicyView = components['schemas']['TrackingPresencePolicyView'];
export type CreateTrackingPresencePolicyRequest =
  components['schemas']['CreateTrackingPresencePolicyRequest'];

export type AdminLiveMapResponseDto = components['schemas']['AdminLiveMapResponseDto'];
export type AdminMapTechnicianDto = components['schemas']['AdminMapTechnicianDto'];
export type AdminMapRequestDto = components['schemas']['AdminMapRequestDto'];
export type AdminOpenRequestSummaryDto = components['schemas']['AdminOpenRequestSummaryDto'];
export type AdminRequestDetailDto = components['schemas']['AdminRequestDetailDto'];
export type ManualAssignRequest = components['schemas']['ManualAssignRequest'];

export interface ApiErrorResponse {
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

export class ApiClientError extends Error {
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
  const response = await fetch(`${API_BASE_URL}/admin/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
  });
  if (!response.ok) {
    throw new ApiClientError(
      response.status,
      'CSRF_BOOTSTRAP_FAILED',
      'Unable to initialize session security token'
    );
  }
  const data = (await response.json()) as CsrfTokenResponse;
  cachedCsrfToken = data.token ?? '';
  return cachedCsrfToken;
}

export function resetCsrfCache(): void {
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
    let fieldErrors: Record<string, string> = {};
    try {
      const err = (await response.json()) as Partial<ApiErrorResponse>;
      if (err.code) code = err.code;
      if (err.message) message = err.message;
      if (err.fieldErrors) fieldErrors = err.fieldErrors;
    } catch {
      // Non-JSON error body
    }
    throw new ApiClientError(response.status, code, message, fieldErrors);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export function formatApiError(err: unknown, fallback: string): string {
  if (err instanceof ApiClientError) {
    const fields = Object.entries(err.fieldErrors);
    if (fields.length > 0) {
      return `${err.message}: ${fields.map(([k, v]) => `${k} — ${v}`).join('; ')}`;
    }
    return err.message;
  }
  return fallback;
}

export const adminApi = {
  getRuntimeStatus: () => request<RuntimeStatusDto>('/public/runtime-status'),
  login: (payload: AdminLoginRequest) =>
    request<AdminPrincipalResponse>('/admin/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  refresh: () => request<AdminPrincipalResponse>('/admin/auth/refresh', { method: 'POST' }),
  logout: () => request<void>('/admin/auth/logout', { method: 'POST' }),
  me: () => request<AdminPrincipalResponse>('/admin/auth/me'),
  overview: () => request<AdminOverviewResponse>('/admin/overview'),

  // Catalogue
  listCategories: () => request<CategoryResponse[]>('/admin/catalog/categories'),
  createCategory: (payload: CreateCategoryRequest) =>
    request<CategoryResponse>('/admin/catalog/categories', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateCategory: (id: string, payload: UpdateCategoryRequest) =>
    request<CategoryResponse>(`/admin/catalog/categories/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  deactivateCategory: (id: string, reason: string) =>
    request<CatalogueActionResponse>(
      `/admin/catalog/categories/${id}?reason=${encodeURIComponent(reason)}`,
      { method: 'DELETE' }
    ),

  listServices: (categoryId?: string) =>
    request<ServiceResponse[]>(
      categoryId
        ? `/admin/catalog/services?categoryId=${encodeURIComponent(categoryId)}`
        : '/admin/catalog/services'
    ),
  createService: (payload: CreateServiceRequest) =>
    request<ServiceResponse>('/admin/catalog/services', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateService: (id: string, payload: UpdateServiceRequest) =>
    request<ServiceResponse>(`/admin/catalog/services/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  deactivateService: (id: string, reason: string) =>
    request<CatalogueActionResponse>(
      `/admin/catalog/services/${id}?reason=${encodeURIComponent(reason)}`,
      { method: 'DELETE' }
    ),

  createIssueType: (serviceId: string, payload: CreateIssueTypeRequest) =>
    request<IssueTypeResponse>(`/admin/catalog/services/${serviceId}/issues`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateIssueType: (id: string, payload: UpdateIssueTypeRequest) =>
    request<IssueTypeResponse>(`/admin/catalog/issues/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  updateTranslationReview: (labelId: string, payload: UpdateTranslationReviewRequest) =>
    request<LocalisedLabelResponse>(`/admin/catalog/translations/${labelId}/review`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),

  listAreas: () => request<ServiceAreaResponse[]>('/admin/catalog/areas'),
  createArea: (payload: CreateServiceAreaRequest) =>
    request<ServiceAreaResponse>('/admin/catalog/areas', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateArea: (id: string, payload: UpdateServiceAreaRequest) =>
    request<ServiceAreaResponse>(`/admin/catalog/areas/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  getActiveBotCatalogue: (lang: 'en' | 'hi' | 'mr', page = 0, size = 10) =>
    request<BotCataloguePageDto>(`/public/catalog/active?lang=${lang}&page=${page}&size=${size}`),

  // Pricing & Commercial Policies
  listVisitFees: () => request<VisitFeeConfigResponse[]>('/admin/config/visit-fees'),
  upsertVisitFee: (serviceId: string, payload: UpsertVisitFeeRequest) =>
    request<VisitFeeConfigResponse>(`/admin/config/visit-fees/${serviceId}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  approveVisitFee: (id: string, payload: ApprovePolicyRequest) =>
    request<VisitFeeConfigResponse>(`/admin/config/visit-fees/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listCommissionRules: () => request<CommissionRuleResponse[]>('/admin/config/commission-rules'),
  createCommissionRule: (payload: CreateCommissionRuleRequest) =>
    request<CommissionRuleResponse>('/admin/config/commission-rules', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveCommissionRule: (id: string, payload: ApprovePolicyRequest) =>
    request<CommissionRuleResponse>(`/admin/config/commission-rules/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listCancellationPolicies: () =>
    request<CancellationPolicyResponse[]>('/admin/config/cancellation-policies'),
  createCancellationPolicy: (payload: CreateCancellationPolicyRequest) =>
    request<CancellationPolicyResponse>('/admin/config/cancellation-policies', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveCancellationPolicy: (id: string, payload: ApprovePolicyRequest) =>
    request<CancellationPolicyResponse>(`/admin/config/cancellation-policies/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  resolveCommercialPreview: (params: {
    serviceId: string;
    areaId?: string;
    technicianId?: string;
    repeatBooking?: boolean;
    atTime?: string;
  }) => {
    const query = new URLSearchParams({ serviceId: params.serviceId });
    if (params.areaId) query.set('areaId', params.areaId);
    if (params.technicianId) query.set('technicianId', params.technicianId);
    if (params.repeatBooking) query.set('repeatBooking', 'true');
    if (params.atTime) query.set('atTime', params.atTime);
    return request<ResolvedCommercialSnapshot>(`/admin/config/resolve-preview?${query.toString()}`);
  },

  // Operational Policies
  listDispatchPolicies: () => request<DispatchPolicyView[]>('/admin/config/dispatch-policies'),
  createDispatchPolicy: (payload: CreateDispatchPolicyRequest) =>
    request<DispatchPolicyView>('/admin/config/dispatch-policies', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveDispatchPolicy: (id: string, payload: ApproveOperationalPolicyRequest) =>
    request<DispatchPolicyView>(`/admin/config/dispatch-policies/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listWarrantyPolicies: () => request<WarrantyPolicyView[]>('/admin/config/warranty-policies'),
  createWarrantyPolicy: (payload: CreateWarrantyPolicyRequest) =>
    request<WarrantyPolicyView>('/admin/config/warranty-policies', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveWarrantyPolicy: (id: string, payload: ApproveOperationalPolicyRequest) =>
    request<WarrantyPolicyView>(`/admin/config/warranty-policies/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listRemittancePolicies: () =>
    request<WeeklyRemittancePolicyView[]>('/admin/config/remittance-policies'),
  createRemittancePolicy: (payload: CreateWeeklyRemittancePolicyRequest) =>
    request<WeeklyRemittancePolicyView>('/admin/config/remittance-policies', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveRemittancePolicy: (id: string, payload: ApproveOperationalPolicyRequest) =>
    request<WeeklyRemittancePolicyView>(`/admin/config/remittance-policies/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listTrackingPolicies: () =>
    request<TrackingPresencePolicyView[]>('/admin/config/tracking-policies'),
  createTrackingPolicy: (payload: CreateTrackingPresencePolicyRequest) =>
    request<TrackingPresencePolicyView>('/admin/config/tracking-policies', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveTrackingPolicy: (id: string, payload: ApproveOperationalPolicyRequest) =>
    request<TrackingPresencePolicyView>(`/admin/config/tracking-policies/${id}/approve`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  // Phase 3: Technician Verification, Presence & Audited Private Document Access
  listTechnicians: (status?: string) => {
    const query = status ? `?status=${encodeURIComponent(status)}` : '';
    return request<AdminTechnicianSummaryResponse[]>(`/admin/technicians${query}`);
  },
  getTechnician: (id: string) => request<TechnicianProfileResponse>(`/admin/technicians/${id}`),
  createTechnician: (payload: CreateTechnicianAccountRequest) =>
    request<TechnicianProfileResponse>('/admin/technicians', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateTechnicianVerification: (id: string, payload: UpdateTechnicianVerificationRequest) =>
    request<TechnicianProfileResponse>(`/admin/technicians/${id}/verification`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  verifyTechnicianSkill: (techId: string, skillId: string, payload: VerifySkillRequest) =>
    request<TechnicianSkillResponse>(`/admin/technicians/${techId}/skills/${skillId}/verify`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  reviewTechnicianDocument: (techId: string, docId: string, payload: ReviewDocumentRequest) =>
    request<TechnicianDocumentResponse>(`/admin/technicians/${techId}/documents/${docId}/review`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  downloadTechnicianDocument: async (techId: string, docId: string): Promise<Blob> => {
    const response = await fetch(
      `${API_BASE_URL}/admin/technicians/${techId}/documents/${docId}/download`,
      {
        method: 'GET',
        credentials: 'include',
      }
    );
    if (!response.ok) {
      throw new ApiClientError(
        response.status,
        'DOCUMENT_DOWNLOAD_FAILED',
        `Unable to download document (${response.status})`
      );
    }
    return response.blob();
  },
  listTechnicianPresence: () =>
    request<AdminTechnicianPresenceView[]>('/admin/technicians/presence'),

  // Phase 5: Live Operations Map, Dispatch Monitoring, Alerts & Manual Assignment
  getLiveMap: () => request<AdminLiveMapResponseDto>('/admin/live-map'),
  listOpenDispatchRequests: () => request<AdminOpenRequestSummaryDto[]>('/admin/dispatch/requests'),
  listNoTechnicianAlerts: () =>
    request<AdminOpenRequestSummaryDto[]>('/admin/dispatch/alerts/no-technician'),
  getDispatchRequestDetail: (id: string) =>
    request<AdminRequestDetailDto>(`/admin/dispatch/requests/${id}`),
  manualAssignTechnician: (id: string, payload: ManualAssignRequest) =>
    request<AdminRequestDetailDto>(`/admin/requests/${id}/assign`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  retryNoTechnicianDispatch: (id: string) =>
    request<AdminRequestDetailDto>(`/admin/requests/${id}/retry-dispatch`, {
      method: 'POST',
    }),
};
