package dev.lilkuzco.missileprogram.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.MissileProgramTab;
import dev.lilkuzco.missileprogram.launcher.LauncherBlockEntity;
import dev.lilkuzco.missileprogram.launcher.LauncherStructure;
import dev.lilkuzco.missileprogram.warhead.AreaStrike;
import dev.lilkuzco.missileprogram.warhead.BlastQueue;
import dev.lilkuzco.missileprogram.warhead.FalloutState;
import dev.lilkuzco.missileprogram.warhead.Warhead;
import dev.lilkuzco.missileprogram.missile.LaunchTracker;
import dev.lilkuzco.missileprogram.missile.MissileEntity;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Verification commands.
 *
 * <p>This repo cannot take screenshots — Screen Recording permission is not granted to the
 * terminal, so {@code screencapture} returns desktop wallpaper and could never prove anything
 * (CLAUDE.md rule 6). The standing answer is to prove things with logs, and these are that:
 * {@code survey} counts real blocks in real generated chunks and prints the density, so "the ore
 * generates" is an arithmetic claim a reviewer can check rather than an assurance.
 */
public final class MissileProgramCommands {

    private MissileProgramCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                build(dispatcher));
    }

    private static void build(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("missileprogram")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))

                .then(Commands.literal("content")
                        .executes(MissileProgramCommands::content))

                .then(Commands.literal("detonate")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (Warhead warhead : Warhead.LADDER) {
                                        builder.suggest(warhead.id());
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(MissileProgramCommands::detonateHere)
                                .then(Commands.argument("at", Vec3Argument.vec3())
                                        .executes(MissileProgramCommands::detonateAt))))

                .then(Commands.literal("launch")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .then(Commands.argument("launcher", StringArgumentType.word())
                                        .then(Commands.argument("guidance",
                                                        StringArgumentType.word())
                                                .then(Commands.argument("target",
                                                                Vec3Argument.vec3())
                                                        .executes(MissileProgramCommands::launch))))))

                .then(Commands.literal("buildlauncher")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .then(Commands.argument("guidance",
                                                        StringArgumentType.word())
                                                .then(Commands.argument("target",
                                                                Vec3Argument.vec3())
                                                        .executes(MissileProgramCommands
                                                                ::buildLauncher))))))

                .then(Commands.literal("showmissile")
                        .then(Commands.argument("elevation",
                                        com.mojang.brigadier.arguments.DoubleArgumentType
                                                .doubleArg(-90, 90))
                                .executes(MissileProgramCommands::showMissile)
                                .then(Commands.argument("heading",
                                                com.mojang.brigadier.arguments.DoubleArgumentType
                                                        .doubleArg(-180, 180))
                                        .executes(MissileProgramCommands::showMissile))))

                .then(Commands.literal("flights")
                        .executes(MissileProgramCommands::flights))

                .then(Commands.literal("damagetest")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .executes(MissileProgramCommands::damageTest)))

                .then(Commands.literal("fallout")
                        .executes(MissileProgramCommands::fallout))

                .then(Commands.literal("measure")
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 80))
                                .executes(MissileProgramCommands::measure)))

                .then(Commands.literal("survey")
                        .executes(context -> survey(context, 4))
                        .then(Commands.argument("chunk_radius", IntegerArgumentType.integer(1, 16))
                                .executes(context -> survey(context,
                                        IntegerArgumentType.getInteger(context,
                                                "chunk_radius"))))));
    }

    /**
     * Audit the creative tab against the item registry.
     *
     * <p>Borrowed from crude_empire. An item that is registered but missing from the tab is
     * invisible to a survival player, and an item in the tab that is not registered is a crash
     * waiting for someone to open the tab — both are silent until somebody goes looking.
     */
    private static int content(CommandContext<CommandSourceStack> context) {
        List<Item> listed = MissileProgramTab.contents();
        List<String> registered = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals(dev.lilkuzco.missileprogram.MissileProgram.MOD_ID)) {
                registered.add(id.getPath());
            }
        }

        List<String> listedPaths = listed.stream()
                .map(item -> BuiltInRegistries.ITEM.getKey(item).getPath())
                .sorted()
                .toList();

        List<String> missingFromTab = registered.stream()
                .filter(path -> !listedPaths.contains(path))
                .sorted()
                .toList();

        context.getSource().sendSuccess(() -> Component.literal(
                "missile_program: " + registered.size() + " items registered, "
                + listedPaths.size() + " in the creative tab"), false);

        if (missingFromTab.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal(
                    "  tab is complete"), false);
        } else {
            context.getSource().sendFailure(Component.literal(
                    "  registered but NOT in the tab: " + String.join(", ", missingFromTab)));
        }
        return missingFromTab.isEmpty() ? 1 : 0;
    }

    /**
     * Stand a missile up next to the camera at a chosen elevation, going nowhere.
     *
     * <p>The model board, and CLAUDE.md rule 9 asks for one by name: "give any part that is hard
     * to photograph a model board... build the fast loop before spending hours on the slow one".
     * A missile in flight is a few pixels tall, moving at 80 m/s, several hundred blocks away.
     * Answering "is it drawn, and is it pointing the right way" from a real launch took cosmos six
     * runs and never produced a legible frame. This answers it in one.
     */
    private static int showMissile(CommandContext<CommandSourceStack> context) {
        double elevation = com.mojang.brigadier.arguments.DoubleArgumentType
                .getDouble(context, "elevation");
        // Heading is optional and defaults to due +z (0). It exists because heading 0 is the one
        // heading a mirrored yaw cannot show, and a board that only ever tested it passed a
        // missile that flew east tail-first.
        double heading = 0.0;
        try {
            heading = com.mojang.brigadier.arguments.DoubleArgumentType
                    .getDouble(context, "heading");
        } catch (IllegalArgumentException absent) {
            // Not given.
        }
        ServerLevel level = context.getSource().getLevel();
        net.minecraft.world.phys.Vec3 at = context.getSource().getPosition();

        MissileEntity missile = new MissileEntity(level);
        missile.setPos(at.x, at.y, at.z);

        // Aim it by handing it a velocity it will never have, along the requested heading
        // (atan2(vx, vz), so 90 is east) at the requested elevation.
        double rad = Math.toRadians(elevation);
        double hrad = Math.toRadians(heading);
        missile.aimAlong(Math.sin(hrad) * Math.cos(rad), Math.sin(rad),
                Math.cos(hrad) * Math.cos(rad));

        if (!level.addFreshEntity(missile)) {
            context.getSource().sendFailure(Component.literal("could not spawn the missile view"));
            return 0;
        }
        double shownHeading = heading;
        context.getSource().sendSuccess(() -> Component.literal(String.format(
                "missile view at %.0f %.0f %.0f, elevation %.0f deg, heading %.0f deg",
                at.x, at.y, at.z, elevation, shownHeading)), false);
        return 1;
    }

    // ---- launcher harness -------------------------------------------------

    /**
     * Build a working launcher, load it, target it and arm it, in one command.
     *
     * <p>Purely a verification harness. Placing 24 blocks of shaft lining by hand through a server
     * console is not a test of anything, and the thing actually worth testing — that structure
     * validation, tier gating, the countdown and the launch all agree with each other — is
     * downstream of that tedium.
     */
    private static int buildLauncher(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String kind = StringArgumentType.getString(context, "kind");
        String tierName = StringArgumentType.getString(context, "tier");
        boolean guided = StringArgumentType.getString(context, "guidance")
                .equalsIgnoreCase("guided");
        net.minecraft.world.phys.Vec3 target = Vec3Argument.getVec3(context, "target");

        Warhead warhead = tierByName(tierName);
        if (warhead == null) {
            context.getSource().sendFailure(Component.literal("unknown warhead '" + tierName + "'"));
            return 0;
        }
        boolean silo = kind.equalsIgnoreCase("silo");
        boolean rail = kind.equalsIgnoreCase("rail");

        ServerLevel level = context.getSource().getLevel();
        BlockPos base = BlockPos.containing(context.getSource().getPosition());
        BlockPos pad = new BlockPos(base.getX(), base.getY(), base.getZ());

        if (rail) {
            level.setBlockAndUpdate(pad.below(),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pad,
                    net.minecraft.world.level.block.Blocks.RAIL.defaultBlockState());
            var cart = new dev.lilkuzco.missileprogram.launcher.RailLauncherEntity(level,
                    pad.getX() + 0.5, pad.getY() + 0.1, pad.getZ() + 0.5);
            cart.setItem(dev.lilkuzco.missileprogram.launcher.LauncherCore.SLOT_BODY,
                    new ItemStack(MissileProgramItems.MISSILE_BODY));
            cart.setItem(dev.lilkuzco.missileprogram.launcher.LauncherCore.SLOT_WARHEAD,
                    new ItemStack(MissileProgramItems.itemFor(warhead)));
            if (guided) {
                cart.setItem(dev.lilkuzco.missileprogram.launcher.LauncherCore.SLOT_GUIDANCE,
                        new ItemStack(MissileProgramItems.GUIDANCE_COMPUTER));
            }
            cart.setTarget(BlockPos.containing(target));
            level.addFreshEntity(cart);

            String railWhy = cart.arm();
            if (railWhy != null) {
                context.getSource().sendFailure(Component.literal("arm refused: " + railWhy));
                return 0;
            }
            context.getSource().sendSuccess(() -> Component.literal(String.format(
                    "rail launcher on track at %s, %s %s armed at %.0f %.0f %.0f - T-%d s",
                    pad.toShortString(), guided ? "guided" : "unguided", warhead.id(),
                    target.x, target.y, target.z,
                    LauncherBlockEntity.COUNTDOWN_TICKS / 20)), false);
            return 1;
        }

        var concrete = MissileProgramBlocks.REINFORCED_CONCRETE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();

        if (silo) {
            for (int depth = 1; depth <= LauncherStructure.SILO_DEPTH; depth++) {
                BlockPos centre = pad.below(depth);
                level.setBlockAndUpdate(centre, air);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        level.setBlockAndUpdate(centre.offset(dx, 0, dz), concrete);
                    }
                }
            }
        } else {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlockAndUpdate(pad.offset(dx, -1, dz), concrete);
                }
            }
        }

        // Clear the sky above it.
        for (int dy = 1; dy <= 6; dy++) {
            level.setBlockAndUpdate(pad.above(dy), air);
        }

        level.setBlockAndUpdate(pad, (silo ? MissileProgramBlocks.MISSILE_SILO
                : MissileProgramBlocks.LAUNCH_PAD).defaultBlockState());

        if (!(level.getBlockEntity(pad) instanceof LauncherBlockEntity launcher)) {
            context.getSource().sendFailure(Component.literal("the launcher did not place"));
            return 0;
        }

        launcher.setItem(LauncherBlockEntity.SLOT_BODY,
                new ItemStack(MissileProgramItems.MISSILE_BODY));
        launcher.setItem(LauncherBlockEntity.SLOT_WARHEAD,
                new ItemStack(MissileProgramItems.itemFor(warhead)));
        if (guided && silo) {
            launcher.setItem(LauncherBlockEntity.SLOT_GUIDANCE,
                    new ItemStack(MissileProgramItems.GUIDANCE_COMPUTER));
        }
        launcher.setTarget(BlockPos.containing(target));

        String why = launcher.arm(level);
        if (why != null) {
            context.getSource().sendFailure(Component.literal("arm refused: " + why));
            return 0;
        }

        context.getSource().sendSuccess(() -> Component.literal(String.format(
                "%s built at %s, %s %s armed at %.0f %.0f %.0f - T-%d s",
                silo ? "silo" : "pad", pad.toShortString(),
                guided && silo ? "guided" : "unguided", warhead.id(),
                target.x, target.y, target.z,
                LauncherBlockEntity.COUNTDOWN_TICKS / 20)), false);
        return 1;
    }

    // ---- flight -----------------------------------------------------------

    /**
     * Fire a missile from the caller's position at a point.
     *
     * <p>Part 8 asks for a command-triggered launch before the launcher blocks exist, and it is
     * the right order: it separates "does the missile fly and land where it was aimed" from "does
     * the silo UI work", and those are two completely different bugs that look identical from the
     * far end of a flight.
     */
    private static int launch(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String tierName = StringArgumentType.getString(context, "tier");
        String launcherName = StringArgumentType.getString(context, "launcher");
        String guidanceName = StringArgumentType.getString(context, "guidance");
        net.minecraft.world.phys.Vec3 target = Vec3Argument.getVec3(context, "target");

        Warhead warhead = tierByName(tierName);
        if (warhead == null) {
            context.getSource().sendFailure(Component.literal("unknown warhead '" + tierName + "'"));
            return 0;
        }

        LauncherClass launcher;
        try {
            launcher = LauncherClass.valueOf(launcherName.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            context.getSource().sendFailure(Component.literal(
                    "unknown launcher '" + launcherName + "'. Known: pad, rail, silo"));
            return 0;
        }

        boolean guided = guidanceName.equalsIgnoreCase("guided");

        ServerLevel level = context.getSource().getLevel();
        net.minecraft.world.phys.Vec3 from = context.getSource().getPosition();

        LaunchTracker.Result result = LaunchTracker.launch(level,
                new dev.lilkuzco.kinetics.math.Vec3(from.x, from.y + 1.0, from.z),
                new dev.lilkuzco.kinetics.math.Vec3(target.x, target.y, target.z),
                warhead, launcher, guided);

        if (!result.launched()) {
            context.getSource().sendFailure(Component.literal("refused: " + result.detail()));
            return 0;
        }

        double downrange = Math.hypot(target.x - from.x, target.z - from.z);
        context.getSource().sendSuccess(() -> Component.literal(String.format(
                "%s away: %s %s from a %s, %.0f blocks downrange",
                result.bodyId(), guided ? "guided" : "unguided", warhead.id(),
                launcher.id(), downrange)), false);
        return 1;
    }

    private static int flights(CommandContext<CommandSourceStack> context) {
        var live = LaunchTracker.inFlight();
        context.getSource().sendSuccess(() -> Component.literal(
                live.size() + " missile(s) in the air"), false);
        for (LaunchTracker.Flight flight : live) {
            context.getSource().sendSuccess(() -> Component.literal(String.format(
                    "  %s %s %s aimed at %.0f,%.0f,%.0f",
                    flight.bodyId(), flight.warhead().id(),
                    flight.guided() ? "guided" : "unguided",
                    flight.aimPoint().x(), flight.aimPoint().y(),
                    flight.aimPoint().z())), false);
        }
        return live.size();
    }

    // ---- detonation -------------------------------------------------------

    private static Warhead tierByName(String name) {
        for (Warhead warhead : Warhead.LADDER) {
            if (warhead.id().equals(name) || warhead.id().equals(name + "_warhead")) {
                return warhead;
            }
        }
        return null;
    }

    private static int detonateHere(CommandContext<CommandSourceStack> context) {
        return detonate(context, context.getSource().getPosition());
    }

    private static int detonateAt(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return detonate(context, Vec3Argument.getVec3(context, "at"));
    }

    /**
     * Fire a warhead's effect with no missile attached.
     *
     * <p>Exists so the blast and the denial zone can be tuned against measurements long before
     * anything flies — Part 8 asks for exactly this order, and it is the right one: a wrong
     * crater radius and a wrong trajectory look identical from the far end of a flight.
     */
    private static int detonate(CommandContext<CommandSourceStack> context, Vec3 at) {
        String name = StringArgumentType.getString(context, "tier");
        Warhead warhead = tierByName(name);
        if (warhead == null) {
            context.getSource().sendFailure(Component.literal(
                    "unknown warhead '" + name + "'. Known: "
                    + Warhead.LADDER.stream().map(Warhead::id).toList()));
            return 0;
        }

        ServerLevel level = context.getSource().getLevel();
        int exposed = AreaStrike.wouldHit(level, at, warhead).size();
        AreaStrike.resolve(level, at, warhead);

        context.getSource().sendSuccess(() -> Component.literal(String.format(
                "detonated %s at %.1f %.1f %.1f - blast r=%.0f, crater r=%.0f, %d entities in range",
                warhead.id(), at.x, at.y, at.z,
                warhead.blastRadius(), warhead.terrainRadius(), exposed)), false);
        if (warhead.leavesDenialZone()) {
            context.getSource().sendSuccess(() -> Component.literal(String.format(
                    "  fallout r=%.0f for %ds", warhead.denialRadius(),
                    warhead.denialSeconds())), false);
        }
        return 1;
    }

    /**
     * Measure the damage falloff by putting something in the way and hurting it.
     *
     * <p>Test subjects get a 1,000 HP maximum, which is the trick that makes this a measurement
     * rather than a body count: at vanilla's 20 HP every subject inside the blast simply dies and
     * the only thing learned is "more than 20". With headroom, the health left afterwards IS the
     * damage curve.
     *
     * <p>Damage is applied synchronously inside {@link AreaStrike#resolve}, so the reading is
     * taken in the same tick and cannot drift.
     */
    /**
     * Vanilla's MAX_HEALTH ceiling. Asking for more is silently clamped to this, which is how
     * the first re-measurement read a constant at every distance; the reading itself no longer
     * depends on it (see {@link DamageProbe}), it only keeps the small tiers' subjects alive.
     */
    private static final double SUBJECT_HP = 1024.0;

    private static int damageTest(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "tier");
        Warhead warhead = tierByName(name);
        if (warhead == null) {
            context.getSource().sendFailure(Component.literal("unknown warhead '" + name + "'"));
            return 0;
        }

        ServerLevel level = context.getSource().getLevel();
        net.minecraft.world.phys.Vec3 centre = context.getSource().getPosition();

        int[] distances = {0, 2, 5, 8, 12, 16, 20, 25, 30, 40, 50, 60, 70};
        List<net.minecraft.world.entity.LivingEntity> subjects = new ArrayList<>();

        // Resolved from the registry rather than a static constant: 26.2's EntityType has none,
        // and ENTITY_TYPE is a DEFAULTED registry, so an unresolved key silently becomes a pig.
        var zombieType = BuiltInRegistries.ENTITY_TYPE.getOptional(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "zombie"))
                .orElse(null);
        if (zombieType == null) {
            context.getSource().sendFailure(Component.literal("no zombie entity type"));
            return 0;
        }

        for (int distance : distances) {
            if (!(zombieType.create(level,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND)
                            instanceof net.minecraft.world.entity.LivingEntity zombie)) {
                continue;
            }
            zombie.snapTo(centre.x + distance, centre.y, centre.z, 0.0F, 0.0F);
            var attribute = zombie.getAttribute(net.minecraft.world.entity.ai.attributes
                    .Attributes.MAX_HEALTH);
            if (attribute != null) attribute.setBaseValue(SUBJECT_HP);
            zombie.setHealth((float) SUBJECT_HP);
            // No armour, no AI wandering off between spawn and blast.
            if (zombie instanceof net.minecraft.world.entity.Mob mob) {
                mob.setNoAi(true);
                mob.setPersistenceRequired();
            }
            level.addFreshEntity(zombie);
            subjects.add(zombie);
        }

        // The reading is the amount handed to hurtServer, captured on the way in: since the
        // ladder was re-anchored to ten TNT blocks every tier above the Hornet kills a 1,024 HP
        // subject outright, and a dead subject's health says nothing about the blast.
        DamageProbe.arm();
        AreaStrike.resolve(level, centre, warhead);
        java.util.Map<Integer, Float> reaching = DamageProbe.disarm();

        context.getSource().sendSuccess(() -> Component.literal(
                "damage falloff for " + warhead.id() + " (stated blast r="
                + (int) warhead.blastRadius() + ", centre "
                + (int) (warhead.maxDamage() / 2) + " hearts):"), false);

        StringBuilder line = new StringBuilder();
        for (int i = 0; i < subjects.size(); i++) {
            var zombie = subjects.get(i);
            double taken = reaching.getOrDefault(zombie.getId(), 0.0F);
            line.append(distances[i]).append('m').append(':')
                .append(String.format("%.0f", taken / 2.0)).append("h  ");
            if (i % 5 == 4) {
                final String text = line.toString();
                context.getSource().sendSuccess(() -> Component.literal("  " + text), false);
                line.setLength(0);
            }
        }
        if (line.length() > 0) {
            final String text = line.toString();
            context.getSource().sendSuccess(() -> Component.literal("  " + text), false);
        }

        subjects.forEach(net.minecraft.world.entity.Entity::discard);
        return 1;
    }

    private static int fallout(CommandContext<CommandSourceStack> context) {
        var server = context.getSource().getServer();
        var state = FalloutState.of(server);
        long now = server.overworld().getGameTime();

        context.getSource().sendSuccess(() -> Component.literal(
                "fallout zones: " + state.zones().size()
                + ", craters pending: " + BlastQueue.pending()), false);
        for (FalloutState.Zone zone : state.zones()) {
            long remaining = Math.max(0, zone.expiresAt() - now);
            context.getSource().sendSuccess(() -> Component.literal(String.format(
                    "  %s r=%.0f expires in %ds",
                    zone.centre().toShortString(), zone.radius(), remaining / 20)), false);
        }
        return state.zones().size();
    }

    /**
     * Report the air fraction of each integer shell around the caller.
     *
     * <p>This is how a crater radius gets <em>measured</em> rather than asserted. Detonate onto a
     * solid platform, run this, and the shell where the air fraction falls off the cliff is the
     * real terrain radius — which is the number that belongs in the stat table, not the one in
     * the tier record.
     */
    private static int measure(CommandContext<CommandSourceStack> context) {
        int radius = IntegerArgumentType.getInteger(context, "radius");
        ServerLevel level = context.getSource().getLevel();
        BlockPos centre = BlockPos.containing(context.getSource().getPosition());

        int[] air = new int[radius + 1];
        int[] total = new int[radius + 1];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int shell = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
                    if (shell > radius) continue;
                    int y = centre.getY() + dy;
                    if (y < level.getMinY() || y >= level.getMaxY()) continue;
                    pos.set(centre.getX() + dx, y, centre.getZ() + dz);
                    total[shell]++;
                    if (level.getBlockState(pos).isAir()) air[shell]++;
                }
            }
        }

        context.getSource().sendSuccess(() -> Component.literal(
                "shell air-fraction around " + centre.toShortString() + ":"), false);
        StringBuilder line = new StringBuilder();
        for (int shell = 0; shell <= radius; shell++) {
            if (total[shell] == 0) continue;
            line.append(shell).append(':')
                .append(String.format("%.2f", air[shell] / (double) total[shell]))
                .append(shell % 8 == 7 ? "\n" : "  ");
        }
        for (String chunk : line.toString().split("\n")) {
            final String text = chunk;
            context.getSource().sendSuccess(() -> Component.literal("  " + text), false);
        }
        return 1;
    }

    /**
     * Count uranium ore in already-generated chunks around the caller.
     *
     * <p>Only chunks the server already has are counted; nothing is generated to satisfy the
     * survey, because a command that forces generation measures its own side effect.
     */
    private static int survey(CommandContext<CommandSourceStack> context, int chunkRadius) {
        ServerLevel level = context.getSource().getLevel();
        BlockPos origin = BlockPos.containing(context.getSource().getPosition());
        ChunkPos centre = ChunkPos.containing(origin);

        int stoneOre = 0;
        int deepslateOre = 0;
        int chunksScanned = 0;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                ChunkAccess chunk = level.getChunk(centre.x() + dx, centre.z() + dz,
                        net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                if (chunk == null) continue;
                chunksScanned++;

                int baseX = (centre.x() + dx) << 4;
                int baseZ = (centre.z() + dz) << 4;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = level.getMinY(); y < level.getMaxY(); y++) {
                            BlockPos pos = new BlockPos(baseX + x, y, baseZ + z);
                            var block = chunk.getBlockState(pos).getBlock();
                            if (block == MissileProgramBlocks.URANIUM_ORE) {
                                stoneOre++;
                            } else if (block == MissileProgramBlocks.DEEPSLATE_URANIUM_ORE) {
                                deepslateOre++;
                            } else {
                                continue;
                            }
                            lowest = Math.min(lowest, y);
                            highest = Math.max(highest, y);
                        }
                    }
                }
            }
        }

        final int total = stoneOre + deepslateOre;
        final int chunks = chunksScanned;
        final int stone = stoneOre;
        final int deep = deepslateOre;
        final int lo = lowest;
        final int hi = highest;

        context.getSource().sendSuccess(() -> Component.literal(
                "uranium survey: " + total + " ore blocks across " + chunks
                + " loaded chunks (" + (chunks == 0 ? "n/a"
                        : String.format("%.2f", total / (double) chunks)) + " per chunk)"), false);
        context.getSource().sendSuccess(() -> Component.literal(
                "  stone " + stone + ", deepslate " + deep
                + (total == 0 ? "" : ", y range " + lo + ".." + hi)), false);
        return total;
    }
}
