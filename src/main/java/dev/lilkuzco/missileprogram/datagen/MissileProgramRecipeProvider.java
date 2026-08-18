package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Every recipe in the mod, with one deliberate omission.
 *
 * <p><b>Plutonium has no crafting recipe and never will.</b> It is produced only by the
 * centrifuge, which is a block entity rather than a recipe type, so there is nothing to generate
 * here. That is the point: Part 1 asks for plutonium to be refined rather than dug up or
 * assembled on a bench, and the cleanest way to guarantee that is for no bench to know how.
 */
public final class MissileProgramRecipeProvider extends FabricRecipeProvider {

    public MissileProgramRecipeProvider(FabricPackOutput output,
                                        CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    public String getName() {
        return "Missile Program Recipes";
    }

    @Override
    protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries,
                                                  RecipeOutput output) {
        return new RecipeProvider(registries, output) {
            @Override
            public void buildRecipes() {
                // ---- the uranium line ------------------------------------

                List<ItemLike> rawUranium = List.of(MissileProgramItems.RAW_URANIUM);
                oreSmelting(rawUranium, RecipeCategory.MISC, CookingBookCategory.BLOCKS,
                        MissileProgramItems.URANIUM_INGOT, 1.0F, 200, "uranium_ingot");
                oreBlasting(rawUranium, RecipeCategory.MISC, CookingBookCategory.BLOCKS,
                        MissileProgramItems.URANIUM_INGOT, 1.0F, 100, "uranium_ingot");

                threeByThreePacker(RecipeCategory.BUILDING_BLOCKS,
                        MissileProgramBlocks.RAW_URANIUM_BLOCK, MissileProgramItems.RAW_URANIUM);
                threeByThreePacker(RecipeCategory.BUILDING_BLOCKS,
                        MissileProgramBlocks.URANIUM_BLOCK, MissileProgramItems.URANIUM_INGOT);

                shapeless(RecipeCategory.MISC, MissileProgramItems.RAW_URANIUM, 9)
                        .requires(MissileProgramBlocks.RAW_URANIUM_BLOCK)
                        .unlockedBy("has_block", has(MissileProgramBlocks.RAW_URANIUM_BLOCK))
                        .save(output, key("raw_uranium_from_block"));

                shapeless(RecipeCategory.MISC, MissileProgramItems.URANIUM_INGOT, 9)
                        .requires(MissileProgramBlocks.URANIUM_BLOCK)
                        .unlockedBy("has_block", has(MissileProgramBlocks.URANIUM_BLOCK))
                        .save(output, key("uranium_ingot_from_block"));

                // ---- the machine -----------------------------------------

                // Mid-game on purpose: iron, a furnace to build on, and a redstone block. It
                // should land shortly after a player has a working mine, not before.
                shaped(RecipeCategory.MISC, MissileProgramBlocks.CENTRIFUGE)
                        .define('I', Items.IRON_INGOT)
                        .define('F', Items.BLAST_FURNACE)
                        .define('R', Items.REDSTONE_BLOCK)
                        .pattern("III")
                        .pattern("IFI")
                        .pattern("IRI")
                        .unlockedBy("has_uranium", has(MissileProgramItems.RAW_URANIUM))
                        .save(output);

                // ---- missile hardware ------------------------------------

                // Cheap, and meant to be. A casing is a tube; the cost of a missile should sit in
                // what goes inside it, so the conventional tier stays genuinely high-volume.
                shaped(RecipeCategory.MISC, MissileProgramItems.MISSILE_CASING, 2)
                        .define('I', Items.IRON_INGOT)
                        .pattern("I I")
                        .pattern("I I")
                        .pattern("III")
                        .unlockedBy("has_iron", has(Items.IRON_INGOT))
                        .save(output);

                // Guidance is the one component that changes how a missile flies rather than how
                // hard it lands, so it is priced against a different resource line entirely.
                shaped(RecipeCategory.MISC, MissileProgramItems.GUIDANCE_COMPUTER)
                        .define('C', Items.COPPER_INGOT)
                        .define('R', Items.REDSTONE)
                        .define('A', Items.AMETHYST_SHARD)
                        .define('E', Items.ENDER_EYE)
                        .pattern("CRC")
                        .pattern("RAR")
                        .pattern("CEC")
                        .unlockedBy("has_ender_eye", has(Items.ENDER_EYE))
                        .save(output);
            }

            private net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>>
                    key(String path) {
                return net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.RECIPE,
                        dev.lilkuzco.missileprogram.MissileProgram.id(path));
            }
        };
    }
}
