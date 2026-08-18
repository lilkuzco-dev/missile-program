package dev.lilkuzco.missileprogram.missile;

import dev.lilkuzco.kinetics.ballistics.BallisticSolver;
import dev.lilkuzco.kinetics.constants.Constants;
import dev.lilkuzco.kinetics.env.Environment;
import dev.lilkuzco.kinetics.math.Vec3;
import dev.lilkuzco.kinetics.profile.Profile;
import dev.lilkuzco.missileprogram.warhead.Warhead;

/**
 * How fast, and at what angle, to throw this missile so it lands there.
 *
 * <p><b>This replaced a fudge factor, and the fudge factor is worth remembering.</b> The first
 * version estimated range from the vacuum relation {@code R = v²/g} and multiplied by a measured
 * "drag efficiency" of 0.70. It was accurate at 1,500 blocks (23 off) and useless at 200 (155
 * short), because a single constant cannot describe a drag loss that depends on how much of the
 * flight happens in dense air — and kinetics' atmosphere has a 55 m scale height, so that varies
 * enormously between a low flat shot and a lofted one.
 *
 * <p>Kinetics already integrates the real thing. {@link BallisticSolver#simulate} flies the shot
 * through the same atmosphere, the same drag polar and the same compressibility model the live
 * flight will use, headlessly and in microseconds. So the solver asks it, rather than approximating
 * it: binary-search the launch speed until the simulated shot lands at the range wanted. No fudge
 * factor survives.
 */
public final class FiringSolver {

    /**
     * Launch elevation, and it is 40 degrees for a specific reason rather than a rounded 45.
     *
     * <p>kinetics' {@code guidance.boresight_align_limit_deg} is <b>45</b>. If the angle between
     * the missile's velocity and the line of sight to its target exceeds that during BOOST,
     * {@link dev.lilkuzco.kinetics.phase.FlightDirector} flies a velocity-to-be-gained alignment
     * turn instead of coasting on thrust — correct behaviour for an interceptor launched across a
     * target's bearing, and completely wrong here. A ground target is at a line of sight of about
     * zero, so a 45-degree launch sits exactly on the limit: every shot triggered an alignment
     * turn that thrusted the vertical component back out of the trajectory and flattened the arc
     * the solver had just sized the propellant for.
     *
     * <p>The signature was unmistakable once the constant was found. The launcher with the most
     * thrust to waste on the turn missed by the most: silo shots fell 128 and 280 blocks short
     * while a rail launcher at the same 800 blocks, same 79 m/s burnout, same burnout altitude,
     * landed 8 blocks out.
     *
     * <p>40 degrees stays clear of the limit and costs almost nothing — the vacuum range at 40 is
     * 98.5% of the range at 45.
     */
    public static final double ELEVATION_DEG = 40.0;

    /**
     * Gravity loss is computed, not guessed.
     *
     * <p>A rocket is not a gun: it takes real time to reach its burnout speed, and for every
     * second of that, gravity removes {@code g·sin(elevation)} from the component that matters.
     * The estimate is therefore {@code g · burnTime · sin(elev)}, with burn time taken from
     * kinetics' own stage figures.
     *
     * <p><b>The empirical per-launcher factor this replaced could not have worked.</b> It was
     * calibrated on a light Hornet and was accurate for one — and a Tactical warhead, 260 kg
     * against 40, landed 63 blocks short of a 700-block shot from the same rail launcher. Burn
     * time depends on the fuel load, the fuel load depends on the delta-v, and the delta-v depends
     * on the loss, so the three are solved together below rather than papered over with a
     * constant that only describes one point in that space.
     */
    private static final double GRAVITY_LOSS_FLOOR = 2.0;

    /** The speed a body needs before a ballistic arc is meaningful at all. */
    private static final double MIN_SPEED = 12.0;

    /**
     * How much of the solved range a real rocket actually makes good. Measured.
     *
     * <p>{@link BallisticSolver#simulate} models a gun: full speed at the origin, then coast. A
     * rocket spends its boost accelerating through the densest air there is, and loses range doing
     * it. One factor covers it now that the three boosters sit in the same thrust-to-weight band —
     * before that the silo needed its own number and the whole thing was a per-launcher table.
     *
     * <p>Solve for a longer shot than asked for, by this much, and the real one lands on target.
     */
    private static final double BOOST_EFFICIENCY = 0.88;

    /**
     * Speed the missile leaves the rail with, before the motor does anything.
     *
     * <p>Subtracted from the delta-v the motor is asked for, which is not a detail: leaving it in
     * meant every missile arrived carrying the rail speed on top of its solved speed, and since
     * range goes as v² a 43 m/s solution flown at 55 m/s overshoots by 65%. Pad shots were landing
     * 180-220 blocks long, uniformly, which is exactly the signature of a constant speed error.
     */
    private static final double RAIL_SPEED = 12.0;

