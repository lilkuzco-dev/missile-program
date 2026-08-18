package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.MissileProgramMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Three slots and the readout: body, warhead, guidance. */
public class LauncherMenu extends AbstractContainerMenu {

    private static final int SLOT_COUNT = 3;
    private static final int INVENTORY_START = SLOT_COUNT;
    private static final int INVENTORY_END = INVENTORY_START + 27;
    private static final int HOTBAR_END = INVENTORY_END + 9;

    private final Container container;
    private final ContainerData data;

    /** Client-side constructor. */
    public LauncherMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(SLOT_COUNT),
                new SimpleContainerData(LauncherBlockEntity.DATA_COUNT));
    }

    public LauncherMenu(int containerId, Inventory inventory, Container container,
                        ContainerData data) {
        super(MissileProgramMenus.LAUNCHER, containerId);
        checkContainerSize(container, SLOT_COUNT);
        checkContainerDataCount(data, LauncherBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        addSlot(new Slot(container, LauncherBlockEntity.SLOT_BODY, 26, 20) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(MissileProgramItems.MISSILE_BODY);
            }
        });
        addSlot(new Slot(container, LauncherBlockEntity.SLOT_WARHEAD, 26, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return MissileProgramItems.warheadOf(stack) != null;
            }
        });
        addSlot(new Slot(container, LauncherBlockEntity.SLOT_GUIDANCE, 26, 68) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(MissileProgramItems.GUIDANCE_COMPUTER);
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 162));
        }

        addDataSlots(data);
    }

    public int state() { return data.get(LauncherBlockEntity.DATA_STATE); }

    public int countdownTicks() { return data.get(LauncherBlockEntity.DATA_COUNTDOWN); }

    public boolean hasTarget() { return data.get(LauncherBlockEntity.DATA_HAS_TARGET) != 0; }

    public boolean guided() { return data.get(LauncherBlockEntity.DATA_GUIDED) != 0; }

    public int rangeBlocks() { return data.get(LauncherBlockEntity.DATA_RANGE); }

    public BlockPos target() {
        return new BlockPos(data.get(LauncherBlockEntity.DATA_TARGET_X),
                data.get(LauncherBlockEntity.DATA_TARGET_Y),
                data.get(LauncherBlockEntity.DATA_TARGET_Z));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < SLOT_COUNT) {
            if (!moveItemStackTo(stack, INVENTORY_START, HOTBAR_END, true)) return ItemStack.EMPTY;
        } else if (stack.is(MissileProgramItems.MISSILE_BODY)) {
            if (!moveItemStackTo(stack, LauncherBlockEntity.SLOT_BODY,
                    LauncherBlockEntity.SLOT_BODY + 1, false)) return ItemStack.EMPTY;
        } else if (MissileProgramItems.warheadOf(stack) != null) {
            if (!moveItemStackTo(stack, LauncherBlockEntity.SLOT_WARHEAD,
                    LauncherBlockEntity.SLOT_WARHEAD + 1, false)) return ItemStack.EMPTY;
        } else if (stack.is(MissileProgramItems.GUIDANCE_COMPUTER)) {
            if (!moveItemStackTo(stack, LauncherBlockEntity.SLOT_GUIDANCE,
                    LauncherBlockEntity.SLOT_GUIDANCE + 1, false)) return ItemStack.EMPTY;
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
