package com.roll_54.roll_mod.items.cyberware;

import com.perigrine3.createcybernetics.api.CyberwareDurabilityCategory;
import com.perigrine3.createcybernetics.api.CyberwareRepairType;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.util.CyberwareAttributeHelper;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.createcybernetics.sculk.SculkRegenConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * Sculk Powered Regeneration Unit: a wetware HEART implant (it replaces the heart, like Create
 * Cybernetics' Sculk Heart) giving {@link SculkRegenConstants#BONUS_HEARTS} extra hearts. Its sculk
 * storage, filled by the Sculk Injection, absorbs part of each hit
 * ({@link com.roll_54.roll_mod.compat.createcybernetics.sculk.SculkRegenEvents}).
 */
public class SculkRegenerationUnitItem extends Item implements ICyberwareItem {

    public static final String HEALTH_MODIFIER = "roll_mod_sculk_regeneration_health";

    private final int humanityCost;

    public SculkRegenerationUnitItem(Properties properties, int humanityCost) {
        super(properties);
        this.humanityCost = humanityCost;
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.HEART);
    }

    @Override
    public boolean replacesOrgan() {
        return true;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of(CyberwareSlot.HEART);
    }

    @Override
    public int getHumanityCost() {
        return humanityCost;
    }

    @Override
    public CyberwareRepairType getRepairType(ItemStack installedStack, CyberwareSlot slot) {
        return CyberwareRepairType.BIOLOGICAL;
    }

    @Override
    public CyberwareDurabilityCategory getDurabilityCategory(ItemStack installedStack, CyberwareSlot slot) {
        return CyberwareDurabilityCategory.WETWARE;
    }

    @Override
    public int getMaxCyberwareDurability(ItemStack installedStack, CyberwareSlot slot) {
        return 1000;
    }

    /** Listed in Create Cybernetics' toggle wheel: switching it on starts the regeneration burst. */
    @Override
    public boolean isToggleableByWheel(ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public void onInstalled(LivingEntity entity) {
        CyberwareAttributeHelper.applyModifier(entity, HEALTH_MODIFIER);
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        CyberwareAttributeHelper.removeModifier(entity, HEALTH_MODIFIER);
    }

    @Override
    public void onTick(LivingEntity entity) {
    }

    static {
        CyberwareAttributeHelper.registerModifierDynamicAttribute(
                HEALTH_MODIFIER,
                Attributes.MAX_HEALTH.unwrapKey().orElseThrow().location(),
                ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "sculk_regeneration_health"),
                SculkRegenConstants.BONUS_HEARTS * 2.0,
                AttributeModifier.Operation.ADD_VALUE);
    }
}
