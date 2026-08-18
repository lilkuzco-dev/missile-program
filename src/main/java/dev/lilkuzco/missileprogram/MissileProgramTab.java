package dev.lilkuzco.missileprogram;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import dev.lilkuzco.missileprogram.warhead.Warhead;

import java.util.ArrayList;
import java.util.List;

/**
 * The Missile Program creative tab.
 *
 * <p>{@link #contents()} is the single source of truth for "everything this mod adds that a player
 * can hold", borrowed from crude_empire: {@code /missileprogram content} audits the item registry
 * against this list, so an item registered but forgotten here — or listed here but never
 * registered — is a reported failure rather than something noticed months later by a player who
 * went looking for it in creative.
 */
public final class MissileProgramTab {

    public static final ResourceKey<CreativeModeTab> KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, MissileProgram.id("main"));

    /** Ordered as the progression reads: dig it, refine it, arm it, launch it. */
    public static List<Item> contents() {
        List<Item> out = new ArrayList<>(materials());
        for (Warhead warhead : Warhead.LADDER) {
            out.add(MissileProgramItems.itemFor(warhead));
        }
        return List.copyOf(out);
    }

    private static List<Item> materials() {
        return List.of(
                MissileProgramBlocks.URANIUM_ORE.asItem(),
                MissileProgramBlocks.DEEPSLATE_URANIUM_ORE.asItem(),
                MissileProgramItems.RAW_URANIUM,
                MissileProgramBlocks.RAW_URANIUM_BLOCK.asItem(),
                MissileProgramItems.URANIUM_INGOT,
                MissileProgramBlocks.URANIUM_BLOCK.asItem(),
                MissileProgramBlocks.CENTRIFUGE.asItem(),
                MissileProgramItems.PLUTONIUM_INGOT,
                MissileProgramItems.DEPLETED_URANIUM,
                MissileProgramItems.MISSILE_CASING,
                MissileProgramItems.MISSILE_BODY,
                MissileProgramItems.GUIDANCE_COMPUTER,
                MissileProgramBlocks.REINFORCED_CONCRETE.asItem(),
                MissileProgramBlocks.LAUNCH_PAD.asItem(),
                MissileProgramBlocks.MISSILE_SILO.asItem(),
                MissileProgramItems.RAIL_LAUNCHER);
    }

    public static void register() {
        CreativeModeTab tab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.missile_program.main"))
                .icon(() -> new ItemStack(MissileProgramItems.URANIUM_INGOT))
                .displayItems((parameters, output) -> contents().forEach(output::accept))
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, tab);
    }

    private MissileProgramTab() {}
}
