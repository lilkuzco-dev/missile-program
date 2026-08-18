package dev.lilkuzco.missileprogram.launcher;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lilkuzco.missileprogram.MissileProgramBlockEntities;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** The pad and the silo. Same block class, different {@link LauncherClass}. */
public class LauncherBlock extends BaseEntityBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final LauncherClass launcherClass;

    public LauncherBlock(LauncherClass launcherClass, BlockBehaviour.Properties properties) {
        super(properties);
        this.launcherClass = launcherClass;
        registerDefaultState(stateDefinition.any().setValue(LIT, Boolean.FALSE));
    }

    public LauncherClass launcherClass() {
        return launcherClass;
    }

    @Override
    protected MapCodec<? extends LauncherBlock> codec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                LauncherClass.CODEC.fieldOf("launcher").forGetter(LauncherBlock::launcherClass),
                propertiesCodec()
        ).apply(instance, LauncherBlock::new));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LauncherBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, MissileProgramBlockEntities.LAUNCHER,
                LauncherBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof LauncherBlockEntity launcher) {
            launcher.refresh(level);
            player.openMenu(launcher);
        }
        return InteractionResult.CONSUME;
    }
}
