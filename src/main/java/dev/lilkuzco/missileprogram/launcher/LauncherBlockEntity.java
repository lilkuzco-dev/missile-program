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
public class LauncherBlockEntity extends BaseContainerBlockEntity implements LauncherHost {

    public static final int SLOT_BODY = LauncherCore.SLOT_BODY;
    public static final int SLOT_WARHEAD = LauncherCore.SLOT_WARHEAD;
    public static final int SLOT_GUIDANCE = LauncherCore.SLOT_GUIDANCE;
    private static final int CONTAINER_SIZE = LauncherCore.SLOT_COUNT;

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
        return LauncherCore.guided(this);
    }

    public Warhead loadedWarhead() {
        return LauncherCore.warhead(this);
    }

    public boolean hasBody() {
        return LauncherCore.hasBody(this);
    }

    // ---- LauncherHost -----------------------------------------------------

    @Override
    public Level hostLevel() { return level; }

    @Override
    public net.minecraft.world.phys.Vec3 muzzle() {
        BlockPos m = LauncherStructure.muzzle(worldPosition);
        return new net.minecraft.world.phys.Vec3(m.getX() + 0.5, m.getY(), m.getZ() + 0.5);
    }

    @Override
    public BlockPos structurePos() { return worldPosition; }

    @Override
    public ItemStack slot(int index) { return items.get(index); }

    @Override
    public void consume(int index, int count) { items.get(index).shrink(count); }

    @Override
    public BlockPos aimPoint() { return target; }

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
     * Everything that has to be true before this launcher will fire, as a state code.
     *
     * <p>The decision itself lives in {@link LauncherCore}, shared with the rail launcher. This
     * only translates the reason into something the terminal can colour.
     */
    private String evaluate(Level level) {
        String why = LauncherCore.evaluate(this);
        if (why == null) {
            state = STATE_READY;
            return null;
        }
        if (why.contains("body") || why.contains("warhead socketed")) {
            state = STATE_NO_MISSILE;
        } else if (why.contains("silo") || why.contains("rail launcher")) {
            state = STATE_TIER_REFUSED;
        } else if (why.contains("target")) {
            state = STATE_NO_TARGET;
        } else {
            state = STATE_BAD_STRUCTURE;
        }
        return why;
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
        String why = LauncherCore.fire(this, level);
        if (why != null) {
            state = STATE_OUT_OF_RANGE;
            detail = why;
            setChanged();
            return;
        }
        detail = "away";
        state = STATE_IDLE;
        setChanged();
    }

    private static void setLit(ServerLevel level, BlockPos pos, BlockState state, boolean lit) {
        if (state.hasProperty(LauncherBlock.LIT) && state.getValue(LauncherBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(LauncherBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }
}
