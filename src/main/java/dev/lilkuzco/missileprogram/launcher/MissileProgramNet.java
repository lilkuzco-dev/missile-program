package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgram;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;

/**
 * The launcher control wire.
 *
 * <p>Every command is server-authoritative and re-validated on arrival. The screen's buttons are
 * a convenience, not a permission: a client that sends FIRE at a launcher with no warhead gets the
 * same refusal the button would have shown, because {@link LauncherBlockEntity#arm} is what
 * decides, not the widget.
 */
public final class MissileProgramNet {

    /** C2S: set the launcher's aim point. */
    public record SetTargetC2S(BlockPos launcher, BlockPos target) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SetTargetC2S> TYPE =
                new CustomPacketPayload.Type<>(MissileProgram.id("set_target"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetTargetC2S> CODEC =
                StreamCodec.of((buf, p) -> {
                    buf.writeBlockPos(p.launcher());
                    buf.writeBlockPos(p.target());
                }, buf -> new SetTargetC2S(buf.readBlockPos(), buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** C2S: arm (begin the countdown) or abort it. */
    public record ArmC2S(BlockPos launcher, boolean arm) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ArmC2S> TYPE =
                new CustomPacketPayload.Type<>(MissileProgram.id("arm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ArmC2S> CODEC =
                StreamCodec.of((buf, p) -> {
                    buf.writeBlockPos(p.launcher());
                    buf.writeBoolean(p.arm());
                }, buf -> new ArmC2S(buf.readBlockPos(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private MissileProgramNet() {}

    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(SetTargetC2S.TYPE, SetTargetC2S.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ArmC2S.TYPE, ArmC2S.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SetTargetC2S.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    LauncherBlockEntity launcher = launcherAt(context, payload.launcher());
                    if (launcher == null) return;
                    launcher.setTarget(payload.target());
                    launcher.refresh(context.player().level());
                }));

        ServerPlayNetworking.registerGlobalReceiver(ArmC2S.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    LauncherBlockEntity launcher = launcherAt(context, payload.launcher());
                    if (launcher == null) return;
                    if (!payload.arm()) {
                        launcher.abort();
                        context.player().sendSystemMessage(
                                Component.translatable("missile_program.msg.aborted"), true);
                        return;
                    }
                    String why = launcher.arm((ServerLevel) context.player().level());
                    if (why != null) {
                        context.player().sendSystemMessage(
                                Component.translatable("missile_program.msg.refused", why), true);
                    }
                }));
    }

    /**
     * Resolve the launcher, refusing anything the player could not legitimately be using.
     *
     * <p>The reach check is the point: a payload carries whatever position its sender chose, so
     * without it any client could fire any silo in the world from anywhere.
     */
    private static LauncherBlockEntity launcherAt(ServerPlayNetworking.Context context,
                                                  BlockPos pos) {
        var player = context.player();
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
            return null;
        }
        return player.level().getBlockEntity(pos) instanceof LauncherBlockEntity launcher
                ? launcher : null;
    }
}
