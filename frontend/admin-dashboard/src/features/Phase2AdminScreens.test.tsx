import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { resetCsrfCache } from '../api/client';

const SAMPLE_SERVICE_ID = '30000000-0000-4000-8000-000000000001';
const SAMPLE_CATEGORY_ID = '20000000-0000-4000-8000-000000000001';
const SAMPLE_AREA_ID = '10000000-0000-4000-8000-000000000001';
const SAMPLE_HI_LABEL_ID = '90000000-0000-4000-8000-000000000099';

function createBaseFetchMock(overrides?: {
  onPutVisitFee?: (body: Record<string, unknown>) => void;
  onReviewTranslation?: () => void;
}) {
  return vi.fn((input: string, init?: RequestInit) => {
    if (input.endsWith('/public/runtime-status')) {
      return Promise.resolve(
        new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
          status: 200,
        })
      );
    }
    if (input.endsWith('/admin/auth/me')) {
      return Promise.resolve(
        new Response(
          JSON.stringify({
            id: '00000000-0000-0000-0000-000000000001',
            displayName: 'Pilot Super Admin',
            role: 'SUPER_ADMIN',
            mfaEnabled: true,
          }),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/auth/csrf')) {
      return Promise.resolve(
        new Response(
          JSON.stringify({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'tok-p2' }),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/catalog/categories')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: SAMPLE_CATEGORY_ID,
              slug: 'electrician',
              displayOrder: 1,
              active: true,
              version: 1,
              updatedByName: 'System Seed',
              updatedAt: '2026-01-01T00:00:00Z',
              serviceCount: 5,
              labels: [
                {
                  id: '90000000-0000-4000-8000-000000000098',
                  languageCode: 'en',
                  labelText: 'Electrician',
                  translationReviewStatus: 'REVIEWED',
                },
                {
                  id: SAMPLE_HI_LABEL_ID,
                  languageCode: 'hi',
                  labelText: 'इलेक्ट्रीशियन',
                  translationReviewStatus: 'NEEDS_REVIEW',
                },
              ],
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.includes('/admin/catalog/services')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: SAMPLE_SERVICE_ID,
              categoryId: SAMPLE_CATEGORY_ID,
              categorySlug: 'electrician',
              slug: 'elec-fan',
              displayOrder: 1,
              active: true,
              quotePolicy: 'INSPECTION_THEN_QUOTE',
              requiredSkill: 'ELECTRICIAN',
              referencedByHistory: false,
              version: 1,
              updatedByName: 'System Seed',
              updatedAt: '2026-01-01T00:00:00Z',
              labels: [
                {
                  id: '90000000-0000-4000-8000-000000000097',
                  languageCode: 'en',
                  labelText: 'Fan repair and installation',
                  translationReviewStatus: 'REVIEWED',
                },
                {
                  id: SAMPLE_HI_LABEL_ID,
                  languageCode: 'hi',
                  labelText: 'पंखा रिपेयर और इंस्टॉलेशन',
                  translationReviewStatus: 'NEEDS_REVIEW',
                },
              ],
              issues: [],
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/catalog/areas')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: SAMPLE_AREA_ID,
              code: 'mum-andheri-w-azad-nagar',
              name: 'Azad Nagar, Andheri West',
              locality: 'Azad Nagar, Andheri West',
              city: 'Mumbai',
              state: 'Maharashtra',
              pincode: '400053',
              timezone: 'Asia/Kolkata',
              centroidLat: 19.1297,
              centroidLng: 72.833,
              active: true,
              version: 1,
              updatedByName: 'System Seed',
              updatedAt: '2026-01-01T00:00:00Z',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.includes('/translations/') && init?.method === 'PATCH') {
      overrides?.onReviewTranslation?.();
      return Promise.resolve(
        new Response(
          JSON.stringify({
            id: SAMPLE_HI_LABEL_ID,
            languageCode: 'hi',
            labelText: 'पंखा रिपेयर और इंस्टॉलेशन',
            translationReviewStatus: 'REVIEWED',
          }),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/visit-fees') && (!init?.method || init.method === 'GET')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: '50000000-0000-4000-8000-000000000001',
              serviceId: SAMPLE_SERVICE_ID,
              serviceName: 'Fan repair and installation',
              areaId: null,
              areaName: 'All Areas (Default)',
              version: 1,
              visitingFeePaise: 19900,
              enabled: true,
              commissionable: false,
              visitFeeAdjustableInQuote: true,
              placeholderFee: true,
              effectiveFrom: '2026-01-01T00:00:00Z',
              effectiveTo: null,
              approvalStatus: 'APPROVED',
              requiresSecondApprover: false,
              changeReason: 'Phase 2 binding placeholder seed',
              changedByName: 'System Seed',
              createdAt: '2026-01-01T00:00:00Z',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.includes('/admin/config/visit-fees/') && init?.method === 'PUT') {
      const parsed = JSON.parse(String(init.body ?? '{}')) as Record<string, unknown>;
      overrides?.onPutVisitFee?.(parsed);
      return Promise.resolve(
        new Response(
          JSON.stringify({
            id: '50000000-0000-4000-8000-000000000099',
            serviceId: SAMPLE_SERVICE_ID,
            serviceName: 'Fan repair and installation',
            areaId: null,
            areaName: 'All Areas (Default)',
            version: 2,
            visitingFeePaise: parsed.visitingFeePaise,
            enabled: true,
            commissionable: false,
            visitFeeAdjustableInQuote: true,
            placeholderFee: true,
            effectiveFrom: parsed.effectiveFrom,
            approvalStatus: 'APPROVED',
            changeReason: parsed.changeReason,
            changedByName: 'Pilot Super Admin',
          }),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/commission-rules')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: '60000000-0000-4000-8000-000000000001',
              scopeType: 'GLOBAL',
              version: 1,
              rateBps: 1200,
              minAllowedBps: 500,
              maxAllowedBps: 2500,
              repeatRateBps: null,
              includeVisitFeeInBase: false,
              includeMaterialsInBase: false,
              effectiveFrom: '2026-01-01T00:00:00Z',
              approvalStatus: 'APPROVED',
              changeReason: 'Seed 12% global default',
              changedByName: 'System Seed',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/warranty-policies')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: '90000000-0000-4000-8000-000000000001',
              serviceName: 'All Services (Default)',
              version: 1,
              durationDays: 7,
              claimWindowDays: 7,
              coveredScope: 'PLACEHOLDER (TEST MODE): 7-day warranty',
              exclusions: 'PLACEHOLDER',
              placeholderText: true,
              effectiveFrom: '2026-01-01T00:00:00Z',
              approvalStatus: 'APPROVED',
              changeReason: 'Placeholder seed',
              changedByName: 'System Seed',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/remittance-policies')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: 'a0000000-0000-4000-8000-000000000001',
              version: 1,
              cutoffDay: 'SUNDAY',
              statementDay: 'MONDAY',
              dueDay: 'WEDNESDAY',
              gracePeriodDays: 3,
              requireAdminReviewBeforePause: true,
              excludeDisputedFromPause: true,
              officialUpiIdPlaceholder: 'PLACEHOLDER-TEST-MODE@quickfix',
              officialBankNote: 'PLACEHOLDER',
              placeholder: true,
              effectiveFrom: '2026-01-01T00:00:00Z',
              approvalStatus: 'APPROVED',
              changeReason: 'Seed weekly cycle',
              changedByName: 'System Seed',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/cancellation-policies')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: '70000000-0000-4000-8000-000000000001',
              actorType: 'CUSTOMER_CANCELLATION',
              serviceName: 'All Services',
              areaName: 'All Areas',
              version: 1,
              feeEnabled: false,
              freeWindowMinutes: 0,
              noShowWaitMinutes: 15,
              lateFeePaise: 0,
              lateFeeBpsOfVisitFee: 5000,
              collectionMode: 'RECORDED_MANUAL',
              notificationText: 'Fees disabled by default',
              effectiveFrom: '2026-01-01T00:00:00Z',
              approvalStatus: 'APPROVED',
              changeReason: 'Seed default',
              changedByName: 'System Seed',
            },
          ]),
          { status: 200 }
        )
      );
    }
    if (input.endsWith('/admin/config/dispatch-policies')) {
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: '80000000-0000-4000-8000-000000000001',
              version: 1,
              waves: [
                { wave: 1, minKm: 0, maxKm: 1 },
                { wave: 2, minKm: 1, maxKm: 2 },
                { wave: 3, minKm: 2, maxKm: 3 },
              ],
              maxRadiusKm: 5,
              offerWindowSeconds: 15,
              batchSize: 3,
              operatingStartLocal: '09:00:00',
              operatingEndLocal: '21:00:00',
              timezone: 'Asia/Kolkata',
              noTechFallback: 'SCHEDULE_OR_WAITLIST',
              effectiveFrom: '2026-01-01T00:00:00Z',
              approvalStatus: 'APPROVED',
              changeReason: 'Dense urban default',
              changedByName: 'System Seed',
            },
          ]),
          { status: 200 }
        )
      );
    }
    return Promise.resolve(new Response(JSON.stringify({}), { status: 200 }));
  });
}

