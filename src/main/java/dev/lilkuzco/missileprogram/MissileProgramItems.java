package dev.lilkuzco.missileprogram;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import dev.lilkuzco.missileprogram.warhead.Warhead;
import dev.lilkuzco.missileprogram.warhead.WarheadItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The materials ladder.
 *
 * <p>Two rules shape this list and both are deliberate:
 *
 * <p><b>Uranium is mined; plutonium is made.</b> There is no plutonium ore and there is no
 * plutonium in any loot table — the only way one exists in a world is that a player ran a
 * centrifuge for a long time. That is the mid-game gate the whole heavy tier sits behind.
 *
 * <p><b>Everything here is namespaced.</b> {@code missile_program:uranium_ingot}, never a bare
 * generic id, so this mod can sit beside any tech mod that also thinks it owns "uranium" without
 * either of them fighting over the registry.
 */
public final class MissileProgramItems {

    // ---- the uranium line ------------------------------------------------

    /** Ore drop. Smelts to an ingot; three of them press into a storage block. */
    public static final Item RAW_URANIUM = register("raw_uranium", Item::new);

    /** The refined metal. Everything heavy-tier starts here. */
    public static final Item URANIUM_INGOT = register("uranium_ingot", Item::new);

    /**
     * The centrifuge's other output, and the reason a long run is not wasted.
     *
     * <p>Dense, dull, and useless for a warhead — which is exactly why it is good for casings.
     * It gives the centrifuge a second product so the machine is worth running even when the
     * plutonium is not what you are short of.
     */
    public static final Item DEPLETED_URANIUM = register("depleted_uranium", Item::new);

    /**
     * Craft-only, per the brief. Not an ore, not a drop, not obtainable in survival by any route
     * except the centrifuge.
     */
    public static final Item PLUTONIUM_INGOT = register("plutonium_ingot", Item::new);

    // ---- missile hardware ------------------------------------------------

    /** The shell a warhead is packed into. Cheap on purpose: the cost should be the filling. */
    public static final Item MISSILE_CASING = register("missile_casing", Item::new);

    /**
     * The airframe: motor, fins, and a socket where the warhead goes.
     *
     * <p>One body rather than a ladder of them, deliberately. Range and speed already vary with
     * what is bolted to the front — a 400 kg Mass Destruction warhead flies far shorter than a
     * 40 kg Hornet on the same motor, because kinetics works that out from the mass rather than
     * from a table. A second airframe would be a second knob controlling the same thing.
     */
    public static final Item MISSILE_BODY = register("missile_body", Item::new);

    /**
     * Unlocks terminal-phase course correction — the difference between a missile that flies its
     * arc and one that corrects toward the target in the last leg.
     *
     * <p>Sold as a component rather than a tier so a player chooses guidance per missile and can
     * feel what it bought them.
     */
    public static final Item GUIDANCE_COMPUTER = register("guidance_computer", Item::new);

    // ---- warheads --------------------------------------------------------

    /**
     * One item per rung of {@link Warhead#LADDER}, registered from the ladder itself.
     *
     * <p>Built from the table rather than declared one by one, so adding a tier is a single line
     * in {@code Warhead} and cannot leave an item, a tooltip and a recipe disagreeing about what
     * that tier is.
     */
    public static final Map<Warhead, Item> WARHEADS = registerWarheads();

    private static Map<Warhead, Item> registerWarheads() {
        Map<Warhead, Item> out = new LinkedHashMap<>();
        for (Warhead warhead : Warhead.LADDER) {
            out.put(warhead, register(warhead.id(),
                    properties -> new WarheadItem(warhead, properties.stacksTo(16))));
        }
        return Collections.unmodifiableMap(out);
    }

    /** The warhead a stack carries, or null if it is not a warhead. */
    public static Warhead warheadOf(ItemStack stack) {
        return stack.getItem() instanceof WarheadItem item ? item.warhead() : null;
    }

    public static Item itemFor(Warhead warhead) {
        return WARHEADS.get(warhead);
    }

    /** The mobile launcher, as an item. Placed on a rail; it is a vehicle from then on. */
    public static final Item RAIL_LAUNCHER = register("rail_launcher",
            properties -> new dev.lilkuzco.missileprogram.launcher.RailLauncherItem(
                    properties.stacksTo(1)));

    static void register() {
        // Class-load only; the constants above have already registered themselves.
    }

    private static Item register(String name, Function<Item.Properties, Item> factory) {
        Identifier id = MissileProgram.id(name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, key,
                factory.apply(new Item.Properties().setId(key)));
    }

    private MissileProgramItems() {}
}
