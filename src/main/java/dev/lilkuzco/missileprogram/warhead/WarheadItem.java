package dev.lilkuzco.missileprogram.warhead;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A warhead in the hand.
 *
 * <p>The tooltip states the real numbers — the same fields {@link AreaStrike} reads, not a
 * hand-written description that can drift away from them. Part 2 asks for tier, blast radius and
 * cost at a glance so tiers can be compared; printing them from the record is the only version of
 * that which stays true after the next tuning pass.
 */
public class WarheadItem extends Item {

    private final Warhead warhead;

    public WarheadItem(Warhead warhead, Properties properties) {
        super(properties);
        this.warhead = warhead;
    }

    public Warhead warhead() {
        return warhead;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        lines.accept(Component.literal(warhead.displayTier())
                .withStyle(warhead.heavy() ? ChatFormatting.RED : ChatFormatting.GOLD));

        lines.accept(Component.translatable("missile_program.tooltip.blast",
                        fmt(warhead.blastRadius()))
                .withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("missile_program.tooltip.crater",
                        fmt(warhead.terrainRadius()))
                .withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("missile_program.tooltip.damage",
                        fmt(warhead.maxDamage() / 2.0))
                .withStyle(ChatFormatting.GRAY));

        if (warhead.leavesDenialZone()) {
            lines.accept(Component.translatable("missile_program.tooltip.denial",
                            fmt(warhead.denialRadius()), warhead.denialSeconds())
                    .withStyle(ChatFormatting.DARK_GREEN));
        }

        if (warhead.heavy()) {
            lines.accept(Component.translatable("missile_program.tooltip.silo_only")
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }

    private static String fmt(double value) {
        return value == Math.rint(value)
                ? String.valueOf((int) value)
                : String.format("%.1f", value);
    }
}
