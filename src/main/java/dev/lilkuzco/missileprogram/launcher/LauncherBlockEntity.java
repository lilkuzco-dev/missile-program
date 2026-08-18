package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgram;
import dev.lilkuzco.missileprogram.MissileProgramBlockEntities;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.missile.LaunchTracker;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import dev.lilkuzco.missileprogram.warhead.Warhead;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;

/**
 * The launcher. One class serves the pad and the silo; the block it belongs to says which.
 *
 * <p><b>Assembly happens here rather than at a bench.</b> Part 3 allows either, and doing it at
 * the launcher means the multi-step process is the thing the player already has to do anyway —
 * load a body, socket a warhead, optionally fit guidance, set a target, arm, confirm, watch the
 * countdown. A separate assembly table would add a block and a screen to buy a step that this
 * flow already contains.
 *
 * <p>The countdown runs on the block-entity tick, and that is <em>correct</em> here in a way it
 * would not be for the flight: a countdown that pauses when nobody is nearby is not a bug, it is
 * a launcher waiting for someone to be there. The moment the missile leaves, ownership passes to
 * {@link LaunchTracker} and the server tick, because from then on nobody may be nearby at all.
 */
public class LauncherBlockEntity extends BaseContainerBlockEntity {

    public static final int SLOT_BODY = 0;
    public static final int SLOT_WARHEAD = 1;
    public static final int SLOT_GUIDANCE = 2;
    private static final int CONTAINER_SIZE = 3;

    /** Long enough to be an event and to run away from; short enough not to be a punishment. */
    public static final int COUNTDOWN_TICKS = 200;

    public static final int STATE_IDLE = 0;
    public static final int STATE_NO_MISSILE = 1;
    public static final int STATE_NO_TARGET = 2;
    public static final int STATE_BAD_STRUCTURE = 3;
    public static final int STATE_TIER_REFUSED = 4;
    public static final int STATE_OUT_OF_RANGE = 5;
    public static final int STATE_READY = 6;
    public static final int STATE_COUNTDOWN = 7;

    public static final int DATA_STATE = 0;
    public static final int DATA_COUNTDOWN = 1;
    public static final int DATA_TARGET_X = 2;
    public static final int DATA_TARGET_Y = 3;
    public static final int DATA_TARGET_Z = 4;
    public static final int DATA_HAS_TARGET = 5;
    public static final int DATA_GUIDED = 6;
    public static final int DATA_RANGE = 7;
    public static final int DATA_COUNT = 8;

