import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { parseFaaXml, toMinutes } from '../src/faa/parser.js';

const xml = readFileSync(new URL('./fixtures/faa-sample.xml', import.meta.url), 'utf8');

test('toMinutes', () => {
  assert.equal(toMinutes('2 hours and 18 minutes'), 138);
  assert.equal(toMinutes('1 hour and 1 minute'), 61);
  assert.equal(toMinutes('34 minutes'), 34);
  assert.equal(toMinutes('n/a'), undefined);
});

test('parses all delay types from real FAA sample', () => {
  const s = parseFaaXml(xml);
  assert.ok(s.updatedAt);
  const types = new Set(s.events.map((e) => e.type));
  for (const t of ['GROUND_STOP', 'GROUND_DELAY', 'DEPARTURE_DELAY', 'CLOSURE']) assert.ok(types.has(t as any), t);
  const sfo = s.events.find((e) => e.airport === 'SFO' && e.type === 'GROUND_DELAY');
  assert.equal(sfo?.avgMin, 138);
  assert.equal(s.events.find((e) => e.airport === 'LAX' && e.type === 'CLOSURE')?.partial, true);
  assert.equal(s.events.find((e) => e.airport === 'SNA' && e.type === 'CLOSURE')?.partial, false);
});

test('single-element lists and empty doc', () => {
  const one = `<AIRPORT_STATUS_INFORMATION><Update_Time>t</Update_Time><Delay_type><Name>x</Name>
    <Arrival_Departure_Delay_List><Delay><ARPT>JFK</ARPT><Reason>wx</Reason>
    <Arrival_Departure Type="Arrival"><Min>15 minutes</Min><Max>30 minutes</Max><Trend>Steady</Trend></Arrival_Departure>
    </Delay></Arrival_Departure_Delay_List></Delay_type></AIRPORT_STATUS_INFORMATION>`;
  const s = parseFaaXml(one);
  assert.deepEqual(s.events.map((e) => [e.airport, e.type, e.maxMin]), [['JFK', 'ARRIVAL_DELAY', 30]]);
  assert.equal(parseFaaXml('<AIRPORT_STATUS_INFORMATION><Update_Time>t</Update_Time></AIRPORT_STATUS_INFORMATION>').events.length, 0);
  assert.throws(() => parseFaaXml('<foo/>'));
});
