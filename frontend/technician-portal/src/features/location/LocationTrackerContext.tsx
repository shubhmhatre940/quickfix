import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import {
  technicianApi,
  TechnicianApiError,
  type LocationMode,
  type LocationUpdateRequest,
  type PresenceSessionView,
  type TechnicianProfileResponse,
} from '../../api/client';
import { useTechnicianAuth } from '../../auth/useTechnicianAuth';
import type { Locale } from '../../i18n/translations';
import { useI18n } from '../../i18n/useI18n';
import { LocationTrackerContext } from './useLocationTracker';

const FALLBACK_WAITING_SECONDS = 30;
const FALLBACK_EN_ROUTE_SECONDS = 10;
const BASE_RETRY_MS = 5000;
const MAX_RETRY_MS = 30000;

function isValidLocale(value: string | undefined): value is Locale {
  return value === 'en' || value === 'hi' || value === 'mr';
}

export function LocationTrackerProvider({ children }: { children: ReactNode }) {
  const { principal } = useTechnicianAuth();
  const { t, setLocale } = useI18n();

  const [profile, setProfile] = useState<TechnicianProfileResponse | null>(null);
  const [presence, setPresence] = useState<PresenceSessionView | null>(null);
  const [loading, setLoading] = useState(true);
  const [actionBusy, setActionBusy] = useState(false);
  const [watchActive, setWatchActive] = useState(false);
  const [networkLost, setNetworkLost] = useState(false);
  const [pendingRetryCount, setPendingRetryCount] = useState(0);
  const [lastThrottled, setLastThrottled] = useState(false);
  const [locationError, setLocationError] = useState<string | null>(null);
  const [poorAccuracyMeters, setPoorAccuracyMeters] = useState<number | null>(null);

  const watchIdRef = useRef<number | null>(null);
  const retryTimerRef = useRef<number | null>(null);
  const pendingPayloadRef = useRef<LocationUpdateRequest | null>(null);
  const retryAttemptsRef = useRef<number>(0);
  const lastSentEpochMsRef = useRef<number>(0);
  const isOnlineRef = useRef<boolean>(false);
  const goingOnlineRef = useRef<boolean>(false);
  const presenceRef = useRef<PresenceSessionView | null>(null);
  const localeSyncedRef = useRef<boolean>(false);

  useEffect(() => {
    presenceRef.current = presence;
    isOnlineRef.current = Boolean(presence?.online);
  }, [presence]);

  const stopBrowserWatch = useCallback(() => {
    if (watchIdRef.current !== null && typeof navigator !== 'undefined' && navigator.geolocation) {
      navigator.geolocation.clearWatch(watchIdRef.current);
      watchIdRef.current = null;
    }
    if (retryTimerRef.current !== null) {
      window.clearTimeout(retryTimerRef.current);
      retryTimerRef.current = null;
    }
    pendingPayloadRef.current = null;
    retryAttemptsRef.current = 0;
    goingOnlineRef.current = false;
    setWatchActive(false);
    setPendingRetryCount(0);
  }, []);

  const refreshState = useCallback(async () => {
    if (!principal) {
      setProfile(null);
      setPresence(null);
      setLoading(false);
      return;
    }
    try {
      const [loadedProfile, loadedPresence] = await Promise.all([
        technicianApi.getProfile(),
        technicianApi.getPresence(),
      ]);
      setProfile(loadedProfile);
      setPresence(loadedPresence);
      if (!localeSyncedRef.current && isValidLocale(loadedProfile.preferredLanguage)) {
        localeSyncedRef.current = true;
        setLocale(loadedProfile.preferredLanguage);
      }
      if (!loadedPresence.online) {
        stopBrowserWatch();
      }
    } catch {
      // Keep previous state visible; individual screens display errors if needed
    } finally {
      setLoading(false);
    }
  }, [principal, setLocale, stopBrowserWatch]);

  useEffect(() => {
    localeSyncedRef.current = false;
    if (!principal) {
      stopBrowserWatch();
      setProfile(null);
      setPresence(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    void refreshState();
  }, [principal, refreshState, stopBrowserWatch]);

  useEffect(() => {
    return () => {
      stopBrowserWatch();
    };
  }, [stopBrowserWatch]);

  const transmitLocation = useCallback(
    async (payload: LocationUpdateRequest): Promise<void> => {
      try {
        const result = await technicianApi.sendLocation(payload);
        lastSentEpochMsRef.current = Date.now();
        pendingPayloadRef.current = null;
        retryAttemptsRef.current = 0;
        setNetworkLost(false);
        setPendingRetryCount(0);
        setLocationError(null);
        setLastThrottled(Boolean(result.throttled));
        if (result.locationState === 'DEGRADED' && typeof result.accuracyM === 'number') {
          setPoorAccuracyMeters(result.accuracyM);
        } else {
          setPoorAccuracyMeters(null);
        }
        setPresence((prev) =>
          prev
            ? {
                ...prev,
                status: result.presenceStatus ?? prev.status,
                locationState: result.locationState ?? prev.locationState,
                latestAccuracyM: result.accuracyM ?? prev.latestAccuracyM,
                latestLocationAt: result.recordedAt ?? prev.latestLocationAt,
                lastSeenAt: result.serverReceivedAt ?? prev.lastSeenAt,
              }
            : prev
        );
      } catch (err) {
        if (err instanceof TechnicianApiError) {
          if (err.status === 409) {
            stopBrowserWatch();
            setLocationError(err.message);
            void refreshState();
            return;
          }
          if (err.status === 400 || err.status === 403 || err.status === 429) {
            setLocationError(err.message);
            return;
          }
        }
        // Network error or transient server error: never claim LIVE, queue retry
        pendingPayloadRef.current = payload;
        retryAttemptsRef.current += 1;
        setNetworkLost(true);
        setPendingRetryCount(retryAttemptsRef.current);
        setLocationError(t.errNetworkRetry);

        if (retryTimerRef.current !== null) {
          window.clearTimeout(retryTimerRef.current);
        }
        const delay = Math.min(
          BASE_RETRY_MS * Math.pow(2, retryAttemptsRef.current - 1),
          MAX_RETRY_MS
        );
        retryTimerRef.current = window.setTimeout(() => {
          retryTimerRef.current = null;
          if (pendingPayloadRef.current && isOnlineRef.current) {
            void transmitLocation(pendingPayloadRef.current);
          }
        }, delay);
      }
    },
    [refreshState, stopBrowserWatch, t.errNetworkRetry]
  );

  useEffect(() => {
    const handleOnline = () => {
      if (pendingPayloadRef.current && isOnlineRef.current) {
        void transmitLocation(pendingPayloadRef.current);
      }
    };
    window.addEventListener('online', handleOnline);
    return () => window.removeEventListener('online', handleOnline);
  }, [transmitLocation]);

  const handleGeolocationSuccess = useCallback(
    async (position: GeolocationPosition) => {
      const recordedAt = new Date(position.timestamp || Date.now()).toISOString();
      const accuracyM = Number.isFinite(position.coords.accuracy) ? position.coords.accuracy : 50;
      const latitude = position.coords.latitude;
      const longitude = position.coords.longitude;

      if (!isOnlineRef.current) {
        if (!goingOnlineRef.current) {
          return;
        }
        goingOnlineRef.current = false;
        setActionBusy(true);
        try {
          const onlineSession = await technicianApi.goOnline({
            latitude,
            longitude,
            accuracyM,
            recordedAt,
            source: 'BROWSER_GEOLOCATION',
          });
          lastSentEpochMsRef.current = Date.now();
          setPresence(onlineSession);
          setNetworkLost(false);
          setLocationError(null);
          if (
            onlineSession.locationState === 'DEGRADED' &&
            typeof onlineSession.latestAccuracyM === 'number'
          ) {
            setPoorAccuracyMeters(onlineSession.latestAccuracyM);
          } else {
            setPoorAccuracyMeters(null);
          }
        } catch (err) {
          stopBrowserWatch();
          if (err instanceof TechnicianApiError) {
            setLocationError(err.message);
          } else {
            setLocationError(t.errOnlineFailed);
          }
        } finally {
          setActionBusy(false);
        }
        return;
      }

      // Already online -> enforce configured cadence for WAITING vs EN_ROUTE
      const current = presenceRef.current;
      const intervalSeconds =
        current?.locationMode === 'EN_ROUTE'
          ? (current.enRouteIntervalSeconds ?? FALLBACK_EN_ROUTE_SECONDS)
          : (current?.waitingIntervalSeconds ?? FALLBACK_WAITING_SECONDS);
      const elapsedMs = Date.now() - lastSentEpochMsRef.current;
      if (elapsedMs < intervalSeconds * 1000 && !pendingPayloadRef.current) {
        return;
      }

      await transmitLocation({
        latitude,
        longitude,
        accuracyM,
        recordedAt,
        source: 'BROWSER_GEOLOCATION',
      });
    },
    [stopBrowserWatch, t.errOnlineFailed, transmitLocation]
  );

  const handleGeolocationError = useCallback(
    (geoError: GeolocationPositionError) => {
      if (geoError.code === 1) {
        // PERMISSION_DENIED
        stopBrowserWatch();
        setLocationError(t.errPermissionDenied);
        if (isOnlineRef.current) {
          void technicianApi
            .reportLocationIssue({
              locationState: 'PERMISSION_DENIED',
              detail: 'Browser geolocation permission denied',
            })
            .then((updated) => setPresence(updated))
            .catch(() => undefined);
        }
        return;
      }
      if (geoError.code === 2) {
        // POSITION_UNAVAILABLE (GPS off)
        setLocationError(t.errGpsUnavailable);
        if (isOnlineRef.current) {
          void technicianApi
            .reportLocationIssue({
              locationState: 'GPS_UNAVAILABLE',
              detail: 'Browser reported GPS / position unavailable',
            })
            .then((updated) => setPresence(updated))
            .catch(() => undefined);
        } else {
          stopBrowserWatch();
        }
        return;
      }
      // TIMEOUT (code 3)
      setLocationError(t.errGpsTimeout);
      if (!isOnlineRef.current) {
        stopBrowserWatch();
      }
    },
    [stopBrowserWatch, t.errGpsTimeout, t.errGpsUnavailable, t.errPermissionDenied]
  );

  const startGoOnline = useCallback(() => {
    setLocationError(null);
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setLocationError(t.errGeolocationUnsupported);
      return;
    }
    stopBrowserWatch();
    goingOnlineRef.current = true;
    setWatchActive(true);

    watchIdRef.current = navigator.geolocation.watchPosition(
      (pos) => {
        void handleGeolocationSuccess(pos);
      },
      (err) => {
        handleGeolocationError(err);
      },
      {
        enableHighAccuracy: true,
        maximumAge: 5000,
        timeout: 15000,
      }
    );
  }, [
    handleGeolocationError,
    handleGeolocationSuccess,
    stopBrowserWatch,
    t.errGeolocationUnsupported,
  ]);

  const goOffline = useCallback(async () => {
    stopBrowserWatch();
    setNetworkLost(false);
    setLocationError(null);
    setPoorAccuracyMeters(null);
    setLastThrottled(false);
    setActionBusy(true);
    try {
      const updated = await technicianApi.goOffline();
      setPresence(updated);
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setLocationError(err.message);
      }
    } finally {
      setActionBusy(false);
    }
  }, [stopBrowserWatch]);

  const pauseAvailability = useCallback(async () => {
    setActionBusy(true);
    setLocationError(null);
    try {
      const updated = await technicianApi.pausePresence();
      setPresence(updated);
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setLocationError(err.message);
      }
    } finally {
      setActionBusy(false);
    }
  }, []);

  const resumeAvailability = useCallback(async () => {
    setActionBusy(true);
    setLocationError(null);
    try {
      const updated = await technicianApi.resumePresence();
      setPresence(updated);
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setLocationError(err.message);
      }
    } finally {
      setActionBusy(false);
    }
  }, []);

  const renewSession = useCallback(async () => {
    setActionBusy(true);
    setLocationError(null);
    try {
      const updated = await technicianApi.renewOnlineSession();
      setPresence(updated);
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setLocationError(err.message);
      }
    } finally {
      setActionBusy(false);
    }
  }, []);

  const switchLocationMode = useCallback(async (mode: LocationMode) => {
    setActionBusy(true);
    setLocationError(null);
    try {
      const updated = await technicianApi.updateLocationMode({ locationMode: mode });
      setPresence(updated);
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setLocationError(err.message);
      }
    } finally {
      setActionBusy(false);
    }
  }, []);

  const clearLocationError = useCallback(() => setLocationError(null), []);

  return (
    <LocationTrackerContext.Provider
      value={{
        profile,
        presence,
        loading,
        actionBusy,
        watchActive,
        networkLost,
        pendingRetryCount,
        lastThrottled,
        locationError,
        poorAccuracyMeters,
        refreshState,
        startGoOnline,
        goOffline,
        pauseAvailability,
        resumeAvailability,
        renewSession,
        switchLocationMode,
        clearLocationError,
      }}
    >
      {children}
    </LocationTrackerContext.Provider>
  );
}
