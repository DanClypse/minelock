package io.github.danclypse.minelock.fabric.spike;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What the spike saw on each side, in arrival order. */
public final class SpikeLog {
  /** The spike's logger. */
  public static final Logger LOG = LoggerFactory.getLogger("minelock-spike53");

  /** Payloads the client sends before it stops. */
  public static final int SENDS = 100;

  /** Server events in order: P(seq) payload, M move, E tick end. */
  public static final List<String> SERVER = new ArrayList<>();

  /** Echo sequence numbers the client received, in order. */
  public static final List<Integer> CLIENT = new ArrayList<>();

  /** How often H-18 returned MineLock's codec. */
  public static volatile int codecHits;

  /** Client payloads sent so far. */
  public static int sent;

  private SpikeLog() {}

  /** Checks the server's order: each payload comes after the last tick end and before the next. */
  public static synchronized void reportServer() {
    int payloads = 0;
    int bad = 0;
    int lastSeq = -1;
    int movesSinceEnd = 0;
    boolean payloadThisTick = false;
    StringBuilder pattern = new StringBuilder();
    for (String e : SERVER) {
      if (pattern.length() < 400) {
        pattern.append(e).append(' ');
      }
      if (e.startsWith("P")) {
        int seq = Integer.parseInt(e.substring(1));
        payloads++;
        // A payload must come first in its client tick: no move since the last tick end.
        if (seq != lastSeq + 1 || payloadThisTick || movesSinceEnd > 0) {
          bad++;
        }
        lastSeq = seq;
        payloadThisTick = true;
      } else if (e.equals("M")) {
        movesSinceEnd++;
      } else if (e.equals("E")) {
        movesSinceEnd = 0;
        payloadThisTick = false;
      }
    }
    LOG.info("SPIKE53 server payloads={} out of order={} codecHits={}", payloads, bad, codecHits);
    LOG.info("SPIKE53 server pattern: {}", pattern);
  }
}
