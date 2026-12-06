package com.roll_54.roll_mod.compat.MBD2.machine;

import com.mojang.blaze3d.platform.NativeImage;
import com.roll_54.roll_mod.RollMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * An empty slot's hint drawn as the smithing table draws its templates: only the outline of the item that goes in,
 * in grey. Built once per item texture from the texture itself (its shape's edge pixels), so no image of its own is
 * shipped. Client only; render thread.
 */
@OnlyIn(Dist.CLIENT)
public final class GhostOutline {

    /** The smithing table's empty-slot grey. */
    private static final int OUTLINE_ABGR = 0xFF8B8B8B;

    private static final Map<String, ResourceLocation> BUILT = new HashMap<>();

    private GhostOutline() {}

    /** The outline texture of {@code image} (e.g. {@code minecraft:textures/item/bone_meal.png}); the image itself if it cannot be read. */
    public static ResourceLocation of(String image) {
        ResourceLocation done = BUILT.get(image);
        if (done != null) return done;
        ResourceLocation source = ResourceLocation.parse(image);
        ResourceLocation id = RollMod.id("dynamic/ghost/" + source.getNamespace() + "/"
                + source.getPath().replace(".png", "").replace('/', '_'));
        try {
            build(source, id);
            BUILT.put(image, id);
            return id;
        } catch (Exception e) {
            RollMod.LOGGER.warn("[CropManager] could not outline {}", image, e);
            BUILT.put(image, source);
            return source;
        }
    }

    private static void build(ResourceLocation source, ResourceLocation id) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        NativeImage in;
        try (InputStream stream = mc.getResourceManager().getResourceOrThrow(source).open()) {
            in = NativeImage.read(stream);
        }
        int w = in.getWidth(), h = in.getHeight();
        NativeImage out = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean edge = solid(in, x, y) && (!solid(in, x - 1, y) || !solid(in, x + 1, y)
                        || !solid(in, x, y - 1) || !solid(in, x, y + 1));
                out.setPixelRGBA(x, y, edge ? OUTLINE_ABGR : 0);
            }
        }
        in.close();
        mc.getTextureManager().register(id, new DynamicTexture(out));
    }

    private static boolean solid(NativeImage image, int x, int y) {
        if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight()) return false;
        return (image.getPixelRGBA(x, y) >>> 24) > 0x20;
    }
}
