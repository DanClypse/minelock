// Parses the lines of Deadlock's console.log (written with the `-condebug` launch option)
// that the measurement pipeline uses. The log's clock has one second resolution.

/**
 * A position and view printed by `getpos_exact` or `getpos`.
 * @typedef {object} PositionLine
 * @property {'position'} kind Entry kind.
 * @property {string} time Log time, `MM/DD HH:MM:SS`.
 * @property {boolean} exact True for `setpos_exact` (feet), false for `setpos` (eyes).
 * @property {number} x Position x in Source units.
 * @property {number} y Position y.
 * @property {number} z Position z.
 * @property {number} pitch View pitch in degrees.
 * @property {number} yaw View yaw in degrees.
 * @property {number} roll View roll in degrees.
 */

/**
 * A cfg file the console ran.
 * @typedef {object} ExecLine
 * @property {'exec'} kind Entry kind.
 * @property {string} time Log time, `MM/DD HH:MM:SS`.
 * @property {string} cfg Name the console printed, without `.cfg`.
 */

/**
 * A line the game marks as notable for setup: unknown commands, noclip changes, demo events.
 * @typedef {object} EventLine
 * @property {'event'} kind Entry kind.
 * @property {string} time Log time, `MM/DD HH:MM:SS`.
 * @property {'unknown-command' | 'noclip' | 'demo' | 'hero'} type What happened.
 * @property {string} text The rest of the line.
 */

/** @typedef {PositionLine | ExecLine | EventLine} LogEntry */

const PREFIX = /^(\d{2}\/\d{2} \d{2}:\d{2}:\d{2}) (.*)$/u;
const NUM = String.raw`(-?\d+(?:\.\d+)?)`;
const POSITION = new RegExp(
  `^(setpos(?:_exact)?) ${NUM} ${NUM} ${NUM};setang(?:_exact)? ${NUM} ${NUM} ${NUM}$`,
  'u',
);
const EXEC = /^\[InputService\] execing (\S+?)(?:\.cfg)?$/u;

/**
 * Parses one console.log line into an entry the pipeline uses.
 * @param {string} line One line of console.log, without the line break.
 * @returns {LogEntry | null} The entry, or null for lines the pipeline ignores.
 */
export function parseLine(line) {
  const prefixed = PREFIX.exec(line.trimEnd());
  if (!prefixed) return null;
  const [, time, rest] = prefixed;
  const position = POSITION.exec(rest);
  if (position) {
    const [x, y, z, pitch, yaw, roll] = position.slice(2).map(Number);
    return {
      kind: 'position',
      time,
      exact: position[1] === 'setpos_exact',
      x,
      y,
      z,
      pitch,
      yaw,
      roll,
    };
  }
  const exec = EXEC.exec(rest);
  if (exec) return { kind: 'exec', time, cfg: exec[1] };
  if (rest.startsWith('Unknown command'))
    return { kind: 'event', time, type: 'unknown-command', text: rest };
  if (/^noclip (ON|OFF)$/u.test(rest)) return { kind: 'event', time, type: 'noclip', text: rest };
  if (rest.startsWith('[Demo]')) return { kind: 'event', time, type: 'demo', text: rest };
  if (/^\[Server\] Loaded hero /u.test(rest))
    return { kind: 'event', time, type: 'hero', text: rest };
  return null;
}

/**
 * Parses a whole console.log.
 * @param {string} text Contents of console.log.
 * @returns {LogEntry[]} The entries the pipeline uses, in log order.
 */
export function parseLog(text) {
  return text
    .split(/\r?\n/u)
    .map(parseLine)
    .filter((entry) => entry !== null);
}
