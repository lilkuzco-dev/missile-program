package dev.lilkuzco.missileprogram.warhead;

import dev.lilkuzco.missileprogram.MissileProgram;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * The area-denial zones: a debuff field that makes ground unusable for a while.
 *
 * <p><b>A gameplay debuff, not a simulation.</b> Nothing here models anything physical — it is a
 * sphere, a timer, and four vanilla status effects. The tier table decides how big and how long,
 * and that is the entire mechanic.
 *
 * <p>Driven from {@code END_SERVER_TICK}, and the zones are stored as absolute expiry times in
 * {@link FalloutState}. That combination is what makes the acceptance criterion hold: a zone
 * expires correctly whether or not its chunk was ever loaded, whether or not a player was near it,
 * and across any number of server restarts. Hanging this off a block entity — the obvious cheap
 * implementation, a "fallout block" placed at the impact point — is precisely the failure CLAUDE.md
 * rule 7 documents three times.
 */
public final class FalloutManager {

    /** How often zones are applied. Every second is often enough and 20x cheaper than every tick. */
    private static final int SCAN_INTERVAL_TICKS = 20;

    /** Effect duration, comfortably longer than the scan interval so the field feels continuous. */
    private static final int EFFECT_TICKS = 60;

    private FalloutManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(FalloutManager::tick);
    }

    /** Open a zone at a point. Called by {@link AreaStrike} on impact. */
    public static void open(ServerLevel level, BlockPos centre, double radius, int seconds) {
        long expiresAt = level.getServer().overworld().getGameTime() + (long) seconds * 20L;
        FalloutState.of(level.getServer())
                .add(new FalloutState.Zone(centre, radius, expiresAt));
        MissileProgram.LOG.info("fallout zone opened at {} r={} for {}s", centre, radius, seconds);
    }

    private static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        FalloutState state = FalloutState.of(server);

        int expired = state.expire(gameTime);
        if (expired > 0) {
            MissileProgram.LOG.info("{} fallout zone(s) expired", expired);
        }

        if (gameTime % SCAN_INTERVAL_TICKS != 0 || state.zones().isEmpty()) return;

        // Zones are overworld-scoped, which is where every launcher in this mod can be built.
        ServerLevel level = server.overworld();
        for (FalloutState.Zone zone : state.zones()) {
            applyTo(level, zone);
        }
    }

    private static void applyTo(ServerLevel level, FalloutState.Zone zone) {
        BlockPos centre = zone.centre();
        double r = zone.radius();
        AABB box = new AABB(centre).inflate(r);

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
                continue;
            }
            if (entity.distanceToSqr(centre.getX() + 0.5, centre.getY() + 0.5,
                    centre.getZ() + 0.5) > r * r) {
                continue;
            }

            entity.addEffect(new MobEffectInstance(MobEffects.POISON, EFFECT_TICKS, 0,
                    false, false, true));
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, EFFECT_TICKS, 0,
                    false, false, true));
            entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, EFFECT_TICKS, 0,
                    false, false, true));
            entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, EFFECT_TICKS, 0,
                    false, false, true));
        }

        // A visible marker, so a denial zone is something a player can see and avoid rather than
        // an invisible trap. Sparse on purpose: this runs once a second, forever, per zone.
        if (level.getRandom().nextInt(2) == 0) {
            for (int i = 0; i < 6; i++) {
                double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
                double dist = Math.sqrt(level.getRandom().nextDouble()) * r;
                level.sendParticles(ParticleTypes.SNEEZE,
                        centre.getX() + Math.cos(angle) * dist,
                        centre.getY() + 1.0 + level.getRandom().nextDouble() * 3.0,
                        centre.getZ() + Math.sin(angle) * dist,
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Live zone count, for the verification command. */
    public static int activeZones(MinecraftServer server) {
        return FalloutState.of(server).zones().size();
    }
}