    /** A solved shot, or a refusal with the reason attached. */
    public record Solution(
            boolean achievable,
            double launchSpeed,
            double elevationDeg,
            double predictedRange,
            double apexAltitude,
            double timeOfFlight,
            double requiredDeltaV,
            String note) {

        public static Solution outOfRange(double wanted, double reach) {
            return new Solution(false, 0, 0, reach, 0, 0, 0, String.format(
                    "out of range: %.0f blocks wanted, %.0f is the most this combination reaches",
                    wanted, reach));
        }
    }

    private FiringSolver() {}

    /**
     * Solve the shot.
     *
     * @param origin where the missile leaves the launcher
     * @param target where it should land
     */
    public static Solution solve(Environment env, Constants k, Warhead warhead,
                                 LauncherClass launcher, Vec3 origin, Vec3 target) {
        BallisticSolver solver = new BallisticSolver(k);

        // The airframe and burnout mass are all simulate() reads, and neither depends on how much
        // propellant is loaded — so one probe profile answers for every fuel load.
        Profile probe = MissileSpec.probeProfile(warhead, launcher, k);

        Vec3 delta = target.sub(origin);
        Vec3 heading = new Vec3(delta.x(), 0.0, delta.z());
        double asked = heading.length();
        double wanted = asked / BOOST_EFFICIENCY;
        if (asked < 1.0) {
            return new Solution(false, 0, 0, 0, 0, 0, 0,
                    "the aim point is directly overhead; pick somewhere to shoot at");
        }
        heading = heading.normalized();

        // The fastest this combination can ever be thrown, from what a full load buys.
        double maxSpeed = Math.max(MIN_SPEED,
                MissileSpec.maxDeltaV(warhead, launcher, k) - GRAVITY_LOSS_FLOOR);

        BallisticSolver.Shot longest = solver.simulate(probe, env, origin, maxSpeed,
                heading, ELEVATION_DEG, target.y(), Vec3.ZERO);
        if (longest.range() < wanted) {
            return Solution.outOfRange(asked, longest.range() * BOOST_EFFICIENCY);
        }

        // Binary search the launch speed. Range rises monotonically with speed at a fixed
        // elevation, so this converges cleanly in well under thirty steps.
        double low = MIN_SPEED;
        double high = maxSpeed;
        BallisticSolver.Shot best = longest;
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) * 0.5;
            BallisticSolver.Shot shot = solver.simulate(probe, env, origin, mid,
                    heading, ELEVATION_DEG, target.y(), Vec3.ZERO);
            if (shot.range() < wanted) {
                low = mid;
            } else {
                high = mid;
                best = shot;
            }
        }

        double launchSpeed = high;

        // Solve delta-v and gravity loss together. Loading fuel lengthens the burn, a longer burn
        // costs more to gravity, and covering that costs more fuel; three passes is comfortably
        // enough for it to settle at these magnitudes.
        double sinElev = Math.sin(Math.toRadians(ELEVATION_DEG));
        double g = k.d("gravity.g0");
        double requiredDeltaV = Math.max(0.0, launchSpeed - RAIL_SPEED) + GRAVITY_LOSS_FLOOR;
        for (int pass = 0; pass < 3; pass++) {
            Profile candidate = MissileSpec.build("solve", warhead, launcher, false,
                    requiredDeltaV, k);
            double loss = g * MissileSpec.burnSeconds(candidate, k) * sinElev;
            requiredDeltaV = Math.max(0.0, launchSpeed - RAIL_SPEED)
                    + Math.max(GRAVITY_LOSS_FLOOR, loss);
        }

        return new Solution(true, launchSpeed, ELEVATION_DEG, best.range(), best.apexAltitude(),
                best.timeOfFlight(), requiredDeltaV,
                String.format("%.0f m/s at %.0f deg, apex %.0f m, %.1f s to impact",
                        launchSpeed, ELEVATION_DEG, best.apexAltitude(), best.timeOfFlight()));
    }

    /** The initial velocity to spawn with: the solved direction, at a modest rail speed. */
    public static Vec3 railVelocity(Vec3 origin, Vec3 target, Solution solution) {
        Vec3 delta = target.sub(origin);
        Vec3 heading = new Vec3(delta.x(), 0.0, delta.z());
        if (heading.lengthSq() < 1e-12) return new Vec3(0.0, RAIL_SPEED, 0.0);
        heading = heading.normalized();

        double elev = Math.toRadians(solution.elevationDeg());
        // Pointed along the firing solution from the first tick, rather than straight up.
        // Launching vertically and letting guidance perform a 90-degree turn spends most of a
        // short shot's propellant on the turn — which is what made 200-block shots land at 45.
        return heading.scale(RAIL_SPEED * Math.cos(elev))
                .add(Vec3.UP.scale(RAIL_SPEED * Math.sin(elev)));
    }
}
