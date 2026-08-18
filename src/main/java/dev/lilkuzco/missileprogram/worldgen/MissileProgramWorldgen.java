package dev.lilkuzco.missileprogram.worldgen;

import dev.lilkuzco.missileprogram.MissileProgram;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Uranium ore generation.
 *
 * <p>Deliberately deep and thin. The heavy warhead tier is meant to read as an industrial
 * programme rather than an afternoon's mining, and the honest way to price that is scarcity at the
 * bottom of the chain rather than an arbitrarily fussy recipe at the top. A player who wants a
 * mass-destruction warhead is going to spend real time underground for it.
 *
 * <p>The features are datagen'd; only the <em>placement into biomes</em> lives here, because
 * Fabric's biome modification is a code API with no data equivalent.
 */
public final class MissileProgramWorldgen {

    public static final ResourceKey<ConfiguredFeature<?, ?>> ORE_URANIUM =
            ResourceKey.create(Registries.CONFIGURED_FEATURE, MissileProgram.id("ore_uranium"));

    public static final ResourceKey<PlacedFeature> ORE_URANIUM_PLACED =
            ResourceKey.create(Registries.PLACED_FEATURE, MissileProgram.id("ore_uranium"));

    public static final ResourceKey<PlacedFeature> ORE_URANIUM_DEEP_PLACED =
            ResourceKey.create(Registries.PLACED_FEATURE, MissileProgram.id("ore_uranium_deep"));

    public static void register() {
        // Two batches, the same shape vanilla uses for its own deep ores: a thin scatter through
        // the ordinary mining range, and a richer one right at the bottom of the world. The lower
        // batch is what makes deepslate-level mining worth doing rather than incidental.
        BiomeModifications.addFeature(
                BiomeSelectors.foundInOverworld(),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                ORE_URANIUM_PLACED);
        BiomeModifications.addFeature(
                BiomeSelectors.foundInOverworld(),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                ORE_URANIUM_DEEP_PLACED);
    }

    private MissileProgramWorldgen() {}
}
