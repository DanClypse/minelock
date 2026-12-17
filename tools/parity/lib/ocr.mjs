// Reads Deadlock's `cl_showpos 1` overlay (top left of the screen) by template matching.
// The overlay is white Courier New on a fixed grid, so each character is compared with
// glyphs rendered from the same font by ffmpeg's drawtext filter.
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

/**
 * Overlay layout at a frame height of 1440 pixels, measured on the owner's screenshots
 * (Steam F12, 3440x1440). Other heights scale every value by `height / 1440`.
 */
export const LAYOUT_1440 = Object.freeze({
  /** Top row of the digits on the `pos:`, `ang:` and `vel:` lines. */
  lineTops: Object.freeze({ pos: 353, ang: 396, vel: 439 }),
  /** Width of one character cell. */
  cellWidth: 23,
  /** Left edge of the first character cell. */
  cellLeft: 1,
  /** Rows above the digit top that each cell also keeps (for parentheses). */
  bandAbove: 6,
  /** Height of each cell, parentheses and minus signs included. */
  bandHeight: 36,
  /** Column where the values start (after `pos:` and two spaces). */
  firstValueColumn: 6,
  /** Columns read per line, enough for three values with a sign and five digits. */
  columns: 26,
  /** Courier New size that gives the cell width above. */
  fontSize: 38.33,
});

/** Characters the overlay's values use, besides the space. */
export const GLYPHS = '0123456789.-()';

const LINES = /** @type {const} */ (['pos', 'ang', 'vel']);
const DEFAULT_FONT =
  process.platform === 'win32' ? 'C:/Windows/Fonts/cour.ttf' : '/usr/share/fonts/cour.ttf';

/**
 * Glyph templates and the grid they were made for.
 * @typedef {object} Templates
 * @property {number} scale Frame height divided by 1440.
 * @property {number} cellWidth Cell width in pixels at this scale.
 * @property {number} bandHeight Cell height in pixels at this scale.
 * @property {{ char: string, pixels: Float32Array }[]} glyphs One zero mean template per glyph.
 */

/**
 * One read of the overlay.
 * @typedef {object} OverlayRead
 * @property {Record<'pos' | 'ang' | 'vel', string>} text Raw text of each line's values.
 * @property {number} minScore Lowest match score of any non blank character (1 is perfect).
 * @property {{ x: number, y: number, z: number } | null} pos Camera position, or null when unreadable.
 * @property {{ pitch: number, yaw: number, roll: number } | null} ang View angles, or null.
 * @property {{ total: number, inParens: number } | null} vel Speed and the second value, shown in
 *   parentheses, or null. What the second value measures (horizontal speed is likely) is not
 *   confirmed yet.
 */

/**
 * Returns the rectangle of a frame that holds the overlay's three value lines.
 * @param {number} height Frame height in pixels.
 * @returns {import('./ffmpeg.mjs').Rect} The rectangle, at the frame's own scale.
 */
export function overlayRect(height) {
  const s = height / 1440;
  return { x: 0, y: Math.round(340 * s), w: Math.round(760 * s), h: Math.round(136 * s) };
}

/**
 * Renders the glyph templates for a frame height with ffmpeg and Courier New.
 * @param {number} height Frame height in pixels.
 * @param {string} [fontFile] Path to Courier New; the Windows font folder by default.
 * @returns {Templates} The templates.
 * @throws {Error} When the font is missing or ffmpeg fails.
 */
export function renderTemplates(height, fontFile = DEFAULT_FONT) {
  if (!fs.existsSync(fontFile)) throw new Error(`font not found: ${fontFile}`);
  const scale = height / 1440;
  const cellWidth = Math.round(LAYOUT_1440.cellWidth * scale);
  const bandHeight = Math.round(LAYOUT_1440.bandHeight * scale);
  const fontSize = LAYOUT_1440.fontSize * scale;
  const advance = fontSize * 0.6;
  const slot = Math.ceil(fontSize * 1.5);
  const width = slot * GLYPHS.length;
  const imageHeight = Math.ceil(fontSize * 2);
  const escape = (p) => p.replaceAll('\\', '/').replaceAll(':', '\\:');
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'parity-glyphs-'));
  // One drawtext per glyph, each in its own slot and on a shared baseline.
  const filters = [...GLYPHS].map((char, i) => {
    const textFile = path.join(dir, `g${i}.txt`);
    fs.writeFileSync(textFile, char);
    return `drawtext=fontfile='${escape(fontFile)}':textfile='${escape(textFile)}':fontsize=${fontSize}:fontcolor=white:x=${i * slot + slot / 4}:y_align=baseline:y=${fontSize * 1.2}`;
  });
  const result = spawnSync(
    'ffmpeg',
    [
      '-v',
      'error',
      '-f',
      'lavfi',
      '-i',
      `color=black:s=${width}x${imageHeight}`,
      '-frames:v',
      '1',
      '-vf',
      filters.join(','),
      '-f',
      'rawvideo',
      '-pix_fmt',
      'rgb24',
      '-',
    ],
    { maxBuffer: 64 * 1024 * 1024 },
  );
  fs.rmSync(dir, { recursive: true, force: true });
  if (result.status !== 0) throw new Error(`ffmpeg drawtext failed: ${result.stderr}`);
  const image = { data: result.stdout, width, height: imageHeight };
  // The digit top of "0" sets the vertical window, as `lineTops` does in the game.
  const zeroTop = firstInkRow(image, 0, slot);
  const top = zeroTop - Math.round(LAYOUT_1440.bandAbove * scale);
  const glyphs = [...GLYPHS].map((char, i) => {
    const left = Math.round(i * slot + slot / 4 + advance / 2 - cellWidth / 2);
    return { char, pixels: cell(image, left, top, cellWidth, bandHeight) };
  });
  return { scale, cellWidth, bandHeight, glyphs };
}

