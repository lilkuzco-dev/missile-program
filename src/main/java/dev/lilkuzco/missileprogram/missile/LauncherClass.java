package dev.lilkuzco.missileprogram.missile;

import dev.lilkuzco.missileprogram.warhead.Warhead;

/**
 * What a launcher can put in the air, and how hard.
 *
 * <p><b>Range is bought with a booster stage, not with a number.</b> The obvious way to make a
 * silo out-range a launch pad is to write a bigger range on the silo; this instead gives the silo
 * a bigger first stage and lets kinetics work out what that buys. The consequence is a progression
 * nobody had to balance: a Tsiolkovsky logarithm means the same booster buys much less range under
 * a 400 kg warhead than under a 40 kg one, so the top warhead is naturally short-legged and wants
 * to be based near what it is for.
 *
 * <p>The tier cap is the one thing that <em>is</em> a rule rather than physics, because "your
 * mass-destruction warhead technically fits on the cheap pad but flies 200 blocks" is a worse
 * player experience than being told no.
 */
public enum LauncherClass {

    /** Above-ground, cheap, quick to build. Conventional and the smallest heavy rung. */
    PAD("launch_pad", null, false, 1.00),

    /**
     * The rail launcher. A booster it can carry, and the flexibility of being able to leave.
     *
     * <p>Capped below the top tier deliberately: a mobile mass-destruction launcher is a thing
     * with no counterplay, and the trade this launcher is meant to offer is reach for position,
     * not reach for everything.
     */
    RAIL("rail_launcher", new Booster("rail_booster", 120.0, 30.0, 30_000.0, 230.0, 250.0),
            false, 1.02),

    /** The silo. The whole ladder, the biggest booster, and the only guidance upgrade slot. */
    SILO("silo", new Booster("silo_booster", 340.0, 70.0, 60_000.0, 230.0, 255.0), true, 1.105);

    /** For the block codec: launcher blocks differ only by which of these they are. */
    public static final com.mojang.serialization.Codec<LauncherClass> CODEC =
            com.mojang.serialization.Codec.STRING.xmap(
                    name -> valueOf(name.toUpperCase(java.util.Locale.ROOT)),
                    value -> value.name().toLowerCase(java.util.Locale.ROOT));

    /** A first stage bolted under the standard airframe. Sheds at burnout like any stage. */
    public record Booster(String engineName, double fuelMass, double dryMass,
                          double thrustVacuum, double ispSeaLevel, double ispVacuum) {}

    private final String id;
    private final Booster booster;
    private final boolean acceptsTopTier;
    private final double speedCorrection;

    LauncherClass(String id, Booster booster, boolean acceptsTopTier, double speedCorrection) {
        this.id = id;
        this.booster = booster;
        this.acceptsTopTier = acceptsTopTier;
        this.speedCorrection = speedCorrection;
    }

    public String id() { return id; }

    public Booster booster() { return booster; }

    /**
     * Empirical multiplier on the solved launch speed. Measured, and labelled as measured.
     *
     * <p>{@link dev.lilkuzco.missileprogram.missile.FiringSolver} solves the arc as a gun shot:
     * full speed at the origin, then coast. A rocket instead accelerates over a real interval, and
     * gravity bends the velocity vector toward the horizontal for as long as that takes. How much
     * it bends depends on thrust-to-weight — so a launcher with a big booster burns out steeper
     * than the solver assumed and falls short, and one with a small booster does not.
     *
     * <p>The effect is invisible in the burnout numbers, which is what made it awkward to find:
     * a silo and a rail launcher firing at the same 800 blocks both burned out at 79 m/s and 35 m
     * altitude, and landed 123 blocks apart. Only the flight-path angle differed.
     *
     * <p>Measured across the band: the silo lands at 0.82 and 0.81 of the range asked for, which
     * is a speed factor of 1.105 (range goes as v²); the rail launcher at 0.97, and the bare pad
     * at 1.00. Re-measure these if the boosters are ever re-sized.
     */
    public double speedCorrection() { return speedCorrection; }

    /** Whether this launcher will accept a given warhead at all. */
    public boolean accepts(Warhead warhead) {
        if (warhead == Warhead.MASS_DESTRUCTION) return acceptsTopTier;
        if (warhead.heavy()) return this != PAD;
        return true;
    }

    /** Why it will not, for the terminal to print. Null when it will. */
    public String refusalFor(Warhead warhead) {
        if (accepts(warhead)) return null;
        if (warhead == Warhead.MASS_DESTRUCTION) {
            return "a " + warhead.displayTier() + " warhead can only be fired from a silo";
        }
        return "a " + warhead.displayTier() + " warhead needs a silo or a rail launcher";
    }
}
