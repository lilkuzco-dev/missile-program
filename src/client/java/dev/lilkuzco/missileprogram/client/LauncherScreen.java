package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.launcher.LauncherBlockEntity;
import dev.lilkuzco.missileprogram.launcher.LauncherMenu;
import dev.lilkuzco.missileprogram.launcher.MissileProgramNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The fire-control terminal.
 *
 * <p>Drawn rather than textured, following the same reasoning cosmos' screens use: a screen made
 * of fills and text cannot accidentally be anyone else's artwork, and it costs nothing to change
 * when the numbers behind it change.
 *
 * <p><b>Arming is two clicks and a countdown, and all three are deliberate.</b> The first click
 * arms, the second confirms, and then there are ten seconds of audible countdown during which
 * anyone in earshot can leave and the operator can still abort. Part 6 asks for a confirm step and
 * a warning cue; the sequence is also simply the correct shape for a control that ends with a
 * crater somewhere the operator cannot see.
 */
public class LauncherScreen extends AbstractContainerScreen<LauncherMenu> {

    private static final int BACKDROP = 0xF00A0E14;
    private static final int PANEL = 0xFF11161F;
    private static final int TEXT = 0xFFBFD4E6;
    private static final int TEXT_DIM = 0xFF6C8299;
    private static final int GOOD = 0xFF57D6A2;
    private static final int WARN = 0xFFE8B25A;
    private static final int BAD = 0xFFE8865A;

    /** How long the confirm window stays open before it re-safes itself, in ticks. */
    private static final int CONFIRM_WINDOW = 60;

    private final BlockPos launcherPos;

    private EditBox targetX;
    private EditBox targetY;
    private EditBox targetZ;
    private Button armButton;
    private int confirmTicks;

    public LauncherScreen(LauncherMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 186);
        this.launcherPos = inventory.player.blockPosition();
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        targetX = coordinateBox(x + 52, y + 18);
        targetY = coordinateBox(x + 92, y + 18);
        targetZ = coordinateBox(x + 132, y + 18);

        if (menu.hasTarget()) {
            BlockPos target = menu.target();
            targetX.setValue(Integer.toString(target.getX()));
            targetY.setValue(Integer.toString(target.getY()));
            targetZ.setValue(Integer.toString(target.getZ()));
        }

        addRenderableWidget(Button.builder(
                        Component.translatable("missile_program.terminal.set"),
                        button -> sendTarget())
                .bounds(x + 52, y + 36, 56, 16)
                .build());

