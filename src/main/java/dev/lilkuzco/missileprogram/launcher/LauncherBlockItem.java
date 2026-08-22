package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * The pad and silo items: a block item whose tooltip states what has to be built around it.
 *
 * <p>The structure is the launcher's real cost, and a cost that can only be discovered by
 * failing is a trap rather than a cost: a player built a silo on a wooden deck with open ground
 * on every side and read "must be clear for 8 blocks" as clearance around it. The requirement
 * belongs on the item, where it is read before the block is placed. (26.2 has no tooltip hook on
 * {@code Block}; only {@code Item} carries one, which is why this is a class and not a method.)
 */
public class LauncherBlockItem extends BlockItem {

    private final LauncherClass launcherClass;

    public LauncherBlockItem(LauncherBlock block, Properties properties) {
        super(block, properties);
        this.launcherClass = block.launcherClass();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        lines.accept(Component.translatable("missile_program.tooltip.structure."
                        + launcherClass.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("missile_program.tooltip.structure.sky")
                .withStyle(ChatFormatting.GRAY));
    }
}
