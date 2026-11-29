package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Client only. The greenhouse's progress arrow: Modern Industrialization's own machine arrow
 * ({@code modern_industrialization:textures/gui/progress_bar/arrow.png}, 20×40: the empty arrow on top, the filled
 * one under it), the same every MI machine shows; roll_mod ships no arrow of its own for it. Drawn at its own size on
 * whole pixels and cut, not stretched, to the width it is given: the progress bar shrinks its fill element, so a cut
 * draws the arrow filling from the left.
 */
final class GreenhouseArrowTexture implements IGuiTexture {

    static final int WIDTH = 20;
    static final int HEIGHT = 20;
    private static final ResourceLocation ARROW =
            ResourceLocation.fromNamespaceAndPath("modern_industrialization", "textures/gui/progress_bar/arrow.png");

    private final boolean filled;

    /** {@code filled}: the bright fill; otherwise the empty arrow behind it. */
    GreenhouseArrowTexture(boolean filled) {
        this.filled = filled;
    }

    @Override
    public void draw(GuiGraphics g, float mouseX, float mouseY, float x, float y, float w, float h, float partialTicks) {
        int width = Math.min(WIDTH, Math.round(w));
        if (width <= 0) return;
        g.blit(ARROW, (int) Math.floor(x), (int) Math.floor(y), 0, filled ? HEIGHT : 0, width, HEIGHT, WIDTH, 2 * HEIGHT);
    }
}
