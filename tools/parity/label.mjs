#!/usr/bin/env node
// Measures the overlay reader's error against frames labeled by hand.
//
//   node tools/parity/label.mjs export <video> [--count 10] [--out <dir>]
//     Saves evenly spaced frames as PNG and a labels.csv with empty value columns.
//   node tools/parity/label.mjs score <dir>
//     Reads each PNG listed in <dir>/labels.csv and compares with the values typed in.
//
// labels.csv columns: file,pos,ang,vel. Type each line's values as the overlay shows them,
// for example `2210.44 13.12 82.91`, `0.44 88.06 0.00` and `546.80 (546.80)`.
import fs from 'node:fs';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { cropFilter, firstFrame, probe, savePng } from './lib/ffmpeg.mjs';
import { calibrate, overlayRect, readOverlay, renderTemplates } from './lib/ocr.mjs';

/**
 * Levenshtein distance between two strings.
 * @param {string} a First string.
 * @param {string} b Second string.
 * @returns {number} Fewest single character edits that turn a into b.
 */
export function editDistance(a, b) {
  let prev = Array.from({ length: b.length + 1 }, (_, j) => j);
  for (let i = 1; i <= a.length; i++) {
    const row = [i];
    for (let j = 1; j <= b.length; j++) {
      row[j] = Math.min(prev[j] + 1, row[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    }
    prev = row;
  }
  return prev[b.length];
}

/**
 * Compares reader output with hand labels.
 * @param {{ label: Record<string, string>, read: Record<string, string> }[]} pairs Labeled
 *   and read text per frame, keyed by line (`pos`, `ang`, `vel`).
 * @returns {{ frames: number, fields: number, wrongFields: number, chars: number, charErrors: number }}
 *   Counts; field error rate is wrongFields / fields, character error rate charErrors / chars.
 */
export function scorePairs(pairs) {
  const result = { frames: pairs.length, fields: 0, wrongFields: 0, chars: 0, charErrors: 0 };
  for (const { label, read } of pairs) {
    for (const key of ['pos', 'ang', 'vel']) {
      const expected = (label[key] ?? '').trim();
      if (!expected) continue;
      const got = (read[key] ?? '').trim();
      result.fields++;
      result.chars += expected.length;
      const d = editDistance(expected, got);
      result.charErrors += d;
      if (d > 0) result.wrongFields++;
    }
  }
  return result;
}

const isMain =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(import.meta.filename);
if (isMain) {
  const { values, positionals } = parseArgs({
    allowPositionals: true,
    options: { count: { type: 'string', default: '10' }, out: { type: 'string' } },
  });
  const [command, target] = positionals;
  if (command === 'export' && target) {
    const out = values.out ?? path.join('.local', 'parity', `${path.parse(target).name}-labels`);
    fs.mkdirSync(out, { recursive: true });
    const length = Number(
      (await import('node:child_process')).spawnSync(
        'ffprobe',
        ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', target],
        { encoding: 'utf8' },
      ).stdout,
    );
    const count = Number(values.count);
    const lines = ['file,pos,ang,vel'];
    for (let i = 0; i < count; i++) {
      const file = `frame-${String(i).padStart(3, '0')}.png`;
      savePng(target, ((i + 0.5) * length) / count, path.join(out, file));
      lines.push(`${file},,,`);
    }
    fs.writeFileSync(path.join(out, 'labels.csv'), lines.join('\n') + '\n');
    console.log(`${count} frames and labels.csv in ${out}`);
  } else if (command === 'score' && target) {
    const rows = fs
      .readFileSync(path.join(target, 'labels.csv'), 'utf8')
      .split(/\r?\n/u)
      .slice(1)
      .filter(Boolean)
      .map((line) => {
        const [file, pos, ang, vel] = line.split(',');
        return { file, label: { pos, ang, vel } };
      });
    const pairs = [];
    let templates = null;
    let shift = null;
    for (const row of rows) {
      const image = path.join(target, row.file);
      const info = probe(image);
      const rect = overlayRect(info.height);
      templates ??= renderTemplates(info.height);
      const data = await firstFrame(image, cropFilter(rect), rect.w, rect.h);
      const crop = { data, width: rect.w, height: rect.h };
      shift ??= calibrate(crop, templates);
      const read = readOverlay(crop, templates, shift).text;
      pairs.push({ label: row.label, read });
      for (const key of ['pos', 'ang', 'vel']) {
        if (row.label[key] && row.label[key].trim() !== read[key]) {
          console.log(
            `${row.file} ${key}: labeled "${row.label[key].trim()}", read "${read[key]}"`,
          );
        }
      }
    }
    const s = scorePairs(pairs);
    const pct = (a, b) => (b ? ((100 * a) / b).toFixed(2) : 'n/a');
    console.log(
      `${s.frames} frames, ${s.fields} fields: ${s.wrongFields} wrong (${pct(s.wrongFields, s.fields)}%), ` +
        `${s.charErrors} of ${s.chars} characters wrong (${pct(s.charErrors, s.chars)}%)`,
    );
  } else {
    console.error(
      'usage: label.mjs export <video> [--count N] [--out dir] | label.mjs score <dir>',
    );
    process.exit(2);
  }
}
