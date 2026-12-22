import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef } from 'react';
import type { AdminMapRequestDto, AdminMapTechnicianDto } from '../../api/client';
import { formatInstant } from '../../utils/format';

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

function technicianColor(tech: AdminMapTechnicianDto): {
  fill: string;
  stroke: string;
  label: string;
} {
  if (!tech.online) {
    return { fill: '#94a3b8', stroke: '#475569', label: 'OFFLINE' };
  }
  if (tech.stale || tech.locationState === 'STALE') {
    return { fill: '#f87171', stroke: '#991b1b', label: 'STALE (NOT LIVE)' };
  }
  if (tech.locationState === 'DEGRADED') {
    return { fill: '#fbbf24', stroke: '#92400e', label: 'DEGRADED' };
  }
  return { fill: '#10b981', stroke: '#065f46', label: 'LIVE' };
}

interface LeafletOperationsMapProps {
  technicians: AdminMapTechnicianDto[];
  openRequests: AdminMapRequestDto[];
  selectedRequestId: string | null;
  onSelectRequest: (requestId: string) => void;
}

export function LeafletOperationsMap({
  technicians,
  openRequests,
  selectedRequestId,
  onSelectRequest,
}: LeafletOperationsMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el || mapRef.current) {
      return;
    }

    const map = L.map(el, {
      center: AZAD_NAGAR_CENTER,
      zoom: 14,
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
  }, []);

  useEffect(() => {
    const group = layerGroupRef.current;
    if (!group) {
      return;
    }
    group.clearLayers();

    technicians.forEach((tech) => {
      if (typeof tech.latitude !== 'number' || typeof tech.longitude !== 'number') {
        return;
      }
      const style = technicianColor(tech);
      const marker = L.circleMarker([tech.latitude, tech.longitude], {
        radius: 9,
        color: style.stroke,
        weight: 2,
        fillColor: style.fill,
        fillOpacity: tech.stale ? 0.55 : 0.9,
      });

      const accuracyText =
        typeof tech.accuracyMeters === 'number' ? `±${Math.round(tech.accuracyMeters)}m` : 'n/a';
      marker.bindPopup(
        `<strong>${escapeHtml(tech.displayName ?? 'Technician')}</strong><br/>` +
          `Status: <strong>${escapeHtml(style.label)}</strong> (${escapeHtml(tech.presenceStatus ?? '')})<br/>` +
          `Mode: ${escapeHtml(tech.locationMode ?? '')} · Accuracy: ${escapeHtml(accuracyText)}<br/>` +
          `Updated: ${escapeHtml(formatInstant(tech.lastUpdatedAt))}`
      );
      marker.addTo(group);
    });

    openRequests.forEach((req) => {
      if (typeof req.latitude !== 'number' || typeof req.longitude !== 'number') {
        return;
      }
      const isAlert = req.status === 'NO_TECHNICIAN';
      const isSelected = req.requestId === selectedRequestId;
      const marker = L.circleMarker([req.latitude, req.longitude], {
        radius: isSelected ? 12 : 10,
        color: isAlert ? '#b91c1c' : '#1d4ed8',
        weight: isSelected ? 4 : 2,
        fillColor: isAlert ? '#fecaca' : '#93c5fd',
        fillOpacity: 0.85,
      });
      marker.bindPopup(
        `<strong>${escapeHtml(req.bookingCode ?? 'Booking')}</strong><br/>` +
          `${escapeHtml(req.serviceName ?? '')} · ${escapeHtml(req.status ?? '')} (Wave ${req.currentWave ?? 0})<br/>` +
          `${escapeHtml(req.localitySummary ?? '')}`
      );
      if (req.requestId) {
        const reqId = req.requestId;
        marker.on('click', () => onSelectRequest(reqId));
      }
      marker.addTo(group);
    });
  }, [technicians, openRequests, selectedRequestId, onSelectRequest]);

  return (
    <div
      ref={containerRef}
      className="qf-map-canvas"
      role="region"
      aria-label="Live operations Leaflet map showing technicians and open service requests"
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
