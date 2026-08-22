package dev.lilkuzco.missileprogram.command;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import java.util.HashMap;
import java.util.Map;

/**
 * Records the damage that reaches each living entity while a {@code damagetest} is running.
 *
 * <p>The test used to read damage back as health lost, which stopped working the day the ladder
 * was re-anchored to ten TNT blocks: vanilla caps {@code MAX_HEALTH} at 1,024, so a subject can
 * hold 512 hearts at most, and every tier above the Hornet now kills it outright. A dead subject
 * reads as exactly its own health whatever the blast did, and the first re-measurement printed
 * the same number at every distance of every tier and called it a falloff. So the amount is
 * captured on the way in instead, through Fabric's {@code ALLOW_DAMAGE} hook, which sees the
 * figure {@code AreaStrike} actually hands to {@code hurtServer} — after exposure, before armour.
 *
 * <p>Armed only for the duration of a test, so a stray hit elsewhere on the server is never
 * mistaken for a reading.
 */
public final class DamageProbe {

    private static final Map<Integer, Float> CAPTURED = new HashMap<>();
    private static volatile boolean armed;

    private DamageProbe() {}

    /** Hook in once at mod init; the listener is inert until {@link #arm()}. */
    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (armed) {
                CAPTURED.merge(entity.getId(), amount, Float::sum);
            }
            return true;
        });
    }

    public static void arm() {
        CAPTURED.clear();
        armed = true;
    }

    /** Stops recording and returns what was captured, keyed by entity id. */
    public static Map<Integer, Float> disarm() {
        armed = false;
        Map<Integer, Float> out = Map.copyOf(CAPTURED);
        CAPTURED.clear();
        return out;
    }
}
