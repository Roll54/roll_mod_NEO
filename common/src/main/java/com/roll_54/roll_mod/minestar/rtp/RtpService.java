package com.roll_54.roll_mod.minestar.rtp;

import com.roll_54.roll_mod.config.MyConfig;
import com.roll_54.roll_mod.economy.vendingblock.auction.LuckPermsCompat;
import com.roll_54.roll_mod.minestar.data.PlayerPositions;
import com.roll_54.roll_mod.minestar.teleport.TeleportService;
import com.roll_54.roll_mod.util.Durations;
import com.roll_54.roll_mod.util.SafeSpot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * {@code /rtp} — a random spot in the world, found without stalling the server.
 *
 * <p>FTB Essentials used to do this. The search is the whole difficulty: a candidate position is
 * worthless until its chunk exists, and generating a chunk can cost tens of milliseconds, so trying
 * a hundred of them inside the command would freeze the server. Instead a search is spread over
 * ticks, and each candidate is first tested against the generator's own height and biome data,
 * which costs no chunk at all. Only the few that survive that are worth loading.
 *
 * <p>The cooldown is stamped on arrival, not on the request: a search that finds nothing has cost
 * the player their wait for nothing, and charging them for it as well would be unkind.
 */
public final class RtpService {

    /**
     * How many players may be searching at once.
     *
     * <p>Each one may generate a chunk in a tick, so without a cap a popular server could spend an
     * entire tick on nothing but random teleports.
     */
    private static final int MAX_CONCURRENT = 4;

    /** How far below the generator's surface reading a standable block may still be. */
    private static final int SURFACE_DEPTH = 24;

    /**
     * How far inside the world border a random teleport may still land.
     *
     * <p>Not zero: the border pushes anything touching it back, and arriving with the wall in your
     * face is not the welcome the command is for.
     */
    private static final int BORDER_MARGIN = 16;

    /**
     * {@code pending}: the column whose chunk has been asked for and is being generated off the server thread, or
     * null; {@code waited}: ticks spent waiting on it.
     */
    private record Search(ResourceKey<Level> level, int triesLeft, Column pending, int waited) {
        Search(ResourceKey<Level> level, int triesLeft) {
            this(level, triesLeft, null, 0);
        }
    }

    /**
     * Holds a candidate's chunk while it generates and until the player has landed (the warm-up). Expires on its
     * own, so a search dropped half-way (logout, reload) leaves nothing loaded behind.
     */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> TICKET =
            net.minecraft.server.level.TicketType.create("roll_mod_rtp",
                    java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 20 * 60);

    /** How long a chunk may take to generate before the candidate is given up (ticks). */
    private static final int MAX_WAIT = 20 * 15;

    private static final Map<UUID, Search> SEARCHING = new ConcurrentHashMap<>();

    /** How many chunks a landing keeps from anyone's claim (Open Parties and Claims). */
    private static final int CLAIM_MARGIN = 1;

    /** Where the End's outer islands begin, out past the void around the main island. */
    private static final int END_OUTER = 1100;
    /** The main End island's ring the player may land on: off the exit portal and the obsidian platform, short of its edge. */
    private static final int END_ISLAND_MIN = 20;
    private static final int END_ISLAND_MAX = 90;

    private RtpService() {}

    /* -------------------------------------------- request ------------------------------------------- */

    /**
     * Starts a search, or explains why it will not.
     *
     * @return whether a search was started.
     */
    public static boolean request(ServerPlayer player) {
        if (SEARCHING.containsKey(player.getUUID())) {
            refuse(player, "msg.roll_mod.rtp.searching");
            return false;
        }

        long remaining = cooldownRemainingMillis(player);
        if (remaining > 0) {
            player.sendSystemMessage(Component.translatable("msg.roll_mod.rtp.cooldown",
                    Durations.format(remaining)).withStyle(ChatFormatting.RED));
            return false;
        }

        ServerLevel level = target(player);
        if (level == null) {
            refuse(player, "msg.roll_mod.rtp.nowhere");
            return false;
        }

        if (SEARCHING.size() >= MAX_CONCURRENT) {
            refuse(player, "msg.roll_mod.rtp.busy");
            return false;
        }

        // Out of the hub and back to the world, the same reason warps close it: the countdown and
        // the search line both run over the hotbar, which an open hub covers.
        player.closeContainer();

        if (level != player.level()) {
            // Blacklisted dimension: the overworld is where the spread happens, so go there first.
            BlockPos spawn = level.getSharedSpawnPos();
            TeleportService.teleport(player, level, spawn.getX() + 0.5, spawn.getY(),
                    spawn.getZ() + 0.5, level.getSharedSpawnAngle(), 0.0F);
        }

        SEARCHING.put(player.getUUID(), new Search(level.dimension(), MyConfig.INSTANCE.rtp.maxTries.get()));
        return true;
    }

