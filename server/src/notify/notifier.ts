import { getMessaging } from 'firebase-admin/messaging';
import { type Change, shouldNotify } from '../core/diff.js';
import { buildMessage } from '../core/message.js';
import { airportName } from '../airports/index.js';
import { topicOf } from '../config.js';

export interface Notifier { send(changes: Change[]): Promise<{ sent: number; failed: number }> }

export function fcmNotifier(): Notifier {
  const fcm = getMessaging();
  return {
    async send(changes) {
      const targets = changes.filter(shouldNotify);
      const results = await Promise.allSettled(targets.map((c) => {
        const { title, body } = buildMessage(c, airportName(c.code));
        return fcm.send({
          topic: topicOf(c.code),
          notification: { title, body },
          data: { code: c.code, level: String(c.to), kind: c.kind },
          android: {
            priority: 'high',
            collapseKey: topicOf(c.code),
            ttl: 3600_000,
            notification: { channelId: 'airport_alerts', tag: c.code }, // 같은 공항 알림은 덮어쓰기
          },
        });
      }));
      const failed = results.filter((r) => r.status === 'rejected');
      failed.forEach((r) => console.error('FCM send failed', (r as PromiseRejectedResult).reason));
      return { sent: results.length - failed.length, failed: failed.length };
    },
  };
}
