import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import path from 'node:path';
import test from 'node:test';
import {
  alignKeys,
  findRecordings,
  findTeleports,
  keysCsv,
  parseKeyLog,
  pickRecording,
} from '../lib/keys.mjs';

const LOG = [
  '# minelock key log',
  '# started,2026-12-17T03:32:28.5204771-05:00',
  '# frequency,10000000',
  't_ms,key,state,injected',
  '1000.000,f13,down,1',
  '1010.000,f13,up,1',
  '3000.000,kp1,down,0',
  '3080.000,kp1,up,0',
  '4000.000,w,down,0',
  '4120.500,lshift,down,0',
  '4200.000,w,up,0',
  '9000.000,f15,down,1',
  '12000.000,f13,down,1',
  '13000.000,f15,down,1',
].join('\r\n');

test('parseKeyLog reads the start time and every event', () => {
  const { started, events } = parseKeyLog(LOG);
  assert.equal(started, '2026-12-17T03:32:28.5204771-05:00');
  assert.equal(events.length, 10);
  assert.deepEqual(events[5], { t: 4.1205, key: 'lshift', down: true, injected: false });
  assert.equal(events[0].injected, true);
});

test('recordings pair each start press with the next stop press', () => {
  const recordings = findRecordings(parseKeyLog(LOG).events);
  assert.deepEqual(recordings, [
    { start: 1, stop: 9 },
    { start: 12, stop: 13 },
  ]);
  assert.equal(pickRecording(recordings, 7.9), 0);
  assert.equal(pickRecording(recordings, 1.2), 1);
  assert.equal(pickRecording([], 5), -1);
});

test('teleports are camera jumps farther than the speed allows between readable frames', () => {
  const row = (t, x) => ({ t, overlay: { pos: x === null ? null : { x, y: 0, z: 0 } } });
  const rows = [row(0, 0), row(0.1, 10), row(0.2, null), row(0.3, 900), row(0.4, 905)];
  assert.deepEqual(findTeleports(rows), [0.3]);
});

test('a short hop between stations counts, a fast move across unreadable frames does not', () => {
  const dt = 1 / 120;
  const row = (i, x, total) => ({
    t: i * dt,
    overlay: { pos: x === null ? null : { x, y: 0, z: 0 }, vel: { total } },
  });
  // Standing still, then a 68 unit hop to the next station.
  const hop = [row(0, 0, 0), row(1, 0, 0), row(2, 68, 0), row(3, 68, 0)];
  assert.deepEqual(findTeleports(hop), [2 * dt]);
  // Moving at 500 u/s with 10 unreadable frames between two readable ones.
  const fast = [row(0, 0, 500), ...Array.from({ length: 10 }, (_, i) => row(i + 1, null, 500))];
  fast.push(row(11, (500 * 11) / 120, 500));
  assert.deepEqual(findTeleports(fast), []);
});

test('alignKeys anchors on the start press, then on the teleport delay', () => {
  const { events } = parseKeyLog(LOG);
  const recording = findRecordings(events)[0];
  // kp1 is pressed 2.000 s after F13; its teleport shows at 2.050 s in the video.
  const aligned = alignKeys(events, recording, [2.05, 6.5]);
  assert.equal(aligned.lags.length, 1);
  assert.ok(Math.abs(aligned.offset - 0.05) < 1e-9);
  const w = aligned.events.find((e) => e.key === 'w' && e.down);
  assert.ok(Math.abs(w.t - 3.05) < 1e-9);
  assert.equal(aligned.events.at(-1).key, 'f15');
  assert.equal(keysCsv(aligned.events.slice(0, 1)), 't,key,state,injected\n0.0500,f13,down,1\n');
});

test('alignKeys finds a teleport that shows before its press', () => {
  const { events } = parseKeyLog(LOG);
  // The video starts 38 ms after F13, so the teleport of kp1 shows at 1.962 s in F13 time.
  const aligned = alignKeys(events, findRecordings(events)[0], [1.962]);
  assert.equal(aligned.lags.length, 1);
  assert.ok(Math.abs(aligned.offset + 0.038) < 1e-9);
});

test('alignKeys keeps the start press anchor when no teleport follows a station key', () => {
  const { events } = parseKeyLog(LOG);
  const aligned = alignKeys(events, findRecordings(events)[0], []);
  assert.equal(aligned.offset, 0);
  assert.deepEqual(aligned.lags, []);
});

// The logger itself needs Windows: its self test checks the key table, the line format and
// that the keyboard hook installs.
const powershell =
  process.platform === 'win32' &&
  spawnSync('powershell', ['-NoProfile', '-Command', 'exit 0']).status === 0;
test('keys.ps1 self test', { skip: !powershell && 'needs Windows PowerShell' }, () => {
  const script = path.join(import.meta.dirname, '..', 'keys.ps1');
  const result = spawnSync(
    'powershell',
    ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', script, '-SelfTest'],
    { encoding: 'utf8' },
  );
  assert.equal(result.status, 0, result.stderr || result.stdout);
  assert.match(result.stdout, /self test passed/);
});
