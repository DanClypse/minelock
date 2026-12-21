/**
 * The stamina arc in the HUD: the per connection {@link
 * io.github.danclypse.minelock.fabric.client.hud.StaminaArc} and its render element.
 *
 * <p>Client only: nothing here loads on a dedicated server. Drawn through vanilla's GUI render
 * state, never through OpenGL. Geometry, colors and timing come from {@code
 * io.github.danclypse.minelock.hud}; nothing here decides them.
 */
package io.github.danclypse.minelock.fabric.client.hud;
