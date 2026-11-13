import { HttpsError, type CallableRequest } from 'firebase-functions/v2/https';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';
import { getMessaging } from 'firebase-admin/messaging';
import { isUsAirport } from '../airports/index.js';
import { FREE_WATCHLIST_LIMIT, MAX_TOKENS_PER_USER, topicOf } from '../config.js';

interface Req { airports?: unknown; token?: unknown; notify?: unknown }

const DEAD_TOKEN = new Set(['messaging/registration-token-not-registered', 'messaging/invalid-registration-token']);

/** 관심공항 저장 + FCM topic 구독 동기화. 무료 한도는 서버에서 강제. */
export async function handleSetWatchlist(req: CallableRequest<Req>) {
  const uid = req.auth?.uid;
  if (!uid) throw new HttpsError('unauthenticated', 'Sign-in required');
  const { airports, token, notify = true } = req.data ?? {};
  if (!Array.isArray(airports) || typeof token !== 'string' || !token || typeof notify !== 'boolean') {
    throw new HttpsError('invalid-argument', 'airports[], token, notify? required');
  }
  const codes = [...new Set(airports.map((a) => String(a).trim().toUpperCase()))];
  const unknown = codes.filter((c) => !isUsAirport(c));
  if (unknown.length) throw new HttpsError('invalid-argument', `Unknown airport: ${unknown.join(',')}`);

  const db = getFirestore();
  const ref = db.doc(`users/${uid}`);
  const { prev, prevNotify, tokens, pro } = await db.runTransaction(async (tx) => {
    const d = (await tx.get(ref)).data() ?? {};
    const pro = d.pro === true; // pro 필드는 결제검증 함수만 기록
    if (!pro && codes.length > FREE_WATCHLIST_LIMIT) {
      throw new HttpsError('permission-denied', 'FREE_LIMIT', { limit: FREE_WATCHLIST_LIMIT });
    }
    const tokens: string[] = [token, ...((d.tokens as string[]) ?? []).filter((t) => t !== token)]
      .slice(0, MAX_TOKENS_PER_USER);
    tx.set(ref, { watchlist: codes, notify, tokens, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return { prev: (d.watchlist as string[]) ?? [], prevNotify: d.notify !== false, tokens, pro };
  });

  const subscribe = notify ? codes : [];
  const unsubscribe = (prevNotify ? prev : []).filter((c) => !subscribe.includes(c));
  const dead = await syncTopics(tokens, subscribe, unsubscribe);
  if (dead.size) await ref.update({ tokens: FieldValue.arrayRemove(...dead) });

  return { watchlist: codes, notify, pro, limit: pro ? null : FREE_WATCHLIST_LIMIT };
}

/** 구독은 멱등 → 신규 기기 토큰도 기존 공항 전체 구독. 만료 토큰 반환. */
async function syncTopics(tokens: string[], sub: string[], unsub: string[]): Promise<Set<string>> {
  const fcm = getMessaging();
  const dead = new Set<string>();
  const ops = [
    ...sub.map((c) => fcm.subscribeToTopic(tokens, topicOf(c))),
    ...unsub.map((c) => fcm.unsubscribeFromTopic(tokens, topicOf(c))),
  ];
  const results = await Promise.allSettled(ops);
  for (const r of results) {
    if (r.status === 'rejected') { console.error('topic op failed', r.reason); continue; }
    for (const e of r.value.errors) if (DEAD_TOKEN.has(e.error.code)) dead.add(tokens[e.index]);
  }
  return dead;
}
