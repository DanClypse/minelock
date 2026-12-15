#!/usr/bin/env node
/**
 * Runs the Gradle wrapper the same way on Windows and Unix, for npm scripts and lint-staged.
 *
 * Usage:
 * - `node scripts/gradle.mjs <tasks and options>`: runs `gradlew` (or `gradlew.bat`) with them.
 * - `node scripts/gradle.mjs --format-staged <files>`: formats each given Java file with
 *   Spotless, as lint-staged passes them.
 *
 * Exits with Gradle's exit code.
 */
import { spawnSync } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

/**
 * Runs the Gradle wrapper in the project root and waits for it.
 * @param {string[]} args Tasks and options for Gradle.
 * @returns {number} Gradle's exit code (1 when it could not start).
 */
export function runGradle(args) {
  const windows = process.platform === 'win32';
  const wrapper = path.join(root, windows ? 'gradlew.bat' : 'gradlew');
  // A .bat file needs a shell on Windows; arguments are file paths and task names only.
  const result = spawnSync(wrapper, ['--console=plain', ...args], {
    cwd: root,
    stdio: 'inherit',
    shell: windows,
  });
  if (result.error) console.error(result.error.message);
  return result.status ?? 1;
}

/**
 * Builds the Gradle arguments that format the given files with Spotless's IDE hook.
 * @param {string} file Path of one Java file, absolute or relative to the working directory.
 * @returns {string[]} Arguments for {@link runGradle}.
 */
export function formatArgs(file) {
  return ['spotlessApply', `-PspotlessIdeHook=${path.resolve(file)}`, '--quiet'];
}

// Run only when executed directly, not when imported by tests.
if (process.argv[1]?.endsWith('gradle.mjs')) {
  const args = process.argv.slice(2);
  let status = 0;
  if (args[0] === '--format-staged') {
    // The IDE hook formats one file per call; stop at the first failure.
    for (const file of args.slice(1)) {
      status = runGradle(formatArgs(file));
      if (status !== 0) break;
    }
  } else {
    status = runGradle(args);
  }
  process.exit(status);
}
