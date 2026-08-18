package dev.lilkuzco.missileprogram.warhead;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lilkuzco.missileprogram.MissileProgram;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * The lingering area-denial zones, persisted.
 *
 * <p>A zone is three numbers and a position, and it expires at an absolute game time rather than
 * counting down. That is the difference between a zone that survives a server restart and one that
 * quietly becomes permanent because nothing was there to decrement it — the acceptance criterion
 * "don't persist forever or crash on world reload" is met by the storage format, not by a tick.
 */
public final class FalloutState extends SavedData {

    /** One zone: where, how wide, and the absolute game time it stops existing. */
    public record Zone(BlockPos centre, double radius, long expiresAt) {
        public static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("centre").forGetter(Zone::centre),
                Codec.DOUBLE.fieldOf("radius").forGetter(Zone::radius),
                Codec.LONG.fieldOf("expires_at").forGetter(Zone::expiresAt)
        ).apply(i, Zone::new));
    }

    private static final Codec<FalloutState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Zone.CODEC.listOf().optionalFieldOf("zones", List.of())
                    .forGetter(state -> List.copyOf(state.zones))
    ).apply(i, FalloutState::new));

    public static final SavedDataType<FalloutState> TYPE = new SavedDataType<>(
            MissileProgram.id("fallout"), FalloutState::new, CODEC, DataFixTypes.LEVEL);

    private final List<Zone> zones = new ArrayList<>();

    public FalloutState() {}

    private FalloutState(List<Zone> zones) {
        this.zones.addAll(zones);
    }

    public static FalloutState of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Zone> zones() {
        return zones;
    }

    public void add(Zone zone) {
        zones.add(zone);
        setDirty();
    }

    /** Drop every zone whose expiry has passed. Returns how many went. */
    public int expire(long gameTime) {
        int before = zones.size();
        zones.removeIf(zone -> gameTime >= zone.expiresAt());
        int removed = before - zones.size();
        if (removed > 0) setDirty();
        return removed;
    }
}
