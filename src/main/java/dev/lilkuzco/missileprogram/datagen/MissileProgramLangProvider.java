package dev.lilkuzco.missileprogram.datagen;

import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import dev.lilkuzco.missileprogram.warhead.Warhead;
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

        builder.add(MissileProgramItems.itemFor(Warhead.HORNET), "Hornet Warhead");
        builder.add(MissileProgramItems.itemFor(Warhead.BREAKER), "Breaker Warhead");
        builder.add(MissileProgramItems.itemFor(Warhead.MINI), "Mini Warhead");
        builder.add(MissileProgramItems.itemFor(Warhead.TACTICAL), "Tactical Warhead");
        builder.add(MissileProgramItems.itemFor(Warhead.MASS_DESTRUCTION),
                "Mass Destruction Warhead");

        builder.add("missile_program.tooltip.blast", "Blast radius: %s blocks");
        builder.add("missile_program.tooltip.crater", "Crater radius: %s blocks");
        builder.add("missile_program.tooltip.damage", "Damage at centre: %s hearts");
        builder.add("missile_program.tooltip.denial", "Fallout: %s blocks for %ss");
        builder.add("missile_program.tooltip.silo_only", "Requires a silo");
        builder.add("missile_program.tooltip.structure.pad",
                "Build: 3x3 reinforced concrete directly under the pad");
        builder.add("missile_program.tooltip.structure.silo",
                "Build: shaft straight down, 8 deep, each level ringed by 8 reinforced concrete (64)");
        builder.add("missile_program.tooltip.structure.sky",
                "Needs 5 clear blocks straight above");

        builder.add(MissileProgramItems.MISSILE_BODY, "Missile Body");
        builder.add(MissileProgramBlocks.REINFORCED_CONCRETE, "Reinforced Concrete");
        builder.add(MissileProgramBlocks.LAUNCH_PAD, "Launch Pad");
        builder.add(MissileProgramBlocks.MISSILE_SILO, "Missile Silo");
        builder.add(MissileProgramItems.RAIL_LAUNCHER, "Rail Launcher");
        builder.add("entity.missile_program.rail_launcher", "Rail Launcher");
        builder.add("entity.missile_program.missile", "Missile");

        builder.add("container.missile_program.launch_pad", "Launch Pad");
        builder.add("container.missile_program.silo", "Missile Silo");
        builder.add("container.missile_program.rail_launcher", "Rail Launcher");

        builder.add("missile_program.centrifuge.feed", "Uranium + redstone in, plutonium out");

        builder.add("missile_program.terminal.target", "Target");
        builder.add("missile_program.terminal.slot_body", "Body");
        builder.add("missile_program.terminal.slot_warhead", "Warhead");
        builder.add("missile_program.terminal.slot_guidance", "Guidance");
        builder.add("missile_program.terminal.set", "Set");
        builder.add("missile_program.terminal.arm", "Arm");
        builder.add("missile_program.terminal.confirm", "Confirm");
        builder.add("missile_program.terminal.abort", "Abort");
        builder.add("missile_program.terminal.confirm_hint", "Click again to commit");
        builder.add("missile_program.terminal.state.idle", "Standing by");
        builder.add("missile_program.terminal.state.no_missile", "No missile loaded");
        builder.add("missile_program.terminal.state.no_target", "No target set");
        builder.add("missile_program.terminal.state.bad_structure", "Structure incomplete");
        builder.add("missile_program.terminal.state.tier_refused", "Warhead too large");
        builder.add("missile_program.terminal.state.out_of_range", "Target out of range");
        builder.add("missile_program.terminal.state.ready", "Ready to fire");
        builder.add("missile_program.terminal.state.countdown", "LAUNCH SEQUENCE");
        builder.add("missile_program.msg.refused", "Launch refused: %s");
        builder.add("missile_program.msg.aborted", "Launch aborted");
    }
}
