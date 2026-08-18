package dev.lilkuzco.missileprogram.launcher;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Places a rail launcher, and only on a rail. */
public class RailLauncherItem extends Item {

    public RailLauncherItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        if (!state.is(BlockTags.RAILS)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        // Sit it in the middle of the rail, at the height a minecart rides at.
        double y = pos.getY() + 0.0625
                + (BaseRailBlock.isRail(state) && state.getBlock() instanceof BaseRailBlock
                        ? 0.0 : 0.0);

        RailLauncherEntity launcher = new RailLauncherEntity(level,
                pos.getX() + 0.5, y, pos.getZ() + 0.5);
        level.addFreshEntity(launcher);

        ItemStack stack = context.getItemInHand();
        stack.consume(1, context.getPlayer());
        return InteractionResult.SUCCESS;
    }
}
