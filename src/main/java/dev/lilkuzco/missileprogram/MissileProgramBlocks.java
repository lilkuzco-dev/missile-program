package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.material.CentrifugeBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.util.valueproviders.UniformInt;

import java.util.function.Function;

/** Ore, storage blocks, and the one machine that turns the first into something worth launching. */
public final class MissileProgramBlocks {

    /**
     * Uranium ore. Emits a faint light so a vein reads as <em>wrong</em> in a dark tunnel before
     * you have a lamp on it — the visual language Part 1 asks for, done with a light level rather
     * than only a texture, because a glowing fleck that does not actually glow is a wasted idea.
     */
    public static final Block URANIUM_ORE = register(
            "uranium_ore",
            properties -> new DropExperienceBlock(UniformInt.of(2, 5), properties),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 3.0F)
                    .lightLevel(state -> 4)
                    .sound(SoundType.STONE));

    public static final Block DEEPSLATE_URANIUM_ORE = register(
            "deepslate_uranium_ore",
            properties -> new DropExperienceBlock(UniformInt.of(2, 5), properties),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(4.5F, 3.0F)
                    .lightLevel(state -> 4)
                    .sound(SoundType.DEEPSLATE));

    public static final Block RAW_URANIUM_BLOCK = register(
            "raw_uranium_block", Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F)
                    .lightLevel(state -> 5)
                    .sound(SoundType.STONE));

    public static final Block URANIUM_BLOCK = register(
            "uranium_block", Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F)
                    .lightLevel(state -> 6)
                    .sound(SoundType.METAL));

    /**
     * The processing step. Takes uranium in, takes a long time, gives plutonium and depleted
     * uranium back.
     *
     * <p>Deliberately <b>not</b> wired to any energy system: kinetics' API fences energy as
     * crude_empire's lane, and inventing a second one here would be exactly the "two mods
     * disagreeing" failure that fence exists to prevent. The gate is time and materials.
     */
    public static final Block CENTRIFUGE = register(
            "centrifuge", CentrifugeBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.METAL));

    static void register() {
        // Class-load only.
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
                                  BlockBehaviour.Properties properties) {
        Identifier id = MissileProgram.id(name);
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                factory.apply(properties.setId(blockKey)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties()
                        .useBlockDescriptionPrefix().setId(itemKey)));
        return block;
    }

    private MissileProgramBlocks() {}
}
