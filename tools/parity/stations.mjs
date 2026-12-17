// Watches Deadlock's console.log and turns each press of the save key into a station cfg.
// It only reads the log and writes minelock_station_<n>.cfg files; it never sends input to the game.
//
//   node tools/parity/stations.mjs --deadlock <Deadlock folder>
//
// Runs until stopped (Ctrl+C). Each save also goes to .local/parity/stations.csv.

import fs from 'node:fs';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { parseLine } from './lib/console-log.mjs';
import { initialSaveState, stationCfg, stepSave } from './lib/stations.mjs';

const POLL_MS = 300;
const CSV = path.join('.local', 'parity', 'stations.csv');

/**
 * Follows a growing text file, calling back once per complete line.
 * Starts at the current end, and starts over from the top when the file shrinks (a new game run).
 * @param {string} file File to follow.
 * @param {(line: string) => void} onLine Called for each new line, without its line break.
 * @returns {() => void} Stops following.
 */
export function followLines(file, onLine) {
  let offset = fs.existsSync(file) ? fs.statSync(file).size : 0;
  let partial = '';
  const timer = setInterval(() => {
    if (!fs.existsSync(file)) return;
    const size = fs.statSync(file).size;
    if (size < offset) {
      offset = 0;
      partial = '';
    }
    if (size === offset) return;
    const buffer = Buffer.alloc(size - offset);
    const fd = fs.openSync(file, 'r');
    try {
      fs.readSync(fd, buffer, 0, buffer.length, offset);
    } finally {
      fs.closeSync(fd);
    }
    offset = size;
    const lines = (partial + buffer.toString('utf8')).split(/\r?\n/u);
    partial = lines.pop() ?? '';
    lines.forEach(onLine);
  }, POLL_MS);
  return () => clearInterval(timer);
}

const isMain =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(import.meta.filename);
if (isMain) {
  const { values } = parseArgs({ options: { deadlock: { type: 'string' } } });
  if (!values.deadlock) {
    console.error('Usage: node tools/parity/stations.mjs --deadlock <Deadlock folder>');
    process.exit(2);
  }
  const citadel = path.join(values.deadlock, 'game', 'citadel');
  const log = path.join(citadel, 'console.log');
  const cfgDir = path.join(citadel, 'cfg');
  if (!fs.existsSync(cfgDir)) {
    console.error(`No cfg folder at ${cfgDir}`);
    process.exit(2);
  }
  fs.mkdirSync(path.dirname(CSV), { recursive: true });
  if (!fs.existsSync(CSV)) fs.writeFileSync(CSV, 'log_time,slot,x,y,z,pitch,yaw\n');

  let state = initialSaveState();
  followLines(log, (line) => {
    const entry = parseLine(line);
    if (!entry) return;
    const step = stepSave(state, entry);
    state = step.state;
    if (!step.save) return;
    const { slot, position: p } = step.save;
    fs.writeFileSync(path.join(cfgDir, `minelock_station_${slot}.cfg`), stationCfg(step.save));
    fs.appendFileSync(CSV, `${p.time},${slot},${p.x},${p.y},${p.z},${p.pitch},${p.yaw}\n`);
    console.log(`station ${slot} saved: ${p.x} ${p.y} ${p.z}, view ${p.pitch} ${p.yaw}`);
  });
  console.log(`Watching ${log}. Saves go to the last station used (station 1 at start).`);
}
