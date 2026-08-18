package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.worldgen.MissileProgramWorldgen;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistrySetBuilder;

/**
 * Recipes, loot tables, tags, language and ore worldgen are generated, not hand-written.
 *
 * <p>Models live in the client entrypoint instead — {@code FabricModelProvider} extends a
 * client-only Minecraft class, and this source set cannot see one.
 */
public final class MissileProgramDataGenerator implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        FabricDataGenerator.Pack pack = generator.createPack();

        pack.addProvider(MissileProgramRecipeProvider::new);
        pack.addProvider(MissileProgramLootProvider::new);
        pack.addProvider(MissileProgramTagProvider.BlockTagGen::new);
        pack.addProvider(MissileProgramTagProvider.ItemTagGen::new);
        pack.addProvider(MissileProgramLangProvider::new);
        pack.addProvider(MissileProgramDynamicRegistryProvider::new);
    }

    @Override
    public void buildRegistry(RegistrySetBuilder registryBuilder) {
        registryBuilder.add(Registries.CONFIGURED_FEATURE,
                MissileProgramWorldgenProvider::bootstrapConfiguredFeatures);
        registryBuilder.add(Registries.PLACED_FEATURE,
                MissileProgramWorldgenProvider::bootstrapPlacedFeatures);
    }

    static {
        // Touch the key holder so a refactor that drops the worldgen class is a compile error
        // here rather than a world that silently generates no uranium.
        assert MissileProgramWorldgen.ORE_URANIUM != null;
    }
}
