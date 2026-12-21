// Station saving: the owner teleports to a station (keypad 1 to 9), walks to a better spot and
// presses the save key; the console log then holds both lines this module needs.

/** @typedef {import('./console-log.mjs').LogEntry} LogEntry */
/** @typedef {import('./console-log.mjs').PositionLine} PositionLine */

/**
 * What the watcher remembers between log lines.
 * @typedef {object} SaveState
 * @property {number} slot Station the next save writes: the last one teleported to, 1 at start.
 * @property {boolean} pending True after `minelock_save` ran and before its position line.
 */

/**
 * A station to write.
 * @typedef {object} StationSave
 * @property {number} slot Station number, 1 to 9.
 * @property {PositionLine} position Feet position and view from `getpos_exact`.
 */

const STATION_CFG = /^minelock_station_([1-9])$/u;

/** Name of the cfg the save key runs; it only calls `getpos_exact`. */
export const SAVE_CFG = 'minelock_save';

/**
 * Starting state: saves go to station 1 until another station is used.
 * @returns {SaveState} A fresh state.
 */
export function initialSaveState() {
  return { slot: 1, pending: false };
}

/**
 * Advances the save state by one log entry.
 * A station exec selects that slot; the save exec arms it; the next exact position fires it.
 * @param {SaveState} state State before the entry.
 * @param {LogEntry} entry One parsed console.log entry.
 * @returns {{ state: SaveState, save: StationSave | null }} The new state and the station to write, if any.
 */
export function stepSave(state, entry) {
  if (entry.kind === 'exec') {
    const station = STATION_CFG.exec(entry.cfg);
    if (station) return { state: { slot: Number(station[1]), pending: false }, save: null };
    if (entry.cfg === SAVE_CFG) return { state: { ...state, pending: true }, save: null };
    return { state, save: null };
  }
  if (entry.kind === 'position' && entry.exact && state.pending) {
    return { state: { ...state, pending: false }, save: { slot: state.slot, position: entry } };
  }
  return { state, save: null };
}

/**
 * Writes the text of `minelock_station_<n>.cfg` for a saved spot.
 * The teleport turns noclip on, so the cfg ends with `noclip` to turn it off. Roll is dropped.
 * @param {StationSave} save The station and its position.
 * @returns {string} Cfg text with a trailing line break.
 */
export function stationCfg({ slot, position: p }) {
  return [
    `// MineLock station ${slot}, saved with the save key (log time ${p.time}).`,
    '// Teleports to the spot and view, then turns off the noclip the teleport turns on.',
    `setpos_exact ${p.x} ${p.y} ${p.z}`,
    `setang_exact ${p.pitch} ${p.yaw} 0`,
    'noclip',
    '',
  ].join('\n');
}
