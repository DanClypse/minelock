import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { findRuns, readFrames } from '../extract.mjs';
import { editDistance, scorePairs } from '../label.mjs';
import { parseLine, parseLog } from '../lib/console-log.mjs';
import { hasFfmpeg } from '../lib/ffmpeg.mjs';
import { parseText } from '../lib/ocr.mjs';
import { summarize } from '../lib/stats.mjs';

const FONT = 'C:/Windows/Fonts/cour.ttf';

test('parseLine reads getpos_exact, getpos and exec lines', () => {
  assert.deepEqual(
    parseLine(
      '12/16 01:15:05 setpos_exact 1440.000000 -1232.000000 0.000000;setang_exact 10.000000 45.000000 0.000000',
    ),
    {
      kind: 'position',
      time: '12/16 01:15:05',
      exact: true,
      x: 1440,
      y: -1232,
      z: 0,
      pitch: 10,
      yaw: 45,
      roll: 0,
    },
  );
  assert.equal(
    parseLine('12/15 22:07:13 setpos 1511.84 -1160.15 63.37;setang 10 45 0').exact,
    false,
  );
  assert.deepEqual(parseLine('12/16 01:14:56 [InputService] execing minelock_probe2_tp'), {
    kind: 'exec',
    time: '12/16 01:14:56',
    cfg: 'minelock_probe2_tp',
  });
});

test('parseLog keeps only the lines the pipeline uses', () => {
  const log = [
    '12/16 01:14:03 Unknown command: minelock_probe2_hero',
    '12/16 01:14:56 noclip ON',
    '12/16 01:14:57 [Prediction] Prediction time (12.25) is less than sim time (12.26)?  Clamping offset',
    "12/16 01:25:28 [Demo] Completed demo 'minelock_probe2.dem'",
    '12/16 01:14:26 [Server] Loaded hero 100/hero_kelvin',
  ].join('\r\n');
  assert.deepEqual(
    parseLog(log).map((e) => (e.kind === 'event' ? e.type : e.kind)),
    ['unknown-command', 'noclip', 'demo', 'hero'],
  );
});

test('parseText accepts only the overlay format', () => {
  assert.deepEqual(
    parseText({ pos: '2210.44 -13.12 82.91', ang: '0.44 88.06 0.00', vel: '546.80 (546.80)' }),
    {
      pos: { x: 2210.44, y: -13.12, z: 82.91 },
      ang: { pitch: 0.44, yaw: 88.06, roll: 0 },
      vel: { total: 546.8, inParens: 546.8 },
    },
  );
  const bad = parseText({ pos: '2210.44 13.12', ang: '0.44  88.06 0.00', vel: '546.8 (546.80)' });
  assert.deepEqual(bad, { pos: null, ang: null, vel: null });
});

test('summarize gives median, range and spread, skipping non finite values', () => {
  assert.deepEqual(summarize([4, 1, 3, 2, Number.NaN]), {
    n: 4,
    median: 2.5,
    min: 1,
    max: 4,
    iqr: 1.5,
  });
  assert.equal(summarize([]), null);
});

test('findRuns splits on slow or unreadable frames and drops runs under three frames', () => {
  const row = (t, speed, x) => ({
    frame: t,
    t,
    overlay: {
      pos: { x, y: 0, z: x / 10 },
      ang: null,
      vel: { total: speed, inParens: speed },
      text: {},
      minScore: 1,
    },
    arc: { litDegrees: 0, segments: [] },
  });
  const rows = [
    row(0, 0, 0),
    row(1, 100, 0),
    row(2, 300, 30),
    row(3, 200, 60),
    row(4, 0, 60),
    row(5, 100, 60),
    row(6, 100, 70),
  ];
  assert.deepEqual(findRuns(rows, 20), [
    { start: 1, duration: 2, peakSpeed: 300, peakInParens: 300, cameraTravel: 60, cameraRise: 6 },
  ]);
});

test('editDistance and scorePairs count character and field errors', () => {
  assert.equal(editDistance('1389.62', '1339.62'), 1);
  assert.equal(editDistance('', 'abc'), 3);
  const s = scorePairs([
    {
      label: { pos: '1.00 2.00 3.00', ang: '', vel: '0.00 (0.00)' },
      read: { pos: '1.00 2.00 3.00', vel: '0.00 (0.08)' },
    },
  ]);
  assert.deepEqual(s, { frames: 1, fields: 2, wrongFields: 1, chars: 25, charErrors: 1 });
});

test(
  'readFrames reads a rendered overlay from a compressed video',
  { skip: !hasFfmpeg() || !fs.existsSync(FONT) ? 'needs ffmpeg and Courier New' : false },
  async () => {
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'parity-test-'));
    const video = path.join(dir, 'synth.mp4');
    const font = `fontfile='C\\:/Windows/Fonts/cour.ttf':fontsize=38.33:fontcolor=white:y_align=baseline:x=1`;
    // Three overlay lines at the game's positions; position and speed change every frame.
    const filter = [
      `drawtext=${font}:y=377:text='pos\\:  %{eif\\:1000+n*5\\:d}.25 -%{eif\\:200+n\\:d}.50 12.00'`,
      `drawtext=${font}:y=420:text='ang\\:  0.00 90.00 0.00'`,
      `drawtext=${font}:y=463:text='vel\\:  %{eif\\:n*5\\:d}.00 (%{eif\\:n*5\\:d}.00)'`,
    ].join(',');
    const made = spawnSync('ffmpeg', [
      '-v',
      'error',
      '-y',
      '-f',
      'lavfi',
      '-i',
      'color=0x6fa8dc:s=1720x1440:r=30:d=1',
      '-vf',
      filter,
      '-c:v',
      'libx264',
      '-crf',
      '18',
      '-pix_fmt',
      'yuv420p',
      video,
    ]);
    assert.equal(made.status, 0, String(made.stderr));
    const { fps, rows } = await readFrames(video);
    fs.rmSync(dir, { recursive: true, force: true });
    assert.equal(fps, 30);
    assert.equal(rows.length, 30);
    rows.forEach((r, n) => {
      assert.deepEqual(r.overlay.pos, { x: 1000.25 + n * 5, y: -(200.5 + n), z: 12 }, `frame ${n}`);
      assert.deepEqual(r.overlay.vel, { total: n * 5, inParens: n * 5 }, `frame ${n}`);
    });
  },
);
