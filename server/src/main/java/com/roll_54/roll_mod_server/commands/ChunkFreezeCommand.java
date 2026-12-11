package com.roll_54.roll_mod_server.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.roll_54.roll_mod.network.packet.FreezeIncidentPacket;
import com.roll_54.roll_mod_server.crash.ChunkFreezer;
import com.roll_54.roll_mod_server.crash.TickGuardLog;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /rollmod admin chunkfreeze list | info [<chunkX> <chunkZ>] | pause [<player>] | unfreeze [<dimension> <chunkX> <chunkZ>]
 * | unfreezeall} — inspect, pause and thaw chunks frozen by {@link ChunkFreezer}; {@code info} opens the freeze details
 * screen (why the chunk was frozen) for a chunk in the player's dimension, by default the one they stand in. Overload-frozen chunks refreeze on the next scan
 * while they are still over the limit.
 */
public class ChunkFreezeCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Gate the unique child, never the shared "rollmod"/"admin" literals (see NetherstormCommand).
        dispatcher.register(Commands.literal("rollmod")
                .then(Commands.literal("admin")
                        .then(Commands.literal("chunkfreeze")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                                .then(Commands.literal("info")
                                        .executes(ctx -> info(ctx.getSource(), null))
                                        .then(Commands.argument("chunkX", IntegerArgumentType.integer())
                                                .then(Commands.argument("chunkZ", IntegerArgumentType.integer())
                                                        .executes(ctx -> info(ctx.getSource(), new ChunkPos(
                                                                IntegerArgumentType.getInteger(ctx, "chunkX"),
                                                                IntegerArgumentType.getInteger(ctx, "chunkZ")))))))
                                .then(Commands.literal("pause")
                                        .executes(ctx -> pause(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> pause(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                                .then(Commands.literal("unfreeze")
                                        .executes(ctx -> {
                                            CommandSourceStack src = ctx.getSource();
                                            return unfreeze(src, src.getLevel(), new ChunkPos(BlockPos.containing(src.getPosition())));
                                        })
                                        .then(Commands.argument("dimension", DimensionArgument.dimension())
                                                .then(Commands.argument("chunkX", IntegerArgumentType.integer())
                                                        .then(Commands.argument("chunkZ", IntegerArgumentType.integer())
                                                                .executes(ctx -> unfreeze(ctx.getSource(),
                                                                        DimensionArgument.getDimension(ctx, "dimension"),
                                                                        new ChunkPos(IntegerArgumentType.getInteger(ctx, "chunkX"),
                                                                                IntegerArgumentType.getInteger(ctx, "chunkZ"))))))))
                                .then(Commands.literal("unfreezeall")
                                        .executes(ctx -> {
                                            int count = ChunkFreezer.unfreezeAll();
                                            ctx.getSource().sendSuccess(() -> Component.literal("Unfroze " + count + " chunk(s)"), true);
                                            return count;
                                        })))));
    }

    private static int list(CommandSourceStack src) {
        var snapshot = ChunkFreezer.snapshot();
        if (snapshot.isEmpty()) {
            src.sendSuccess(() -> Component.literal("No frozen chunks"), false);
            return 0;
        }
        int[] total = {0};
        long now = System.currentTimeMillis();
        snapshot.forEach((dim, map) -> map.long2ObjectEntrySet().forEach(e -> {
            total[0]++;
            ChunkFreezer.Frozen f = e.getValue();
            long minutes = (now - f.sinceMillis()) / 60_000L;
            src.sendSuccess(() -> ChunkFreezer.chunkLink(dim, new ChunkPos(e.getLongKey()))
                    .append(Component.literal(" " + f.reason().name().toLowerCase() + ", " + minutes + " min: " + f.detail())
                            .withStyle(ChatFormatting.GRAY)), false);
        }));
        return total[0];
    }

    /** Pause the chunk {@code target} is standing in. The player keeps ticking; everything else there stops. */
    private static int pause(CommandSourceStack src, ServerPlayer target) {
        ServerLevel level = target.serverLevel();
        ChunkPos pos = target.chunkPosition();
        // Who paused it: a player by name and UUID, anything else (the server console, an RCON client) as the console.
        ServerPlayer by = src.getPlayer();
        String name = by != null ? by.getGameProfile().getName() : "console";
        if (!ChunkFreezer.freezeManually(level, pos.toLong(), name, by != null ? by.getUUID() : null)) {
            src.sendFailure(Component.literal("Chunk " + pos + " in " + level.dimension().location() + " is already frozen"));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Paused chunk ").append(ChunkFreezer.chunkLink(level.dimension(), pos))
                .append(Component.literal(" (" + target.getGameProfile().getName() + "'s current chunk)")), true);
        return 1;
    }

    /**
     * Sends the player the freeze details of {@code pos} (null: the chunk they stand in) in their own dimension, which
     * opens the screen. The {@code chunkfreeze} node's op check is the permission; nothing is sent to anyone else.
     */
    private static int info(CommandSourceStack src, @Nullable ChunkPos pos) {
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            src.sendFailure(Component.translatable("msg.roll_mod.freeze_incident.players_only"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        ChunkPos chunk = pos != null ? pos : player.chunkPosition();
        ChunkFreezer.Frozen frozen = ChunkFreezer.get(level, chunk.toLong());
        if (frozen == null) {
            src.sendFailure(Component.translatable("msg.roll_mod.freeze_incident.not_frozen",
                    chunk.x, chunk.z, level.dimension().location().toString()));
            return 0;
        }
        CompoundTag data = new CompoundTag();
        data.putString("dim", level.dimension().location().toString());
        data.putInt("x", chunk.x);
        data.putInt("z", chunk.z);
        data.putString("reason", frozen.reason().name());
        data.putLong("since", frozen.sinceMillis());
        data.putString("detail", frozen.detail() == null ? "" : frozen.detail());
        if (frozen.incident() != null) data.put("incident", frozen.incident().toTag());
        // What the tick guards caught since it froze: newest first, the newest 20 with their trace.
        data.put("guard", TickGuardLog.since(frozen.sinceMillis(), 20));
        PacketDistributor.sendToPlayer(player, new FreezeIncidentPacket(data));
        return 1;
    }

    private static int unfreeze(CommandSourceStack src, ServerLevel level, ChunkPos pos) {
        if (!ChunkFreezer.unfreeze(level, pos.toLong())) {
            src.sendFailure(Component.literal("Chunk " + pos + " in " + level.dimension().location() + " is not frozen"));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Unfroze chunk " + pos + " in " + level.dimension().location()), true);
        return 1;
    }
}
