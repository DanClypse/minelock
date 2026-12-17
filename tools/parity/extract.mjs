#!/usr/bin/env node
// Extracts per-frame overlay values and stamina arc state from a Deadlock recording, then
// summarizes each movement run. Developer tool for docs/PARITY.md; never shipped with the mod.
//
// Usage: node tools/parity/extract.mjs <video> [--out <dir>] [--min-speed <u/s>] [--keys <log>]
import fs from 'node:fs';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { arcRect, readArc } from './lib/arc.mjs';
import { cropFilter, probe, rgbFrames } from './lib/ffmpeg.mjs';
import {
  alignKeys,
  findRecordings,
  findTeleports,
  keysCsv,
  parseKeyLog,
  pickRecording,
} from './lib/keys.mjs';
import { calibrate, overlayRect, readOverlay, renderTemplates } from './lib/ocr.mjs';
import { UNITS_PER_METER, summarize } from './lib/stats.mjs';

/**
 * Values read from one frame.
 * @typedef {object} FrameRow
 * @property {number} frame Frame index.
 * @property {number} t Time in seconds from the start of the recording.
 * @property {import('./lib/ocr.mjs').OverlayRead} overlay Overlay read.
 * @property {import('./lib/arc.mjs').ArcRead} arc Arc read.
 */

/**
 * One stretch of movement: consecutive readable frames above the speed threshold.
 * Travel and rise come from the overlay's position, which is the third person camera, not
 * the hero: they follow the hero only while the camera's offset stays the same (same view
 * angles, no crouch, slide or wall nearby). Hero positions come from `getpos_exact`.
 * @typedef {object} Run
 * @property {number} start Time of the first frame, seconds.
 * @property {number} duration Seconds from the first to the last frame.
 * @property {number} peakSpeed Highest total speed, units per second.
 * @property {number} peakInParens Highest second speed value (in parentheses), units per second.
 * @property {number} cameraTravel Horizontal camera travel from the first to the last frame, units.
 * @property {number} cameraRise Highest camera height above the first frame, units.
 * @property {import('./lib/keys.mjs').KeyEvent[]} [keys] Key events from one second before the
 *   run to its end, in video time, when a key log was given.
 */

/**
 * Reads the overlay and the arc from every frame of a recording. When no frame in the first
 * ten seconds has a readable overlay (a capture made for the arc only), every overlay read
 * is empty and only the arc is measured.
 * @param {string} video Path to the recording.
 * @returns {Promise<{ fps: number, overlayFound: boolean, rows: FrameRow[] }>} Frame rate,
 *   whether the overlay was found, and one row per frame.
 */
export async function readFrames(video) {
  const info = probe(video);
  const templates = renderTemplates(info.height);
  const oRect = overlayRect(info.height);
  const aRect = arcRect(info.width, info.height);
  const overlayFilter = cropFilter(oRect);
  // Find the grid offset on the first ten seconds, then stream every frame.
  let shift = null;
  for await (const data of rgbFrames(video, overlayFilter, oRect.w, oRect.h, 10)) {
    const crop = { data, width: oRect.w, height: oRect.h };
    const guess = calibrate(crop, templates);
    if (readOverlay(crop, templates, guess).pos) {
      shift = guess;
      break;
    }
  }
  /** @type {FrameRow[]} */
  const rows = [];
  for await (const data of rgbFrames(video, overlayFilter, oRect.w, oRect.h)) {
    const frame = rows.length;
    const overlay = shift
      ? readOverlay({ data, width: oRect.w, height: oRect.h }, templates, shift)
      : { text: { pos: '', ang: '', vel: '' }, minScore: 0, pos: null, ang: null, vel: null };
    rows.push({ frame, t: frame / info.fps, overlay, arc: { litDegrees: 0, segments: [] } });
  }
  let frame = 0;
  for await (const data of rgbFrames(video, cropFilter(aRect), aRect.w, aRect.h)) {
    if (rows[frame])
      rows[frame].arc = readArc({ data, width: aRect.w, height: aRect.h }, info.height);
    frame++;
  }
  return { fps: info.fps, overlayFound: shift !== null, rows };
}

/**
 * Splits frames into movement runs: consecutive readable frames whose total speed is above
 * a threshold, at least three frames long.
 * @param {FrameRow[]} rows Frames in order.
 * @param {number} minSpeed Speed threshold in units per second.
 * @returns {Run[]} The runs, in order.
 */
export function findRuns(rows, minSpeed) {
  const runs = [];
  let current = [];
  const close = () => {
    if (current.length >= 3) runs.push(describeRun(current));
    current = [];
  };
  for (const row of rows) {
    const { pos, vel } = row.overlay;
    if (pos && vel && vel.total > minSpeed) current.push(row);
    else close();
  }
  close();
  return runs;
}

/**
 * Measures one run.
 * @param {FrameRow[]} rows Consecutive frames of the run, all with position and speed.
 * @returns {Run} The run's measures.
 */
function describeRun(rows) {
  const first = rows[0].overlay.pos;
  const last = rows.at(-1).overlay.pos;
  return {
    start: rows[0].t,
    duration: rows.at(-1).t - rows[0].t,
    peakSpeed: Math.max(...rows.map((r) => r.overlay.vel.total)),
    peakInParens: Math.max(...rows.map((r) => r.overlay.vel.inParens)),
    cameraTravel: Math.hypot(last.x - first.x, last.y - first.y),
    cameraRise: Math.max(...rows.map((r) => r.overlay.pos.z)) - first.z,
  };
}