/**
 * Finds the first row with ink in a vertical strip of an image.
 * @param {{ data: Buffer, width: number, height: number }} image RGB image.
 * @param {number} x0 Left edge of the strip.
 * @param {number} w Width of the strip.
 * @returns {number} Row index, or 0 when the strip is empty.
 */
function firstInkRow(image, x0, w) {
  for (let y = 0; y < image.height; y++) {
    for (let x = x0; x < x0 + w; x++) if (image.data[(y * image.width + x) * 3] > 128) return y;
  }
  return 0;
}

/**
 * Cuts one cell from an RGB image as zero mean whiteness values.
 * Whiteness is the darkest channel, so colored backgrounds count less than white text.
 * @param {{ data: Buffer, width: number, height: number }} image RGB image.
 * @param {number} left Left edge.
 * @param {number} top Top edge.
 * @param {number} w Cell width.
 * @param {number} h Cell height.
 * @returns {Float32Array} The cell, mean subtracted; all zero when it lies outside the image.
 */
export function cell(image, left, top, w, h) {
  const out = new Float32Array(w * h);
  let sum = 0;
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const ix = left + x;
      const iy = top + y;
      if (ix < 0 || iy < 0 || ix >= image.width || iy >= image.height) continue;
      const i = (iy * image.width + ix) * 3;
      const v = Math.min(image.data[i], image.data[i + 1], image.data[i + 2]);
      out[y * w + x] = v;
      sum += v;
    }
  }
  const mean = sum / out.length;
  for (let i = 0; i < out.length; i++) out[i] -= mean;
  return out;
}

/**
 * Normalized cross correlation of two zero mean arrays of the same length.
 * @param {Float32Array} a First array.
 * @param {Float32Array} b Second array.
 * @returns {number} Correlation from -1 to 1; 0 when either array is flat.
 */
export function correlate(a, b) {
  let ab = 0;
  let aa = 0;
  let bb = 0;
  for (let i = 0; i < a.length; i++) {
    ab += a[i] * b[i];
    aa += a[i] * a[i];
    bb += b[i] * b[i];
  }
  return aa > 0 && bb > 0 ? ab / Math.sqrt(aa * bb) : 0;
}

/**
 * Lowest correlation accepted as a character. On the owner's screenshots real characters
 * scored 0.38 to 0.98 (the lower ones over the open console) and background texture at
 * most 0.28.
 */
export const MIN_SCORE = 0.33;

/**
 * Picks the glyph that best matches a cell, or a space when the cell has no text.
 * A cell is blank when its whiteness range is under 80 of 255 (overlay text is near white)
 * or when no glyph reaches {@link MIN_SCORE}.
 * @param {Float32Array} pixels Zero mean cell from {@link cell}.
 * @param {Templates} templates Glyph templates of the same size.
 * @returns {{ char: string, score: number }} The glyph and its correlation (1 for a space).
 */
export function classify(pixels, templates) {
  let min = Infinity;
  let max = -Infinity;
  for (const v of pixels) {
    if (v < min) min = v;
    if (v > max) max = v;
  }
  if (max - min < 80) return { char: ' ', score: 1 };
  let best = { char: '?', score: -1 };
  for (const glyph of templates.glyphs) {
    const score = correlate(pixels, glyph.pixels);
    if (score > best.score) best = { char: glyph.char, score };
  }
  return best.score < MIN_SCORE ? { char: ' ', score: 1 } : best;
}

