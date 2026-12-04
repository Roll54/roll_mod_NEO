package com.roll_54.roll_mod.minestar.theme;

import com.mojang.blaze3d.platform.NativeImage;
import com.roll_54.roll_mod.RollMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Extreme Sound Muffler's window sheet with rounded corners, drawn in its place while the theme recolours the screen.
 * ESM draws its window, arrow boxes, title bar, list well, Recent button, search field, bin and speaker buttons and the
 * inventory button straight from its sheet, all in a square, Windows 95 bevel; on a themed screen beside vanilla's
 * rounded buttons they looked out of place. This copy takes each bevelled box's corner pixel off (it shows the panel
 * behind instead), as vanilla's buttons have, so the recolour then gives them the theme's tones with rounded corners.
 * The icons inside the buttons are left as they are.
 *
 * @deprecated the theme no longer touches Extreme Sound Muffler at all ({@link GuiRecolor}); kept, not deleted.
 */
@Deprecated
@OnlyIn(Dist.CLIENT)
public final class EsmRoundedSheet {

    private static final ResourceLocation LIGHT =
            ResourceLocation.fromNamespaceAndPath("extremesoundmuffler", "textures/gui/sm_gui.png");
    private static final ResourceLocation DARK =
            ResourceLocation.fromNamespaceAndPath("extremesoundmuffler", "textures/gui/sm_gui_dark.png");

    /** Per original sheet, its rounded copy; the original itself once building failed. */
    private static final Map<ResourceLocation, ResourceLocation> BUILT = new HashMap<>();

    /** Where the icons are (bin, speaker on the window; the small button icons under it): no corner taken there. */
    private static final int[][] ICONS = {{207, 180, 220, 194}, {230, 180, 245, 194}, {32, 202, 42, 212},
            {44, 203, 53, 211}, {32, 214, 42, 222}, {44, 214, 53, 222}, {54, 204, 70, 234}};

    private EsmRoundedSheet() {}

    public static boolean applies(@Nullable ResourceLocation texture) {
        return LIGHT.equals(texture) || DARK.equals(texture);
    }

    /** The rounded copy of {@code texture}, built once. Render thread. */
    public static ResourceLocation rounded(ResourceLocation texture) {
        ResourceLocation done = BUILT.get(texture);
        if (done != null) return done;
        ResourceLocation id = RollMod.id("dynamic/esm_rounded_" + (DARK.equals(texture) ? "dark" : "light"));
        try {
            build(texture, id);
            BUILT.put(texture, id);
            return id;
        } catch (Exception e) {
            RollMod.LOGGER.warn("[Theme] could not round Extreme Sound Muffler's sheet {}", texture, e);
            BUILT.put(texture, texture);
            return texture;
        }
    }

    private static void build(ResourceLocation texture, ResourceLocation id) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        NativeImage image;
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(texture).open()) {
            image = NativeImage.read(in);
        }
        int w = image.getWidth(), h = image.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = image.getPixelRGBA(x, y);
        int[] out = px.clone();
        java.util.Set<Integer> edges = DARK.equals(texture) ? DARK_EDGES : LIGHT_EDGES;
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                if (inIcon(x, y) || !bevel(px[y * w + x], edges)) continue;
                boolean left = bevel(px[y * w + x - 1], edges), right = bevel(px[y * w + x + 1], edges);
                boolean up = bevel(px[(y - 1) * w + x], edges), down = bevel(px[(y + 1) * w + x], edges);
                // A box's corner: its edge runs on one side and one way only (right and down for the top-left corner,
                // and so on), with what is outside the box on the other two sides.
                int outside;
                if (right && down && !left && !up) outside = px[y * w + x - 1];
                else if (left && down && !right && !up) outside = px[y * w + x + 1];
                else if (right && up && !left && !down) outside = px[y * w + x - 1];
                else if (left && up && !right && !down) outside = px[y * w + x + 1];
                else continue;
                out[y * w + x] = outside;
            }
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, out[y * w + x]);
        mc.getTextureManager().register(id, new DynamicTexture(image));
    }

    private static boolean inIcon(int x, int y) {
        for (int[] b : ICONS) if (x >= b[0] && x < b[2] && y >= b[1] && y < b[3]) return true;
        return false;
    }

    /** The colours ESM draws its boxes' edges in: highlights, shadows and their corner greys, per sheet. */
    private static final java.util.Set<Integer> LIGHT_EDGES = java.util.Set.of(0xFFFFFF, 0xF9F9F9, 0x343434, 0x8A8A8A,
            0x373737, 0x555555);
    private static final java.util.Set<Integer> DARK_EDGES = java.util.Set.of(0x6B6B6B, 0x212121, 0x333333, 0x303030,
            0x2F2F2F);

    /** Whether an (ABGR) pixel is an opaque edge of one of ESM's boxes; its panel fill, wells and icons are not. */
    private static boolean bevel(int abgr, java.util.Set<Integer> edges) {
        if ((abgr >>> 24) != 0xFF) return false;
        int rgb = ((abgr & 0xFF) << 16) | (abgr & 0xFF00) | ((abgr >> 16) & 0xFF);
        return edges.contains(rgb);
    }
}
