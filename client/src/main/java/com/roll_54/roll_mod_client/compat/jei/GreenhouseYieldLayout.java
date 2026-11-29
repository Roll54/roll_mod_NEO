package com.roll_54.roll_mod_client.compat.jei;

import com.roll_54.roll_mod.compat.MBD2.greenhouse.GreenhouseGrowth;
import com.roll_54.roll_mod.compat.MBD2.greenhouse.GreenhouseSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The EV Greenhouse yield page's layout, shared by its JEI and EMI versions so both keep every line inside the page:
 * the label column is as wide as its widest label, each product column as wide as its widest number (wider than a
 * slot), and the header and the two lines under the table wrap within the page instead of running past its edge.
 * The page's height counts the wrapped lines.
 */
public final class GreenhouseYieldLayout {

    public static final int WIDTH = 176, SLOT = 18, LINE = 10, PAD = 4;
    /** Where the table starts: under the seed and product slots. */
    public static final int TOP = 3 + SLOT + 4;
    private static final int GAP = 6;

    private GreenhouseYieldLayout() {}

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    /** A row's label: the gains and how many harvests they give. */
    public static String label(int[] group) {
        return group[0] + "-" + group[1] + " ×" + GreenhouseGrowth.harvestRolls(group[0]);
    }

    /** A table number, short enough for its column: whole numbers plain, else one decimal (none from 100 up). */
    public static String value(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.05) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.ROOT, v >= 100 ? "%.0f" : "%.1f", v);
    }

    /** Width of one product column: the widest number it can hold, or a slot, whichever is wider. */
    public static int column() {
        return Math.max(SLOT, font().width("00.0") + 4);
    }

    /** Left edge of the product columns: right of the widest row label. */
    public static int productsX() {
        int w = 0;
        for (int[] group : GreenhouseYieldRecipe.GAIN_GROUPS) w = Math.max(w, font().width(label(group)));
        return Math.max(PAD + SLOT + GAP, PAD + w + GAP);
    }

    /** How many products fit across the page. */
    public static int maxProducts() {
        return Math.max(1, (WIDTH - PAD - productsX()) / column());
    }

    /** The left edge of product {@code i}'s slot, centred in its column. */
    public static int slotX(int i) {
        return productsX() + i * column() + (column() - SLOT) / 2;
    }

    /** The centre of product {@code i}'s column, where its numbers stand. */
    public static int columnCentre(int i) {
        return productsX() + i * column() + column() / 2;
    }

    public static List<FormattedCharSequence> wrap(Component text) {
        return font().split(text, WIDTH - 2 * PAD);
    }

    public static Component header() {
        return Component.translatable("jei.roll_mod.ev_greenhouse_yield.header");
    }

    public static Component cycle(long growth1, long growth10) {
        return Component.translatable("jei.roll_mod.ev_greenhouse_yield.cycle",
                GreenhouseYieldRecipe.time(growth1), GreenhouseYieldRecipe.time(growth10));
    }

    public static Component energy() {
        return Component.translatable("jei.roll_mod.ev_greenhouse_yield.energy",
                String.format(Locale.ROOT, "%,d", GreenhouseSettings.RECIPE_EU));
    }

    /** Where the table's first row is, under the wrapped header. */
    public static int firstRowY() {
        return TOP + wrap(header()).size() * LINE;
    }

    /** Where the lines under the table start. */
    public static int footerY() {
        return firstRowY() + GreenhouseYieldRecipe.GAIN_GROUPS.length * LINE + 3;
    }

    /** The lines under the table, wrapped: the regrowth times, then the energy. */
    public static List<FormattedCharSequence> footer(long growth1, long growth10, List<Boolean> dimOut) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (FormattedCharSequence l : wrap(cycle(growth1, growth10))) {
            lines.add(l);
            dimOut.add(false);
        }
        for (FormattedCharSequence l : wrap(energy())) {
            lines.add(l);
            dimOut.add(true);
        }
        return lines;
    }

    /** The page's height for the longest times a plant can show, so every recipe fits. */
    public static int height() {
        int footer = wrap(Component.translatable("jei.roll_mod.ev_greenhouse_yield.cycle", "99:59", "99:59")).size()
                + wrap(energy()).size();
        return footerY() + footer * LINE + PAD;
    }

    /** Body text: the theme's text colour. */
    public static int text() {
        return ThemedText.accent(0xFF404040, 0xFFFFFFFF);
    }

    /** Muted text, never grey on a dark panel. */
    public static int dim() {
        return ThemedText.muted(0xFF707070);
    }
}
