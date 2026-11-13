import { getFirestore, FieldValue } from 'firebase-admin/firestore';
import { EMPTY_INDEX, type Change, type StatusIndex } from '../core/diff.js';
import { airportName } from '../airports/index.js';

export interface StatusStore {
  load(): Promise<{ index: StatusIndex; faaUpdatedAt: string }>;
  commit(changes: Change[], index: StatusIndex, faaUpdatedAt: string): Promise<void>;
}

/**
 * meta/index           : { levels, sigs, faaUpdatedAt }  (서버 전용)
 * airportStatus/{code} : { code, name, level, events, faaUpdatedAt, updatedAt } (앱 구독용)
 */
export function firestoreStatusStore(): StatusStore {
  const db = getFirestore();
  const metaRef = db.doc('meta/index');
  return {
    async load() {
      const d = (await metaRef.get()).data();
      return {
        index: d ? { levels: d.levels ?? {}, sigs: d.sigs ?? {} } : EMPTY_INDEX,
        faaUpdatedAt: d?.faaUpdatedAt ?? '',
      };
    },
    async commit(changes, index, faaUpdatedAt) {
      // 배치 한도 500 → 450 단위 분할
      for (let i = 0; i < changes.length || i === 0; i += 450) {
        const batch = db.batch();
        for (const c of changes.slice(i, i + 450)) {
          batch.set(db.doc(`airportStatus/${c.code}`), {
            code: c.code, name: airportName(c.code), level: c.to,
            events: c.status?.events.map(stripUndefined) ?? [],
            faaUpdatedAt, updatedAt: FieldValue.serverTimestamp(),
          });
        }
        if (i + 450 >= changes.length) batch.set(metaRef, { ...index, faaUpdatedAt });
        await batch.commit();
      }
    },
  };
}

const stripUndefined = <T extends object>(o: T) =>
  Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
