package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.missile.MissileEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Entity types.
 *
 * <p><b>Every type registered here must have a renderer registered on the client.</b>
 * {@code EntityRenderDispatcher} returns null for an unregistered type and the render thread
 * dereferences it, so the failure mode is a hard client crash the moment one is spawned — with a
 * perfectly clean server log. Cosmos shipped exactly that in 0.1.0-A.
 */
public final class MissileProgramEntities {

    public static final EntityType<MissileEntity> MISSILE = register("missile",
            EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F)
                    // Seen from a long way off against the sky; the default 80 blocks loses it.
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune());

    /** The mobile launcher. A container minecart that happens to fire ballistic missiles. */
    public static final EntityType<dev.lilkuzco.missileprogram.launcher.RailLauncherEntity>
            RAIL_LAUNCHER = register("rail_launcher",
                    EntityType.Builder.<dev.lilkuzco.missileprogram.launcher.RailLauncherEntity>of(
                                    dev.lilkuzco.missileprogram.launcher.RailLauncherEntity::new,
                                    MobCategory.MISC)
                            .sized(0.98F, 0.9F)
                            .clientTrackingRange(8));

    static void register() {
        // Class-load only.
    }

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(
            String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key =
                ResourceKey.create(Registries.ENTITY_TYPE, MissileProgram.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    private MissileProgramEntities() {}
}
