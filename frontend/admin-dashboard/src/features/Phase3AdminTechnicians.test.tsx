import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { resetCsrfCache } from '../api/client';

const OPS_ADMIN = {
  id: '00000000-0000-0000-0000-000000000001',
  displayName: 'Operations Admin',
  role: 'OPERATIONS_ADMIN',
  mfaEnabled: true,
  lastLoginAt: '2026-12-10T09:00:00Z',
};

const TECH_ID = '00000000-0000-0000-0000-000000000099';
const DOC_ID = '00000000-0000-0000-0000-000000000088';

const TECH_SUMMARY = {
  userId: TECH_ID,
  phoneE164: '+919800000101',
  displayName: 'Ramesh Electrician',
  accountStatus: 'ACTIVE',
  verificationStatus: 'PENDING',
  activeStatus: false,
  experienceYears: 6,
  termsAcceptedForCurrentVersion: true,
  skillCount: 1,
  verifiedSkillCount: 0,
  areaCount: 1,
  documentCount: 1,
  pendingDocumentCount: 1,
};

const TECH_DETAIL = {
  userId: TECH_ID,
  phoneE164: '+919800000101',
  displayName: 'Ramesh Electrician',
  accountStatus: 'ACTIVE',
  verificationStatus: 'PENDING',
  activeStatus: false,
  profileCompletionPercent: 90,
  skills: [
    {
      id: 'skill-1',
      serviceId: 'svc-1',
      serviceName: 'Fan repair and installation',
      skillLevel: 'SENIOR',
      verified: false,
    },
  ],
  serviceAreas: [],
  documents: [
    {
      id: DOC_ID,
      documentType: 'GOVERNMENT_ID',
      originalFilename: 'synthetic-id.png',
      contentType: 'image/png',
      sizeBytes: 2048,
      reviewStatus: 'PENDING',
      syntheticTestFile: true,
    },
  ],
};

describe('Phase 3 Admin Technician Verification & Presence Screen', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    resetCsrfCache();
    vi.stubGlobal('fetch', fetchMock);
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:mock-doc');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    fetchMock.mockReset();
  });

  it('shows honest STALE presence badge, downloads private document via audited endpoint, and approves technician', async () => {
    const user = userEvent.setup();
    let approved = false;

    fetchMock.mockImplementation((input: string, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
            status: 200,
          })
        );
      }
      if (url.endsWith('/admin/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'a-csrf' }),
            { status: 200 }
          )
        );
      }
      if (url.endsWith('/admin/me')) {
        return Promise.resolve(new Response(JSON.stringify(OPS_ADMIN), { status: 200 }));
      }
      if (url.includes('/admin/technicians/presence')) {
        return Promise.resolve(
          new Response(
            JSON.stringify([
              {
                technicianId: TECH_ID,
                online: true,
                status: 'LOCATION_STALE',
                locationState: 'STALE',
                latestLocationAt: '2026-12-10T09:00:00Z',
                stale: true,
              },
            ]),
            { status: 200 }
          )
        );
      }
      if (url.endsWith(`/admin/technicians/${TECH_ID}/documents/${DOC_ID}/download`)) {
        return Promise.resolve(
          new Response(new Uint8Array([0x89, 0x50, 0x4e, 0x47]), { status: 200 })
        );
      }
      if (url.endsWith(`/admin/technicians/${TECH_ID}/verification`) && init?.method === 'PATCH') {
        approved = true;
        return Promise.resolve(
          new Response(
            JSON.stringify({
              ...TECH_DETAIL,
              verificationStatus: 'APPROVED',
              activeStatus: true,
              verifiedByName: 'Operations Admin',
            }),
            { status: 200 }
          )
        );
      }
      if (url.endsWith(`/admin/technicians/${TECH_ID}`)) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              ...TECH_DETAIL,
              verificationStatus: approved ? 'APPROVED' : 'PENDING',
              activeStatus: approved,
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/admin/technicians')) {
        return Promise.resolve(
          new Response(
            JSON.stringify([
              {
                ...TECH_SUMMARY,
                verificationStatus: approved ? 'APPROVED' : 'PENDING',
                activeStatus: approved,
              },
            ]),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify({}), { status: 200 }));
    });

    render(
      <MemoryRouter initialEntries={['/technicians']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByText('Ramesh Electrician')).toBeInTheDocument();
    expect(screen.getByText('STALE (NOT LIVE)')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /inspect & review/i }));
    expect(
      await screen.findByRole('heading', { name: /review technician: ramesh electrician/i })
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /download \(audited\)/i }));
    expect(await screen.findByText(/ADMIN_DOCUMENT_ACCESSED/i)).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText(/verification decision/i), 'APPROVED');
    await user.click(screen.getByLabelText(/active status enabled/i));
    await user.type(screen.getByLabelText(/mandatory audit reason/i), 'Synthetic docs approved');
    await user.click(screen.getByRole('button', { name: /save verification decision/i }));

    await waitFor(() => {
      expect(
        screen.getByText(/updated verification status for ramesh electrician to approved/i)
      ).toBeInTheDocument();
    });
  });
});