    /** Drops a player's search, for logout and for {@code /rollmod reload}. */
    public static void cancel(UUID player) {
        SEARCHING.remove(player);
    }

    /* --------------------------------------------- search ------------------------------------------- */

    /**
     * Advances every search. Called once a tick alongside {@link TeleportService#tick}.
     *
     * <p>Over a copy of the keys, with {@code remove} and {@code replace} rather than
     * {@code entrySet().removeIf}: a {@link ConcurrentHashMap} hands that predicate an immutable
     * entry, so {@code setValue} on it throws {@link UnsupportedOperationException} — and it threw
     * out of the server tick event, taking every listener after this one with it.
     *
     * <p>{@code replace}, not {@code put}: a player who logs out while their own search is being
     * advanced has already been dropped by {@link #cancel}, and {@code put} would bring the entry
     * back for a search nobody is waiting on.
     */
    public static void tick(MinecraftServer server) {
        if (SEARCHING.isEmpty()) return;

        int perTick = MyConfig.INSTANCE.rtp.triesPerTick.get();
        // The action-bar line fades on its own after a few seconds: every 10 ticks is plenty, not a packet a tick.
        boolean remind = server.getTickCount() % 10 == 0;

        for (UUID id : new ArrayList<>(SEARCHING.keySet())) {
            Search search = SEARCHING.get(id);
            if (search == null) continue;

            ServerPlayer player = server.getPlayerList().getPlayer(id);
            ServerLevel level = server.getLevel(search.level());
            if (player == null || level == null) {
                SEARCHING.remove(id);
                continue;
            }

            if (remind) {
                player.displayClientMessage(Component.translatable("msg.roll_mod.rtp.searching")
                        .withStyle(ChatFormatting.GREEN), true);
            }

            // A chunk asked for earlier: generated off the server thread under a ticket, never here. Until it is
            // there the search just waits; the tick costs nothing.
            Column pending = search.pending();
            if (pending != null) {
                net.minecraft.world.level.chunk.LevelChunk chunk =
                        level.getChunkSource().getChunkNow(pending.x() >> 4, pending.z() >> 4);
                if (chunk == null) {
                    if (search.waited() < MAX_WAIT) {
                        SEARCHING.replace(id, new Search(search.level(), search.triesLeft(), pending, search.waited() + 1));
                        continue;
                    }
                } else {
                    // The whole chunk, nearest column first, not only the one picked: a chunk with nowhere to stand
                    // anywhere in it is rare, so a loaded chunk almost always ends the search.
                    BlockPos found = inChunk(level, chunk, pending);
                    if (found != null) {
                        SEARCHING.remove(id);
                        arrive(player, level, found);
                        continue;
                    }
                }
                // Unsafe after all (or too slow): on to the next candidate, tries kept.
                search = new Search(search.level(), search.triesLeft());
            }

            int tries = Math.min(perTick, search.triesLeft());
            Column column = null;
            int used = 0;
            for (int i = 0; i < tries && column == null; i++) {
                used++;
                column = candidate(level);
            }

            int left = search.triesLeft() - used;
            if (column != null) {
                // Ask for the chunk and come back for it: the chunk system generates it on its worker threads, so
                // the server tick never waits on terrain generation (that wait was the whole cost of a /rtp).
                net.minecraft.world.level.ChunkPos chunkPos = new net.minecraft.world.level.ChunkPos(column.x() >> 4, column.z() >> 4);
                level.getChunkSource().addRegionTicket(TICKET, chunkPos, 0, chunkPos);
                SEARCHING.replace(id, new Search(search.level(), left, column, 0));
                continue;
            }
            if (left <= 0) {
                SEARCHING.remove(id);
                player.sendSystemMessage(Component.translatable("msg.roll_mod.rtp.failed")
                        .withStyle(ChatFormatting.RED));
                continue;
            }
            SEARCHING.replace(id, new Search(search.level(), left));
        }
    }

