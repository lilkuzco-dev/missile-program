package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * What has to be built around a launcher before it will fire.
 *
 * <p>The structures are the launchers' real cost. A pad's recipe is cheap and its apron is not;
 * a silo's recipe is cheap and its shaft is eight blocks of digging and twenty-four of reinforced
 * concrete. Pricing a launcher by what you have to build rather than by what you have to craft is
 * what makes a silo read as installation rather than as an item you happen to own.
 */
public final class LauncherStructure {

    /** Clear sky a missile needs above the launcher before it will leave. */
    private static final int CLEARANCE = 5;

    /** How deep a silo shaft runs. */
    public static final int SILO_DEPTH = 8;

    private LauncherStructure() {}

    /** Null when the structure is good; otherwise why it is not. */
    public static String check(Level level, BlockPos pos, LauncherClass launcher) {
        String clearance = checkClearance(level, pos);
        if (clearance != null) return clearance;

        return switch (launcher) {
            case PAD -> checkApron(level, pos);
            case SILO -> checkShaft(level, pos);
            case RAIL -> null;   // a rail launcher carries its own structure
        };
    }

    private static String checkClearance(Level level, BlockPos pos) {
        for (int dy = 1; dy <= CLEARANCE; dy++) {
            if (!level.getBlockState(pos.above(dy)).isAir()) {
                return "blocked: needs " + CLEARANCE + " clear blocks above, "
                        + "obstructed at " + dy;
            }
        }
        return null;
    }

    /** A 3x3 apron of reinforced concrete directly under the pad. */
    private static String checkApron(Level level, BlockPos pos) {
        int missing = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos below = pos.offset(dx, -1, dz);
                if (!level.getBlockState(below).is(MissileProgramBlocks.REINFORCED_CONCRETE)) {
                    missing++;
                }
            }
        }
        return missing == 0 ? null
                : "apron incomplete: " + missing + " of 9 reinforced concrete missing below";
    }

    /**
     * A lined shaft: eight clear blocks straight down, with concrete on all eight sides of each.
     *
     * <p>The descent shaft is the silo, mechanically as well as visually — it is why the silo is a
     * project and the pad is an afternoon.
     */
    private static String checkShaft(Level level, BlockPos pos) {
        for (int depth = 1; depth <= SILO_DEPTH; depth++) {
            BlockPos centre = pos.below(depth);
            if (!level.getBlockState(centre).isAir()) {
                return "shaft blocked at depth " + depth + "; it must be clear for "
                        + SILO_DEPTH + " blocks";
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    BlockPos wall = centre.offset(dx, 0, dz);
                    if (!level.getBlockState(wall).is(MissileProgramBlocks.REINFORCED_CONCRETE)) {
                        return "shaft unlined at depth " + depth
                                + "; all eight sides need reinforced concrete";
                    }
                }
            }
        }
        return null;
    }

    /** Where a missile actually leaves from: the top of the launcher. */
    public static BlockPos muzzle(BlockPos pos) {
        return pos.above(2);
    }
}
