// Thin wrappers around the ffmpeg and ffprobe command line tools, which must be on PATH.
import { spawn, spawnSync } from 'node:child_process';

/**
 * Basic facts about a video or image file.
 * @typedef {object} MediaInfo
 * @property {number} width Frame width in pixels.
 * @property {number} height Frame height in pixels.
 * @property {number} fps Frames per second (1 for a still image).
 */

/**
 * A rectangle in pixels, as ffmpeg's crop filter takes it.
 * @typedef {object} Rect
 * @property {number} x Left edge.
 * @property {number} y Top edge.
 * @property {number} w Width.
 * @property {number} h Height.
 */

/**
 * Tells whether ffmpeg and ffprobe can be run.
 * @returns {boolean} True when both answer `-version`.
 */
export function hasFfmpeg() {
  return ['ffmpeg', 'ffprobe'].every(
    (tool) => spawnSync(tool, ['-version'], { stdio: 'ignore' }).status === 0,
  );
}

/**
 * Reads the size and frame rate of the first video stream of a file.
 * @param {string} file Path to a video or image.
 * @returns {MediaInfo} Size and frame rate.
 * @throws {Error} When ffprobe fails or finds no video stream.
 */
export function probe(file) {
  const result = spawnSync(
    'ffprobe',
    [
      '-v',
      'error',
      '-select_streams',
      'v:0',
      '-show_entries',
      'stream=width,height,avg_frame_rate',
      '-of',
      'json',
      file,
    ],
    { encoding: 'utf8' },
  );
  if (result.status !== 0) throw new Error(`ffprobe failed on ${file}: ${result.stderr}`);
  const stream = JSON.parse(result.stdout).streams?.[0];
  if (!stream) throw new Error(`no video stream in ${file}`);
  const [num, den] = String(stream.avg_frame_rate).split('/').map(Number);
  const fps = den > 0 && num > 0 ? num / den : 1;
  return { width: stream.width, height: stream.height, fps };
}

/**
 * Builds the crop filter for a rectangle, rounded to whole pixels.
 * @param {Rect} rect Rectangle to keep.
 * @returns {string} An ffmpeg filter such as `crop=760:136:0:340`.
 */
export function cropFilter(rect) {
  const r = [rect.w, rect.h, rect.x, rect.y].map((v) => Math.round(v));
  return `crop=${r.join(':')}`;
}

/**
 * Decodes every frame of a file as raw RGB pixels, after an ffmpeg filter.
 * Frames arrive in order; frame n is at n / fps seconds.
 * @param {string} file Path to a video or image.
 * @param {string} filter ffmpeg video filter that produces `width` by `height` frames.
 * @param {number} width Width of the filtered frames.
 * @param {number} height Height of the filtered frames.
 * @param {number} [seconds] Decode only this many seconds from the start; all by default.
 * @yields {Buffer} One frame, `width * height * 3` bytes, rows top to bottom.
 * @returns {AsyncGenerator<Buffer>} The frames.
 */
export async function* rgbFrames(file, filter, width, height, seconds) {
  const limit = seconds ? ['-t', String(seconds)] : [];
  const child = spawn(
    'ffmpeg',
    [
      '-v',
      'error',
      '-i',
      file,
      ...limit,
      '-vf',
      filter,
      '-f',
      'rawvideo',
      '-pix_fmt',
      'rgb24',
      '-',
    ],
    { stdio: ['ignore', 'pipe', 'pipe'] },
  );
  let stderr = '';
  child.stderr.on('data', (chunk) => (stderr += chunk));
  const exited = new Promise((resolve) => child.on('close', resolve));
  const size = width * height * 3;
  let pending = Buffer.alloc(0);
  // Cut the byte stream into whole frames.
  for await (const chunk of child.stdout) {
    pending = pending.length ? Buffer.concat([pending, chunk]) : chunk;
    while (pending.length >= size) {
      yield pending.subarray(0, size);
      pending = pending.subarray(size);
    }
  }
  const code = await exited;
  if (code !== 0) throw new Error(`ffmpeg failed on ${file}: ${stderr}`);
}

/**
 * Decodes the first frame of a file as raw RGB pixels.
 * @param {string} file Path to a video or image.
 * @param {string} filter ffmpeg video filter that produces `width` by `height` frames.
 * @param {number} width Width of the filtered frame.
 * @param {number} height Height of the filtered frame.
 * @returns {Promise<Buffer>} The frame.
 * @throws {Error} When the file has no frame.
 */
export async function firstFrame(file, filter, width, height) {
  for await (const frame of rgbFrames(file, filter, width, height)) return Buffer.from(frame);
  throw new Error(`no frame in ${file}`);
}

/**
 * Writes one frame of a video to a PNG file.
 * @param {string} file Path to the video.
 * @param {number} seconds Time of the frame.
 * @param {string} out Path of the PNG to write.
 * @throws {Error} When ffmpeg fails.
 */
export function savePng(file, seconds, out) {
  const result = spawnSync(
    'ffmpeg',
    ['-v', 'error', '-y', '-ss', String(seconds), '-i', file, '-frames:v', '1', out],
    { encoding: 'utf8' },
  );
  if (result.status !== 0) throw new Error(`ffmpeg failed on ${file}: ${result.stderr}`);
}
