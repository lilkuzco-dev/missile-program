package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.material.CentrifugeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Uranium and drive in on the left, plutonium and depleted uranium out on the right. */
public class CentrifugeScreen extends AbstractContainerScreen<CentrifugeMenu> {

    private static final int BACKDROP = 0xF00A0E14;
    private static final int PANEL = 0xFF11161F;
    private static final int TEXT_DIM = 0xFF6C8299;
    private static final int GOOD = 0xFF57D6A2;
    private static final int BAR_BACK = 0xFF1B2836;

    public CentrifugeScreen(CentrifugeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
        this.inventoryLabelY = 88;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY,
                                  float partialTick) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BACKDROP);
        g.fill(x + 4, y + 16, x + imageWidth - 4, y + 84, PANEL);

        slotFrame(g, x + 43, y + 24);
        slotFrame(g, x + 43, y + 54);
        slotFrame(g, x + 115, y + 24);
        slotFrame(g, x + 115, y + 54);

        // Below the slots and above the inventory label, with room for both. The first version
        // put this at y+68 with the label at y+72 and the screenshot showed them written over
        // each other.
        g.text(font, Component.translatable("missile_program.centrifuge.feed"),
                x + 8, y + 76, TEXT_DIM);

        // The progress bar spans the gap between the input column and the output column, so it
        // reads as material moving across rather than as a decoration.
        int barX = x + 68;
        int barWidth = 44;
        g.fill(barX, y + 41, barX + barWidth, y + 47, BAR_BACK);
        int filled = (int) (barWidth * menu.progress());
        if (filled > 0) {
            g.fill(barX, y + 41, barX + filled, y + 47, GOOD);
        }

        String status = menu.running() ? "running" : "idle";
        g.text(font, Component.literal(status), barX + 6, y + 30,
                menu.running() ? GOOD : TEXT_DIM);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slotFrame(g, x + 7 + col * 18, y + 97 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            slotFrame(g, x + 7 + col * 18, y + 155);
        }
    }

    private void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 19, y + 19, 0xFF2A3646);
        g.fill(x, y, x + 18, y + 18, 0xFF0F141B);
    }
}
