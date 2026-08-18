package dev.lilkuzco.missileprogram.missile;

import dev.lilkuzco.kinetics.constants.Constants;
import dev.lilkuzco.kinetics.profile.Airframe;
import dev.lilkuzco.kinetics.profile.EngineFrame;
import dev.lilkuzco.kinetics.profile.Profile;
import dev.lilkuzco.kinetics.profile.Recovery;
import dev.lilkuzco.kinetics.profile.SeekerSpec;
import dev.lilkuzco.kinetics.profile.Stage;
import dev.lilkuzco.missileprogram.warhead.Warhead;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a body, a warhead and an optional guidance computer into a kinetics {@link Profile}.
 *
 * <p><b>This mod decides what a missile is made of. Kinetics decides what that means.</b> Nothing
 * here computes a range, a speed or a trajectory — it fills in masses, a motor and an airframe,
 * and every question about what the result can actually do is answered by asking kinetics. That is
 * the whole of the arrangement, and it is why the numbers in this file are hardware descriptions
 * rather than outcomes.
 */
public final class MissileSpec {

    // ---- the airframe, shared by every missile in the mod -----------------

    /** Structure that never stages away. The warhead's mass is added on top of this. */
    private static final double AIRFRAME_DRY_MASS = 60.0;

    /** The sustainer. Always present; a booster from the launcher goes underneath it. */
    private static final double SUSTAINER_FUEL = 180.0;
    private static final double SUSTAINER_DRY = 40.0;
    private static final double SUSTAINER_THRUST = 24_000.0;
    private static final double SUSTAINER_ISP_SEA = 235.0;
    private static final double SUSTAINER_ISP_VAC = 260.0;

    private static final double REFERENCE_AREA = 0.09;
    private static final double CD0 = 0.14;
    private static final double WING_AREA = 0.25;
    private static final double ASPECT_RATIO = 2.2;
    private static final double LIFT_SLOPE_PER_DEG = 0.1;
    private static final double G_LIMIT = 20.0;
    private static final double Q_MAX = 150_000.0;
    private static final double NOSE_RADIUS = 0.07;
    private static final double RCS = 0.12;
    private static final double MAX_SLEW_RATE_DEG = 160.0;

    /**
     * Circular error probable, in blocks.
     *
     * <p>The unguided figure is the whole reason to build a guidance computer, and it is large on
     * purpose: 22 blocks means an unguided missile is an area weapon, and hitting a specific
     * building with one is luck. Guided is 2, which is a hit.
     */
    public static final double CEP_UNGUIDED = 22.0;
    public static final double CEP_GUIDED = 2.0;

    private MissileSpec() {}

    /**
     * The seeker a guidance computer fits.
     *
     * <p>STANDARD rather than ADVANCED: augmented PN exists in kinetics for manoeuvring targets,
     * and everything this mod shoots at is a patch of ground. Paying for a head that leads a
     * turning aircraft would be paying for nothing.
     */
    public static SeekerSpec guidedSeeker() {
        return new SeekerSpec(
                SeekerSpec.Quality.STANDARD,
                40.0,       // field of view, deg
                3.5,        // PN gain
                4.0,        // memory track, s
                8.0,        // min range
                500.0,      // max range - the handover to TERMINAL is a quarter of this
                -64.0,      // altitude floor: the bottom of the world
                1.0e6,      // altitude ceiling: no practical limit
                90.0,       // max crossing rate, deg/s
                120.0,      // max flight time, s
                0.6, 0.55); // flare / chaff resistance
    }

    /**
     * What a missile has without a guidance computer.
     *
     * <p><b>Not "no seeker" — a bad one.</b> Both cases fly {@code Mission.GUIDED}, and the whole
     * difference is how early the head can see anything: 500 m against 150 m. The guided missile
     * has a third of a kilometre to correct its aim; this one is committed to whatever arc the
     * boost gave it and only starts correcting in the last second or so, by which point a bad arc
     * cannot be fixed. That is a difference a player can watch, rather than a number in a tooltip.
     *
     * <p>Neither number is large, and that is deliberate too: the trajectory belongs to
     * {@link FiringSolver}, which sized the propellant for a specific arc. A seeker that acquires
     * at launch would have PN steering the whole flight, competing with the arc the fuel was
     * bought for.
     *
     * <p>Kinetics ships {@code kinetics:cheap_missile} as a worked example of exactly this
     * contrast, "included so the difference a good seeker makes is visible rather than asserted".
     */
    public static SeekerSpec cheapSeeker() {
        return new SeekerSpec(
                SeekerSpec.Quality.CHEAP,
                20.0,       // narrow cone
                3.0,        // plain PN; CHEAP gates out augmented PN anyway
                1.5,        // very little memory track
                8.0,
                150.0,      // sees the target only at the very end
                -64.0,
                1.0e6,
                60.0,
                120.0,
                0.2, 0.2);
    }

