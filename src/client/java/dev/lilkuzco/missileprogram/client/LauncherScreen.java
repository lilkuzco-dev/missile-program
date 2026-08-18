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
        super(menu, inventory, title, 176, 200);
        this.launcherPos = inventory.player.blockPosition();
        this.inventoryLabelY = 106;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        targetX = coordinateBox(x + 88, y + 30);
        targetY = coordinateBox(x + 116, y + 30);
        targetZ = coordinateBox(x + 144, y + 30);

        if (menu.hasTarget()) {
            BlockPos target = menu.target();
            targetX.setValue(Integer.toString(target.getX()));
            targetY.setValue(Integer.toString(target.getY()));
            targetZ.setValue(Integer.toString(target.getZ()));
        }

        addRenderableWidget(Button.builder(
                        Component.translatable("missile_program.terminal.set"),
                        button -> sendTarget())
                .bounds(x + 88, y + 50, 40, 16)
                .build());

        armButton = addRenderableWidget(Button.builder(
                        Component.translatable("missile_program.terminal.arm"),
                        button -> onArm())
                .bounds(x + 131, y + 50, 40, 16)
                .build());
    }

    private EditBox coordinateBox(int x, int y) {
        EditBox box = new EditBox(font, x, y, 25, 14, Component.empty());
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
        BlockPos aim = new BlockPos(tx, ty, tz);
        int cart = railLauncherId();
        ClientPlayNetworking.send(cart >= 0
                ? MissileProgramNet.SetTargetC2S.ofEntity(cart, aim)
                : MissileProgramNet.SetTargetC2S.ofBlock(menuPos(), aim));
    }

    private void onArm() {
        int cart = railLauncherId();
        if (menu.state() == LauncherBlockEntity.STATE_COUNTDOWN) {
            ClientPlayNetworking.send(cart >= 0
                    ? MissileProgramNet.ArmC2S.ofEntity(cart, false)
                    : MissileProgramNet.ArmC2S.ofBlock(menuPos(), false));
            confirmTicks = 0;
            return;
        }
        if (confirmTicks > 0) {
            ClientPlayNetworking.send(cart >= 0
                    ? MissileProgramNet.ArmC2S.ofEntity(cart, true)
                    : MissileProgramNet.ArmC2S.ofBlock(menuPos(), true));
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

    /** The rail launcher this screen belongs to, or -1 if it is a block launcher. */
    private int railLauncherId() {
        if (minecraft == null || minecraft.level == null) return -1;
        var hit = minecraft.hitResult;
        if (hit instanceof net.minecraft.world.phys.EntityHitResult entityHit
                && entityHit.getEntity()
                        instanceof dev.lilkuzco.missileprogram.launcher.RailLauncherEntity cart) {
            return cart.getId();
        }
        // The cart the player is standing closest to, within reach: after opening the screen the
        // crosshair is no longer on the entity, so a hit-result lookup alone finds nothing.
        var player = minecraft.player;
        if (player == null) return -1;
        var nearby = minecraft.level.getEntitiesOfClass(
                dev.lilkuzco.missileprogram.launcher.RailLauncherEntity.class,
                player.getBoundingBox().inflate(6.0));
        return nearby.isEmpty() ? -1 : nearby.getFirst().getId();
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
        g.fill(x + 4, y + 16, x + imageWidth - 4, y + 106, PANEL);

        // Three slots down the left, each labelled. The first version put them where the target
        // row wanted to be and the screenshot showed the word "Target" clipped to "Tar".
        slotFrame(g, x + 8, y + 22);
        slotFrame(g, x + 8, y + 46);
        slotFrame(g, x + 8, y + 70);
        g.text(font, Component.translatable("missile_program.terminal.slot_body"),
                x + 30, y + 27, TEXT_DIM);
        g.text(font, Component.translatable("missile_program.terminal.slot_warhead"),
                x + 30, y + 51, TEXT_DIM);
        g.text(font, Component.translatable("missile_program.terminal.slot_guidance"),
                x + 30, y + 75, TEXT_DIM);

        g.text(font, Component.translatable("missile_program.terminal.target"),
                x + 88, y + 20, TEXT_DIM);

        int state = menu.state();
        g.text(font, Component.translatable(stateKey(state)), x + 8, y + 90, stateColour(state));

        if (menu.hasTarget()) {
            String range = menu.rangeBlocks() + " blocks downrange";
            g.text(font, Component.literal(range), x + 88, y + 72, TEXT_DIM);
        }

        String guidance = menu.guided() ? "guidance fitted" : "unguided";
        g.text(font, Component.literal(guidance), x + 88, y + 82,
                menu.guided() ? GOOD : WARN);

        if (state == LauncherBlockEntity.STATE_COUNTDOWN) {
            int seconds = (menu.countdownTicks() + 19) / 20;
            String count = "T-" + seconds;
            g.text(font, Component.literal(count),
                    x + imageWidth - 10 - font.width(count) * 2, y + 88,
                    seconds <= 3 ? BAD : WARN);
        } else if (confirmTicks > 0) {
            g.text(font, Component.translatable("missile_program.terminal.confirm_hint"),
                    x + 8, y + 98, BAD);
        }

        inventoryFrames(g, x, y, 116);
    }

    /**
     * Slot frames for the player inventory.
     *
     * <p>A drawn screen gets no vanilla background texture, so without these the player's own
     * slots are invisible outlines on a flat panel — which is exactly how the first screenshot
     * came out.
     */
    private void inventoryFrames(GuiGraphicsExtractor g, int x, int y, int firstRowY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slotFrame(g, x + 7 + col * 18, y + firstRowY - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            slotFrame(g, x + 7 + col * 18, y + firstRowY + 57);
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
