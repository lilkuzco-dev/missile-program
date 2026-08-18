package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgram;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.missile.LaunchTracker;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import dev.lilkuzco.missileprogram.warhead.Warhead;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Everything a launcher does, independent of whether it is bolted down.
 *
 * <p>Both the ground launchers and the rail launcher run this. That is the point: the tier gate,
 * the structure requirement and the launch itself are decided once, so a mobile launcher cannot
 * quietly acquire the ability to fire something a silo would have refused.
 */
public final class LauncherCore {

    /** Slot indices, shared by every launcher. */
    public static final int SLOT_BODY = 0;
    public static final int SLOT_WARHEAD = 1;
    public static final int SLOT_GUIDANCE = 2;
    public static final int SLOT_COUNT = 3;

    private LauncherCore() {}

    /** Whether a guidance computer is fitted AND this launcher can use one. */
    public static boolean guided(LauncherHost host) {
        return host.launcherClass().acceptsGuidance()
                && host.slot(SLOT_GUIDANCE).is(MissileProgramItems.GUIDANCE_COMPUTER);
    }

    public static Warhead warhead(LauncherHost host) {
        return MissileProgramItems.warheadOf(host.slot(SLOT_WARHEAD));
    }

    public static boolean hasBody(LauncherHost host) {
        return host.slot(SLOT_BODY).is(MissileProgramItems.MISSILE_BODY);
    }

    /** Why this launcher will not fire, or null when it will. */
    public static String evaluate(LauncherHost host) {
        if (!hasBody(host)) return "no missile body loaded";

        Warhead warhead = warhead(host);
        if (warhead == null) return "no warhead socketed";

        LauncherClass launcher = host.launcherClass();
        String refusal = launcher.refusalFor(warhead);
        if (refusal != null) return refusal;

        if (host.aimPoint() == null) return "no target set";

        BlockPos structure = host.structurePos();
        if (structure != null) {
            String bad = LauncherStructure.check(host.hostLevel(), structure, launcher);
            if (bad != null) return bad;
        }
        return null;
    }

    /** Fire. Returns null on success, or the reason it did not. */
    public static String fire(LauncherHost host, ServerLevel level) {
        String why = evaluate(host);
        if (why != null) {
            MissileProgram.LOG.info("launch aborted at T-0: {}", why);
            return why;
        }

        Warhead warhead = warhead(host);
        Vec3 muzzle = host.muzzle();
        BlockPos aim = host.aimPoint();

        LaunchTracker.Result result = LaunchTracker.launch(level,
                new dev.lilkuzco.kinetics.math.Vec3(muzzle.x, muzzle.y, muzzle.z),
                new dev.lilkuzco.kinetics.math.Vec3(aim.getX() + 0.5, aim.getY(),
                        aim.getZ() + 0.5),
                warhead, host.launcherClass(), guided(host));

        if (!result.launched()) {
            MissileProgram.LOG.info("launch refused: {}", result.detail());
            return result.detail();
        }

        // The round is consumed; the guidance computer is not. It is the launcher's fit rather
        // than the round's, which is what makes it worth fitting to something you keep.
        host.consume(SLOT_BODY, 1);
        host.consume(SLOT_WARHEAD, 1);

        level.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                net.minecraft.sounds.SoundSource.BLOCKS, 3.0F, 1.6F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                muzzle.x, muzzle.y, muzzle.z, 150, 0.6, 0.3, 0.6, 0.08);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                muzzle.x, muzzle.y, muzzle.z, 60, 0.4, 0.2, 0.4, 0.12);
        return null;
    }
}
