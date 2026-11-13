import type { FaaSnapshot } from '../faa/types.js';
import { summarize } from '../core/status.js';
import { diffStatuses, toIndex } from '../core/diff.js';
import type { StatusStore } from '../store/statusStore.js';
import type { Notifier } from '../notify/notifier.js';

export interface PollDeps {
  fetchSnapshot: () => Promise<FaaSnapshot>;
  store: StatusStore;
  notifier: Notifier;
  isTracked: (code: string) => boolean;
  now?: () => Date;
}

export async function runPoll(d: PollDeps) {
  const [snap, { index, faaUpdatedAt }] = await Promise.all([d.fetchSnapshot(), d.store.load()]);
  if (snap.updatedAt && snap.updatedAt === faaUpdatedAt) return { skipped: true as const };

  const next = summarize(snap.events, d.now?.() ?? new Date(), d.isTracked);
  const changes = diffStatuses(index, next);
  if (changes.length === 0) return { skipped: true as const };

  // 알림 먼저 → 저장 실패 시 다음 폴링에서 재전송(중복은 collapseKey/tag로 흡수). 누락보다 중복이 안전.
  const push = await d.notifier.send(changes);
  await d.store.commit(changes, toIndex(next), snap.updatedAt);
  return { skipped: false as const, changes: changes.length, ...push };
}
