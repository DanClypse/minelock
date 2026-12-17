// Reads the key log of tools/parity/keys.ps1 and places its events on a recording's timeline.

/**
 * One key press or release from the log.
 * @typedef {object} KeyEvent
 * @property {number} t Seconds: from the start of the log as read, or video time once aligned.
 * @property {string} key Key name, such as `w`, `space`, `lshift`, `kp1` or `f13`.
 * @property {boolean} down True for a press, false for a release.
 * @property {boolean} injected True when Windows marks the event as sent by software.
 */

/**
 * One OBS recording in the log: the start hotkey press and the next stop hotkey press.
 * @typedef {object} Recording
 * @property {number} start Log time of the start press (F13), seconds.
 * @property {number} stop Log time of the stop press (F15), seconds, or Infinity when none.
 */

/**
 * How a log was placed on a video.
 * @typedef {object} Alignment
 * @property {number} recording Index of the recording used, from 0.
 * @property {number} offset Seconds added after anchoring on the start press: the median
 *   delay from a station key press to the teleport it causes on screen, 0 when no station
 *   key was pressed. Usually negative, because OBS writes its first frame a little after the
 *   start press.
 * @property {number[]} lags Each station press's delay to its teleport, seconds.
 * @property {KeyEvent[]} events The recording's events in video time.
 */

/** Keys that run a station cfg, which teleports the hero; their presses anchor the timeline. */
export const STATION_KEYS = Object.freeze([
  'kp1',
  'kp2',
  'kp3',
  'kp4',
  'kp5',
  'kp6',
  'kp7',
  'kp8',
  'kp9',
]);

/**
 * Parses a key log.
 * @param {string} text Contents of a CSV written by `keys.ps1`.
 * @returns {{ started: string | null, events: KeyEvent[] }} The log's start time as written
 *   (ISO 8601, local time with offset) and its events in order.
 */
export function parseKeyLog(text) {
  let started = null;
  /** @type {KeyEvent[]} */
  const events = [];
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (line.startsWith('# started,')) started = line.slice('# started,'.length);
    if (!line || line.startsWith('#') || line.startsWith('t_ms')) continue;
    const [ms, key, state, injected] = line.split(',');
    const t = Number(ms) / 1000;
    if (!Number.isFinite(t) || !key || (state !== 'down' && state !== 'up')) continue;
    events.push({ t, key, down: state === 'down', injected: injected === '1' });
  }
  return { started, events };
}

/**
 * Finds the recordings in a log: each start hotkey press up to the next stop hotkey press.
 * @param {KeyEvent[]} events Events in log time.
 * @param {{ startKey?: string, stopKey?: string }} [keys] Hotkeys, F13 and F15 by default.
 * @returns {Recording[]} The recordings, in order.
 */
export function findRecordings(events, { startKey = 'f13', stopKey = 'f15' } = {}) {
  /** @type {Recording[]} */
  const recordings = [];
  for (const e of events) {
    if (!e.down) continue;
    if (e.key === startKey) recordings.push({ start: e.t, stop: Infinity });
    const last = recordings.at(-1);
    if (e.key === stopKey && last && last.stop === Infinity) last.stop = e.t;
  }
  return recordings;
}

/**
 * Picks the recording whose length is closest to a video's.
 * @param {Recording[]} recordings Recordings from {@link findRecordings}.
 * @param {number} duration The video's length, seconds.
 * @returns {number} Index of the closest recording, or -1 when there is none.
 */
export function pickRecording(recordings, duration) {
  let best = -1;
  let bestGap = Infinity;
  recordings.forEach((r, i) => {
    const gap = Number.isFinite(r.stop) ? Math.abs(r.stop - r.start - duration) : duration;
    if (gap < bestGap) {
      best = i;
      bestGap = gap;
    }
  });
  return best;
}

/** Speed assumed when a frame's speed is unreadable, units per second: above any move measured. */
const FASTEST = 1500;

/**
 * Finds teleports in a recording: a camera jump between consecutive readable frames farther
 * than the overlay's speed allows over the time between them. The limit is twice the higher
 * speed of the two frames times that time, plus `margin`, so short hops between stations next
 * to each other count, while fast moves seen across unreadable frames do not.
 * @param {{ t: number, overlay: { pos: { x: number, y: number, z: number } | null,
 *   vel?: { total: number } | null } }[]} rows Frames in order, as from `readFrames` in
 *   `extract.mjs`.
 * @param {number} [margin] Distance added to the limit, Source units; 32 by default.
 * @returns {number[]} Video time of the first frame after each teleport, seconds.
 */
export function findTeleports(rows, margin = 32) {
  const times = [];
  let last = null;
  for (const row of rows) {
    const p = row.overlay.pos;
    if (!p) continue;
    const speed = row.overlay.vel ? row.overlay.vel.total : FASTEST;
    if (last) {
      const limit = 2 * Math.max(speed, last.speed) * (row.t - last.t) + margin;
      if (Math.hypot(p.x - last.p.x, p.y - last.p.y, p.z - last.p.z) > limit) times.push(row.t);
    }
    last = { p, speed, t: row.t };
  }
  return times;
}

/**
 * Places one recording's key events on the video's timeline. The start hotkey press is time 0;
 * then the median delay from each station key press to the nearest teleport within `window`
 * seconds, before or after it, is added, so each event lands where a teleport it caused would
 * first show. Movement the game predicts on the client shows sooner, about 0.02 s before its
 * aligned press. A teleport can show before its press in start press time, because the video
 * starts a little after the start press.
 * @param {KeyEvent[]} events Events in log time.
 * @param {Recording} recording The recording that made the video.
 * @param {number[]} teleports Teleport times in the video, seconds.
 * @param {number} [window] Largest gap between a station press and its teleport, either way;
 *   0.5 s by default.
 * @returns {Omit<Alignment, 'recording'>} Offset, delays and the events in video time.
 */
export function alignKeys(events, recording, teleports, window = 0.5) {
  const inside = events.filter((e) => e.t >= recording.start && e.t <= recording.stop);
  const shifted = inside.map((e) => ({ ...e, t: e.t - recording.start }));
  const lags = [];
  for (const e of shifted) {
    if (!e.down || !STATION_KEYS.includes(e.key)) continue;
    const nearest = teleports.reduce(
      (best, t) => (Math.abs(t - e.t) < Math.abs(best - e.t) ? t : best),
      Infinity,
    );
    if (Math.abs(nearest - e.t) <= window) lags.push(nearest - e.t);
  }
  const sorted = [...lags].sort((a, b) => a - b);
  const offset = sorted.length ? sorted[Math.floor((sorted.length - 1) / 2)] : 0;
  return { offset, lags, events: shifted.map((e) => ({ ...e, t: e.t + offset })) };
}

/**
 * Formats aligned events as CSV.
 * @param {KeyEvent[]} events Events in video time.
 * @returns {string} CSV text with a header line.
 */
export function keysCsv(events) {
  const lines = events.map(
    (e) => `${e.t.toFixed(4)},${e.key},${e.down ? 'down' : 'up'},${e.injected ? 1 : 0}`,
  );
  return ['t,key,state,injected', ...lines].join('\n') + '\n';
}
