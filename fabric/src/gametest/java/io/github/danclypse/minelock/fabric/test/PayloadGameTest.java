package io.github.danclypse.minelock.fabric.test;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.core.MovementMode;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.fabric.server.MineLockConnection;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import io.github.danclypse.minelock.net.ActionCode;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Server game tests for MineLock's channel: H-18's codec and H-19's dispatch (REQ-MP-01). */
public final class PayloadGameTest {
  /** Creates the test class; the game test framework calls this. */
  public PayloadGameTest() {}

  /**
   * Sends each payload through vanilla's custom payload packet codecs, both ways, and checks it
   * comes back equal with no byte left over.
   *
   * @param helper The game test helper.
   */
  @GameTest
  public void vanillaCodecsCarryPayloads(GameTestHelper helper) {
    List<MineLockPayload> payloads =
        List.of(
            new MineLockPayload.Hello(PayloadCodec.PROTOCOL),
            new MineLockPayload.ActionPayload(42, ActionCode.DASH, 1234, 0),
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()),
            new MineLockPayload.Correction(42, 2.0, MovementMode.GROUND, 0, 1, 0));
    var registries = helper.getLevel().registryAccess();
    for (MineLockPayload payload : payloads) {
      // H-18: vanilla's serverbound dispatch decodes minelock:m with MineLock's codec.
      FriendlyByteBuf serverbound = new FriendlyByteBuf(Unpooled.buffer());
      ServerboundCustomPayloadPacket.STREAM_CODEC.encode(
          serverbound, new ServerboundCustomPayloadPacket(MineLockPacket.of(payload)));
      var decoded = ServerboundCustomPayloadPacket.STREAM_CODEC.decode(serverbound);
      helper.assertTrue(
          MineLockPacket.of(payload).equals(decoded.payload()), "Serverbound changed " + payload);
      helper.assertTrue(serverbound.readableBytes() == 0, "Serverbound left bytes");
      // And the clientbound dispatch of the game phase.
      RegistryFriendlyByteBuf clientbound =
          new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
      ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(
          clientbound, new ClientboundCustomPayloadPacket(MineLockPacket.of(payload)));
      var back = ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(clientbound);
      helper.assertTrue(
          MineLockPacket.of(payload).equals(back.payload()), "Clientbound changed " + payload);
      helper.assertTrue(clientbound.readableBytes() == 0, "Clientbound left bytes");
    }
    helper.succeed();
  }

  /**
   * Checks that bytes on {@code minelock:m} that are not a payload decode to a refused packet,
   * reading every byte, instead of failing the connection.
   *
   * @param helper The game test helper.
   */
  @GameTest
  public void malformedBytesAreRefused(GameTestHelper helper) {
    FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
    buf.writeIdentifier(Identifier.fromNamespaceAndPath("minelock", "m"));
    buf.writeByte(2);
    buf.writeByte(7);
    var decoded = ServerboundCustomPayloadPacket.STREAM_CODEC.decode(buf);
    helper.assertTrue(
        decoded.payload() instanceof MineLockPacket packet && packet.error() != null,
        "A short action payload was not refused");
    helper.assertTrue(buf.readableBytes() == 0, "Refused payload left bytes");
    helper.succeed();
  }

  /**
   * Sends 100 action payloads and one malformed payload through H-19 and checks the session took
   * the actions in order and dropped the malformed one.
   *
   * @param helper The game test helper.
   */
  @GameTest
  @SuppressWarnings("removal")
  public void actionsReachTheSessionInOrder(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    for (int tick = 0; tick < 100; tick++) {
      player.connection.handleCustomPayload(
          new ServerboundCustomPayloadPacket(
              MineLockPacket.of(new MineLockPayload.ActionPayload(tick, ActionCode.DASH, 0, 0))));
    }
    player.connection.handleCustomPayload(
        new ServerboundCustomPayloadPacket(new MineLockPacket(null, "test")));
    MineLockServerSession session = ((MineLockConnection) player.connection).minelock$session();
    helper.assertTrue(session.received() == 100, "Received " + session.received());
    helper.assertTrue(session.lastActionTick() == 99, "Last tick " + session.lastActionTick());
    helper.assertTrue(session.actionsOutOfOrder() == 0, "Out of order actions");
    helper.assertTrue(session.malformed() == 1, "Malformed " + session.malformed());
    player.discard();
    helper.succeed();
  }
}
