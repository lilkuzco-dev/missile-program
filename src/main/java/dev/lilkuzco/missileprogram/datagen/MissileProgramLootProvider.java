package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;

import java.util.concurrent.CompletableFuture;

/** Block drops. Ore drops raw material and respects Fortune; everything else drops itself. */
public final class MissileProgramLootProvider extends FabricBlockLootSubProvider {

    public MissileProgramLootProvider(FabricPackOutput output,
                                      CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    public void generate() {
        add(MissileProgramBlocks.URANIUM_ORE,
                block -> createOreDrop(block, MissileProgramItems.RAW_URANIUM));
        add(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE,
                block -> createOreDrop(block, MissileProgramItems.RAW_URANIUM));

        dropSelf(MissileProgramBlocks.RAW_URANIUM_BLOCK);
        dropSelf(MissileProgramBlocks.URANIUM_BLOCK);
        dropSelf(MissileProgramBlocks.CENTRIFUGE);
        dropSelf(MissileProgramBlocks.REINFORCED_CONCRETE);
        dropSelf(MissileProgramBlocks.LAUNCH_PAD);
        dropSelf(MissileProgramBlocks.MISSILE_SILO);
    }
}
