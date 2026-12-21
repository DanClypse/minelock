/**
 * The movement core: movement state, stamina and the rules of each action, on plain numbers.
 *
 * <p>The client runs it to predict and the server runs it to validate, so it is deterministic and
 * allocates nothing per tick. No Minecraft or loader classes go here; world queries come through
 * interfaces in the platform package.
 */
package io.github.danclypse.minelock.core;
