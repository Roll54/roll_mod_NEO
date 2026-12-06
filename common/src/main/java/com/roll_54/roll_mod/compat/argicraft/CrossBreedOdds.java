package com.roll_54.roll_mod.compat.argicraft;

import com.agricraft.agricraft.api.AgriApi;
import com.agricraft.agricraft.api.codecs.AgriMutation;
import com.agricraft.agricraft.api.crop.AgriCrop;
import com.agricraft.agricraft.api.genetic.AgriAllele;
import com.agricraft.agricraft.api.genetic.AgriGenePair;
import com.agricraft.agricraft.api.plant.AgriPlant;
import com.agricraft.agricraft.common.block.CropBlock;
import com.agricraft.agricraft.common.block.SprinklerBlock;
import com.agricraft.agricraft.common.block.entity.CropBlockEntity;
import com.agricraft.agricraft.common.util.LangUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * What a cross crop stick will get within the next minute, worked out exactly from AgriCraft's
 * breeding rules plus roll_mod's (crops wiki §4, §6, §11.7). Shown by the Crop Analyzer implant only.
 *
 * <p>Growth ticks come from vanilla random ticking ({@code randomTickSpeed / 4096} per game tick) and from
 * every sprinkler that can reach the sticks ({@code SprinklerGrowthMixin}'s capped chance once per sweep);
 * as a Poisson stream of {@code λ} ticks a minute with a success chance {@code q} per tick, something
 * appears within a minute with {@code 1 − e^(−λq)}, and each outcome takes its share {@code q_x / q} of that
 * (the first success replaces the sticks, so outcomes never stack).
 *
 * <p>One growth tick on cross sticks is either a weed tick ({@code shouldWeedsActivate}: 50 % × the
 * sticks' material factor, herbicide or not) or a breeding tick. A breeding tick takes the mature
 * neighbours, most fertile first, and rolls each one's fertility on its own; every subset of survivors
 * is enumerated here. One survivor clones ({@code cloneable} and {@code spread_chance}); two or more
 * combine the first two: a random species allele from each, then one mutation of that allele pair
 * picked by AgriCraft's random {@code min} and rolled against its {@code chance} (a {@code needs_mutagen}
 * one only when both parents have the mutagen); otherwise the child's species is the dominant of the two
 * alleles. Mutations the mutagen gate blocks are listed apart, with the chance they would have if both parents had it (a hit
 * only takes from the plain child, so the overall chance is the same either way).
 *
 * <p>Runs on the client with the server's tick speed and AgriCraft config ({@link CropOddsSettings}).
 * Random ticks only reach chunks near a player, and a sprinkler without water adds nothing; neither is
 * visible here, so the figures assume a loaded chunk and watered sprinklers.
 */
public final class CrossBreedOdds {

    /** Set by the client: whether the local player has a Crop Analyzer in their eyes. */
    private static BooleanSupplier viewer = () -> false;

    /** At most this many outcome lines; the rest are folded into one. */
    private static final int MAX_LINES = 8;
    private static final double MINUTE_TICKS = 1200;
    /** {@code SprinklerBlockEntity}: a 7x7 sweep, one column a tick, up to 5 blocks below the sprinkler. */
    private static final int SPRINKLER_RADIUS = 3;
    private static final int SPRINKLER_DEPTH = 5;
    private static final int SPRINKLER_SWEEP_TICKS = 49;

    private CrossBreedOdds() {
    }

    public static void setViewer(BooleanSupplier check) {
        viewer = check;
    }

    public static boolean shouldShow() {
        return viewer.getAsBoolean();
    }

    private enum Kind { CLONE, CHILD, MUTATION }

    private record Outcome(Kind kind, String species) {
    }

    /** Per breeding tick: what can come out, and mutations the mutagen gate blocks (as if it didn't). */
    private record Breeding(Map<Outcome, Double> odds, Map<String, Double> blocked) {
    }

    public static void addTooltip(CropBlockEntity sticks, List<Component> tooltip) {
        CropOddsSettings settings = CropOddsSettings.current();
        double weedShare = weedTickChance(sticks, settings);
        Breeding breeding = breedingOdds(sticks, settings);
        int sprinklers = sprinklersReaching(sticks);
        double vanillaPerMinute = MINUTE_TICKS * settings.randomTickSpeed() / 4096.0;
        double ticksPerMinute = vanillaPerMinute + sprinklers * sprinklerTicksPerMinute(settings);

        // q: chance one growth tick puts something on the sticks.
        double perTick = 0;
        for (double p : breeding.odds.values()) perTick += p;
        perTick *= 1 - weedShare;
        double perMinute = 1 - Math.exp(-ticksPerMinute * perTick);
        // Share of the minute's chance each outcome gets, per unit of per-breeding-tick odds.
        double scale = perTick > 0 ? perMinute * (1 - weedShare) / perTick : 0;

        line(tooltip, Component.translatable("message.roll_mod.magnifying.odds.header"), ChatFormatting.AQUA);
        line(tooltip, sprinklers > 0
                ? Component.translatable("message.roll_mod.magnifying.odds.ticks.sprinklers",
                        decimal(ticksPerMinute), sprinklers)
                : Component.translatable("message.roll_mod.magnifying.odds.ticks", decimal(ticksPerMinute)),
                ChatFormatting.GRAY);
        if (perMinute <= 0) {
            line(tooltip, Component.translatable(ticksPerMinute <= 0
                    ? "message.roll_mod.magnifying.odds.no_ticks"
                    : "message.roll_mod.magnifying.odds.none"), ChatFormatting.RED);
        } else {
            line(tooltip, Component.translatable("message.roll_mod.magnifying.odds.anything",
                    percent(perMinute), duration(1 / (ticksPerMinute * perTick))), ChatFormatting.GREEN);
        }
        if (weedShare > 0) {
            line(tooltip, Component.translatable("message.roll_mod.magnifying.odds.weeds", percent(weedShare)),
                    ChatFormatting.DARK_GREEN);
        }

        List<Map.Entry<Outcome, Double>> sorted = new ArrayList<>(breeding.odds.entrySet());
        sorted.sort(Map.Entry.<Outcome, Double>comparingByValue().reversed());
        double rest = 0;
        int restCount = 0;
        for (int i = 0; i < sorted.size(); i++) {
            Outcome outcome = sorted.get(i).getKey();
            double p = sorted.get(i).getValue() * scale;
            if (p <= 0) continue;
            if (i >= MAX_LINES - 1 && sorted.size() > MAX_LINES) {
                rest += p;
                restCount++;
                continue;
            }
            String key = switch (outcome.kind()) {
                case CLONE -> "message.roll_mod.magnifying.odds.clone";
                case CHILD -> "message.roll_mod.magnifying.odds.child";
                case MUTATION -> "message.roll_mod.magnifying.odds.mutation";
            };
            ChatFormatting colour = switch (outcome.kind()) {
                case CLONE -> ChatFormatting.YELLOW;
                case CHILD -> ChatFormatting.WHITE;
                case MUTATION -> ChatFormatting.LIGHT_PURPLE;
            };
            outcomeLine(tooltip, Component.translatable(key, LangUtils.plantName(outcome.species()), percent(p)), colour);
        }
        if (restCount > 0) {
            outcomeLine(tooltip, Component.translatable("message.roll_mod.magnifying.odds.more", restCount, percent(rest)),
                    ChatFormatting.GRAY);
        }

        if (!breeding.blocked.isEmpty()) {
            line(tooltip, Component.translatable("message.roll_mod.magnifying.odds.blocked",
                    CropBreedingSettings.MUTAGEN_GATE), ChatFormatting.RED);
            List<Map.Entry<String, Double>> blocked = new ArrayList<>(breeding.blocked.entrySet());
            blocked.sort(Map.Entry.<String, Double>comparingByValue().reversed());
            for (Map.Entry<String, Double> entry : blocked) {
                outcomeLine(tooltip, Component.translatable("message.roll_mod.magnifying.odds.blocked_entry",
                        LangUtils.plantName(entry.getKey()), percent(entry.getValue() * scale)), ChatFormatting.LIGHT_PURPLE);
            }
        }
    }

    // ── The odds ────────────────────────────────────────────────────────

    /** Chance a growth tick on these (plantless) sticks is spent on weeds instead of breeding. */
    static double weedTickChance(CropBlockEntity sticks, CropOddsSettings settings) {
        if (settings.disableWeeds() || sticks.getLevel() == null) {
            return 0;
        }
        double material = switch (sticks.getBlockState().getValue(CropBlock.STICK_VARIANT)) {
            case IRON -> 0.7;
            case OBSIDIAN -> 0.4;
            case WOODEN -> 1.0;
        };
        return 0.5 * Math.min(1.0, material);
    }

    /** Outcome → chance, given that the tick is a breeding tick. What is left over is "nothing". */
    private static Breeding breedingOdds(CropBlockEntity sticks, CropOddsSettings settings) {
        Breeding breeding = new Breeding(new LinkedHashMap<>(), new LinkedHashMap<>());
        // AgriCraft's own pick: mature neighbours, sorted by fertility (stable, N/E/S/W on ties).
        List<AgriCrop> candidates = sticks.streamNeighbours()
                .filter(AgriCrop::hasPlant)
                .filter(AgriCrop::canBeHarvested)
                .filter(crop -> !settings.onlyFertileCropsSpread() || crop.isFertile())
                .sorted(Comparator.comparingInt((AgriCrop crop) -> crop.getGenome().getFertility()).reversed())
                .toList();
        int n = candidates.size();
        double[] pass = new double[n];
        for (int i = 0; i < n; i++) {
            pass[i] = fertilityPass(candidates.get(i), settings);
        }
        for (int mask = 1; mask < (1 << n); mask++) {
            double p = 1;
            int first = -1;
            int second = -1;
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) {
                    p *= pass[i];
                    if (first < 0) first = i;
                    else if (second < 0) second = i;
                } else {
                    p *= 1 - pass[i];
                }
            }
            if (p <= 0) continue;
            if (second < 0) {
                addClone(breeding.odds, candidates.get(first), p, settings);
            } else {
                addCombine(breeding, candidates.get(first), candidates.get(second), p);
            }
        }
        return breeding;
    }

    /** {@code rollFertility} with roll_mod's reference max of 10 (AgriCrossBreedEngineMixin). */
    private static double fertilityPass(AgriCrop crop, CropOddsSettings settings) {
        int max = CropBreedingSettings.STAT_REFERENCE_MAX;
        int trait = crop.getGenome().getFertility();
        long boosted = Math.min(max, Math.round(trait * settings.mutationChanceMultiplier()));
        return Math.max(0, Math.min(1, boosted / (double) max));
    }

    private static void addClone(Map<Outcome, Double> odds, AgriCrop parent, double p, CropOddsSettings settings) {
        AgriPlant plant = parent.getPlant();
        boolean maCloning = settings.mysticalAgricultureCloning()
                && parent.getPlantId().startsWith("mysticalagriculture:");
        if (!plant.allowsCloning(parent.getGrowthStage()) && !maCloning) {
            return;
        }
        double spread = CropBreeding.spreadChance(plant.getSpreadChance(parent.getGrowthStage()));
        add(odds, new Outcome(Kind.CLONE, parent.getPlantId()), p * spread);
    }

    private static void addCombine(Breeding breeding, AgriCrop a, AgriCrop b, double p) {
        boolean mutagenOk = CropBreeding.canMutate(a, b);
        AgriGenePair<String> geneA = a.getGenome().getSpeciesGene();
        AgriGenePair<String> geneB = b.getGenome().getSpeciesGene();
        List<AgriAllele<String>> allelesA = List.of(geneA.getDominant(), geneA.getRecessive());
        List<AgriAllele<String>> allelesB = List.of(geneB.getDominant(), geneB.getRecessive());
        for (AgriAllele<String> first : allelesA) {
            for (AgriAllele<String> second : allelesB) {
                double pair = p * 0.25;
                double mutated = 0;
                List<AgriMutation> mutations = AgriApi.getMutationsFromParents(first.trait(), second.trait()).toList();
                int count = mutations.size();
                for (int k = 0; k < count; k++) {
                    double chance = CropBreeding.mutationChance(mutations.get(k).chance());
                    double hit = pair * pickChance(k, count) * chance;
                    String child = mutations.get(k).child().toString();
                    if (mutagenOk || !MutagenGated.needsMutagen(mutations.get(k))) {
                        add(breeding.odds, new Outcome(Kind.MUTATION, child), hit);
                        mutated += hit;
                    } else if (hit > 0) {
                        breeding.blocked.merge(child, hit, Double::sum);
                    }
                }
                String species = new AgriGenePair<>(geneA.getGene(), first, second).getDominant().trait();
                add(breeding.odds, new Outcome(Kind.CHILD, species), pair - mutated);
            }
        }
    }

    // ── Growth ticks ────────────────────────────────────────────────────

    /**
     * Sprinklers whose sweep reaches the sticks: up to 5 blocks above, within 3 sideways, with nothing but
     * air or other growable blocks in between (any other block ends the sprinkler's column).
     */
    private static int sprinklersReaching(CropBlockEntity sticks) {
        Level level = sticks.getLevel();
        if (level == null) {
            return 0;
        }
        BlockPos origin = sticks.getBlockPos();
        int found = 0;
        for (int dx = -SPRINKLER_RADIUS; dx <= SPRINKLER_RADIUS; dx++) {
            for (int dz = -SPRINKLER_RADIUS; dz <= SPRINKLER_RADIUS; dz++) {
                for (int dy = 1; dy <= SPRINKLER_DEPTH; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (!(level.getBlockState(pos).getBlock() instanceof SprinklerBlock)) {
                        continue;
                    }
                    if (columnOpen(level, pos, dy)) {
                        found++;
                    }
                }
            }
        }
        return found;
    }

    private static boolean columnOpen(Level level, BlockPos sprinkler, int depth) {
        for (int k = 1; k < depth; k++) {
            BlockState state = level.getBlockState(sprinkler.below(k));
            if (!state.isAir() && !(state.getBlock() instanceof BonemealableBlock)) {
                return false;
            }
        }
        return true;
    }

    /** One sprinkler's extra growth ticks a minute, with {@code SprinklerGrowthMixin}'s cap. */
    private static double sprinklerTicksPerMinute(CropOddsSettings settings) {
        int period = Math.max(SPRINKLER_SWEEP_TICKS, settings.sprinklerInterval());
        double chance = Math.min(settings.sprinklerGrowthChance(), period * settings.randomTickSpeed() / 4096.0);
        return Math.max(0, chance) * MINUTE_TICKS / period;
    }

    /**
     * AgriCraft picks the mutation with {@code stream.min} and a comparator that answers at random, so
     * each later element replaces the running pick half the time: the k-th (0-based) of n wins with
     * {@code ½^(n−k)}, the first with {@code ½^(n−1)}.
     */
    private static double pickChance(int k, int n) {
        return k == 0 ? Math.pow(0.5, n - 1) : Math.pow(0.5, n - k);
    }

    private static void add(Map<Outcome, Double> odds, Outcome outcome, double p) {
        if (p > 0) {
            odds.merge(outcome, p, Double::sum);
        }
    }

    // ── Formatting ──────────────────────────────────────────────────────

    private static String percent(double p) {
        double value = p * 100;
        if (value > 0 && value < 0.1) return "<0.1%";
        String text = String.format(Locale.ROOT, "%.1f", value);
        if (text.endsWith(".0")) text = text.substring(0, text.length() - 2);
        return text + "%";
    }

    private static String decimal(double value) {
        String text = String.format(Locale.ROOT, value < 10 ? "%.2f" : "%.1f", value);
        return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
    }

    /** A mean wait in minutes, as seconds, minutes or hours. */
    private static Component duration(double minutes) {
        if (minutes < 1) {
            return Component.translatable("message.roll_mod.magnifying.odds.seconds", Math.max(1, Math.round(minutes * 60)));
        }
        if (minutes < 120) {
            return Component.translatable("message.roll_mod.magnifying.odds.minutes", decimal(minutes));
        }
        return Component.translatable("message.roll_mod.magnifying.odds.hours", decimal(minutes / 60));
    }

    private static void line(List<Component> tooltip, Component line, ChatFormatting colour) {
        tooltip.add(Component.literal("  ").append(line).withStyle(colour));
    }

    private static void outcomeLine(List<Component> tooltip, Component line, ChatFormatting colour) {
        tooltip.add(Component.literal("    ").append(line).withStyle(colour));
    }
}