    /**
     * Propellant needed for a shot of this length, as ideal delta-v.
     *
     * <p><b>A missile is fuelled for its target, not filled to the brim.</b> The first flight test
     * skipped this and it is worth recording why it mattered: a full tank bought 487 m/s, which is
     * a vacuum ballistic range of roughly twenty-four kilometres, and the missile aimed at a point
     * 400 blocks away duly impacted 20,602 blocks downrange. Every symptom pointed at the guidance
     * and none of them were guidance — the missile did exactly what that much energy does.
     *
     * <p>The relation is the vacuum ballistic range at 45 degrees, {@code R = v^2 / g}, inverted.
     * It ignores drag, which is why {@link #DRAG_MARGIN} exists and why that figure was measured
     * rather than derived: kinetics' atmosphere is compressed, so a low flat shot loses far more
     * to drag than the textbook says and a lofted one loses far less.
     */
    /**
     * A profile with no propellant, for asking questions about the airframe.
     *
     * <p>{@link dev.lilkuzco.kinetics.ballistics.BallisticSolver#simulate} reads only the airframe
     * and {@code payloadDryMass}, so the fuel load is irrelevant to it and one probe answers for
     * every shot.
     */
    public static Profile probeProfile(Warhead warhead, LauncherClass launcher, Constants k) {
        return assemble("probe", warhead, launcher, false, 0.0, k);
    }

    /**
     * The fraction of full tanks that buys a given delta-v, found by asking kinetics.
     *
     * <p>Binary search over candidate profiles rather than an inverted Tsiolkovsky, because with
     * a booster and a sustainer the closed form is a two-stage simultaneous equation and this is
     * twenty iterations of arithmetic the library already knows how to do. It also means the
     * answer stays correct if the stage layout changes.
     */
    private static double fuelFractionFor(double targetDeltaV, Warhead warhead,
                                          LauncherClass launcher, Constants k) {
        EngineFrame frame = EngineFrame.of(k);
        if (deltaVAt(1.0, warhead, launcher, k, frame) <= targetDeltaV) return 1.0;

        double low = 0.0;
        double high = 1.0;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) * 0.5;
            if (deltaVAt(mid, warhead, launcher, k, frame) < targetDeltaV) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    private static double deltaVAt(double fraction, Warhead warhead, LauncherClass launcher,
                                   Constants k, EngineFrame frame) {
        return assemble("probe", warhead, launcher, false, fraction, k).idealDeltaVVacuum(frame);
    }

    /**
     * Total powered flight time for a given fuel load, from kinetics' own stage burn times.
     *
     * <p>This is what a gravity-loss estimate needs, and it is the term that makes the estimate
     * generalise: a heavy warhead on the same motor burns for the same time but climbs more
     * slowly, and a big booster under a light warhead burns for a very short one.
     */
    public static double burnSeconds(Profile profile, Constants k) {
        EngineFrame frame = EngineFrame.of(k);
        double total = 0.0;
        for (Stage stage : profile.stages()) {
            total += stage.burnTime(frame);
        }
        return total;
    }

    /** The delta-v a full load buys, which is what sets this launcher's maximum range. */
    public static double maxDeltaV(Warhead warhead, LauncherClass launcher, Constants k) {
        return deltaVAt(1.0, warhead, launcher, k, EngineFrame.of(k));
    }

    /**
     * Build the profile for one missile, fuelled for exactly the delta-v the shot needs.
     *
     * @param bodyId        the kinetics body id; must be unique per shot
     * @param guided        whether a guidance computer is fitted
     * @param requiredDelta the delta-v the firing solution asked for, m/s
     */
    public static Profile build(String bodyId, Warhead warhead, LauncherClass launcher,
                                boolean guided, double requiredDelta, Constants k) {
        double fraction = fuelFractionFor(requiredDelta, warhead, launcher, k);
        return assemble(bodyId, warhead, launcher, guided, fraction, k);
    }

    private static Profile assemble(String bodyId, Warhead warhead, LauncherClass launcher,
                                    boolean guided, double fuelFraction, Constants k) {
        double fraction = Math.clamp(fuelFraction, 0.0, 1.0);
        List<Stage> stages = new ArrayList<>(2);

        // Booster first: kinetics burns stages in list order, so the thing that leaves the pad
        // has to be at index 0.
        LauncherClass.Booster booster = launcher.booster();
        if (booster != null) {
            stages.add(new Stage(booster.engineName(), booster.fuelMass() * fraction,
                    booster.dryMass(), booster.thrustVacuum(),
                    booster.ispSeaLevel(), booster.ispVacuum()));
        }
        stages.add(new Stage("sustainer", SUSTAINER_FUEL * fraction, SUSTAINER_DRY,
                SUSTAINER_THRUST, SUSTAINER_ISP_SEA, SUSTAINER_ISP_VAC));

        Airframe airframe = new Airframe(
                REFERENCE_AREA, WING_AREA, CD0, ASPECT_RATIO,
                k.d("aerodynamics.oswald_efficiency_default"),
                LIFT_SLOPE_PER_DEG,
                k.d("aerodynamics.default_stall_aoa_deg"),
                k.d("aerodynamics.post_stall_aoa_deg"),
                k.d("aerodynamics.post_stall_cl_fraction"),
                G_LIMIT, Q_MAX, NOSE_RADIUS,
                k.d("reentry.overheat_threshold_default"), RCS);

        return new Profile(
                bodyId,
                AIRFRAME_DRY_MASS + warhead.payloadMass(),
                stages,
                airframe,
                Recovery.none(),
                guided ? guidedSeeker() : cheapSeeker(),
                0,
                MAX_SLEW_RATE_DEG,
                guided ? CEP_GUIDED : CEP_UNGUIDED);
    }

    /** All-up mass on the rail for a shot needing this delta-v, kg. What the terminal shows. */
    public static double liftoffMass(Warhead warhead, LauncherClass launcher,
                                     double requiredDelta, Constants k) {
        return build("mass_probe", warhead, launcher, false, requiredDelta, k).wetMass();
    }
}
