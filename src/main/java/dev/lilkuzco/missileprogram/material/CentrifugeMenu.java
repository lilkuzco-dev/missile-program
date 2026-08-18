package dev.lilkuzco.missileprogram.material;

import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.MissileProgramMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Four slots and a progress bar: uranium and drive in, plutonium and depleted uranium out. */
public class CentrifugeMenu extends AbstractContainerMenu {

    private static final int SLOT_COUNT = 4;
    private static final int INVENTORY_START = SLOT_COUNT;
    private static final int INVENTORY_END = INVENTORY_START + 27;
    private static final int HOTBAR_END = INVENTORY_END + 9;

    private final Container container;
    private final ContainerData data;

    /** Client-side constructor. */
    public CentrifugeMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(SLOT_COUNT),
                new SimpleContainerData(CentrifugeBlockEntity.DATA_COUNT));
    }

    public CentrifugeMenu(int containerId, Inventory inventory, Container container,
                          ContainerData data) {
        super(MissileProgramMenus.CENTRIFUGE, containerId);
        checkContainerSize(container, SLOT_COUNT);
        checkContainerDataCount(data, CentrifugeBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        addSlot(new Slot(container, CentrifugeBlockEntity.SLOT_INPUT, 44, 25) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(MissileProgramItems.URANIUM_INGOT);
            }
        });
        addSlot(new Slot(container, CentrifugeBlockEntity.SLOT_DRIVE, 44, 55) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.REDSTONE);
            }
        });
        addSlot(new OutputSlot(container, CentrifugeBlockEntity.SLOT_PLUTONIUM, 116, 25));
        addSlot(new OutputSlot(container, CentrifugeBlockEntity.SLOT_DEPLETED, 116, 55));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 98 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 156));
        }

        addDataSlots(data);
    }

    /** Products only come out. */
    private static final class OutputSlot extends Slot {
        OutputSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }
    }

    /** 0..1 through the current cycle, for the arrow. */
    public float progress() {
        int cycle = data.get(CentrifugeBlockEntity.DATA_CYCLE_TICKS);
        if (cycle <= 0) return 0.0F;
        return Math.clamp(data.get(CentrifugeBlockEntity.DATA_PROGRESS) / (float) cycle, 0.0F, 1.0F);
    }

    public boolean running() {
        return data.get(CentrifugeBlockEntity.DATA_RUNNING) != 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < SLOT_COUNT) {
            // Machine -> player inventory.
            if (!moveItemStackTo(stack, INVENTORY_START, HOTBAR_END, true)) return ItemStack.EMPTY;
        } else if (stack.is(MissileProgramItems.URANIUM_INGOT)) {
            if (!moveItemStackTo(stack, CentrifugeBlockEntity.SLOT_INPUT,
                    CentrifugeBlockEntity.SLOT_INPUT + 1, false)) return ItemStack.EMPTY;
        } else if (stack.is(Items.REDSTONE)) {
            if (!moveItemStackTo(stack, CentrifugeBlockEntity.SLOT_DRIVE,
                    CentrifugeBlockEntity.SLOT_DRIVE + 1, false)) return ItemStack.EMPTY;
        } else if (index < INVENTORY_END) {
            if (!moveItemStackTo(stack, INVENTORY_END, HOTBAR_END, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