    private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);

    private BlockPos target;
    private int countdown = -1;
    private int state = STATE_IDLE;
    private String detail = "";

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_STATE -> state;
                case DATA_COUNTDOWN -> countdown;
                case DATA_TARGET_X -> target == null ? 0 : target.getX();
                case DATA_TARGET_Y -> target == null ? 0 : target.getY();
                case DATA_TARGET_Z -> target == null ? 0 : target.getZ();
                case DATA_HAS_TARGET -> target == null ? 0 : 1;
                case DATA_GUIDED -> hasGuidance() ? 1 : 0;
                case DATA_RANGE -> target == null ? 0
                        : (int) Math.round(Math.hypot(target.getX() - worldPosition.getX(),
                                target.getZ() - worldPosition.getZ()));
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // The client never drives the launcher; every command arrives as a payload.
        }

        @Override
        public int getCount() { return DATA_COUNT; }
    };

    public LauncherBlockEntity(BlockPos pos, BlockState state) {
        super(MissileProgramBlockEntities.LAUNCHER, pos, state);
    }

    /** Which launcher this is, taken from the block rather than stored. */
    public LauncherClass launcherClass() {
        return getBlockState().getBlock() instanceof LauncherBlock block
                ? block.launcherClass() : LauncherClass.PAD;
    }

    // ---- container --------------------------------------------------------

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> replacement) { this.items = replacement; }

    @Override
    public int getContainerSize() { return CONTAINER_SIZE; }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.missile_program." + launcherClass().id());
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new LauncherMenu(containerId, inventory, this, dataAccess);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_BODY -> stack.is(MissileProgramItems.MISSILE_BODY);
            case SLOT_WARHEAD -> MissileProgramItems.warheadOf(stack) != null;
            case SLOT_GUIDANCE -> stack.is(MissileProgramItems.GUIDANCE_COMPUTER);
            default -> false;
        };
    }

    // ---- persistence ------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.countdown = input.getIntOr("countdown", -1);
        int tx = input.getIntOr("target_x", Integer.MIN_VALUE);
        if (tx != Integer.MIN_VALUE) {
            this.target = new BlockPos(tx, input.getIntOr("target_y", 64),
                    input.getIntOr("target_z", 0));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt("countdown", countdown);
        if (target != null) {
            output.putInt("target_x", target.getX());
            output.putInt("target_y", target.getY());
            output.putInt("target_z", target.getZ());
        }
    }

    // ---- state ------------------------------------------------------------

    public BlockPos target() { return target; }

    public String detail() { return detail; }

    public boolean hasGuidance() {
        return items.get(SLOT_GUIDANCE).is(MissileProgramItems.GUIDANCE_COMPUTER)
                && launcherClass() == LauncherClass.SILO;
    }

    public Warhead loadedWarhead() {
        return MissileProgramItems.warheadOf(items.get(SLOT_WARHEAD));
    }

    public boolean hasBody() {
        return items.get(SLOT_BODY).is(MissileProgramItems.MISSILE_BODY);
    }

    public boolean counting() { return countdown >= 0; }

    public void setTarget(BlockPos pos) {
        this.target = pos;
        setChanged();
    }

    /** Begin the countdown, or say why not. Returns null on success. */
    public String arm(ServerLevel level) {
        if (countdown >= 0) return "already counting down";
        String why = evaluate(level);
        if (why != null) return why;

        countdown = COUNTDOWN_TICKS;
        state = STATE_COUNTDOWN;
        setChanged();

        level.playSound(null, worldPosition, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS,
                2.0F, 0.6F);
        return null;
    }

    public void abort() {
        countdown = -1;
        setChanged();
    }

    /**
     * Everything that has to be true before this launcher will fire.
     *
     * <p>Returns the reason it will not, so the terminal can print something a player can act on
     * rather than a disabled button.
     */
    private String evaluate(Level level) {
        if (!hasBody()) {
            state = STATE_NO_MISSILE;
            return "no missile body loaded";
        }
        Warhead warhead = loadedWarhead();
        if (warhead == null) {
            state = STATE_NO_MISSILE;
            return "no warhead socketed";
        }
        LauncherClass launcher = launcherClass();
        String refusal = launcher.refusalFor(warhead);
        if (refusal != null) {
            state = STATE_TIER_REFUSED;
            return refusal;
        }
        if (target == null) {
            state = STATE_NO_TARGET;
            return "no target set";
        }
        String structure = LauncherStructure.check(level, worldPosition, launcher);
        if (structure != null) {
            state = STATE_BAD_STRUCTURE;
            return structure;
        }
        state = STATE_READY;
        return null;
    }

    /** Refresh the readout without arming. */
    public void refresh(Level level) {
        if (countdown >= 0) {
            state = STATE_COUNTDOWN;
            return;
        }
        String why = evaluate(level);
        detail = why == null ? "ready" : why;
    }

    // ---- the tick ---------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState blockState,
                                  LauncherBlockEntity launcher) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        if (launcher.countdown < 0) {
            if (level.getGameTime() % 20 == 0) launcher.refresh(level);
            setLit(serverLevel, pos, blockState, false);
            return;
        }

        setLit(serverLevel, pos, blockState, true);

        // The audible warning. Part 6 asks for a cue near the launcher so anyone nearby gets a
        // fair chance to leave, and a countdown nobody outside the UI can hear is not that.
        if (launcher.countdown % 20 == 0) {
            float pitch = launcher.countdown <= 60 ? 1.4F : 0.9F;
            serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(),
                    SoundSource.BLOCKS, 2.5F, pitch);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    12, 0.4, 0.2, 0.4, 0.02);
        }

        launcher.countdown--;
        if (launcher.countdown > 0) {
            launcher.setChanged();
            return;
        }

        launcher.countdown = -1;
        launcher.fire(serverLevel, pos);
    }

    private void fire(ServerLevel level, BlockPos pos) {
        String why = evaluate(level);
        if (why != null) {
            MissileProgram.LOG.info("launch aborted at T-0: {}", why);
            detail = "aborted: " + why;
            setChanged();
            return;
        }

        Warhead warhead = loadedWarhead();
        BlockPos muzzle = LauncherStructure.muzzle(pos);
        BlockPos aim = target;

        LaunchTracker.Result result = LaunchTracker.launch(level,
                new dev.lilkuzco.kinetics.math.Vec3(muzzle.getX() + 0.5, muzzle.getY(),
                        muzzle.getZ() + 0.5),
                new dev.lilkuzco.kinetics.math.Vec3(aim.getX() + 0.5, aim.getY(),
                        aim.getZ() + 0.5),
                warhead, launcherClass(), hasGuidance());

        if (!result.launched()) {
            state = STATE_OUT_OF_RANGE;
            detail = result.detail();
            MissileProgram.LOG.info("launch refused: {}", result.detail());
            setChanged();
            return;
        }

        // Consume the missile. The guidance computer survives: it is the launcher's fit, not the
        // round's, which is what makes it worth building for a silo you intend to keep using.
        items.get(SLOT_BODY).shrink(1);
        items.get(SLOT_WARHEAD).shrink(1);

        detail = "away";
        state = STATE_IDLE;
        setChanged();

        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 3.0F, 1.6F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                150, 0.6, 0.3, 0.6, 0.08);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                60, 0.4, 0.2, 0.4, 0.12);
    }

    private static void setLit(ServerLevel level, BlockPos pos, BlockState state, boolean lit) {
        if (state.hasProperty(LauncherBlock.LIT) && state.getValue(LauncherBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(LauncherBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }
}
