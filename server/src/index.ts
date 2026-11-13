import { initializeApp } from 'firebase-admin/app';
import { onSchedule } from 'firebase-functions/v2/scheduler';
import { onCall } from 'firebase-functions/v2/https';
import { REGION, POLL_SCHEDULE } from './config.js';
import { fetchFaaSnapshot } from './faa/fetcher.js';
import { firestoreStatusStore } from './store/statusStore.js';
import { fcmNotifier } from './notify/notifier.js';
import { isUsAirport } from './airports/index.js';
import { runPoll } from './jobs/poll.js';
import { handleSetWatchlist } from './api/watchlist.js';

initializeApp();

export const pollFaa = onSchedule(
  { schedule: POLL_SCHEDULE, region: REGION, timeoutSeconds: 60, memory: '256MiB', retryCount: 0 },
  async () => {
    try {
      const r = await runPoll({
        fetchSnapshot: () => fetchFaaSnapshot(),
        store: firestoreStatusStore(),
        notifier: fcmNotifier(),
        isTracked: isUsAirport,
      });
      console.log('poll', r);
    } catch (e) {
      console.error('poll failed', e); // 다음 스케줄에서 자연 재시도
    }
  },
);

export const setWatchlist = onCall({ region: REGION }, handleSetWatchlist);