describe('Phase 2 Admin Configuration Screens', () => {
  beforeEach(() => {
    resetCsrfCache();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('displays NEEDS REVIEW badges in Catalogue and marks translation reviewed', async () => {
    const user = userEvent.setup();
    let reviewCalled = false;
    vi.stubGlobal(
      'fetch',
      createBaseFetchMock({
        onReviewTranslation: () => {
          reviewCalled = true;
        },
      })
    );

    render(
      <MemoryRouter initialEntries={['/catalogue']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByText('elec-fan')).toBeInTheDocument();
    expect(screen.getAllByText('NEEDS REVIEW').length).toBeGreaterThan(0);

    await user.click(screen.getByRole('button', { name: /mark reviewed/i }));
    await waitFor(() => {
      expect(reviewCalled).toBe(true);
    });
  });

  it('shows PLACEHOLDER badges on Visit Fees, previews before publishing, and sends integer paise', async () => {
    const user = userEvent.setup();
    const captured: Array<Record<string, unknown>> = [];
    vi.stubGlobal(
      'fetch',
      createBaseFetchMock({
        onPutVisitFee: (body) => {
          captured.push(body);
        },
      })
    );

    render(
      <MemoryRouter initialEntries={['/pricing']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByText(/₹199.00 \(19900 paise\)/i)).toBeInTheDocument();
    expect(screen.getAllByText(/placeholder \/ test mode/i).length).toBeGreaterThan(0);

    // Missing change reason must show validation error
    await user.click(screen.getByRole('button', { name: /preview before publishing/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/mandatory change reason/i);

    const amountInput = screen.getByLabelText(/visiting fee \(inr/i);
    await user.clear(amountInput);
    await user.type(amountInput, '249');
    await user.type(screen.getByLabelText(/change reason/i), 'Updated pilot test visiting fee');

    await user.click(screen.getByRole('button', { name: /preview before publishing/i }));
    expect(
      screen.getByRole('heading', { name: /preview visiting fee version/i })
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /confirm & publish/i }));
    await waitFor(() => {
      expect(captured).toHaveLength(1);
    });
    expect(captured[0]?.visitingFeePaise).toBe(24900);
  });

  it('validates commission allowed bounds and renders cancellation & dispatch screens', async () => {
    const user = userEvent.setup();
    vi.stubGlobal('fetch', createBaseFetchMock());

    render(
      <MemoryRouter initialEntries={['/policies/commission']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByText(/12.00% \(1200 bps\)/i)).toBeInTheDocument();

    const rateInput = screen.getByLabelText(/commission rate \(%\)/i);
    await user.clear(rateInput);
    await user.type(rateInput, '30');
    await user.type(screen.getByLabelText(/change reason/i), 'Test out of bounds');
    await user.click(screen.getByRole('button', { name: /preview before publishing/i }));

    expect(screen.getByRole('alert')).toHaveTextContent(/outside the configured allowed range/i);

    // Switch to Cancellation Rules and Dispatch Settings via nav
    await user.click(screen.getByRole('link', { name: /cancellation rules/i }));
    expect(await screen.findByText('FEES DISABLED')).toBeInTheDocument();
    expect(screen.getAllByText('RECORDED_MANUAL').length).toBeGreaterThan(0);

    await user.click(screen.getByRole('link', { name: /dispatch settings/i }));
    expect(await screen.findByText(/W1: 0–1 km/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Asia\/Kolkata/i).length).toBeGreaterThan(0);
  });
});
