package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The three things a launcher needs to be, whether it is a block or a vehicle.
 *
 * <p>Extracted the moment the rail launcher arrived. The alternative was a second copy of the
 * arm/evaluate/fire logic living in an entity, and a second copy is how a tier gate ends up
 * enforced in one place and not the other.
 */
public interface LauncherHost {

    LauncherClass launcherClass();

    Level hostLevel();

    /** Where the missile leaves from. */
    Vec3 muzzle();

    /** Block position for structure checks; a vehicle has none to check. */
    BlockPos structurePos();

    ItemStack slot(int index);

    void consume(int index, int count);

    BlockPos aimPoint();
}
