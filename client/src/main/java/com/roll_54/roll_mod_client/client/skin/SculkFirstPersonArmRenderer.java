package com.roll_54.roll_mod_client.client.skin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.roll_54.roll_mod_client.RollModClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;

import java.util.List;

/**
 * First-person counterpart to {@link SculkSkinLayer}: draws the same sculk texture over the held arm
 * and sleeve. The vanilla arm is drawn here first (the event fires before it), then the overlay on top, and also over a cyberware arm that
 * {@link CyberwareFirstPersonArmRenderer} has taken over (hence receiving cancelled events, last).
 */
@EventBusSubscriber(modid = RollModClient.MODID, value = Dist.CLIENT)
public final class SculkFirstPersonArmRenderer {
    private SculkFirstPersonArmRenderer() {}

    /** Set while we draw the plain arm: NeoForge's renderRight/LeftHand fires this event again. */
    private static boolean drawingArm;

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onRenderArm(RenderArmEvent event) {
        if (drawingArm) return;
        AbstractClientPlayer player = event.getPlayer();
        if (player == null || player.isInvisible()) return;

        ResourceLocation texture = SculkSkinLayer.currentTexture(player);
        if (texture == null) return;

        EntityRenderer<? super AbstractClientPlayer> renderer =
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) return;

        // The event fires before vanilla draws the arm, and vanilla's arm at the same depth would cover
        // the overlay. So unless another renderer (the cyberware arm) has already drawn it, draw the
        // vanilla arm here first and cancel vanilla's.
        if (!event.isCanceled()) {
            event.setCanceled(true);
            drawingArm = true;
            try {
                if (event.getArm() == HumanoidArm.RIGHT) {
                    playerRenderer.renderRightHand(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
                } else {
                    playerRenderer.renderLeftHand(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), player);
                }
            } finally {
                drawingArm = false;
            }
        }

        PlayerModel<AbstractClientPlayer> model = playerRenderer.getModel();
        BodyRegion region = event.getArm() == HumanoidArm.RIGHT ? BodyRegion.RIGHT_ARM : BodyRegion.LEFT_ARM;
        List<ModelPart> parts = region.parts(model);
        boolean[] prevVisible = new boolean[parts.size()];

        HumanoidModel.ArmPose prevRightPose = model.rightArmPose;
        HumanoidModel.ArmPose prevLeftPose = model.leftArmPose;
        boolean prevCrouching = model.crouching;
        float prevSwimAmount = model.swimAmount;
        float prevAttackTime = model.attackTime;

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        try {
            // The arm's first-person pose, as vanilla's renderHand sets it up.
            model.attackTime = 0.0F;
            model.crouching = false;
            model.swimAmount = 0.0F;
            model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
            model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
            model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

            VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(texture));
            for (int i = 0; i < parts.size(); i++) {
                ModelPart part = parts.get(i);
                prevVisible[i] = part.visible;
                part.visible = true;
                part.render(poseStack, vc, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            }
        } finally {
            for (int i = 0; i < parts.size(); i++) parts.get(i).visible = prevVisible[i];
            model.rightArmPose = prevRightPose;
            model.leftArmPose = prevLeftPose;
            model.crouching = prevCrouching;
            model.swimAmount = prevSwimAmount;
            model.attackTime = prevAttackTime;
            poseStack.popPose();
        }
    }
}