    /**
     * The nearest standable spot to {@code column} anywhere in its (loaded) chunk. On the surface each column costs a
     * heightmap read and a few blocks; in the Nether, whose heightmap only finds the roof, each column is walked from
     * under the roof down to the lava sea.
     */
    private static BlockPos inChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, Column column) {
        boolean nether = level.dimension() == Level.NETHER;
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        for (int[] offset : CHUNK_ORDER) {
            int lx = Math.floorMod(column.x() - baseX + offset[0], 16);
            int lz = Math.floorMod(column.z() - baseZ + offset[1], 16);
            int x = baseX + lx;
            int z = baseZ + lz;
            BlockPos found;
            if (nether) {
                found = SafeSpot.inNetherColumn(level, x, z);
            } else {
                int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz);
                if (top <= level.getMinBuildHeight() + 1) continue; // the End's void, or an empty column
                found = SafeSpot.onTop(level, x, z, top);
                // Under leaves or a tree top: the ground a little lower down.
                if (found == null) found = SafeSpot.inColumnFrom(level, x, z, top, SURFACE_DEPTH);
            }
            if (found != null && level.getWorldBorder().isWithinBounds(found.getX(), found.getZ(), -BORDER_MARGIN)) return found;
        }
        return null;
    }

    /** Every offset in a chunk's width, nearest first: the order {@link #inChunk} tries its columns in. */
    private static final int[][] CHUNK_ORDER = chunkOrder();

    private static int[][] chunkOrder() {
        java.util.List<int[]> offsets = new ArrayList<>();
        for (int dx = -8; dx < 8; dx++) for (int dz = -8; dz < 8; dz++) offsets.add(new int[]{dx, dz});
        offsets.sort(java.util.Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        return offsets.toArray(new int[0][]);
    }

    /** A column that passed every no-chunk test and is worth the cost of loading its chunk. */
    private record Column(int x, int z, int surface) {}

    /**
     * One candidate column, or {@code null} when it did not pass. Costs no chunk: everything here
     * is answered from the generator's own height and biome data, so {@link #tick} can afford to
     * run this many times a tick and pay for a chunk only once.
     *
     * <p>The radius is square-rooted so the points are spread evenly by area; picking the radius
     * uniformly would bunch everybody near the inner ring.
     *
     * <p>The world border is a hard ceiling on the radius, not merely a filter: a border smaller
     * than the configured radius would otherwise throw away nearly every candidate and leave the
     * player with "found nowhere safe" after a hundred tries. So the configured radii are first
     * clamped to what fits inside the border, and the point is checked against it afterwards
     * anyway, because the border can be off-centre or moving.
     */
    private static Column candidate(ServerLevel level) {
        MyConfig.RtpSettings config = MyConfig.INSTANCE.rtp;
        WorldBorder border = level.getWorldBorder();

        // Spawn, unless spawn itself is outside the border, in which case there is no sense
        // measuring from it — the border's own middle is the only place every direction has room.
        BlockPos spawn = level.getSharedSpawnPos();
        double originX = spawn.getX();
        double originZ = spawn.getZ();
        if (!border.isWithinBounds(originX, originZ)) {
            originX = border.getCenterX();
            originZ = border.getCenterZ();
        }

        // The biggest circle around the origin that still fits: distance to the nearest wall.
        double room = Math.min(
                Math.min(originX - border.getMinX(), border.getMaxX() - originX),
                Math.min(originZ - border.getMinZ(), border.getMaxZ() - originZ)) - BORDER_MARGIN;
        if (room < 1) return null;

        int max = (int) Math.min(Math.max(1, config.maxRadius.get()), room);
        int min = Math.min(Math.max(0, config.minRadius.get()), max - 1);
        if (level.dimension() == Level.END) {
            // Between the main island and the outer islands lies a ring of void about a thousand blocks wide: a spot
            // in it is never land. The outer islands when there is room for them, else the main island.
            if (max > END_OUTER + 64) {
                min = Math.max(min, END_OUTER);
            } else {
                min = END_ISLAND_MIN;
                max = Math.min(max, END_ISLAND_MAX);
                if (max <= min) return null;
            }
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        double radius = min + (max - min) * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Math.PI * 2;

        int x = (int) Math.round(originX + Math.cos(angle) * radius);
        int z = (int) Math.round(originZ + Math.sin(angle) * radius);

        // Negative offset shrinks the bounds rather than widening them, so this is the margin.
        if (!border.isWithinBounds(x, z, -BORDER_MARGIN)) return null;

        // Never into someone's claim, nor right at its edge: Open Parties and Claims' claims are a lookup each, no
        // chunk needed.
        if (com.roll_54.roll_mod.compat.opac.OpacClaims.claimedNear(level, x >> 4, z >> 4, CLAIM_MARGIN)) return null;

        // The generator can say how high the land is and which biome is there without a chunk
        // existing, which throws out oceans, rivers and the void for free.
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState randomState = level.getChunkSource().randomState();

        // The biome first, at sea level: a few noise lookups, where the height below is a whole column of terrain
        // noise — most rejected candidates (oceans, rivers) never pay for it.
        int probeY = level.dimension() == Level.NETHER ? 64 : level.getSeaLevel();
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(x), QuartPos.fromBlock(probeY), QuartPos.fromBlock(z),
                randomState.sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)
                || biome.is(BiomeTags.IS_RIVER)) {
            return null;
        }

        // The Nether's surface reading is its roof: nothing to learn from it, and the chunk scan walks under the roof.
        if (level.dimension() == Level.NETHER) return new Column(x, z, 0);

        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        // The void (the End between islands, a void world).
        if (surface <= level.getMinBuildHeight() + 8) return null;
        if (level.dimension() == Level.OVERWORLD && surface < level.getSeaLevel() + 2) return null;

        return new Column(x, z, surface);
    }

    private static void arrive(ServerPlayer player, ServerLevel level, BlockPos spot) {
        double x = spot.getX() + 0.5;
        double z = spot.getZ() + 0.5;
        TeleportService.schedule(player, arriving -> {
            TeleportService.teleport(arriving, level, x, spot.getY(), z,
                    arriving.getYRot(), arriving.getXRot());
            PlayerPositions.rtpUsed(arriving.getUUID(), System.currentTimeMillis());
            arriving.sendSystemMessage(Component.translatable("msg.roll_mod.rtp.arrived",
                    spot.getX(), spot.getY(), spot.getZ()));
        });
    }

    /* -------------------------------------------- cooldown ------------------------------------------ */

    /** Milliseconds left before this player may use {@code /rtp} again; {@code 0} when ready. */
    public static long cooldownRemainingMillis(ServerPlayer player) {
        if (LuckPermsCompat.canBypassRtpCooldown(player)) return 0L;
        // Prime teleports with no cooldown.
        if (com.roll_54.roll_mod.minestar.teleport.TeleportService.isPrime(player)) return 0L;

        Integer meta = LuckPermsCompat.rtpCooldownTicks(player);
        long ticks = meta != null ? meta : MyConfig.INSTANCE.rtp.cooldownTicks.get();
        if (ticks <= 0) return 0L;

        long last = PlayerPositions.rtpLastUsed(player.getUUID());
        if (last <= 0) return 0L;

        long elapsed = System.currentTimeMillis() - last;
        return Math.max(0L, ticks * 50L - elapsed);
    }

    /* --------------------------------------------- helpers ------------------------------------------ */

    /**
     * Where the spread should happen: here, unless this dimension is blacklisted, in which case the
     * overworld — or nowhere at all, when the overworld is blacklisted too.
     */
    private static ServerLevel target(ServerPlayer player) {
        Set<ResourceLocation> blacklist = blacklist();
        if (!blacklist.contains(player.level().dimension().location())) {
            return player.serverLevel();
        }
        if (blacklist.contains(Level.OVERWORLD.location())) return null;
        return player.server.getLevel(ResourceKey.create(Registries.DIMENSION, Level.OVERWORLD.location()));
    }

    private static Set<ResourceLocation> blacklist() {
        Set<ResourceLocation> set = new HashSet<>();
        for (String id : MyConfig.INSTANCE.rtp.blacklistedDimensions) {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed != null) set.add(parsed);
        }
        return set;
    }

    private static void refuse(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
    }

}
