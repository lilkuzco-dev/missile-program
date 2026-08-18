package dev.lilkuzco.missileprogram.material;

import dev.lilkuzco.missileprogram.MissileProgramBlockEntities;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Turns uranium into plutonium, slowly, and gives back depleted uranium for the trouble.
 *
 * <p><b>Entirely fictional and entirely a game-balance device.</b> It is a hopper with a timer:
 * put in metal, wait, take out different metal. There is no enrichment cascade modelled here, no
 * isotope fractions, no separative work — the machine's only inputs are "how much" and "how long",
 * because those are the two things a progression gate is actually made of.
 *
 * <p><b>Progress is recomputed from an epoch, never accumulated.</b> CLAUDE.md rule 7 was learned
 * three times, and the third was this exact shape: cosmos' lunar ISRU roster ran off block-entity
 * ticks, so a player who built four electrolysers and flew home found the base had produced
 * nothing while they were away. A block entity does not tick in an unloaded chunk. So this stores
 * <em>when the current run started</em> and derives everything from {@code level.getGameTime()};
 * a centrifuge left alone for an hour has genuinely done an hour of work when you come back,
 * bounded only by the input it had. The ticker below is a delivery trigger and a view, not the
 * simulation — which is what rule 7 means by "entities are views".
 */
public class CentrifugeBlockEntity extends BaseContainerBlockEntity {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_DRIVE = 1;
    public static final int SLOT_PLUTONIUM = 2;
    public static final int SLOT_DEPLETED = 3;
    private static final int CONTAINER_SIZE = 4;

    /** One cycle: 60 seconds. The heavy tier's real cost is measured in these. */
    public static final int CYCLE_TICKS = 1200;

    public static final int URANIUM_PER_CYCLE = 4;
    public static final int DRIVE_PER_CYCLE = 1;
    public static final int PLUTONIUM_PER_CYCLE = 1;
    public static final int DEPLETED_PER_CYCLE = 2;

    /** Cap on cycles settled in one delivery, so a year-long absence cannot stall a tick. */
    private static final int MAX_CATCHUP_CYCLES = 64;

    public static final int DATA_PROGRESS = 0;
    public static final int DATA_CYCLE_TICKS = 1;
    public static final int DATA_RUNNING = 2;
    public static final int DATA_COUNT = 3;

    private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);

    /** Game time the current run started, or -1 when idle. The whole simulation is this field. */
    private long runStartedAt = -1L;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progressTicks();
                case DATA_CYCLE_TICKS -> CYCLE_TICKS;
                case DATA_RUNNING -> runStartedAt >= 0 ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Read-only readout: the client never drives the machine.
        }

        @Override
        public int getCount() { return DATA_COUNT; }
    };

    public CentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(MissileProgramBlockEntities.CENTRIFUGE, pos, state);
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
        return Component.translatable("container.missile_program.centrifuge");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new CentrifugeMenu(containerId, inventory, this, dataAccess);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_INPUT -> stack.is(MissileProgramItems.URANIUM_INGOT);
            case SLOT_DRIVE -> stack.is(Items.REDSTONE);
            default -> false;
        };
    }

    // ---- persistence ------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.runStartedAt = input.getLongOr("run_started_at", -1L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putLong("run_started_at", runStartedAt);
    }

    // ---- the simulation ---------------------------------------------------

    /** Ticks into the current run, for the progress arrow. Zero when idle. */
    public int progressTicks() {
        if (runStartedAt < 0 || level == null) return 0;
        long elapsed = level.getGameTime() - runStartedAt;
        if (elapsed < 0) return 0;
        return (int) Math.min(elapsed % CYCLE_TICKS, CYCLE_TICKS);
    }

    private boolean hasInputs() {
        return items.get(SLOT_INPUT).getCount() >= URANIUM_PER_CYCLE
                && items.get(SLOT_DRIVE).getCount() >= DRIVE_PER_CYCLE;
    }

    private boolean hasOutputRoom() {
        ItemStack plutonium = items.get(SLOT_PLUTONIUM);
        ItemStack depleted = items.get(SLOT_DEPLETED);
        boolean plutoniumOk = plutonium.isEmpty()
                || (plutonium.is(MissileProgramItems.PLUTONIUM_INGOT)
                    && plutonium.getCount() + PLUTONIUM_PER_CYCLE <= plutonium.getMaxStackSize());
        boolean depletedOk = depleted.isEmpty()
                || (depleted.is(MissileProgramItems.DEPLETED_URANIUM)
                    && depleted.getCount() + DEPLETED_PER_CYCLE <= depleted.getMaxStackSize());
        return plutoniumOk && depletedOk;
    }

    private void settleOneCycle() {
        items.get(SLOT_INPUT).shrink(URANIUM_PER_CYCLE);
        items.get(SLOT_DRIVE).shrink(DRIVE_PER_CYCLE);
        grow(SLOT_PLUTONIUM, MissileProgramItems.PLUTONIUM_INGOT, PLUTONIUM_PER_CYCLE);
        grow(SLOT_DEPLETED, MissileProgramItems.DEPLETED_URANIUM, DEPLETED_PER_CYCLE);
    }

    private void grow(int slot, net.minecraft.world.item.Item item, int count) {
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            items.set(slot, new ItemStack(item, count));
        } else {
            existing.grow(count);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CentrifugeBlockEntity centrifuge) {
        boolean changed = false;

        if (centrifuge.runStartedAt < 0) {
            // Idle: start a run the moment it can.
            if (centrifuge.hasInputs() && centrifuge.hasOutputRoom()) {
                centrifuge.runStartedAt = level.getGameTime();
                changed = true;
            }
        } else {
            long elapsed = level.getGameTime() - centrifuge.runStartedAt;
            long completed = elapsed / CYCLE_TICKS;

            // The catch-up. Every cycle the world advanced through gets settled here, whether or
            // not this chunk was loaded for it — that is the whole point of storing the epoch.
            int settled = 0;
            while (settled < completed && settled < MAX_CATCHUP_CYCLES
                    && centrifuge.hasInputs() && centrifuge.hasOutputRoom()) {
                centrifuge.settleOneCycle();
                settled++;
                changed = true;
            }

            if (settled > 0) {
                // Re-base the epoch past what was settled rather than resetting to now, so the
                // remainder of a partly-elapsed cycle is not silently thrown away.
                centrifuge.runStartedAt += (long) settled * CYCLE_TICKS;
            }

            // Out of inputs, out of room, or the run was interrupted: go idle and stop the clock.
            if (!centrifuge.hasInputs() || !centrifuge.hasOutputRoom()) {
                centrifuge.runStartedAt = -1L;
                changed = true;
            }
        }

        boolean lit = centrifuge.runStartedAt >= 0;
        if (state.getValue(CentrifugeBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(CentrifugeBlock.LIT, lit), Block.UPDATE_ALL);
            changed = true;
        }

        if (changed) centrifuge.setChanged();
    }

}
