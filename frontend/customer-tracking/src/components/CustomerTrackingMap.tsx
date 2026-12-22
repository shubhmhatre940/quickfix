import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef } from 'react';
import type { CustomerTrackingViewDto } from '../api/client';

const AZAD_NAGAR_CENTER: [number, number] = [19.133, 72.8295];
const DEFAULT_TILE_URL = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';
const DEFAULT_ATTRIBUTION = '© OpenStreetMap contributors';

function resolveTileUrl(): string {
  const configured = import.meta.env.VITE_MAP_TILE_URL || DEFAULT_TILE_URL;
  const apiKey = import.meta.env.VITE_MAP_TILE_API_KEY || '';
  return configured.replace('{apikey}', encodeURIComponent(apiKey));
}

function resolveAttribution(): string {
  return import.meta.env.VITE_MAP_ATTRIBUTION || DEFAULT_ATTRIBUTION;
}

function markerColors(status?: string): { fill: string; stroke: string; label: string } {
  switch (status) {
    case 'LIVE':
      return { fill: '#10b981', stroke: '#065f46', label: 'LIVE' };
    case 'DEGRADED':
      return { fill: '#fbbf24', stroke: '#92400e', label: 'DEGRADED' };
    case 'STALE':
      return { fill: '#f87171', stroke: '#991b1b', label: 'Last known (STALE — NOT LIVE)' };
    default:
      return { fill: '#94a3b8', stroke: '#475569', label: 'Last known' };
  }
}

interface CustomerTrackingMapProps {
  view: CustomerTrackingViewDto;
}

export function CustomerTrackingMap({ view }: CustomerTrackingMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el || mapRef.current) {
      return;
    }

    const initialCenter: [number, number] =
      typeof view.technicianLatitude === 'number' && typeof view.technicianLongitude === 'number'
        ? [view.technicianLatitude, view.technicianLongitude]
        : typeof view.destinationLatitude === 'number' &&
            typeof view.destinationLongitude === 'number'
          ? [view.destinationLatitude, view.destinationLongitude]
          : AZAD_NAGAR_CENTER;

    const map = L.map(el, {
      center: initialCenter,
      zoom: 15,
      scrollWheelZoom: true,
    });

    L.tileLayer(resolveTileUrl(), {
      attribution: resolveAttribution(),
      maxZoom: 19,
    }).addTo(map);

    const group = L.layerGroup().addTo(map);
    mapRef.current = map;
    layerGroupRef.current = group;

    return () => {
      map.remove();
      mapRef.current = null;
      layerGroupRef.current = null;
    };
    // Initialize map once per mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const group = layerGroupRef.current;
    if (!map || !group) {
      return;
    }
    group.clearLayers();

    const points: [number, number][] = [];

    if (
      typeof view.technicianLatitude === 'number' &&
      typeof view.technicianLongitude === 'number'
    ) {
      const style = markerColors(view.locationStatus);
      const techPoint: [number, number] = [view.technicianLatitude, view.technicianLongitude];
      points.push(techPoint);
      L.circleMarker(techPoint, {
        radius: 10,
        color: style.stroke,
        weight: 3,
        fillColor: style.fill,
        fillOpacity: view.locationStatus === 'STALE' ? 0.55 : 0.92,
      })
        .bindPopup(
          `<strong>${escapeHtml(view.technicianFirstName ?? 'Technician')}</strong><br/>${escapeHtml(style.label)}`
        )
        .addTo(group);
    }

    if (
      typeof view.destinationLatitude === 'number' &&
      typeof view.destinationLongitude === 'number'
    ) {
      const destPoint: [number, number] = [view.destinationLatitude, view.destinationLongitude];
      points.push(destPoint);
      L.circleMarker(destPoint, {
        radius: 9,
        color: '#1d4ed8',
        weight: 2,
        fillColor: '#93c5fd',
        fillOpacity: 0.85,
      })
        .bindPopup(
          `<strong>Service Location</strong><br/>${escapeHtml(view.localitySummary ?? '')}`
        )
        .addTo(group);
    }

    if (points.length === 2 && typeof map.fitBounds === 'function') {
      map.fitBounds(points, { padding: [36, 36], maxZoom: 16 });
    } else if (points.length === 1 && typeof map.setView === 'function') {
      map.setView(points[0]!, 15);
    }
  }, [view]);

  return (
    <div
      ref={containerRef}
      className="qf-map"
      role="region"
      aria-label="Live tracking map showing your assigned technician and service location"
    />
  );
}

function escapeHtml(value: string): string {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}
