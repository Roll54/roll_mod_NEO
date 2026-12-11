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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.network.payload.CyberwareEnabledStatePayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Injection, damage absorption, keeping through death and syncing of the Sculk Powered Regeneration Unit. */
@EventBusSubscriber(modid = RollMod.MODID)
public final class SculkRegenEvents {

    private SculkRegenEvents() {}

    /**
     * Installed. Its on/off switch in the cyberware wheel only starts the regeneration burst
     * ({@link #onPlayerTick}), so the passive part (hearts, absorption, injections) ignores it.
     */
    public static boolean hasUnit(Player player) {
        return player != null && InstalledCyberwareChecks.find(player, ItemRegistry.HEARTUPGRADE_SCULK_REGENERATION.get()) != null;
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
     * {@link SculkRegenConstants#FULL_COVERAGE_HEARTS} hearts or fewer; a hit within {@link SculkRegenConstants#OVERLAY_HOLD_TICKS} of the last adds to its coverage, a later one replaces it.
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

        long now = player.level().getGameTime();
        // Still showing (inside the hold): this hit's share adds to what is already there.
        boolean stacking = data.getCoverage() > 0F
                && now - data.getLastHitTick() <= SculkRegenConstants.OVERLAY_HOLD_TICKS;
        float previous = stacking ? data.getCoverage() : 0F;
        data.setPoints(points);
        data.markHit(now);
        if (points > 0) {
            float maxHp = player.getMaxHealth();
            float healthAfter = player.getHealth() - remaining;
            boolean nearlyDead = healthAfter <= SculkRegenConstants.FULL_COVERAGE_HEARTS * 2F;
            float share = maxHp > 0F ? remaining / maxHp * 100F : 0F;
            data.setCoverage(nearlyDead ? 100F : previous + share);
        }
        sync(player);
    }

    private static final String BURST_END = "roll_mod_sculk_burst_end";
    private static final String COOLDOWN_END = "roll_mod_sculk_burst_cd_end";
    /** Set once the unit has been seen installed, so a fresh install starts switched off, not bursting. */
    private static final String SEEN = "roll_mod_sculk_burst_seen";

    /**
     * Wheel-activated burst. The cyberware wheel (and its server handler) flips the implant's slot
     * enabled flag ({@link PlayerCyberwareData#isEnabled}); switching the unit on heals
     * {@link SculkRegenConstants#BURST_HEAL_FRACTION} of max HP each second for
     * {@link SculkRegenConstants#BURST_TICKS}, then switches it off and starts
     * {@link SculkRegenConstants#BURST_COOLDOWN_TICKS}. Switching it on during the cooldown is undone.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag tag = player.getPersistentData();
        long now = player.level().getGameTime();
        InstalledCyberwareChecks.Location at =
                InstalledCyberwareChecks.find(player, ItemRegistry.HEARTUPGRADE_SCULK_REGENERATION.get());
        if (at == null) {
            if (tag.contains(SEEN)) tag.remove(SEEN);
            if (tag.contains(BURST_END)) endBurst(player, tag, now, null);
            return;
        }
        PlayerCyberwareData cw = player.getData(ModAttachments.CYBERWARE);
        if (!tag.getBoolean(SEEN)) {
            tag.putBoolean(SEEN, true);
            if (tag.getLong(BURST_END) <= 0) {
                setSwitch(player, cw, at, false);
                return;
            }
        }
        boolean on = cw.isEnabled(at.slot(), at.index());
        long burstEnd = tag.getLong(BURST_END);

        if (burstEnd > 0) {
            if (!on || now >= burstEnd) {
                endBurst(player, tag, now, on ? at : null);
                return;
            }
            if ((burstEnd - now) % 20 == 0) {
                player.heal(player.getMaxHealth() * SculkRegenConstants.BURST_HEAL_FRACTION);
            }
            return;
        }
        if (!on) return;
        long cdEnd = tag.getLong(COOLDOWN_END);
        if (now < cdEnd) {
            setSwitch(player, cw, at, false);
            player.displayClientMessage(Component.translatable("message.roll_mod.sculk_burst.cooldown",
                    (cdEnd - now + 19) / 20), true);
            return;
        }
        tag.remove(COOLDOWN_END);
        tag.putLong(BURST_END, now + SculkRegenConstants.BURST_TICKS);
        player.heal(player.getMaxHealth() * SculkRegenConstants.BURST_HEAL_FRACTION);
        player.displayClientMessage(Component.translatable("message.roll_mod.sculk_burst.started"), true);
    }

    private static void endBurst(ServerPlayer player, CompoundTag tag, long now, InstalledCyberwareChecks.Location switchOff) {
        tag.remove(BURST_END);
        tag.putLong(COOLDOWN_END, now + SculkRegenConstants.BURST_COOLDOWN_TICKS);
        if (switchOff != null) setSwitch(player, player.getData(ModAttachments.CYBERWARE), switchOff, false);
        player.displayClientMessage(Component.translatable("message.roll_mod.sculk_burst.ended"), true);
    }

    /** Sets the wheel switch the way Create Cybernetics' own toggle does: data, dirty, and the client's copy. */
    private static void setSwitch(ServerPlayer player, PlayerCyberwareData cw, InstalledCyberwareChecks.Location at, boolean on) {
        if (cw.isEnabled(at.slot(), at.index()) == on) return;
        cw.setEnabled(at.slot(), at.index(), on);
        cw.setDirty();
        PacketDistributor.sendToPlayer(player, new CyberwareEnabledStatePayload(at.slot().name(), at.index(), on));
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
