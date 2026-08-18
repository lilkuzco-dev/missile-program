package dev.lilkuzco.missileprogram.warhead;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Digs craters a slice at a time, on the server tick.
 *
 * <p><b>Why this is not a loop inside {@link AreaStrike}.</b> A mass-destruction warhead has a
 * 40-block terrain radius. Its bounding box is 81³ — <b>531,441</b> block positions to test, and
 * a five-figure number of them to actually clear. Doing that inside the impact call is a server
 * that stops responding for several seconds, and on a shared server that reads as a crash rather
 * than as a big explosion. Spreading it over ticks costs about a second and a half of visible
 * digging, which is better than instant anyway: the hole opens outward and you get to watch.
 *
 * <p>It runs on {@code END_SERVER_TICK} rather than any entity or block entity, per CLAUDE.md
 * rule 7 — a crater half-dug when its chunk unloaded would otherwise stay half-dug forever.
 */
public final class BlastQueue {

    /**
     * Block positions examined per tick, across all pending craters.
     *
     * <p>Tuned against the worst case: a mass-destruction crater is ~531k positions, so at 24,000
     * it finishes in about 22 ticks — a bit over a second. Raising it makes the hole appear faster
     * and the tick spike worse; this is the point where neither is objectionable.
     */
    private static final int BUDGET_PER_TICK = 24_000;

    /** Blast resistance above which a block simply survives. Keeps bedrock and portals intact. */
    private static final float INDESTRUCTIBLE = 100.0F;

    private static final Deque<Job> JOBS = new ArrayDeque<>();

    private BlastQueue() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(BlastQueue::tick);
    }

    public static void enqueue(ServerLevel level, BlockPos centre, Warhead warhead) {
        if (warhead.terrainRadius() <= 0.0) return;
        JOBS.add(new Job(level.dimension(), centre, warhead.terrainRadius(), warhead.fire()));
    }

    /** Pending craters, for the verification command. */
    public static int pending() {
        return JOBS.size();
    }

    private static void tick(MinecraftServer server) {
        int budget = BUDGET_PER_TICK;
        while (budget > 0 && !JOBS.isEmpty()) {
            Job job = JOBS.peek();
            ServerLevel level = server.getLevel(job.dimension);
            if (level == null) {
                JOBS.poll();
                continue;
            }
            budget = job.advance(level, budget);
            if (job.done()) JOBS.poll();
        }
    }

    /** One crater, walked as a cursor over its bounding box so nothing large is ever held. */
    private static final class Job {
        private final ResourceKey<Level> dimension;
        private final BlockPos centre;
        private final double radius;
        private final int span;
        private final boolean fire;

        // Cursor over the bounding box. Y is the OUTER axis and descends, so the crater carves
        // layer by layer from the top down — the ground caves in. Sweeping X outermost instead
        // (the obvious nesting) makes a vertical plane slide across the landscape, which reads as
        // a rendering glitch rather than an explosion.
        private int dy;
        private int dx;
        private int dz;

        Job(ResourceKey<Level> dimension, BlockPos centre, double radius, boolean fire) {
            this.dimension = dimension;
            this.centre = centre;
            this.radius = radius;
            this.span = (int) Math.ceil(radius);
            this.fire = fire;
            this.dy = span;
            this.dx = -span;
            this.dz = -span;
        }

        boolean done() {
            return dy < -span;
        }

        /** Consume up to {@code budget} examinations; return what is left. */
        int advance(ServerLevel level, int budget) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int minY = level.getMinY();
            int maxY = level.getMaxY();

            while (budget > 0 && dy >= -span) {
                double distanceSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                budget--;

                int y = centre.getY() + dy;
                if (y >= minY && y < maxY && distanceSq <= radius * radius) {
                    pos.set(centre.getX() + dx, y, centre.getZ() + dz);
                    carve(level, pos, Math.sqrt(distanceSq));
                }

                // Advance the cursor: z inner, x middle, y outer and descending.
                dz++;
                if (dz > span) {
                    dz = -span;
                    dx++;
                    if (dx > span) {
                        dx = -span;
                        dy--;
                    }
                }
            }
            return budget;
        }

        private void carve(ServerLevel level, BlockPos.MutableBlockPos pos, double distance) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) return;

            // Fluids are left alone. Punching a hole in an ocean floor produces a hole that
            // refills in seconds and a lot of fluid ticks in the meantime — all cost, no crater.
            if (!state.getFluidState().isEmpty()) return;

            if (state.getBlock().getExplosionResistance() >= INDESTRUCTIBLE) return;

            // A ragged edge. The outer fifth of the crater is thinned by a deterministic hash of
            // the position rather than a random draw, so the same strike carves the same hole on
            // every machine and after a reload mid-dig.
            double edge = distance / radius;
            if (edge > 0.8) {
                int hash = (pos.getX() * 73856093) ^ (pos.getY() * 19349663) ^ (pos.getZ() * 83492791);
                double keep = (edge - 0.8) / 0.2;
                if (((hash >>> 8) & 0xFF) / 255.0 < keep) return;
            }

            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

            // Scattered fires near the rim, for the tiers that leave them.
            if (fire && edge > 0.6 && edge < 0.95 && level.getRandom().nextInt(48) == 0) {
                BlockPos above = pos.above();
                if (level.getBlockState(above).isAir()
                        && level.getBlockState(pos.below()).isSolidRender()) {
                    level.setBlock(above, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
