package com.roll_54.roll_mod.compat.MBD2.machine;

import com.mojang.blaze3d.platform.NativeImage;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.theme.GuiRecolor;
import com.roll_54.roll_mod.minestar.theme.UiThemeState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * MI's orange auto-extract button, whole and square, in the colours the theme gives MI's own buttons: the theme
 * recolours MI's screens with a shader that does not run on LdLib's, so the same mapping is applied to a copy of the
 * button here ({@link GuiRecolor#recolor}). Rebuilt when the theme changes. Client only; render thread.
 */
@OnlyIn(Dist.CLIENT)
public final class MiButtonArt {

    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("modern_industrialization",
            "textures/gui/container/slot_atlas.png");
    public static final int SIZE = 20;

    private static final Map<Boolean, ResourceLocation> BUILT = new HashMap<>();
    private static int builtFor = Integer.MIN_VALUE;

    private MiButtonArt() {}

    /** The 20x20 texture of the button, lit while {@code on}; the atlas itself (and its region) if it cannot be built. */
    public static ResourceLocation extract(boolean on) {
        int version = UiThemeState.version();
        if (version != builtFor) {
            BUILT.clear();
            builtFor = version;
        }
        return BUILT.computeIfAbsent(on, MiButtonArt::build);
    }

    private static ResourceLocation build(boolean on) {
        ResourceLocation id = RollMod.id("dynamic/mi_extract_" + (on ? "on" : "off") + "_" + (builtFor & 0x7FFFFFFF));
        try (InputStream stream = Minecraft.getInstance().getResourceManager().getResourceOrThrow(ATLAS).open()) {
            NativeImage atlas = NativeImage.read(stream);
            NativeImage out = new NativeImage(SIZE, SIZE, true);
            var recolor = UiThemeState.get().recolor();
            int u = 20, v = on ? 38 : 18;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int abgr = atlas.getPixelRGBA(u + x, v + y);
                    // NativeImage holds ABGR; the mapping works on ARGB.
                    int argb = (abgr & 0xFF00FF00) | ((abgr & 0xFF) << 16) | ((abgr >> 16) & 0xFF);
                    int mapped = GuiRecolor.recolor(recolor, argb);
                    out.setPixelRGBA(x, y, (mapped & 0xFF00FF00) | ((mapped & 0xFF) << 16) | ((mapped >> 16) & 0xFF));
                }
            }
            atlas.close();
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(out));
            return id;
        } catch (Exception e) {
            RollMod.LOGGER.warn("[CropManager] could not build the themed MI button", e);
            return ATLAS;
        }
    }
}
