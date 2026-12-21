/**
 * The config model: every key of the spec's config matrix with its side, default, range and lock,
 * and the JSON files that hold them ({@code config/minelock-server.json} and {@code
 * config/minelock-client.json}).
 *
 * <p>Plain Java plus Gson, which Minecraft ships; no Minecraft or loader classes go here. Key names
 * are contracts: renaming or removing one is a breaking change.
 */
package io.github.danclypse.minelock.config;
