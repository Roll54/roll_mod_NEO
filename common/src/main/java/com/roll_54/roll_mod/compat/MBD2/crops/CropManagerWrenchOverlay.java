package com.roll_54.roll_mod.compat.MBD2.crops;

import aztech.modern_industrialization.machines.MachineOverlay;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.MBD2.machine.RollMBD2Machines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;

/**
 * MI's wrench grid on a Crop Manager: holding a wrench, the face looked at is split into MI's zones, the one under the
 * cursor lit green — the middle picks that face as the item side, an edge the face next to it
 * ({@link MachineOverlay#findHitSide}, which {@link CropManagerWrench} uses on the click too).
 */
@EventBusSubscriber(modid = RollMod.MODID, value = Dist.CLIENT)
public final class CropManagerWrenchOverlay {

    private static final float LIFT = 0.002f;

    private CropManagerWrenchOverlay() {}

    @SubscribeEvent
    public static void onBlockOutline(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.getMainHandItem().is(CropManagerWrench.WRENCHES)) return;
        BlockHitResult hit = event.getTarget();
        BlockPos pos = hit.getBlockPos();
        BlockEntity blockEntity = mc.level.getBlockEntity(pos);
        if (blockEntity == null) return;
        MBDMachine machine = IMachine.ofMachine(blockEntity)
                .filter(MBDMachine.class::isInstance).map(MBDMachine.class::cast).orElse(null);
        if (machine == null || !RollMBD2Machines.isCropManager(machine.getDefinition().id())) return;

        Direction face = hit.getDirection();
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        double[] uv = faceUv(local, face);
        double[] zones = MachineOverlay.ZONES;
        int iu = zone(uv[0], zones), iv = zone(uv[1], zones);

        PoseStack poseStack = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        poseStack.pushPose();
        poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        Matrix4f matrix = poseStack.last().pose();

        // As MI: every zone of the face tinted, blue, the one under the cursor green, at 0.3 alpha.
        VertexConsumer quads = event.getMultiBufferSource().getBuffer(RenderType.debugQuads());
        for (int a = 0; a < zones.length - 1; a++) {
            for (int b = 0; b < zones.length - 1; b++) {
                boolean hovered = a == iu && b == iv;
                quad(matrix, quads, face, (float) zones[a], (float) zones[b], (float) zones[a + 1], (float) zones[b + 1],
                        hovered);
            }
        }

        // The zone lines.
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (int i = 1; i < zones.length - 1; i++) {
            float z = (float) zones[i];
            line(poseStack, lines, face, z, 0, z, 1);
            line(poseStack, lines, face, 0, z, 1, z);
        }
        poseStack.popPose();
    }

    /** The hit's two in-face coordinates, in the same axes {@link #point} maps back. */
    private static double[] faceUv(Vec3 local, Direction face) {
        return switch (face.getAxis()) {
            case Y -> new double[]{local.x, local.z};
            case Z -> new double[]{local.x, local.y};
            case X -> new double[]{local.z, local.y};
        };
    }

    private static int zone(double value, double[] zones) {
        for (int i = 0; i < zones.length - 1; i++) if (value < zones[i + 1]) return i;
        return zones.length - 2;
    }

    /** A point on {@code face} at in-face {@code u, v}, lifted off it. */
    private static float[] point(Direction face, float u, float v) {
        float out = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + LIFT : -LIFT;
        return switch (face.getAxis()) {
            case Y -> new float[]{u, out, v};
            case Z -> new float[]{u, v, out};
            case X -> new float[]{out, v, u};
        };
    }

    /** One zone, once: the debug quads are drawn from both sides, so a second winding would double the tint. */
    private static void quad(Matrix4f matrix, VertexConsumer consumer, Direction face, float u0, float v0, float u1, float v1,
                             boolean hovered) {
        float[][] corners = {point(face, u0, v0), point(face, u0, v1), point(face, u1, v1), point(face, u1, v0)};
        for (float[] c : corners) {
            consumer.addVertex(matrix, c[0], c[1], c[2]).setColor(0f, hovered ? 1f : 0f, hovered ? 0f : 1f, 0.3f);
        }
    }

    private static void line(PoseStack poseStack, VertexConsumer consumer, Direction face, float u0, float v0, float u1, float v1) {
        float[] a = point(face, u0, v0), b = point(face, u1, v1);
        float nx = b[0] - a[0], ny = b[1] - a[1], nz = b[2] - a[2];
        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose, a[0], a[1], a[2]).setColor(0f, 0f, 0f, 0.4f).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, b[0], b[1], b[2]).setColor(0f, 0f, 0f, 0.4f).setNormal(pose, nx, ny, nz);
    }
}
