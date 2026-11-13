import { XMLParser } from 'fast-xml-parser';
import type { AirportEvent, FaaSnapshot } from './types.js';

// 단일 요소일 때 객체로 오는 문제 방지
const ARRAY_TAGS = new Set([
  'Delay_type', 'Program', 'Ground_Delay', 'Delay', 'Arrival_Departure', 'Airport',
]);

const parser = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: '@_',
  parseTagValue: false,
  trimValues: true,
  isArray: (name) => ARRAY_TAGS.has(name),
});

/** "2 hours and 18 minutes" → 138 */
export function toMinutes(s?: string): number | undefined {
  if (!s) return undefined;
  const h = /(\d+)\s*hour/.exec(s);
  const m = /(\d+)\s*minute/.exec(s);
  if (!h && !m) return undefined;
  return (h ? +h[1] * 60 : 0) + (m ? +m[1] : 0);
}

// "AD AP CLSD TO NON SKED ..." 처럼 특정 대상만 폐쇄 → partial
const isPartialClosure = (reason: string) => /\bCLSD TO\b/i.test(reason);

export function parseFaaXml(xml: string): FaaSnapshot {
  const root = parser.parse(xml)?.AIRPORT_STATUS_INFORMATION;
  if (!root) throw new Error('FAA XML: AIRPORT_STATUS_INFORMATION missing');

  const events: AirportEvent[] = [];
  for (const dt of root.Delay_type ?? []) {
    for (const p of dt.Ground_Stop_List?.Program ?? []) {
      events.push({ airport: p.ARPT, type: 'GROUND_STOP', reason: p.Reason ?? '', endTime: p.End_Time });
    }
    for (const g of dt.Ground_Delay_List?.Ground_Delay ?? []) {
      events.push({
        airport: g.ARPT, type: 'GROUND_DELAY', reason: g.Reason ?? '',
        avgMin: toMinutes(g.Avg), maxMin: toMinutes(g.Max),
      });
    }
    for (const d of dt.Arrival_Departure_Delay_List?.Delay ?? []) {
      for (const ad of d.Arrival_Departure ?? []) {
        events.push({
          airport: d.ARPT,
          type: ad['@_Type'] === 'Arrival' ? 'ARRIVAL_DELAY' : 'DEPARTURE_DELAY',
          reason: d.Reason ?? '',
          minMin: toMinutes(ad.Min), maxMin: toMinutes(ad.Max), trend: ad.Trend,
        });
      }
    }
    for (const a of dt.Airport_Closure_List?.Airport ?? []) {
      const reason = a.Reason ?? '';
      events.push({
        airport: a.ARPT, type: 'CLOSURE', reason,
        start: a.Start, reopen: a.Reopen, partial: isPartialClosure(reason),
      });
    }
  }
  return { updatedAt: root.Update_Time ?? '', events: events.filter((e) => !!e.airport) };
}
