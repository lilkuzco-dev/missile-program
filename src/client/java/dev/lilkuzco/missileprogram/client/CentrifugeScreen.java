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
        super(menu, inventory, title, 176, 166);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY,
                                  float partialTick) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BACKDROP);
        g.fill(x + 4, y + 12, x + imageWidth - 4, y + 76, PANEL);

        slotFrame(g, x + 43, y + 19);
        slotFrame(g, x + 43, y + 49);
        slotFrame(g, x + 115, y + 19);
        slotFrame(g, x + 115, y + 49);

        g.text(font, Component.translatable("missile_program.centrifuge.feed"),
                x + 8, y + 68, TEXT_DIM);

        // The progress bar spans the gap between the input column and the output column, so it
        // reads as material moving across rather than as a decoration.
        int barX = x + 68;
        int barWidth = 44;
        g.fill(barX, y + 36, barX + barWidth, y + 42, BAR_BACK);
        int filled = (int) (barWidth * menu.progress());
        if (filled > 0) {
            g.fill(barX, y + 36, barX + filled, y + 42, GOOD);
        }

        String status = menu.running() ? "running" : "idle";
        g.text(font, Component.literal(status), barX, y + 26, menu.running() ? GOOD : TEXT_DIM);
    }

    private void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 19, y + 19, 0xFF2A3646);
        g.fill(x, y, x + 18, y + 18, 0xFF0F141B);
    }
}
