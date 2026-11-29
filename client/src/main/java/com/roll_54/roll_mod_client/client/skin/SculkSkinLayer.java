package com.roll_54.roll_mod_client.client.skin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.roll_54.roll_mod.data.RMMAttachment;
import com.roll_54.roll_mod.compat.createcybernetics.sculk.SculkStorageData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * The Sculk Powered Regeneration Unit's skin overlay: covers the share of the skin given by the
 * synced coverage (last hit ÷ max HP), on the wide or slim sculk texture to match the player's model.
 */
public final class SculkSkinLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public SculkSkinLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /**
     * The sculk texture to draw on {@code player} right now, or null when there is nothing to show.
     * Shared with the first-person arm ({@link SculkFirstPersonArmRenderer}).
     */
    static ResourceLocation currentTexture(AbstractClientPlayer player) {
        if (!player.hasData(RMMAttachment.SCULK_STORAGE)) return null;
        SculkStorageData data = player.getData(RMMAttachment.SCULK_STORAGE);
        float coverage = data.getPoints() > 0 ? data.getCoverage() : 0F;
        if (coverage <= 0F) {
            SculkOverlayTextures.release(player.getUUID());
            return null;
        }
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        return SculkOverlayTextures.get(player.getUUID(), slim, coverage, data.getLastHitTick(), player.level().getGameTime());
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        Entity cam = Minecraft.getInstance().getCameraEntity();
        if (cam instanceof Player viewer ? player.isInvisibleTo(viewer) : player.isInvisible()) return;

        ResourceLocation texture = currentTexture(player);
        if (texture == null) return;

        var vc = buffer.getBuffer(RenderType.entityTranslucent(texture));
        this.getParentModel().renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }
}
