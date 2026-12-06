package com.roll_54.roll_mod.compat.tradingpost;

import com.roll_54.roll_mod.RollMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Trading Post trading with the villagers kept in Easy Villagers' Trader blocks. Trading Post only looks for merchant
 * entities around it, and a villager in a block is not one, so the trader blocks in its range are added to what it
 * finds ({@code TradingPostBlockMixin}); after a trade, and when the post is closed, the villager is written back into
 * its block ({@code MerchantCollectionMixin}). Easy Villagers is reached through reflection: it is not on roll_mod's
 * classpath. Auto Traders are left out, since they spend their villager's trades by themselves.
 */
public final class EasyVillagersTradingPost {

    private static final String TRADER = "de.maxhenkel.easyvillagers.blocks.tileentity.TraderTileentityBase";
    private static final String AUTO_TRADER = "de.maxhenkel.easyvillagers.blocks.tileentity.AutoTraderTileentity";

    /** Villagers handed to a post, and the block they live in. */
    private static final Map<Villager, Home> HOMES = Collections.synchronizedMap(new WeakHashMap<>());

    private record Home(Level level, BlockPos pos) {}

    private EasyVillagersTradingPost() {}

    /** {@code found} plus the trader blocks' villagers inside {@code box} that {@code allowed} accepts. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List withBlockVillagers(Level level, AABB box, Predicate allowed, List found) {
        if (level.isClientSide() || !ModList.get().isLoaded("easy_villagers")) return found;
        Class<?> trader = type(TRADER);
        if (trader == null) return found;
        Class<?> autoTrader = type(AUTO_TRADER);
        List out = new ArrayList(found);
        int minX = (int) Math.floor(box.minX) >> 4, maxX = (int) Math.floor(box.maxX) >> 4;
        int minZ = (int) Math.floor(box.minZ) >> 4, maxZ = (int) Math.floor(box.maxZ) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                // Only chunks already there: a trading post never loads any.
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!trader.isInstance(be) || (autoTrader != null && autoTrader.isInstance(be))) continue;
                    BlockPos pos = be.getBlockPos();
                    if (!box.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) continue;
                    Villager villager = villagerOf(be);
                    if (villager == null || !tradable(villager) || !allowed.test(villager)) continue;
                    // Where Easy Villagers itself stands it when trading: the post's range check and the XP it
                    // teleports read the villager's position.
                    villager.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
                    HOMES.put(villager, new Home(level, pos.immutable()));
                    out.add(villager);
                }
            }
        }
        return out;
    }

    /** As Easy Villagers' own trading allows: a grown villager with a trade, nobody trading with it now. */
    private static boolean tradable(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        return !villager.isBaby() && profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT
                && villager.getTradingPlayer() == null && !villager.getOffers().isEmpty();
    }

    /** After a trade with {@code merchant}: if it lives in a trader block, the block keeps the villager as it is now. */
    public static void saveBack(@Nullable Object merchant) {
        if (!(merchant instanceof Villager villager)) return;
        Home home = HOMES.get(villager);
        if (home == null) return;
        BlockEntity be = home.level().getBlockEntity(home.pos());
        if (be == null || villagerOf(be) != villager) {
            HOMES.remove(villager);
            return;
        }
        call(be, "saveVillagerEntity");
        be.setChanged();
        call(be, "sync");
    }

    /** The post was closed: every villager it had from a block goes back to its block. */
    public static void saveAll() {
        List<Villager> villagers;
        synchronized (HOMES) {
            villagers = new ArrayList<>(HOMES.keySet());
        }
        for (Villager villager : villagers) {
            if (villager.getTradingPlayer() == null) {
                saveBack(villager);
                HOMES.remove(villager);
            }
        }
    }

    @Nullable
    private static Villager villagerOf(BlockEntity be) {
        Object villager = call(be, "getVillagerEntity");
        return villager instanceof Villager v ? v : null;
    }

    @Nullable
    private static Object call(Object target, String name) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Method method = c.getDeclaredMethod(name);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (NoSuchMethodException ignored) {
                // up the hierarchy
            } catch (ReflectiveOperationException | RuntimeException e) {
                RollMod.LOGGER.debug("[TradingPost] {} failed on {}", name, target, e);
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    /** Unused: keeps {@link Entity} in the signature readers expect for the post's list. */
    @SuppressWarnings("unused")
    private static boolean isEntity(Object o) {
        return o instanceof Entity;
    }
}
