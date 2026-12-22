import type { components } from './generated';

export type CustomerTrackingViewDto = components['schemas']['CustomerTrackingViewDto'];

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

export class TrackingApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export const trackingApi = {
  async getTrackingView(token: string, lang: 'en' | 'hi' | 'mr'): Promise<CustomerTrackingViewDto> {
    const response = await fetch(
      `${API_BASE_URL}/public/track/${encodeURIComponent(token)}?lang=${encodeURIComponent(lang)}`,
      {
        method: 'GET',
        headers: { Accept: 'application/json' },
      }
    );

    if (!response.ok) {
      let code = 'TRACKING_LOAD_FAILED';
      let message = `Unable to load tracking (${response.status})`;
      try {
        const body = (await response.json()) as { code?: string; message?: string };
        if (body.code) code = body.code;
        if (body.message) message = body.message;
      } catch {
        // Non-JSON error body
      }
      throw new TrackingApiError(response.status, code, message);
    }

    return (await response.json()) as CustomerTrackingViewDto;
  },
};
