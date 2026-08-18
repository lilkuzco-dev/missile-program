package dev.lilkuzco.missileprogram.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.lilkuzco.missileprogram.MissileProgramBlocks;
import dev.lilkuzco.missileprogram.MissileProgramTab;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;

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
