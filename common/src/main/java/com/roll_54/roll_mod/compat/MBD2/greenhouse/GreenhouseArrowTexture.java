package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.roll_54.roll_mod.RollMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Client only. The greenhouse's progress arrow ({@code textures/gui/arrow_progress.png}, 24×16),
 * drawn at its own size on whole pixels and cut, not stretched, to the width it is given: the
 * progress bar shrinks its fill element, so a cut draws the arrow filling from the left.
 */
final class GreenhouseArrowTexture implements IGuiTexture {

    static final int WIDTH = 24;
    static final int HEIGHT = 16;
    private static final ResourceLocation ARROW = RollMod.id("textures/gui/arrow_progress.png");

    private final float shade;

    /** {@code shade} 1 for the fill, lower for the dim empty arrow behind it. */
    GreenhouseArrowTexture(float shade) {
        this.shade = shade;
    }

    @Override
    public void draw(GuiGraphics g, float mouseX, float mouseY, float x, float y, float w, float h, float partialTicks) {
        int width = Math.min(WIDTH, Math.round(w));
        if (width <= 0) return;
        g.setColor(shade, shade, shade, 1f);
        g.blit(ARROW, (int) Math.floor(x), (int) Math.floor(y), 0, 0, width, HEIGHT, WIDTH, HEIGHT);
        g.setColor(1f, 1f, 1f, 1f);
    }
}
