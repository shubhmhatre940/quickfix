import { createContext, useContext } from 'react';
import type {
  LocationMode,
  PresenceSessionView,
  TechnicianProfileResponse,
} from '../../api/client';

export interface LocationTrackerContextValue {
  profile: TechnicianProfileResponse | null;
  presence: PresenceSessionView | null;
  loading: boolean;
  actionBusy: boolean;
  watchActive: boolean;
  networkLost: boolean;
  pendingRetryCount: number;
  lastThrottled: boolean;
  locationError: string | null;
  poorAccuracyMeters: number | null;
  refreshState: () => Promise<void>;
  startGoOnline: () => void;
  goOffline: () => Promise<void>;
  pauseAvailability: () => Promise<void>;
  resumeAvailability: () => Promise<void>;
  renewSession: () => Promise<void>;
  switchLocationMode: (mode: LocationMode) => Promise<void>;
  clearLocationError: () => void;
}

export const LocationTrackerContext = createContext<LocationTrackerContextValue | null>(null);

export function useLocationTracker(): LocationTrackerContextValue {
  const ctx = useContext(LocationTrackerContext);
  if (!ctx) {
    throw new Error('useLocationTracker must be used within LocationTrackerProvider');
  }
  return ctx;
}
