// Summary statistics for repeated measurements.

/**
 * Summary of repeated measurements of one value.
 * @typedef {object} Summary
 * @property {number} n Number of runs.
 * @property {number} median Median.
 * @property {number} min Smallest value.
 * @property {number} max Largest value.
 * @property {number} iqr Interquartile range (spread of the middle half).
 */

/**
 * Returns a quantile by linear interpolation between the closest ranks.
 * @param {number[]} sorted Values in ascending order, at least one.
 * @param {number} q Quantile from 0 to 1.
 * @returns {number} The quantile.
 */
export function quantile(sorted, q) {
  const pos = (sorted.length - 1) * q;
  const lo = Math.floor(pos);
  const hi = Math.ceil(pos);
  return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo);
}

/**
 * Summarizes repeated measurements; non finite values are left out.
 * @param {number[]} values Measured values.
 * @returns {Summary | null} The summary, or null when no finite value remains.
 */
export function summarize(values) {
  const sorted = values.filter(Number.isFinite).sort((a, b) => a - b);
  if (sorted.length === 0) return null;
  return {
    n: sorted.length,
    median: quantile(sorted, 0.5),
    min: sorted[0],
    max: sorted.at(-1),
    iqr: quantile(sorted, 0.75) - quantile(sorted, 0.25),
  };
}

/** Source units per meter, as Deadlock's wiki states for `cl_showpos`. */
export const UNITS_PER_METER = 39.37;
