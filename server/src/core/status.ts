import type { AirportEvent } from '../faa/types.js';

/** 0 정상 · 1 지연 · 2 운항중단(Ground Stop) · 3 공항폐쇄 */
export type Level = 0 | 1 | 2 | 3;

export interface AirportStatus {
  code: string;
  level: Level;
  events: AirportEvent[];
  signature: string;   // 의미있는 변화 감지용
}

const notamTime = (s: string) =>
  new Date(Date.UTC(2000 + +s.slice(0, 2), +s.slice(2, 4) - 1, +s.slice(4, 6), +s.slice(6, 8), +s.slice(8, 10)));

/** NOTAM 말미 "YYMMDDHHMM-YYMMDDHHMM" 기간 및 "DLY HHMM-HHMM" 일일 시간대(UTC) 체크 */
export function isClosureActive(reason: string, now: Date): boolean {
  const range = /(\d{10})-(\d{10})\s*$/.exec(reason.trim());
  if (range && (now < notamTime(range[1]) || now > notamTime(range[2]))) return false;
  const dly = /\bDLY\s+(\d{4})-(\d{4})\b/.exec(reason);
  if (dly) {
    const cur = now.getUTCHours() * 100 + now.getUTCMinutes();
    const [a, b] = [+dly[1], +dly[2]];
    return a <= b ? cur >= a && cur < b : cur >= a || cur < b;
  }
  return true;
}

export function eventLevel(e: AirportEvent, now: Date): Level {
  switch (e.type) {
    case 'GROUND_STOP': return 2;
    case 'CLOSURE': return !e.partial && isClosureActive(e.reason, now) ? 3 : 0;
    default: return 1;
  }
}

const bucket = (m?: number) => (m == null ? '' : Math.round(m / 15)); // 15분 단위 변화만 반영

export function summarize(
  events: AirportEvent[], now: Date, isTracked: (code: string) => boolean,
): Map<string, AirportStatus> {
  const map = new Map<string, AirportStatus>();
  for (const e of events) {
    const lv = eventLevel(e, now);
    if (lv === 0 || !isTracked(e.airport)) continue;
    const s = map.get(e.airport) ?? { code: e.airport, level: 0, events: [], signature: '' };
    s.events.push(e);
    s.level = Math.max(s.level, lv) as Level;
    map.set(e.airport, s);
  }
  for (const s of map.values()) {
    s.signature = s.events
      .map((e) => [e.type, e.reason, bucket(e.maxMin ?? e.avgMin), e.endTime ?? e.reopen ?? ''].join('|'))
      .sort().join(';');
  }
  return map;
}
