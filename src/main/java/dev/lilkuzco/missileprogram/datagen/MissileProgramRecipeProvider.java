package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.warhead.Warhead;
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

                // ---- warheads --------------------------------------------
                //
                // The heavy rungs each CONSUME the rung below them. That is what makes the ladder
                // a programme rather than three parallel recipes: a Mass Destruction warhead
                // contains a Tactical, which contains a Mini, so its true cost is the whole chain
                // and its true gate is centrifuge time. See MISSILE_PROGRAM.md for the totals.

                shaped(RecipeCategory.COMBAT, warhead(Warhead.HORNET))
                        .define('G', Items.GUNPOWDER)
                        .define('S', Items.SAND)
                        .define('I', Items.IRON_INGOT)
                        .define('C', MissileProgramItems.MISSILE_CASING)
                        .pattern(" G ")
                        .pattern("GCG")
                        .pattern("SIS")
                        .unlockedBy("has_casing", has(MissileProgramItems.MISSILE_CASING))
                        .save(output);

                shaped(RecipeCategory.COMBAT, warhead(Warhead.BREAKER))
                        .define('T', Items.TNT)
                        .define('G', Items.GUNPOWDER)
                        .define('D', MissileProgramItems.DEPLETED_URANIUM)
                        .define('C', MissileProgramItems.MISSILE_CASING)
                        .pattern("GTG")
                        .pattern("TCT")
                        .pattern("DGD")
                        .unlockedBy("has_depleted", has(MissileProgramItems.DEPLETED_URANIUM))
                        .save(output);

                shaped(RecipeCategory.COMBAT, warhead(Warhead.MINI))
                        .define('U', MissileProgramItems.URANIUM_INGOT)
                        .define('D', MissileProgramItems.DEPLETED_URANIUM)
                        .define('C', MissileProgramItems.MISSILE_CASING)
                        .pattern("DUD")
                        .pattern("UCU")
                        .pattern("DUD")
                        .unlockedBy("has_uranium_ingot", has(MissileProgramItems.URANIUM_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, warhead(Warhead.TACTICAL))
                        .define('P', MissileProgramItems.PLUTONIUM_INGOT)
                        .define('U', MissileProgramItems.URANIUM_INGOT)
                        .define('M', warhead(Warhead.MINI))
                        .pattern("UPU")
                        .pattern("PMP")
                        .pattern("UPU")
                        .unlockedBy("has_plutonium", has(MissileProgramItems.PLUTONIUM_INGOT))
                        .save(output);

                shaped(RecipeCategory.COMBAT, warhead(Warhead.MASS_DESTRUCTION))
                        .define('P', MissileProgramItems.PLUTONIUM_INGOT)
                        .define('U', MissileProgramItems.URANIUM_INGOT)
                        .define('T', warhead(Warhead.TACTICAL))
                        .pattern("PUP")
                        .pattern("UTU")
                        .pattern("PUP")
                        .unlockedBy("has_plutonium", has(MissileProgramItems.PLUTONIUM_INGOT))
                        .save(output);

                // ---- launch infrastructure -------------------------------

                shaped(RecipeCategory.MISC, MissileProgramItems.MISSILE_BODY)
                        .define('C', MissileProgramItems.MISSILE_CASING)
                        .define('I', Items.IRON_INGOT)
                        .define('G', Items.GUNPOWDER)
                        .pattern(" C ")
                        .pattern("IGI")
                        .pattern("IGI")
                        .unlockedBy("has_casing", has(MissileProgramItems.MISSILE_CASING))
                        .save(output);

                shaped(RecipeCategory.BUILDING_BLOCKS,
                                MissileProgramBlocks.REINFORCED_CONCRETE, 8)
                        .define('S', Items.STONE)
                        .define('I', Items.IRON_INGOT)
                        .define('G', Items.GRAVEL)
                        .pattern("SIS")
                        .pattern("IGI")
                        .pattern("SIS")
                        .unlockedBy("has_iron", has(Items.IRON_INGOT))
                        .save(output);

                // The pad's recipe is cheap on purpose. Its real cost is the 3x3 apron of
                // reinforced concrete it refuses to fire without.
                shaped(RecipeCategory.MISC, MissileProgramBlocks.LAUNCH_PAD)
                        .define('R', MissileProgramBlocks.REINFORCED_CONCRETE)
                        .define('I', Items.IRON_INGOT)
                        .define('D', Items.REDSTONE)
                        .pattern("IDI")
                        .pattern("RRR")
                        .pattern("RRR")
                        .unlockedBy("has_concrete", has(MissileProgramBlocks.REINFORCED_CONCRETE))
                        .save(output);

                // Likewise the silo: the recipe is a control head, the cost is an eight-block
                // lined shaft underneath it.
                shaped(RecipeCategory.MISC, MissileProgramBlocks.MISSILE_SILO)
                        .define('R', MissileProgramBlocks.REINFORCED_CONCRETE)
                        .define('O', Items.OBSERVER)
                        .define('D', Items.REDSTONE_BLOCK)
                        .define('U', MissileProgramItems.DEPLETED_URANIUM)
                        .pattern("UOU")
                        .pattern("RDR")
                        .pattern("RRR")
                        .unlockedBy("has_depleted", has(MissileProgramItems.DEPLETED_URANIUM))
                        .save(output);


                // The mobile launcher. A minecart, a launch rail, and the electronics to aim it.
                shaped(RecipeCategory.MISC, MissileProgramItems.RAIL_LAUNCHER)
                        .define('M', Items.MINECART)
                        .define('R', MissileProgramBlocks.REINFORCED_CONCRETE)
                        .define('I', Items.IRON_INGOT)
                        .define('D', Items.REDSTONE)
                        .pattern("IDI")
                        .pattern("IRI")
                        .pattern(" M ")
                        .unlockedBy("has_minecart", has(Items.MINECART))
                        .save(output);
            }

            private net.minecraft.world.item.Item warhead(Warhead tier) {
                return MissileProgramItems.itemFor(tier);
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
