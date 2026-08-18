package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import net.minecraft.core.HolderLookup;

import java.util.concurrent.CompletableFuture;

/** en_us. Generated so a new item cannot ship with a raw translation key as its name. */
public final class MissileProgramLangProvider extends FabricLanguageProvider {

    public MissileProgramLangProvider(FabricPackOutput output,
                                      CompletableFuture<HolderLookup.Provider> registries) {
        super(output, "en_us", registries);
    }

    @Override
    public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder builder) {
        builder.add("itemGroup.missile_program.main", "Missile Program");
        builder.add("container.missile_program.centrifuge", "Centrifuge");

        builder.add(MissileProgramBlocks.URANIUM_ORE, "Uranium Ore");
        builder.add(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE, "Deepslate Uranium Ore");
        builder.add(MissileProgramBlocks.RAW_URANIUM_BLOCK, "Block of Raw Uranium");
        builder.add(MissileProgramBlocks.URANIUM_BLOCK, "Block of Uranium");
        builder.add(MissileProgramBlocks.CENTRIFUGE, "Centrifuge");

        builder.add(MissileProgramItems.RAW_URANIUM, "Raw Uranium");
        builder.add(MissileProgramItems.URANIUM_INGOT, "Uranium Ingot");
        builder.add(MissileProgramItems.DEPLETED_URANIUM, "Depleted Uranium");
        builder.add(MissileProgramItems.PLUTONIUM_INGOT, "Plutonium Ingot");
        builder.add(MissileProgramItems.MISSILE_CASING, "Missile Casing");
        builder.add(MissileProgramItems.GUIDANCE_COMPUTER, "Guidance Computer");
    }
}
