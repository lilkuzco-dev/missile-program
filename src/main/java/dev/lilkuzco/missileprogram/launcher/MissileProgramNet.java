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

    /**
     * C2S: set the launcher's aim point.
     *
     * <p>A launcher is either a block or a vehicle, so the address is either a position or an
     * entity id. {@code entityId} of -1 means "use the block position" — one payload rather than
     * two nearly identical ones, because the receiver's validation is the part worth having only
     * one of.
     */
    public record SetTargetC2S(int entityId, BlockPos launcher, BlockPos target)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SetTargetC2S> TYPE =
                new CustomPacketPayload.Type<>(MissileProgram.id("set_target"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetTargetC2S> CODEC =
                StreamCodec.of((buf, p) -> {
                    buf.writeVarInt(p.entityId());
                    buf.writeBlockPos(p.launcher());
                    buf.writeBlockPos(p.target());
                }, buf -> new SetTargetC2S(buf.readVarInt(), buf.readBlockPos(),
                        buf.readBlockPos()));

        public static SetTargetC2S ofBlock(BlockPos launcher, BlockPos target) {
            return new SetTargetC2S(-1, launcher, target);
        }

        public static SetTargetC2S ofEntity(int entityId, BlockPos target) {
            return new SetTargetC2S(entityId, BlockPos.ZERO, target);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** C2S: arm (begin the countdown) or abort it. */
    public record ArmC2S(int entityId, BlockPos launcher, boolean arm)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ArmC2S> TYPE =
                new CustomPacketPayload.Type<>(MissileProgram.id("arm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ArmC2S> CODEC =
                StreamCodec.of((buf, p) -> {
                    buf.writeVarInt(p.entityId());
                    buf.writeBlockPos(p.launcher());
                    buf.writeBoolean(p.arm());
                }, buf -> new ArmC2S(buf.readVarInt(), buf.readBlockPos(), buf.readBoolean()));

        public static ArmC2S ofBlock(BlockPos launcher, boolean arm) {
            return new ArmC2S(-1, launcher, arm);
        }

        public static ArmC2S ofEntity(int entityId, boolean arm) {
            return new ArmC2S(entityId, BlockPos.ZERO, arm);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private MissileProgramNet() {}

    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(SetTargetC2S.TYPE, SetTargetC2S.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ArmC2S.TYPE, ArmC2S.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SetTargetC2S.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    if (payload.entityId() >= 0) {
                        RailLauncherEntity cart = railAt(context, payload.entityId());
                        if (cart != null) cart.setTarget(payload.target());
                        return;
                    }
                    LauncherBlockEntity launcher = launcherAt(context, payload.launcher());
                    if (launcher == null) return;
                    launcher.setTarget(payload.target());
                    launcher.refresh(context.player().level());
                }));

        ServerPlayNetworking.registerGlobalReceiver(ArmC2S.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    String why;
                    if (payload.entityId() >= 0) {
                        RailLauncherEntity cart = railAt(context, payload.entityId());
                        if (cart == null) return;
                        if (!payload.arm()) {
                            cart.abort();
                            context.player().sendSystemMessage(
                                    Component.translatable("missile_program.msg.aborted"), true);
                            return;
                        }
                        why = cart.arm();
                    } else {
                        LauncherBlockEntity launcher = launcherAt(context, payload.launcher());
                        if (launcher == null) return;
                        if (!payload.arm()) {
                            launcher.abort();
                            context.player().sendSystemMessage(
                                    Component.translatable("missile_program.msg.aborted"), true);
                            return;
                        }
                        why = launcher.arm((ServerLevel) context.player().level());
                    }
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

    /** Same reach check, for the vehicle. */
    private static RailLauncherEntity railAt(ServerPlayNetworking.Context context, int entityId) {
        var player = context.player();
        if (!(player.level().getEntity(entityId) instanceof RailLauncherEntity cart)) return null;
        return player.distanceToSqr(cart) > 64.0 ? null : cart;
    }
}
