import assert from 'node:assert/strict';
import test from 'node:test';
import { parseLog } from '../lib/console-log.mjs';
import { initialSaveState, stationCfg, stepSave } from '../lib/stations.mjs';

/**
 * Runs log text through the save state machine.
 * @param {string} text Console log text.
 * @returns {import('../lib/stations.mjs').StationSave[]} The saves, in order.
 */
function savesFrom(text) {
  let state = initialSaveState();
  const saves = [];
  for (const entry of parseLog(text)) {
    const step = stepSave(state, entry);
    state = step.state;
    if (step.save) saves.push(step.save);
  }
  return saves;
}

test('a save writes the last station used, station 1 at start', () => {
  const saves = savesFrom(
    [
      '12/17 02:25:30 [InputService] execing minelock_save',
      '12/17 02:25:30 setpos_exact 10.000000 20.000000 0.281250;setang_exact 0.000000 90.000000 0.000000',
      '12/17 02:25:35 [InputService] execing minelock_station_3',
      '12/17 02:25:40 setpos_exact 1.000000 2.000000 3.000000;setang_exact 5.000000 180.000000 0.000000',
      '12/17 02:25:41 [InputService] execing minelock_save',
      '12/17 02:25:41 setpos_exact 7.500000 -8.000000 9.000000;setang_exact 5.000000 180.000000 0.000000',
    ].join('\n'),
  );
  assert.deepEqual(
    saves.map((s) => [s.slot, s.position.x, s.position.y]),
    [
      [1, 10, 20],
      [3, 7.5, -8],
    ],
  );
});

test('a position without the save key before it saves nothing', () => {
  const saves = savesFrom(
    '12/17 02:25:58 setpos_exact 1440.000000 -1132.000000 0.281250;setang_exact 0.000000 90.000000 0.000000',
  );
  assert.equal(saves.length, 0);
});

test('stationCfg teleports, sets the view without roll and turns noclip off', () => {
  const [save] = savesFrom(
    [
      '12/17 02:25:30 [InputService] execing minelock_save',
      '12/17 02:25:30 setpos_exact 1440.000000 -1132.000000 0.281250;setang_exact -4.500000 90.000000 1.000000',
    ].join('\n'),
  );
  const lines = stationCfg(save).trimEnd().split('\n');
  assert.deepEqual(lines.slice(2), [
    'setpos_exact 1440 -1132 0.28125',
    'setang_exact -4.5 90 0',
    'noclip',
  ]);
});
