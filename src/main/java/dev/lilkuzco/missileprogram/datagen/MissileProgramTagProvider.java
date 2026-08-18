package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.CompletableFuture;

/**
 * Tags.
 *
 * <p>The {@code #c:} convention tags matter more than they look: they are how a mod this one has
 * never heard of can smelt, quarry or transmute uranium without either side writing an
 * integration. Namespacing the <em>items</em> keeps registries from colliding; publishing the
 * <em>tags</em> keeps that isolation from turning into a walled garden.
 */
public final class MissileProgramTagProvider {

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path));
    }

    private static ResourceKey<Block> keyOf(Block block) {
        return BuiltInRegistries.BLOCK.getResourceKey(block).orElseThrow();
    }

    private static ResourceKey<Item> keyOf(Item item) {
        return BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow();
    }

    /** Block tags: what breaks it, and what the wider ecosystem should call it. */
    public static final class BlockTagGen extends FabricTagsProvider.BlockTagsProvider {

        public BlockTagGen(FabricPackOutput output,
                           CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            builder(BlockTags.MINEABLE_WITH_PICKAXE)
                    .add(keyOf(MissileProgramBlocks.URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.RAW_URANIUM_BLOCK))
                    .add(keyOf(MissileProgramBlocks.URANIUM_BLOCK))
                    .add(keyOf(MissileProgramBlocks.CENTRIFUGE))
                    .add(keyOf(MissileProgramBlocks.REINFORCED_CONCRETE))
                    .add(keyOf(MissileProgramBlocks.LAUNCH_PAD))
                    .add(keyOf(MissileProgramBlocks.MISSILE_SILO));

            // Iron-tier to break. Uranium is a mid-game material, not a starting one.
            builder(BlockTags.NEEDS_IRON_TOOL)
                    .add(keyOf(MissileProgramBlocks.URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.RAW_URANIUM_BLOCK))
                    .add(keyOf(MissileProgramBlocks.URANIUM_BLOCK));

            builder(blockTag("ores"))
                    .add(keyOf(MissileProgramBlocks.URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE));
            builder(blockTag("ores/uranium"))
                    .add(keyOf(MissileProgramBlocks.URANIUM_ORE))
                    .add(keyOf(MissileProgramBlocks.DEEPSLATE_URANIUM_ORE));
            builder(blockTag("storage_blocks"))
                    .add(keyOf(MissileProgramBlocks.RAW_URANIUM_BLOCK))
                    .add(keyOf(MissileProgramBlocks.URANIUM_BLOCK));
        }
    }

    /** Item tags: the conventional names other mods look up. */
    public static final class ItemTagGen extends FabricTagsProvider.ItemTagsProvider {

        public ItemTagGen(FabricPackOutput output,
                          CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            builder(itemTag("ingots"))
                    .add(keyOf(MissileProgramItems.URANIUM_INGOT))
                    .add(keyOf(MissileProgramItems.PLUTONIUM_INGOT))
                    .add(keyOf(MissileProgramItems.DEPLETED_URANIUM));
            builder(itemTag("ingots/uranium"))
                    .add(keyOf(MissileProgramItems.URANIUM_INGOT));
            builder(itemTag("ingots/plutonium"))
                    .add(keyOf(MissileProgramItems.PLUTONIUM_INGOT));
            builder(itemTag("raw_materials"))
                    .add(keyOf(MissileProgramItems.RAW_URANIUM));
            builder(itemTag("raw_materials/uranium"))
                    .add(keyOf(MissileProgramItems.RAW_URANIUM));
        }
    }

    private MissileProgramTagProvider() {}
}
