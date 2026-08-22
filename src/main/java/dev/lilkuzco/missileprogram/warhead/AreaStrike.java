package dev.lilkuzco.missileprogram.warhead;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * What happens when a warhead arrives.
 *
 * <p><b>This is the class kinetics' API has been pointing at since v0.1.0 and nobody had written.</b>
 * {@code API.md} documents the single damage door as {@code AreaStrike.resolve(level, position,
 * kineticEnergy)} and attributes it to warfront; it does not exist there, or anywhere else in the
 * empire. Kinetics reports an {@code Impact} — a position, a velocity, a mass — and by invariant
 * I10 it structurally cannot do more: the sealed event hierarchy is reflected over in its own test
 * battery to assert no event carries a damage, health or destruction field. Deciding what an
 * impact <em>means</em> was always going to be the consumer's job. This is that decision.
 *
 * <p>Three things happen here and their order matters. Entities are hurt <b>first</b>, while the
 * terrain they were standing behind still exists, so cover works — <em>outside the crater</em>.
 * Inside it the cover is about to be removed by the same strike, and until 2026-08-22 that was
 * the loophole: a missile that came down in a castle's courtyard, or a block under its surface,
 * had every ray to every defender blocked by masonry or dirt, hurt nobody, and then dug the
 * castle out from around them. Players reported NPCs surviving direct hits from Mass Destruction
 * warheads, and they were right. The denial zone is registered
 * <b>second</b>, so it is live before anyone can walk back in. The crater is dug <b>last and over
 * many ticks</b>, because a 40-block radius is half a million block positions and doing that in one
 * tick is not a big explosion, it is a frozen server.
 */
public final class AreaStrike {

    private AreaStrike() {}

    /**
     * Resolve a warhead detonation at a point.
     *
     * <p>Must be called from the server tick. Every caller in this mod reaches it from the kinetics
     * impact listener or a command, both of which are server-tick contexts (CLAUDE.md rule 7).
     */
    public static void resolve(ServerLevel level, Vec3 centre, Warhead warhead) {
        hurtEntities(level, centre, warhead);

        if (warhead.leavesDenialZone()) {
            FalloutManager.open(level, BlockPos.containing(centre),
                    warhead.denialRadius(), warhead.denialSeconds());
        }

        BlastQueue.enqueue(level, BlockPos.containing(centre), warhead);

        announce(level, centre, warhead);
    }

    // ---- entities ---------------------------------------------------------

    private static void hurtEntities(ServerLevel level, Vec3 centre, Warhead warhead) {
        double r = warhead.blastRadius();
        double crater = warhead.terrainRadius();
        AABB box = new AABB(centre.x - r, centre.y - r, centre.z - r,
                centre.x + r, centre.y + r, centre.z + r);

        DamageSource source = level.damageSources().explosion(null, null);
        Vec3 origin = rayOrigin(level, centre, crater);

        for (Entity entity : level.getEntities((Entity) null, box, AreaStrike::isHurtable)) {
            Vec3 target = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            double distance = centre.distanceTo(target);
            float damage = warhead.damageAt(distance);
            if (damage <= 0.0F) continue;

            // Cover matters — outside the crater. A player behind a hill takes a fraction, not
            // the full centre value; otherwise the only counterplay to a missile is not being in
            // the county. Inside the crater there is no hill by the time the dust settles, so
            // nobody in it gets to stand behind one.
            double exposure = distance <= crater ? 1.0 : exposure(level, origin, target);
            if (exposure <= 0.0) continue;

            entity.hurtServer(level, source, (float) (damage * exposure));

            // Knockback along the blast vector, scaled the same way.
            Vec3 push = target.subtract(centre);
            if (push.lengthSqr() > 1.0e-6) {
                double impulse = (1.0 - distance / r) * exposure * 2.5;
                entity.setDeltaMovement(entity.getDeltaMovement()
                        .add(push.normalize().scale(impulse)));
            }
        }
    }

    private static boolean isHurtable(Entity entity) {
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return entity instanceof LivingEntity;
    }

    /**
     * Where the cover rays are cast from: the impact point, lifted to the first block above it
     * that has no collision shape.
     *
     * <p>A kinetics impact is reported where the body met the ground, which can be a block or
     * two under the surface. Rays cast from inside the dirt hit the dirt, every subject in the
     * open reads as shielded, and the strike hurts nobody outside the crater. The lift is capped
     * at the crater radius so a strike into a cliff face does not start its rays on the plateau
     * above.
     */
    private static Vec3 rayOrigin(ServerLevel level, Vec3 centre, double limit) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(centre).mutable();
        int lifted = 0;
        int max = (int) Math.ceil(limit);
        while (lifted < max && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            pos.move(0, 1, 0);
            lifted++;
        }
        return lifted == 0 ? centre : new Vec3(centre.x, pos.getY() + 0.5, centre.z);
    }

    /**
     * How much of the blast reaches a point: 1.0 in the open, 0.0 fully shielded.
     *
     * <p>Three rays rather than vanilla's dense grid. The cost of an exposure test is paid once per
     * entity rather than once per block, and at these radii the entity count is what varies — a
     * cheap three-sample estimate that says "behind a wall" versus "in the open" is the whole of
     * what the mechanic needs.
     */
    private static double exposure(ServerLevel level, Vec3 centre, Vec3 target) {
        int clear = 0;
        Vec3[] samples = {
                target,
                target.add(0.0, 0.6, 0.0),
                target.add(0.0, -0.4, 0.0),
        };
        for (Vec3 sample : samples) {
            var hit = level.clip(new ClipContext(centre, sample,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.MISS) clear++;
        }
        return clear / (double) samples.length;
    }

    // ---- presentation -----------------------------------------------------

    private static void announce(ServerLevel level, Vec3 centre, Warhead warhead) {
        level.playSound(null, centre.x, centre.y, centre.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                4.0F, 0.6F + level.getRandom().nextFloat() * 0.2F);

        // The flash: a dense core plus a ring scaled to the actual blast radius, so what a player
        // sees is the number on the tooltip rather than a fixed puff.
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                centre.x, centre.y, centre.z, 8, warhead.blastRadius() * 0.15, 2.0,
                warhead.blastRadius() * 0.15, 0.0);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                centre.x, centre.y + 2.0, centre.z, 120,
                warhead.blastRadius() * 0.4, 3.0, warhead.blastRadius() * 0.4, 0.02);
    }

    /** Entities inside the blast, for the verification command's report. */
    public static List<Entity> wouldHit(ServerLevel level, Vec3 centre, Warhead warhead) {
        double r = warhead.blastRadius();
        AABB box = new AABB(centre.x - r, centre.y - r, centre.z - r,
                centre.x + r, centre.y + r, centre.z + r);
        return level.getEntities((Entity) null, box, AreaStrike::isHurtable);
    }
}
