package io.github.danclypse.minelock.fabric.test;

import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.fabric.server.MineLockConnection;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;

/** Server game tests of the session handshake through H-19 (REQ-MP-01, REQ-MP-02). */
public final class HandshakeGameTest {
  /** Creates the test class; the game test framework calls this. */
  public HandshakeGameTest() {}

  /**
   * Checks that a hello at the server's protocol marks the connection and gets settings once, even
   * when the client says hello twice.
   *
   * @param helper The game test helper.
   */
  @GameTest
  @SuppressWarnings("removal")
  public void helloGetsSettingsOnce(GameTestHelper helper) {
    // AC-112
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    hello(player, PayloadCodec.PROTOCOL);
    hello(player, PayloadCodec.PROTOCOL);
    MineLockServerSession session = session(player);
    helper.assertTrue(session.mineLock(), "Not marked as MineLock");
    helper.assertTrue(session.sent() == 1, "Sent " + session.sent());
    player.discard();
    helper.succeed();
  }

  /**
   * Checks that a hello at another protocol leaves the connection vanilla and gets one hello back.
   *
   * @param helper The game test helper.
   */
  @GameTest
  @SuppressWarnings("removal")
  public void otherProtocolStaysVanilla(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    hello(player, PayloadCodec.PROTOCOL + 1);
    hello(player, PayloadCodec.PROTOCOL + 1);
    MineLockServerSession session = session(player);
    helper.assertFalse(session.mineLock(), "Marked as MineLock");
    helper.assertTrue(session.sent() == 1, "Sent " + session.sent());
    player.discard();
    helper.succeed();
  }

  /**
   * Checks that a client that never says hello is never marked and never sent a payload.
   *
   * @param helper The game test helper.
   */
  @GameTest
  @SuppressWarnings("removal")
  public void silentClientStaysVanilla(GameTestHelper helper) {
    // AC-109, RISK-16 on the server's side
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    MineLockServerSession session = session(player);
    helper.assertFalse(session.mineLock(), "Marked as MineLock");
    helper.assertTrue(session.sent() == 0, "Sent " + session.sent());
    player.discard();
    helper.succeed();
  }

  /**
   * Checks that while the server plays vanilla for the tests, a hello reaches no session.
   *
   * @param helper The game test helper.
   */
  @GameTest
  @SuppressWarnings("removal")
  public void disabledServerIgnoresHello(GameTestHelper helper) {
    // RISK-15 on the server's side
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    System.setProperty(MineLockServerSession.DISABLE_PROPERTY, "true");
    try {
      hello(player, PayloadCodec.PROTOCOL);
    } finally {
      System.clearProperty(MineLockServerSession.DISABLE_PROPERTY);
    }
    MineLockServerSession session = session(player);
    helper.assertTrue(session.received() == 0, "Received " + session.received());
    helper.assertFalse(session.mineLock(), "Marked as MineLock");
    player.discard();
    helper.succeed();
  }

  private static void hello(ServerPlayer player, int protocol) {
    player.connection.handleCustomPayload(
        new ServerboundCustomPayloadPacket(MineLockPacket.of(new MineLockPayload.Hello(protocol))));
  }

  private static MineLockServerSession session(ServerPlayer player) {
    return ((MineLockConnection) player.connection).minelock$session();
  }
}
