import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { parseFaaXml } from '../src/faa/parser.js';
import { summarize, isClosureActive } from '../src/core/status.js';
import { diffStatuses, toIndex, EMPTY_INDEX } from '../src/core/diff.js';
import { buildMessage } from '../src/core/message.js';
import { runPoll } from '../src/jobs/poll.js';
import { isUsAirport } from '../src/airports/index.js';

const snap = parseFaaXml(readFileSync(new URL('./fixtures/faa-sample.xml', import.meta.url), 'utf8'));
const NOW = new Date('2026-11-13T23:15:00Z');

test('closure activity window', () => {
  const sna = '!SNA 11/008 SNA AD AP CLSD DLY 0730-1415 2611100730-2611211415';
  assert.equal(isClosureActive(sna, NOW), false);
  assert.equal(isClosureActive(sna, new Date('2026-11-13T08:00:00Z')), true);
  assert.equal(isClosureActive(sna, new Date('2026-12-01T08:00:00Z')), false);
});

test('summarize: US only, partial/inactive closures ignored', () => {
  const m = summarize(snap.events, NOW, isUsAirport);
  assert.deepEqual([...m.keys()].sort(), ['BOS', 'LGA', 'ORD', 'SAN', 'SFO']);
  assert.ok([...m.values()].every((s) => s.level === 1));
});

test('diff: NEW → UPDATED-free rerun → ESCALATED → CLEARED', () => {
  const next = summarize(snap.events, NOW, isUsAirport);
  assert.ok(diffStatuses(EMPTY_INDEX, next).every((c) => c.kind === 'NEW'));
  const idx = toIndex(next);
  assert.equal(diffStatuses(idx, next).length, 0);

  const gs = summarize([...snap.events, { airport: 'SFO', type: 'GROUND_STOP', reason: 'wx' }], NOW, isUsAirport);
  const c = diffStatuses(idx, gs);
  assert.deepEqual(c.map((x) => [x.code, x.kind, x.to]), [['SFO', 'ESCALATED', 2]]);
  assert.match(buildMessage(c[0], 'SFO Intl', NOW).title, /SFO: Ground Stop/);

  const cleared = diffStatuses(idx, new Map());
  assert.equal(cleared.length, 5);
  assert.ok(cleared.every((x) => x.kind === 'CLEARED'));
});

test('runPoll: notify then commit, skip unchanged FAA time', async () => {
  const calls: string[] = [];
  let saved = { index: EMPTY_INDEX, faaUpdatedAt: '' };
  const deps = {
    fetchSnapshot: async () => snap,
    store: {
      load: async () => saved,
      commit: async (_c: any, index: any, faaUpdatedAt: string) => { calls.push('commit'); saved = { index, faaUpdatedAt }; },
    },
    notifier: { send: async (c: any[]) => { calls.push('send'); return { sent: c.length, failed: 0 }; } },
    isTracked: isUsAirport,
    now: () => NOW,
  };
  const r1 = await runPoll(deps);
  assert.equal(r1.skipped, false);
  assert.deepEqual(calls, ['send', 'commit']);
  assert.deepEqual(await runPoll(deps), { skipped: true });
});