/**
 * Reads the text of the three value lines from an overlay crop.
 * @param {{ data: Buffer, width: number, height: number }} crop RGB crop from {@link overlayRect}.
 * @param {Templates} templates Glyph templates for this frame height.
 * @param {{ dx: number, dy: number }} [shift] Offset of the grid in pixels, from {@link calibrate}.
 * @returns {{ text: Record<'pos' | 'ang' | 'vel', string>, minScore: number, total: number }}
 *   Text per line, the lowest character score, and the sum of the non blank character scores.
 */
export function readText(crop, templates, shift = { dx: 0, dy: 0 }) {
  const s = templates.scale;
  const originY = Math.round(340 * s);
  const text = /** @type {Record<'pos' | 'ang' | 'vel', string>} */ ({});
  let minScore = 1;
  let total = 0;
  for (const line of LINES) {
    const top =
      Math.round((LAYOUT_1440.lineTops[line] - LAYOUT_1440.bandAbove) * s) - originY + shift.dy;
    let chars = '';
    // Each cell may sit up to 2 pixels off its neighbor's position, so small differences
    // in character spacing (rounding at other resolutions, video scaling) do not add up.
    let drift = 0;
    for (let c = 0; c < LAYOUT_1440.columns; c++) {
      const column = LAYOUT_1440.firstValueColumn + c;
      const left =
        Math.round((LAYOUT_1440.cellLeft + column * LAYOUT_1440.cellWidth) * s) + shift.dx;
      let hit = { char: ' ', score: 1 };
      let bestDrift = drift;
      for (let d = drift - 2; d <= drift + 2; d++) {
        const h = classify(
          cell(crop, left + d, top, templates.cellWidth, templates.bandHeight),
          templates,
        );
        if (h.char !== ' ' && (hit.char === ' ' || h.score > hit.score)) {
          hit = h;
          bestDrift = d;
        }
      }
      drift = bestDrift;
      // Values are separated by single spaces, so two blanks in a row end the line.
      if (hit.char === ' ' && chars.endsWith(' ')) break;
      chars += hit.char;
      if (hit.char !== ' ') total += hit.score;
      if (hit.char !== ' ') minScore = Math.min(minScore, hit.score);
    }
    text[line] = chars.trim();
  }
  return { text, minScore, total };
}

/**
 * Finds the grid offset that matches a frame best, within a few pixels.
 * Run it once per recording on a frame where the overlay is readable.
 * @param {{ data: Buffer, width: number, height: number }} crop RGB crop from {@link overlayRect}.
 * @param {Templates} templates Glyph templates for this frame height.
 * @param {number} [range] Largest offset tried in each direction, 4 pixels by default.
 * @returns {{ dx: number, dy: number }} The offset with the highest total score.
 */
export function calibrate(crop, templates, range = 4) {
  let best = { dx: 0, dy: 0, total: -Infinity };
  for (let dy = -range; dy <= range; dy++) {
    for (let dx = -range; dx <= range; dx++) {
      const { total } = readText(crop, templates, { dx, dy });
      if (total > best.total) best = { dx, dy, total };
    }
  }
  return { dx: best.dx, dy: best.dy };
}

const NUMBER = String.raw`-?\d+\.\d{2}`;
const TRIPLE = new RegExp(`^(${NUMBER}) (${NUMBER}) (${NUMBER})$`, 'u');
const VELOCITY = new RegExp(`^(${NUMBER}) \\((${NUMBER})\\)$`, 'u');

/**
 * Turns the text of the three lines into numbers. A line whose text does not have the
 * overlay's exact format (two decimals, single spaces) gives null, which catches most misreads.
 * @param {Record<'pos' | 'ang' | 'vel', string>} text Text from {@link readText}.
 * @returns {Pick<OverlayRead, 'pos' | 'ang' | 'vel'>} The parsed values.
 */
export function parseText(text) {
  const pos = TRIPLE.exec(text.pos);
  const ang = TRIPLE.exec(text.ang);
  const vel = VELOCITY.exec(text.vel);
  return {
    pos: pos ? { x: Number(pos[1]), y: Number(pos[2]), z: Number(pos[3]) } : null,
    ang: ang ? { pitch: Number(ang[1]), yaw: Number(ang[2]), roll: Number(ang[3]) } : null,
    vel: vel ? { total: Number(vel[1]), inParens: Number(vel[2]) } : null,
  };
}

/**
 * Reads and parses the overlay of one frame.
 * @param {{ data: Buffer, width: number, height: number }} crop RGB crop from {@link overlayRect}.
 * @param {Templates} templates Glyph templates for this frame height.
 * @param {{ dx: number, dy: number }} shift Grid offset from {@link calibrate}.
 * @returns {OverlayRead} Text, values and the lowest character score.
 */
export function readOverlay(crop, templates, shift) {
  const { text, minScore } = readText(crop, templates, shift);
  return { text, minScore, ...parseText(text) };
}
