package io.github.danclypse.minelock.net;

import java.io.Serial;

/** Thrown when bytes on MineLock's channel do not form a payload of the current protocol. */
public final class MalformedPayloadException extends Exception {
  @Serial private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message What was wrong, for the log.
   */
  public MalformedPayloadException(String message) {
    super(message);
  }
}
