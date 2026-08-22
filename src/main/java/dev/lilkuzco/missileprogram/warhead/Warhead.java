package dev.lilkuzco.missileprogram.warhead;

import java.util.List;

/**
 * The warhead ladder. Five tiers, every one of them a tuning table and nothing else.
 *
 * <p><b>These numbers are game balance, not physics.</b> They are round, they were chosen because
 * they felt right in a playtest, and they will be changed again the next time one of them feels
 * wrong. There is deliberately no relationship between any figure here and any real-world
 * quantity: nothing in this file is derived from a yield, a mass, or an assembly of any kind.
 * A tier is "how big is the hole, how far does the damage carry, and what does it leave behind",
 * which is the whole of what a player experiences.
 *
 * <p>Contrast with kinetics, which is scrupulously real and audits every constant against its
 * published value. That difference is the point: kinetics decides whether a thing flies, and it
 * should be honest about air and gravity. This file decides how much fun a thing is when it lands,
 * and it should be honest about being tuned.
 *
 * <p><b>The one anchor is vanilla TNT.</b> Ruled 2026-08-22: the lowest tier is ten times the
 * damage of a TNT block, and the ladder climbs from there. A TNT block (explosion power 4) does
 * 57 half-hearts at the centre — {@code (1 + 1) / 2 * 7 * (2 * 4) + 1} in 26.2's
 * {@code ServerExplosion} — falling to zero at 8 blocks, and digs roughly a 4-block crater. So
 * the Hornet does 570 at the centre, and its reach and crater are set past TNT's own so the
 * weakest missile is not a smaller hole than the block it is measured against. Every rung above
 * keeps the ratio it had before the anchor moved (x2, x3.5, x5.5, x8 on the centre figure).
 *
 * @param id              registry path; the item is named for it
 * @param displayTier     what the tooltip calls this rung
 * @param blastRadius     radius in blocks at which damage has fallen to zero
 * @param terrainRadius   radius in blocks within which terrain is destroyed - always smaller than
 *                        the blast radius, so a hit hurts further than it digs. Also the
 *                        full-damage core: everything inside takes the centre figure, with no
 *                        cover, because the cover is about to stop existing
 * @param maxDamage       damage at the centre, in half-hearts, before falloff and armour
 * @param falloffExponent 1.0 is linear falloff; higher concentrates damage toward the centre
 * @param fire            whether the blast leaves fires behind
 * @param denialRadius    radius of the lingering area-denial zone, 0 for none
 * @param denialSeconds   how long that zone lasts before it expires
 * @param heavy           whether this tier needs a silo (see LauncherClass)
 * @param payloadMass     kilograms the missile has to carry, fed straight to kinetics
 */
public record Warhead(
        String id,
        String displayTier,
        double blastRadius,
        double terrainRadius,
        float maxDamage,
        double falloffExponent,
        boolean fire,
        double denialRadius,
        int denialSeconds,
        boolean heavy,
        double payloadMass) {

    // ---- conventional ----------------------------------------------------

    /**
     * The cheap one: ten TNT blocks' worth of damage at the centre, half again their reach and
     * crater.
     *
     * <p>It exists to be spent. A player should fire twenty of these at a hillside because it is
     * funny, and the recipe is priced so that is affordable.
     */
    public static final Warhead HORNET = new Warhead(
            "hornet_warhead", "Conventional I",
            12.0, 6.0, 570.0F, 1.0, false, 0.0, 0, false, 40.0);

    /** The better conventional: a real crater, still no lingering anything. */
    public static final Warhead BREAKER = new Warhead(
            "breaker_warhead", "Conventional II",
            18.0, 10.0, 1140.0F, 1.2, true, 0.0, 0, false, 90.0);

    // ---- heavy -----------------------------------------------------------

    /**
     * The first heavy rung, and the first one that leaves something behind.
     *
     * <p>Its denial zone is small and short — two minutes and eight blocks — because this tier's
     * job is to teach the mechanic, not to win with it.
     */
    public static final Warhead MINI = new Warhead(
            "mini_warhead", "Heavy I — Mini",
            26.0, 16.0, 2000.0F, 1.4, true, 8.0, 120, false, 160.0);

    /** Mid heavy. Silo or rail launcher only; the cheap pad will not take it. */
    public static final Warhead TACTICAL = new Warhead(
            "tactical_warhead", "Heavy II — Tactical",
            40.0, 26.0, 3140.0F, 1.5, true, 18.0, 300, true, 260.0);

    /**
     * Top of the ladder. Silo only, and priced like a programme rather than a craft.
     *
     * <p>The denial zone is the real weapon here: 32 blocks for ten minutes makes the ground
     * itself unusable long after the crater has stopped being interesting, which is what makes
     * this a strategic object rather than simply a bigger explosion.
     */
    public static final Warhead MASS_DESTRUCTION = new Warhead(
            "mass_destruction_warhead", "Heavy III — Mass Destruction",
            60.0, 40.0, 4560.0F, 1.6, true, 32.0, 600, true, 400.0);

    /** Ordered weakest to strongest. The ladder a player climbs. */
    public static final List<Warhead> LADDER =
            List.of(HORNET, BREAKER, MINI, TACTICAL, MASS_DESTRUCTION);

    /** Whether this warhead leaves an area-denial zone at all. */
    public boolean leavesDenialZone() {
        return denialRadius > 0.0 && denialSeconds > 0;
    }

    /**
     * Damage at a given distance, before armour and before line-of-sight.
     *
     * <p>The centre figure holds across the whole crater. Ruled 2026-08-22 after NPCs walked out
     * of Mass Destruction strikes: the hole is where everything is destroyed, and a falloff that
     * had already shed a third of the damage by the crater's edge was the wrong shape for that.
     * Falloff runs from the crater's edge to the blast radius as {@code (1 - d'/R')^exponent},
     * which is zero exactly at the edge rather than asymptotically near it — so the stated blast
     * radius is the honest one. A player who reads "26 blocks" on a tooltip and stands at 27
     * takes nothing, which is the only way a tooltip number is worth printing.
     */
    public float damageAt(double distance) {
        if (distance >= blastRadius) return 0.0F;
        if (distance <= terrainRadius) return maxDamage;
        double span = blastRadius - terrainRadius;
        double falloff = Math.pow(1.0 - (distance - terrainRadius) / span, falloffExponent);
        return (float) (maxDamage * falloff);
    }

    public String translationKey() {
        return "item.missile_program." + id;
    }
}
