package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.worldgen.MissileProgramWorldgen;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.tags.BlockTags;

import java.util.List;

/** Bootstraps the ore feature and its two placements. */
public final class MissileProgramWorldgenProvider {

    /** Vein size. Small: four blocks of ore is a find, not a payday. */
    private static final int VEIN_SIZE = 3;

    public static void bootstrapConfiguredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        RuleTest stone = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
        RuleTest deepslate = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);

        List<OreConfiguration.TargetBlockState> targets = List.of(
                OreConfiguration.target(stone,
                        MissileProgramBlocks.URANIUM_ORE.defaultBlockState()),
                OreConfiguration.target(deepslate,
                        MissileProgramBlocks.DEEPSLATE_URANIUM_ORE.defaultBlockState()));

        context.register(MissileProgramWorldgen.ORE_URANIUM,
                new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(targets, VEIN_SIZE)));
    }

    public static void bootstrapPlacedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> features =
                context.lookup(Registries.CONFIGURED_FEATURE);
        var ore = features.getOrThrow(MissileProgramWorldgen.ORE_URANIUM);

        // The thin batch: present through the ordinary mining band, rare enough that finding a
        // vein above deepslate is genuinely unusual. Measured at ~0.1 blocks per chunk.
        context.register(MissileProgramWorldgen.ORE_URANIUM_PLACED,
                new PlacedFeature(ore, orePlacement(
                        CountPlacement.of(1),
                        HeightRangePlacement.triangle(
                                VerticalAnchor.absolute(-64), VerticalAnchor.absolute(16)))));

        // The deep batch: the reason to dig to the bottom of the world rather than stop at -20.
        context.register(MissileProgramWorldgen.ORE_URANIUM_DEEP_PLACED,
                new PlacedFeature(ore, orePlacement(
                        CountPlacement.of(2),
                        HeightRangePlacement.uniform(
                                VerticalAnchor.absolute(-64), VerticalAnchor.absolute(-32)))));
    }

    private static List<PlacementModifier> orePlacement(PlacementModifier count,
                                                        PlacementModifier height) {
        return List.of(count, InSquarePlacement.spread(), height,
                net.minecraft.world.level.levelgen.placement.BiomeFilter.biome());
    }

    private MissileProgramWorldgenProvider() {}
}
