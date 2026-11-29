package com.roll_54.roll_mod.items.cyberware;

import com.perigrine3.createcybernetics.item.generic.BaseAutoinjectorItem;
import com.roll_54.roll_mod.compat.createcybernetics.sculk.SculkRegenEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Sculk Injection ("skulked injection"): an autoinjector, used like Create Cybernetics' own, that
 * fills the Sculk Powered Regeneration Unit. Only a player with the unit can be injected; anyone else
 * is refused, so the injection is not used up. It carries no effects, so a spinal injector never fires it.
 */
public class SculkInjectionItem extends BaseAutoinjectorItem {

    public SculkInjectionItem(Properties properties) {
        super(properties);
    }

    @Override
    protected Optional<String> getDescriptionTranslationKey() {
        return Optional.of("item.roll_mod.sculk_injection.desc");
    }

    @Override
    public List<MobEffectInstance> getSpinalInjectionEffects(ItemStack stack) {
        return List.of();
    }

    @Override
    protected boolean shouldManualInject(Player user, LivingEntity target, ItemStack stack) {
        return target instanceof Player player && SculkRegenEvents.hasUnit(player);
    }

    @Override
    protected void applyInjection(Player user, LivingEntity target, ItemStack stack) {
        if (target instanceof ServerPlayer player) SculkRegenEvents.inject(player);
    }
}