/**
 * Formats frames as CSV, one line per frame.
 * @param {FrameRow[]} rows Frames in order.
 * @returns {string} CSV text with a header line.
 */
export function framesCsv(rows) {
  const header =
    'frame,t,ok,min_score,cam_x,cam_y,cam_z,pitch,yaw,roll,speed,speed_parens,arc_lit_deg,arc_segments,arc_rgb';
  const lines = rows.map(({ frame, t, overlay: o, arc }) => {
    const ok = Boolean(o.pos && o.ang && o.vel);
    const segs = arc.segments.map((s) => `${s.from}-${s.to}`).join(' ');
    const rgb = arc.segments.map((s) => s.rgb.join(':')).join(' ');
    return [
      frame,
      t.toFixed(4),
      ok ? 1 : 0,
      o.minScore.toFixed(2),
      o.pos?.x ?? '',
      o.pos?.y ?? '',
      o.pos?.z ?? '',
      o.ang?.pitch ?? '',
      o.ang?.yaw ?? '',
      o.ang?.roll ?? '',
      o.vel?.total ?? '',
      o.vel?.inParens ?? '',
      arc.litDegrees,
      segs,
      rgb,
    ].join(',');
  });
  return [header, ...lines].join('\n') + '\n';
}

/**
 * Summarizes runs: median, spread and count of each measure, in units and in meters.
 * @param {Run[]} runs Runs from {@link findRuns}.
 * @returns {Record<string, import('./lib/stats.mjs').Summary | null>} One summary per measure.
 */
export function summarizeRuns(runs) {
  /** @type {Record<string, import('./lib/stats.mjs').Summary | null>} */
  const out = {};
  for (const key of /** @type {const} */ ([
    'duration',
    'peakSpeed',
    'peakInParens',
    'cameraTravel',
    'cameraRise',
  ])) {
    out[key] = summarize(runs.map((r) => r[key]));
    if (key !== 'duration') {
      out[`${key}Meters`] = summarize(runs.map((r) => r[key] / UNITS_PER_METER));
    }
  }
  return out;
}

const isMain =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(import.meta.filename);
if (isMain) {
  const { values, positionals } = parseArgs({
    allowPositionals: true,
    options: {
      out: { type: 'string' },
      'min-speed': { type: 'string', default: '20' },
      keys: { type: 'string' },
    },
  });
  const video = positionals[0];
  if (!video) {
    console.error(
      'usage: node tools/parity/extract.mjs <video> [--out <dir>] [--min-speed <u/s>] [--keys <log>]',
    );
    process.exit(2);
  }
  const out = values.out ?? path.join('.local', 'parity', path.parse(video).name);
  fs.mkdirSync(out, { recursive: true });
  const { fps, overlayFound, rows } = await readFrames(video);
  if (!overlayFound) console.warn('no cl_showpos overlay found: only the arc is measured');
  const runs = findRuns(rows, Number(values['min-speed']));
  // Key log: place the recording's events on the video and attach them to each run.
  let keys = null;
  if (values.keys) {
    const { events } = parseKeyLog(fs.readFileSync(values.keys, 'utf8'));
    const recordings = findRecordings(events);
    const recording = pickRecording(recordings, rows.length / fps);
    if (recording < 0) throw new Error(`no start hotkey press in ${values.keys}`);
    const aligned = alignKeys(events, recordings[recording], findTeleports(rows));
    for (const run of runs) {
      run.keys = aligned.events.filter(
        (e) => e.t >= run.start - 1 && e.t <= run.start + run.duration,
      );
    }
    fs.writeFileSync(path.join(out, 'keys.csv'), keysCsv(aligned.events));
    keys = {
      log: values.keys,
      recording,
      recordingSeconds: recordings[recording].stop - recordings[recording].start,
      offset: aligned.offset,
      lags: aligned.lags,
      events: aligned.events.length,
    };
    console.log(
      `keys: recording ${recording}, ${aligned.events.length} events, offset ${aligned.offset.toFixed(3)} s from ${aligned.lags.length} teleports`,
    );
    if (aligned.lags.length === 0) {
      console.warn(
        'keys: no station press matched a teleport, so key times rest on the start press alone (good to about 0.05 s); use intervals between presses',
      );
    }
  }
  const readable = rows.filter((r) => r.overlay.pos && r.overlay.ang && r.overlay.vel).length;
  fs.writeFileSync(path.join(out, 'frames.csv'), framesCsv(rows));
  fs.writeFileSync(path.join(out, 'runs.json'), JSON.stringify(runs, null, 2) + '\n');
  const summary = {
    video,
    fps,
    overlayFound,
    frames: rows.length,
    readable,
    runs: runs.length,
    measures: summarizeRuns(runs),
    keys,
  };
  fs.writeFileSync(path.join(out, 'summary.json'), JSON.stringify(summary, null, 2) + '\n');
  console.log(`${rows.length} frames (${readable} readable), ${runs.length} runs: ${out}`);
}
