package com.roll_54.roll_mod_client.mixin.crops;

import com.agricraft.agricraft.api.codecs.AgriMutation;
import com.agricraft.agricraft.compat.emi.CropMutationRecipe;
import com.roll_54.roll_mod.compat.argicraft.CropBreedingSettings;
import com.roll_54.roll_mod.compat.argicraft.MutagenGated;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * EMI's (and TEI's) one-row mutation recipe gets a second row for a {@code needs_mutagen} mutation
 * ({@link MutagenGated}): a short red "Needs mutagen" under the arrow, with the full requirement as its
 * tooltip (the row is only 125 px wide).
 */
@Mixin(value = CropMutationRecipe.class, remap = false)
public abstract class EmiCropMutationNeedsMutagenMixin {

    @Unique
    private static final int roll_mod$ROW_HEIGHT = 18;
    @Unique
    private static final int roll_mod$NOTE_HEIGHT = 11;
    @Unique
    private static final int roll_mod$WIDTH = 125;
    @Unique
    private static final int roll_mod$COLOUR = 0xFFFF5555;

    @Unique
    private boolean roll_mod$needsMutagen;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void roll_mod$rememberGate(ResourceLocation id, AgriMutation mutation, CallbackInfo ci) {
        this.roll_mod$needsMutagen = MutagenGated.needsMutagen(mutation);
    }

    @Inject(method = "getDisplayHeight", at = @At("RETURN"), cancellable = true)
    private void roll_mod$roomForNote(CallbackInfoReturnable<Integer> cir) {
        if (this.roll_mod$needsMutagen) {
            cir.setReturnValue(cir.getReturnValueI() + roll_mod$NOTE_HEIGHT);
        }
    }

    @Inject(method = "addWidgets", at = @At("TAIL"))
    private void roll_mod$addNote(WidgetHolder widgets, CallbackInfo ci) {
        if (!this.roll_mod$needsMutagen) {
            return;
        }
        Component note = Component.translatable("gui.roll_mod.mutation.needs_mutagen");
        int width = Minecraft.getInstance().font.width(note);
        int x = (roll_mod$WIDTH - width) / 2;
        int y = roll_mod$ROW_HEIGHT + 2;
        widgets.addText(note, x, y, roll_mod$COLOUR, true);
        widgets.addTooltipText(List.of(Component.translatable("gui.roll_mod.mutation.needs_mutagen.detail",
                CropBreedingSettings.MUTAGEN_GATE)), x, y, width, roll_mod$NOTE_HEIGHT - 2);
    }
}
