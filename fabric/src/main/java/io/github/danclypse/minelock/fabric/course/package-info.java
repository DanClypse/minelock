/**
 * The movement course: a builder that places test stations for each mechanic, and the {@code
 * /minelock course} command that runs it.
 *
 * <p>Runs on the server thread only. No client classes go here. The game tests use the same
 * builder, so manual and automatic tests share one geometry (design D-16).
 */
package io.github.danclypse.minelock.fabric.course;
