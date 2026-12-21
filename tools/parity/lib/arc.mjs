// Samples Deadlock's stamina arc, the upside down arc under the crosshair, in polar
// coordinates around the screen center. Angles are in degrees with 0 to the right and
// 90 straight down, as the screen's y axis points down.

/**
 * Arc geometry at a frame height of 1440 pixels, measured on the owner's screenshots
 * (Steam F12, 3440x1440, Kelvin with three stamina): the arc's sections lie between
 * radius 73 and 85 around the screen center, from about 45 to 135 degrees.
 */
export const ARC_1440 = Object.freeze({
  /** Inner and outer radius of the band that is sampled as the arc. */
  ring: Object.freeze([73, 85]),
  /** Radii just inside and outside the arc, sampled as the background. */
  reference: Object.freeze([62, 96]),
  /** Angles sampled, wider than the arc so its ends are found. */
  angles: Object.freeze([20, 160]),
  /** Color distance between the arc band and the background that counts as lit. */
  litDistance: 40,
});

/**
 * One lit stretch of the arc.
 * @typedef {object} ArcSegment
 * @property {number} from First lit angle in degrees.
 * @property {number} to Last lit angle in degrees.
 * @property {[number, number, number]} rgb Mean color of the band over the segment.
 */

/**
 * What the arc shows in one frame.
 * @typedef {object} ArcRead
 * @property {number} litDegrees Number of lit one degree bins.
 * @property {ArcSegment[]} segments Lit stretches, left to right on screen (from high angles to low).
 */

/**
 * Returns the rectangle of a frame that holds the arc.
 * @param {number} width Frame width in pixels.
 * @param {number} height Frame height in pixels.
 * @returns {import('./ffmpeg.mjs').Rect} The rectangle, centered under the screen center.
 */
export function arcRect(width, height) {
  const s = height / 1440;
  const r = Math.ceil(ARC_1440.reference[1] * s) + 2;
  return { x: Math.round(width / 2 - r), y: Math.round(height / 2), w: 2 * r, h: r };
}

/**
 * Reads the arc from a crop made with {@link arcRect}.
 * @param {{ data: Buffer, width: number, height: number }} crop RGB crop.
 * @param {number} frameHeight Height of the full frame, for the scale.
 * @returns {ArcRead} Lit bins and segments.
 */
export function readArc(crop, frameHeight) {
  const s = frameHeight / 1440;
  const cx = crop.width / 2;
  const cy = 0;
  // Mean color along a radius range at one angle.
  const mean = (deg, r0, r1) => {
    const t = (deg * Math.PI) / 180;
    const sum = [0, 0, 0];
    let n = 0;
    for (let r = r0 * s; r <= r1 * s; r += 1) {
      const x = Math.round(cx + r * Math.cos(t));
      const y = Math.round(cy + r * Math.sin(t));
      if (x < 0 || y < 0 || x >= crop.width || y >= crop.height) continue;
      const i = (y * crop.width + x) * 3;
      sum[0] += crop.data[i];
      sum[1] += crop.data[i + 1];
      sum[2] += crop.data[i + 2];
      n++;
    }
    return /** @type {[number, number, number]} */ (sum.map((v) => (n ? v / n : 0)));
  };
  const bins = [];
  for (let deg = ARC_1440.angles[1]; deg >= ARC_1440.angles[0]; deg--) {
    const band = mean(deg, ARC_1440.ring[0], ARC_1440.ring[1]);
    const inner = mean(deg, ARC_1440.reference[0], ARC_1440.reference[0] + 2);
    const outer = mean(deg, ARC_1440.reference[1] - 2, ARC_1440.reference[1]);
    const background = band.map((_, i) => (inner[i] + outer[i]) / 2);
    const distance = Math.hypot(...band.map((v, i) => v - background[i]));
    bins.push({ deg, band, lit: distance > ARC_1440.litDistance });
  }
  // Join neighboring lit bins into segments; a single bin gap splits sections.
  const segments = [];
  let current = null;
  for (const bin of bins) {
    if (bin.lit) {
      if (!current) current = { from: bin.deg, to: bin.deg, sum: [0, 0, 0], n: 0 };
      current.to = bin.deg;
      bin.band.forEach((v, i) => (current.sum[i] += v));
      current.n++;
    } else if (current) {
      segments.push(current);
      current = null;
    }
  }
  if (current) segments.push(current);
  return {
    litDegrees: bins.filter((b) => b.lit).length,
    segments: segments
      .filter((seg) => seg.n >= 2)
      .map((seg) => ({
        from: seg.from,
        to: seg.to,
        rgb: /** @type {[number, number, number]} */ (seg.sum.map((v) => Math.round(v / seg.n))),
      })),
  };
}
