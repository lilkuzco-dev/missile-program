package dev.lilkuzco.missileprogram.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The client render battery.
 *
 * <p><b>Nothing in this mod that draws is considered shipped until these screenshots have been
 * looked at</b> (CLAUDE.md rule 9). The rule exists because cosmos shipped two releases that passed
 * every server-side check while visually broken: one registered no entity renderer and hard-crashed
 * the client on launch, and its fix drew nothing and shipped a completely invisible rocket for a
 * whole release. The server logged a perfect flight both times.
 *
 * <p>Everything here uses <b>absolute coordinates</b> and a <b>spectator camera</b>. Both are
 * hard-won: {@code execute at @p} resolves against a player who may still be falling, and a
 * creative player drops out of the air during the chunk-render wait, so shots came out at a
 * different height every run.
 *
 * <p>Runs only under {@code ./gradlew runGametest}.
 */
public class MissileRenderTest implements FabricClientGameTest {

    private static final String[] BLOCKS = {
            "uranium_ore", "deepslate_uranium_ore", "raw_uranium_block", "uranium_block",
            "centrifuge", "reinforced_concrete", "launch_pad", "missile_silo",
    };

    private static final String[] ITEMS = {
            "raw_uranium", "uranium_ingot", "plutonium_ingot", "depleted_uranium",
            "missile_casing", "missile_body", "guidance_computer",
            "hornet_warhead", "breaker_warhead", "mini_warhead",
            "tactical_warhead", "mass_destruction_warhead",
    };

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(80);
            var server = world.getServer();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamemode creative @p");
            server.runCommand("difficulty peaceful");
            server.runCommand("kill @e[type=!minecraft:player]");

            server.runCommand("forceload add -3 -3 3 3");
            server.runCommand("fill -40 99 -40 40 99 40 minecraft:stone");
            server.runCommand("fill -40 100 -40 40 140 40 minecraft:air");
            server.runCommand("tp @p 0 100 0");
            context.waitTicks(40);

            // ---- 1. the blocks ------------------------------------------------
            for (int i = 0; i < BLOCKS.length; i++) {
                server.runCommand("setblock " + (-7 + i * 2) + " 100 8 missile_program:"
                        + BLOCKS[i]);
            }
            server.runCommand("gamemode spectator @p");
            server.runCommand("tp @p 0 102 -1 0 20");
            context.waitTicks(40);
            context.takeScreenshot("missile_blocks");

            // ---- 2. every item in hand ----------------------------------------
            server.runCommand("gamemode creative @p");
            server.runCommand("tp @p 0 100 0 0 0");
            context.waitTicks(10);
            for (String item : ITEMS) {
                server.runCommand("clear @p");
                server.runCommand("give @p missile_program:" + item);
                context.waitTicks(8);
                context.takeScreenshot("missile_item_" + item);
            }
            server.runCommand("clear @p");

            // ---- 3. THE MISSILE, which is what all of this is for --------------
            //
            // The model board. A missile in flight is a few pixels tall, hundreds of blocks away
            // and moving; this stands one still, next to the camera, at four elevations, and
            // answers "is it drawn and is it pointing the right way" in one run instead of six.
            server.runCommand("gamemode spectator @p");
            for (int i = 0; i < 4; i++) {
                double elevation = new double[] {90.0, 40.0, 0.0, -60.0}[i];
                server.runCommand("kill @e[type=missile_program:missile]");
                server.runCommand("execute positioned 0 101 6 run missileprogram showmissile "
                        + elevation);
                // Camera to the WEST looking east, so the missile is seen in PROFILE. The first
                // version stood behind it looking along its own flight vector, which draws a
                // perfectly correct missile as a four-pixel dot and proves nothing about the
                // angle - the exact failure a model board exists to avoid.
                server.runCommand("tp @p -7 101.5 6 -90 0");
                context.waitTicks(30);
                context.takeScreenshot("missile_model_elev_" + (int) elevation);
            }
            server.runCommand("kill @e[type=missile_program:missile]");

            // ---- 4. the screens ------------------------------------------------
            //
            // A screen that draws its panels after its widgets renders buttons invisible but
            // clickable; cosmos shipped that in the satellite console for all of 0.2.x and only a
            // photograph found it. So both screens get photographed.
            server.runCommand("gamemode creative @p");
            server.runCommand("fill -1 99 3 1 99 5 missile_program:reinforced_concrete");
            server.runCommand("setblock 0 100 4 missile_program:launch_pad");
            server.runCommand("setblock 4 100 4 missile_program:centrifuge");
            server.runCommand("tp @p 0 100 2 0 25");
            context.waitTicks(20);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(20);
            context.takeScreenshot("missile_screen_launch_pad");
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(10);

            server.runCommand("tp @p 4 100 2 0 25");
            context.waitTicks(20);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(20);
            context.takeScreenshot("missile_screen_centrifuge");
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(10);
        }
    }
}
