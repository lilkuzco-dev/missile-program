package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.client.mesh.MissileMeshes;
import dev.lilkuzco.missileprogram.missile.LaunchTracker;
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
            // and moving; this stands one still, near the camera, at four elevations, and
            // answers "is it drawn and is it pointing the right way" in one run instead of six.
            //
            // Distances are set for the real-scale Minuteman: 18 blocks from base to nose. The
            // base sits at Y=120 so that the nose stays inside the cleared box whichever way it
            // points (138 straight up, 104 at -60), and the camera stands 30 blocks off, where
            // the 70-degree frame spans about 42 blocks and the whole missile fits either way up.
            server.runCommand("gamemode spectator @p");
            for (int i = 0; i < 4; i++) {
                double elevation = new double[] {90.0, 40.0, 0.0, -60.0}[i];
                server.runCommand("kill @e[type=missile_program:missile]");
                server.runCommand("execute positioned 0 120 6 run missileprogram showmissile "
                        + elevation);
                // Camera to the WEST looking east, so the missile is seen in PROFILE. The first
                // version stood behind it looking along its own flight vector, which draws a
                // perfectly correct missile as a four-pixel dot and proves nothing about the
                // angle - the exact failure a model board exists to avoid.
                server.runCommand("tp @p -30 120 6 -90 0");
                context.waitTicks(30);
                context.takeScreenshot("missile_model_elev_" + (int) elevation);
            }
            server.runCommand("kill @e[type=missile_program:missile]");

            // One more, flying EAST, photographed from the south looking north so that east is
            // the right of the frame. The four above all fly +z, which is heading 0, and heading
            // 0 is the one heading a sign error in the yaw cannot touch: the Minuteman flew its
            // entire first battery tail-first along +x with a model board that passed. The nose
            // has to be on the right.
            server.runCommand("execute positioned 0 120 6 run missileprogram showmissile 0 90");
            server.runCommand("tp @p 0 120 36 180 0");
            context.waitTicks(30);
            context.takeScreenshot("missile_model_heading_east");
            server.runCommand("kill @e[type=missile_program:missile]");

            // The board has to have photographed the Minuteman, not the cube fallback. A fallback
            // renders cleanly and looks fine in a screenshot, which is exactly why it is asserted
            // rather than left to the reader.
            MissileMeshes.Status meshStatus = MissileMeshes.status();
            if (!meshStatus.loaded()) {
                throw new AssertionError("the missile mesh did not load, so the model board "
                        + "photographed the cube fallback: " + meshStatus.detail());
            }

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

            // ---- 5. a real launch, photographed -------------------------------
            //
            // This is the client smoke test as well as the payoff shot: a full launch-to-impact
            // cycle running on a real client, with the renderer, the particle trail and the blast
            // all live. A crash anywhere in that chain fails the run rather than being noticed
            // by a player later.
            server.runCommand("gamemode spectator @p");
            server.runCommand("forceload add -64 -64 288 64");
            // Aim at the actual surface. The original test commanded Y=100 over a superflat floor
            // whose surface is Y=-59. It therefore tested a point 159 blocks in the air, and the
            // missile correctly flew through that point before continuing to real terrain.
            // Behind the launch point looking along the flight path and slightly up, so the
            // missile climbs away from the camera and stays in frame. Pointing at the launch
            // site from the side puts it out of shot within a second — the first attempt
            // photographed nothing but sky.
            // CLOSE, and just off the launch axis. A missile is 0.25 x 1.6 blocks: at 70 blocks
            // it is about ten pixels tall and the first two attempts photographed an empty sky
            // that looked, in the log, exactly like a successful run.
            // Directly behind the launch axis, looking due east (+X, which is yaw -90) and 25
            // degrees up. The missile leaves at 40 degrees along +X, so it climbs straight up the
            // middle of the frame. Two earlier attempts guessed the yaw and photographed sky.
            // Moved for the real-scale Minuteman, twice. At 6 blocks an 18-block missile was a
            // wall of blue filling the frame; at 30 blocks behind the axis it was a tail-on dot
            // by the second frame, because looking along the flight path foreshortens the one
            // thing the photograph exists to show. So: SOUTH of the pad looking north (yaw 180),
            // pitched up 20, with the shot flying east across the frame in profile. At 62 blocks
            // the frame spans about 150 wide and 85 tall, which holds the first 2.5 seconds of a
            // 40-degree climb, and the plume is seen from the side instead of end-on.
            server.runCommand("tp @p 0 105 62 180 -20");
            context.waitTicks(30);
            LaunchTracker.clearLastImpact();
            server.runCommand(
                    "execute positioned 0 101 0 run missileprogram launch mini_warhead rail "
                    + "guided 260 -59 0");
            for (int frame = 0; frame < 5; frame++) {
                context.waitTicks(4);
                context.takeScreenshot("missile_flight_" + frame);
            }
            // Move to the receiving end for the payoff frame; the launch camera cannot resolve a
            // 0.25-block-wide missile or a small crater from 260 blocks away.
            server.runCommand("tp @p 260 -34 -28 0 35");
            // The flight is about 9 s; the frame loop above covers its first second. Wait out the
            // rest so the run photographs the impact rather than closing the world just early.
            context.waitTicks(140);
            LaunchTracker.ImpactResult impact = LaunchTracker.lastImpact();
            if (impact == null) {
                throw new AssertionError("guided rail test missile did not impact");
            }
            double tolerance = 10.0;
            if (impact.missCommanded() > tolerance) {
                throw new AssertionError(String.format(
                        "guided rail impact missed by %.1f blocks (tolerance %.1f): target %s, impact %s",
                        impact.missCommanded(), tolerance, impact.commanded(), impact.position()));
            }
            context.takeScreenshot("missile_flight_impact");
        }
    }
}
