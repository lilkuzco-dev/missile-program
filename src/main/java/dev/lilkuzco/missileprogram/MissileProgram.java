package dev.lilkuzco.missileprogram;

import dev.lilkuzco.kinetics.constants.Constants;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Missile Program: refined materials, tiered warheads, and three ways to put one somewhere else.
 *
 * <p><b>This mod contains no physics.</b> Every metre of a missile's flight is integrated by
 * kinetics, which owns gravity, atmosphere, drag, the flight-phase state machine and the guidance
 * chain. This mod decides what a missile is made of, what it costs, what it looks like, and
 * — critically — <em>what happens at the far end</em>, because kinetics structurally cannot
 * (invariant I10: no kinetic event carries a damage field). Any motion need not covered by the
 * kinetics API is a proposed addition to kinetics, never local maths here.
 *
 * <p><b>Sub-orbital by construction.</b> Orbital weapons are sealed by ruling in
 * {@code aerospace/lilkuzco_cosmos/ORBITAL-ARMS.md} — no platform, no impactor, not even the
 * event contract. Nothing here uses {@code Mission.LAUNCH} or touches the orbital registry, and
 * the tallest profile in the ladder apogees below the Karman line on purpose. A missile in this
 * mod goes up and comes down; it never stays up.
 */
public final class MissileProgram implements ModInitializer {

    public static final String MOD_ID = "missile_program";
    public static final Logger LOG = LoggerFactory.getLogger("missile-program");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        requireKineticsConstants();

        MissileProgramBlocks.register();
        MissileProgramItems.register();
        MissileProgramBlockEntities.register();
        MissileProgramEntities.register();
        MissileProgramMenus.register();
        MissileProgramTab.register();
        dev.lilkuzco.missileprogram.worldgen.MissileProgramWorldgen.register();
        dev.lilkuzco.missileprogram.command.MissileProgramCommands.register();
        dev.lilkuzco.missileprogram.command.DamageProbe.register();
        dev.lilkuzco.missileprogram.warhead.BlastQueue.register();
        dev.lilkuzco.missileprogram.warhead.FalloutManager.register();
        dev.lilkuzco.missileprogram.missile.LaunchTracker.register();

        LOG.info("missile_program scaffolded against kinetics (g0={} m/s^2, Karman={} m)",
                Constants.get().d("gravity.g0"),
                Constants.get().d("atmosphere.karman_altitude_game"));
    }

    /**
     * Refuse to start against a kinetics that is missing constants this mod reads.
     *
     * <p>Copied deliberately from cosmos, which learned it the expensive way: a version predicate
     * cannot catch a version that changed underneath it. {@code kinetics >=0.1.4} is satisfied by
     * any artifact calling itself 0.1.4, including one built before a constant this mod needs was
     * added. Naming the constants turns that into a loud failure at load instead of a
     * ConstantsException thrown mid-flight the first time somebody fires.
     */
    private static void requireKineticsConstants() {
        Constants constants = Constants.get();
        List<String> missing = new ArrayList<>();
        for (String path : REQUIRED_CONSTANTS) {
            try {
                constants.d(path);
            } catch (RuntimeException e) {
                missing.add(path);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "the loaded kinetics is missing constants missile_program reads: " + missing
                    + ". Refusing to start: a flight resolved against a missing constant is a "
                    + "crash mid-launch rather than a refusal at load.");
        }
    }

    private static final List<String> REQUIRED_CONSTANTS = List.of(
            "world.tick_seconds",
            "gravity.g0",
            "atmosphere.karman_altitude_game",
            "dispersion.cep_to_sigma",
            "guidance.terminal_phase_range_fraction",
            "guidance.proximity_fuse_radius_default");
}
