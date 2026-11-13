import type { AirportEvent } from '../faa/types.js';
import type { Change } from './diff.js';
import { eventLevel } from './status.js';

const LABEL = { 0: 'Normal', 1: 'Delays', 2: 'Ground Stop', 3: 'Airport Closed' } as const;

const fmt = (m?: number) => (m == null ? '?' : m >= 60 ? `${Math.floor(m / 60)}h ${m % 60}m` : `${m}m`);

function describe(e: AirportEvent): string {
  switch (e.type) {
    case 'GROUND_STOP': return `Ground stop (${e.reason})${e.endTime ? ` until ${e.endTime}` : ''}`;
    case 'GROUND_DELAY': return `Avg delay ${fmt(e.avgMin)}, max ${fmt(e.maxMin)} (${e.reason})`;
    case 'DEPARTURE_DELAY':
    case 'ARRIVAL_DELAY':
      return `${e.type === 'ARRIVAL_DELAY' ? 'Arrival' : 'Departure'} delays ${fmt(e.minMin)}–${fmt(e.maxMin)}${e.trend ? `, ${e.trend.toLowerCase()}` : ''}`;
    case 'CLOSURE': return `Closed${e.reopen ? ` until ${e.reopen}` : ''}`;
  }
}

export function buildMessage(c: Change, name: string, now = new Date()): { title: string; body: string } {
  if (c.kind === 'CLEARED') return { title: `✅ ${c.code} back to normal`, body: `${name}: no active FAA delays.` };
  const top = [...(c.status?.events ?? [])].sort((a, b) => eventLevel(b, now) - eventLevel(a, now))[0];
  const icon = c.kind === 'IMPROVED' ? '↘️' : c.to >= 2 ? '🛑' : '⚠️';
  return { title: `${icon} ${c.code}: ${LABEL[c.to]}`, body: `${name} — ${top ? describe(top) : LABEL[c.to]}` };
}
