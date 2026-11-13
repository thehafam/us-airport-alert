import type { AirportStatus, Level } from './status.js';

export type ChangeKind = 'NEW' | 'ESCALATED' | 'IMPROVED' | 'CLEARED' | 'UPDATED';

export interface Change { code: string; kind: ChangeKind; from: Level; to: Level; status?: AirportStatus }

/** Firestore meta/index 단일 문서 — 폴링 1회당 read 1회 */
export interface StatusIndex { levels: Record<string, Level>; sigs: Record<string, string> }

export const EMPTY_INDEX: StatusIndex = { levels: {}, sigs: {} };

export function diffStatuses(prev: StatusIndex, next: Map<string, AirportStatus>): Change[] {
  const changes: Change[] = [];
  for (const s of next.values()) {
    const from = prev.levels[s.code] ?? 0;
    const kind: ChangeKind | null =
      from === 0 ? 'NEW'
      : s.level > from ? 'ESCALATED'
      : s.level < from ? 'IMPROVED'
      : prev.sigs[s.code] !== s.signature ? 'UPDATED' : null;
    if (kind) changes.push({ code: s.code, kind, from, to: s.level, status: s });
  }
  for (const [code, from] of Object.entries(prev.levels)) {
    if (from > 0 && !next.has(code)) changes.push({ code, kind: 'CLEARED', from, to: 0 });
  }
  return changes;
}

/** 레벨 변화만 푸시 (UPDATED는 대시보드만 갱신 → 알림 스팸 방지) */
export const shouldNotify = (c: Change) => c.kind !== 'UPDATED';

export function toIndex(next: Map<string, AirportStatus>): StatusIndex {
  const idx: StatusIndex = { levels: {}, sigs: {} };
  for (const s of next.values()) { idx.levels[s.code] = s.level; idx.sigs[s.code] = s.signature; }
  return idx;
}
