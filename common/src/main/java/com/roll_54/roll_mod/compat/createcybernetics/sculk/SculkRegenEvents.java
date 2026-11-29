package com.roll_54.roll_mod.compat.createcybernetics.sculk;

import com.perigrine3.createcybernetics.ConfigValues;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.createcybernetics.InstalledCyberwareChecks;
import com.roll_54.roll_mod.data.RMMAttachment;
import com.roll_54.roll_mod.registry.ItemRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Injection, damage absorption, keeping through death and syncing of the Sculk Powered Regeneration Unit. */
@EventBusSubscriber(modid = RollMod.MODID)
public final class SculkRegenEvents {

    private SculkRegenEvents() {}

    /** Installed and working (enabled; the unit needs no power), as the other roll_mod implants check. */
    public static boolean hasUnit(Player player) {
        return player != null && InstalledCyberwareChecks.hasWorking(player, ItemRegistry.HEARTUPGRADE_SCULK_REGENERATION.get());
    }

    public static SculkStorageData data(Player player) {
        return player.getData(RMMAttachment.SCULK_STORAGE);
    }

    public static void sync(ServerPlayer player) {
        player.syncData(RMMAttachment.SCULK_STORAGE);
    }

    /** Adds one injection's points; false (nothing changes, nothing used up) without the unit. */
    public static boolean inject(ServerPlayer player) {
        if (!hasUnit(player)) return false;
        SculkStorageData data = data(player);
        data.setPoints(data.getPoints() + SculkRegenConstants.POINTS_PER_INJECTION);
        sync(player);
        return true;
    }

    /**
     * After armour and enchantments, on the damage the player is about to lose: absorbs
     * {@link SculkRegenConstants#DAMAGE_REDUCTION} of it at {@link SculkRegenConstants#POINTS_PER_ABSORBED_HP}
     * points per HP, or only what the points left pay for (then storage is 0). The overlay is then set
     * to this hit's share of max HP, or to all of the body if the hit leaves
     * {@link SculkRegenConstants#FULL_COVERAGE_HEARTS} hearts or fewer; it replaces, never adds to, the last one.
     */
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!hasUnit(player)) return;
        SculkStorageData data = data(player);
        int points = data.getPoints();
        float damage = event.getNewDamage();
        if (points <= 0 || damage <= 0F) return;

        float absorbed = damage * SculkRegenConstants.DAMAGE_REDUCTION;
        float cost = absorbed * SculkRegenConstants.POINTS_PER_ABSORBED_HP;
        if (cost >= points) {
            absorbed = points / SculkRegenConstants.POINTS_PER_ABSORBED_HP;
            points = 0;
        } else {
            points -= (int) Math.ceil(cost);
        }
        float remaining = damage - absorbed;
        event.setNewDamage(remaining);

        data.setPoints(points);
        data.markHit(player.level().getGameTime());
        if (points > 0) {
            float maxHp = player.getMaxHealth();
            float healthAfter = player.getHealth() - remaining;
            boolean nearlyDead = healthAfter <= SculkRegenConstants.FULL_COVERAGE_HEARTS * 2F;
            data.setCoverage(nearlyDead ? 100F : maxHp > 0F ? remaining / maxHp * 100F : 0F);
        }
        sync(player);
    }

    /** Kept through death only when cyberware is ({@code KEEP_CYBERWARE}), as Create Cybernetics keeps implants. */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player clone = event.getEntity();
        if (!event.isWasDeath() || ConfigValues.KEEP_CYBERWARE) {
            SculkStorageData old = data(event.getOriginal());
            SculkStorageData copy = data(clone);
            copy.setPoints(old.getPoints());
            copy.setCoverage(event.isWasDeath() ? 0F : old.getCoverage());
        }
        if (clone instanceof ServerPlayer sp) sync(sp);
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sync(sp);
    }

    /** Others see the overlay too. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        Entity target = event.getTarget();
        if (target instanceof ServerPlayer tracked) sync(tracked);
    }
}
