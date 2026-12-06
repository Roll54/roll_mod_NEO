package com.roll_54.roll_mod_client.mixin.crops;

import com.agricraft.agricraft.api.codecs.AgriMutation;
import com.agricraft.agricraft.compat.jei.CropMutationCategory;
import com.roll_54.roll_mod.compat.argicraft.CropBreedingSettings;
import com.roll_54.roll_mod.compat.argicraft.MutagenGated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * JEI's (and TEI's) mutation page names the mutagen requirement of a {@code needs_mutagen} mutation
 * ({@link MutagenGated}). AgriCraft's category doesn't draw anything itself, so this adds the
 * {@code draw} override: a centred, wrapped note in the free space under the crop-stick picture.
 */
@Mixin(value = CropMutationCategory.class, remap = false)
public abstract class JeiCropMutationNeedsMutagenMixin implements IRecipeCategory<AgriMutation> {

    /** The page is 128 wide; the picture ends around y 72. */
    @Unique
    private static final int roll_mod$WIDTH = 128;
    @Unique
    private static final int roll_mod$TEXT_TOP = 80;
    @Unique
    private static final int roll_mod$TEXT_WIDTH = 120;
    @Unique
    private static final int roll_mod$COLOUR = 0xFF9C1C1C;

    @Override
    public void draw(AgriMutation mutation, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        if (!MutagenGated.needsMutagen(mutation)) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = font.split(Component.translatable(
                "gui.roll_mod.mutation.needs_mutagen.detail", CropBreedingSettings.MUTAGEN_GATE), roll_mod$TEXT_WIDTH);
        int y = roll_mod$TEXT_TOP;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, (roll_mod$WIDTH - font.width(line)) / 2, y, roll_mod$COLOUR, false);
            y += font.lineHeight + 1;
        }
    }
}