        armButton = addRenderableWidget(Button.builder(
                        Component.translatable("missile_program.terminal.arm"),
                        button -> onArm())
                .bounds(x + 112, y + 36, 56, 16)
                .build());
    }

    private EditBox coordinateBox(int x, int y) {
        EditBox box = new EditBox(font, x, y, 36, 14, Component.empty());
        box.setMaxLength(8);
        addRenderableWidget(box);
        return box;
    }

    /**
     * Send the typed coordinates, ignoring anything that is not three integers.
     *
     * <p>Validated on parse rather than on keystroke: 26.2's {@code EditBox} has no
     * {@code setFilter}, and rejecting a bad value silently at the point of use is better
     * behaviour anyway than a field that refuses to accept a minus sign halfway through typing.
     */
    private void sendTarget() {
        Integer tx = parse(targetX);
        Integer ty = parse(targetY);
        Integer tz = parse(targetZ);
        if (tx == null || ty == null || tz == null) return;
        ClientPlayNetworking.send(new MissileProgramNet.SetTargetC2S(
                menuPos(), new BlockPos(tx, ty, tz)));
    }

    private void onArm() {
        if (menu.state() == LauncherBlockEntity.STATE_COUNTDOWN) {
            ClientPlayNetworking.send(new MissileProgramNet.ArmC2S(menuPos(), false));
            confirmTicks = 0;
            return;
        }
        if (confirmTicks > 0) {
            ClientPlayNetworking.send(new MissileProgramNet.ArmC2S(menuPos(), true));
            confirmTicks = 0;
            return;
        }
        confirmTicks = CONFIRM_WINDOW;
    }

    /**
     * The launcher this screen is driving.
     *
     * <p>Taken from the block the player is looking at rather than carried in the menu, because a
     * container menu has no position field and inventing a payload just to ship one would be more
     * moving parts than a ray-trace. The server re-validates the position and the player's reach
     * on arrival regardless, so a wrong answer here is refused rather than obeyed.
     */
    private BlockPos menuPos() {
        if (minecraft != null && minecraft.hitResult
                instanceof net.minecraft.world.phys.BlockHitResult hit) {
            return hit.getBlockPos();
        }
        return launcherPos;
    }

    private static Integer parse(EditBox box) {
        try {
            return Integer.valueOf(box.getValue().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (confirmTicks > 0) confirmTicks--;

        boolean counting = menu.state() == LauncherBlockEntity.STATE_COUNTDOWN;
        armButton.setMessage(Component.translatable(
                counting ? "missile_program.terminal.abort"
                        : confirmTicks > 0 ? "missile_program.terminal.confirm"
                        : "missile_program.terminal.arm"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY,
                                  float partialTick) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BACKDROP);
        g.fill(x + 4, y + 12, x + imageWidth - 4, y + 98, PANEL);

        g.text(font, Component.translatable("missile_program.terminal.target"),
                x + 8, y + 21, TEXT_DIM);

        slotFrame(g, x + 25, y + 19);
        slotFrame(g, x + 25, y + 43);
        slotFrame(g, x + 25, y + 67);

        int state = menu.state();
        g.text(font, Component.translatable(stateKey(state)), x + 8, y + 58, stateColour(state));

        if (menu.hasTarget()) {
            String range = "range " + menu.rangeBlocks() + " blocks";
            g.text(font, Component.literal(range), x + 8, y + 70, TEXT_DIM);
        }

        String guidance = menu.guided()
                ? "guidance: fitted" : "guidance: none (wide dispersion)";
        g.text(font, Component.literal(guidance), x + 8, y + 82,
                menu.guided() ? GOOD : WARN);

        if (state == LauncherBlockEntity.STATE_COUNTDOWN) {
            int seconds = (menu.countdownTicks() + 19) / 20;
            String count = "T-" + seconds;
            g.text(font, Component.literal(count),
                    x + imageWidth - 8 - font.width(count) * 2, y + 56,
                    seconds <= 3 ? BAD : WARN);
        } else if (confirmTicks > 0) {
            g.text(font, Component.translatable("missile_program.terminal.confirm_hint"),
                    x + 8, y + 90, BAD);
        }
    }

    private void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 19, y + 19, 0xFF2A3646);
        g.fill(x, y, x + 18, y + 18, 0xFF0F141B);
    }

    private static String stateKey(int state) {
        return switch (state) {
            case LauncherBlockEntity.STATE_NO_MISSILE -> "missile_program.terminal.state.no_missile";
            case LauncherBlockEntity.STATE_NO_TARGET -> "missile_program.terminal.state.no_target";
            case LauncherBlockEntity.STATE_BAD_STRUCTURE ->
                    "missile_program.terminal.state.bad_structure";
            case LauncherBlockEntity.STATE_TIER_REFUSED ->
                    "missile_program.terminal.state.tier_refused";
            case LauncherBlockEntity.STATE_OUT_OF_RANGE ->
                    "missile_program.terminal.state.out_of_range";
            case LauncherBlockEntity.STATE_READY -> "missile_program.terminal.state.ready";
            case LauncherBlockEntity.STATE_COUNTDOWN -> "missile_program.terminal.state.countdown";
            default -> "missile_program.terminal.state.idle";
        };
    }

    private static int stateColour(int state) {
        return switch (state) {
            case LauncherBlockEntity.STATE_READY -> GOOD;
            case LauncherBlockEntity.STATE_COUNTDOWN -> WARN;
            case LauncherBlockEntity.STATE_IDLE -> TEXT;
            default -> BAD;
        };
    }
}
