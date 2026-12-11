package com.roll_54.roll_mod_client.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.roll_54.roll_mod.RollMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.roll_54.roll_mod.compat.createcybernetics.sculk.SculkRegenConstants;
import java.util.Random;
import java.util.UUID;

/**
 * Client only. Per-player textures for {@link SculkSkinLayer}: the animated sculk strip (64 wide, one
 * 64×64 frame under another) with only the covered pixels kept.
 *
 * <p>Which pixels are covered comes from a fixed order per player: a few seed pixels picked by a
 * {@link Random} seeded with the player's UUID, then every other pixel by its distance to the nearest
 * seed (plus a little seeded jitter). Coverage N% keeps the first N% of that order, so the pattern
 * never changes between hits and only grows outward from the seeds as coverage rises.
 *
 * <p>A hit plays the strip's animation once (a hit stacking onto sculk still showing animates only
 * the pixels it adds), up to its last frame that holds sculk (the strip ends on
 * empty frames meant for looping), holds until {@link SculkRegenConstants#OVERLAY_HOLD_TICKS} after
 * the hit, then the sculk dissolves {@link #DISSOLVE_PIXELS_PER_TICK} pixels
 * a tick in a seeded random order, so it thins out sparsely instead of vanishing at once.
 */
final class SculkOverlayTextures {

    static final ResourceLocation WIDE = RollMod.id("textures/entity/cybernetic/skulked_protection.png");
    static final ResourceLocation SLIM = RollMod.id("textures/entity/cybernetic/skulked_protection_slim.png");

    private static final int SIZE = 64;
    /** Game ticks per animation frame, as the textures' .mcmeta ({@code frametime}). */
    private static final int FRAME_TIME = 2;
    private static final int SEEDS = 6;
    /** Covered pixels that vanish per tick once the animation has played. */
    private static final int DISSOLVE_PIXELS_PER_TICK = 3;

    private static final Map<ResourceLocation, NativeImage> SOURCES = new HashMap<>();
    /** Per source: frames that hold any sculk. The strip ends on empty frames, which are never shown. */
    private static final Map<ResourceLocation, Integer> SHOWN_FRAMES = new HashMap<>();
    private static final Map<String, Entry> ENTRIES = new HashMap<>();

    private SculkOverlayTextures() {}

    private static final class Entry {
        final DynamicTexture texture;
        final ResourceLocation id;
        final int[] order;
        /** Per covered pixel (same index as {@link #order}): when, 0..1 into the dissolve, it vanishes. */
        final float[] vanishAt;
        /** Per pixel (same index as {@link #order}): game time its animation started. */
        final long[] startTick;
        /** The hit {@link #startTick} was last updated for, and how many pixels were covered then. */
        long seenHit = Long.MIN_VALUE;
        int seenCovered;
        long drawnAt = Long.MIN_VALUE;
        int covered = -1;
        int removed = -1;

        Entry(DynamicTexture texture, ResourceLocation id, int[] order, float[] vanishAt) {
            this.texture = texture;
            this.id = id;
            this.order = order;
            this.vanishAt = vanishAt;
            this.startTick = new long[order.length];
        }
    }

    /** The texture to draw for {@code uuid} at {@code coverage} percent, or null if the source is missing. */
    @Nullable
    static ResourceLocation get(UUID uuid, boolean slim, float coverage, long lastHitTick, long gameTime) {
        ResourceLocation sourceId = slim ? SLIM : WIDE;
        NativeImage source = source(sourceId);
        if (source == null) return null;

        String key = uuid + (slim ? "_slim" : "_wide");
        Entry entry = ENTRIES.get(key);
        if (entry == null) {
            DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
            ResourceLocation id = RollMod.id(
                    "dynamic/sculk_overlay/" + uuid.toString().toLowerCase() + (slim ? "_slim" : "_wide"));
            Minecraft.getInstance().getTextureManager().register(id, texture);
            int[] order = order(uuid, source);
            entry = new Entry(texture, id, order, vanishAt(uuid, order.length));
            ENTRIES.put(key, entry);
        }

        // Timed from the hits themselves (server game time, synced). A hit that stacks onto sculk still
        // showing animates only the pixels it adds; the ones already there keep their frame. After the
        // hold the sculk breaks up, scattered pixel by pixel, until the skin is bare again.
        int frames = SHOWN_FRAMES.getOrDefault(sourceId, Math.max(1, source.getHeight() / SIZE));
        long animTicks = (long) frames * FRAME_TIME;
        long elapsed = Math.max(0, gameTime - lastHitTick);
        int covered = Math.round(Math.min(100F, coverage) / 100F * entry.order.length);
        if (lastHitTick != entry.seenHit) {
            boolean stacking = entry.seenHit != Long.MIN_VALUE
                    && entry.covered > 0 && entry.removed < entry.covered
                    && lastHitTick - entry.seenHit <= SculkRegenConstants.OVERLAY_HOLD_TICKS
                    && covered >= entry.seenCovered;
            int from = stacking ? entry.seenCovered : 0;
            for (int i = from; i < covered; i++) entry.startTick[i] = lastHitTick;
            entry.seenHit = lastHitTick;
            entry.seenCovered = covered;
            entry.drawnAt = Long.MIN_VALUE;
        } else if (covered > entry.seenCovered) {
            for (int i = entry.seenCovered; i < covered; i++) entry.startTick[i] = lastHitTick;
            entry.seenCovered = covered;
        }
        // Held whole for OVERLAY_HOLD_TICKS after the last hit (or until its animation ends, if longer).
        long holdEnd = Math.max(animTicks, SculkRegenConstants.OVERLAY_HOLD_TICKS);
        long afterHold = Math.max(0, elapsed - holdEnd);
        int removed = (int) Math.min(covered, afterHold * DISSOLVE_PIXELS_PER_TICK);
        if (removed >= covered) return null;
        boolean animating = elapsed < animTicks;
        if (covered != entry.covered || removed != entry.removed || (animating && gameTime != entry.drawnAt)
                || entry.drawnAt == Long.MIN_VALUE) {
            // The first `removed` covered pixels in this player's vanishing order are gone.
            boolean[] gone = new boolean[covered];
            if (removed > 0) {
                Integer[] byVanish = new Integer[covered];
                for (int i = 0; i < covered; i++) byVanish[i] = i;
                final float[] at = entry.vanishAt;
                Arrays.sort(byVanish, (x, y) -> Float.compare(at[x], at[y]));
                for (int i = 0; i < removed; i++) gone[byVanish[i]] = true;
            }
            NativeImage pixels = entry.texture.getPixels();
            if (pixels == null) return null;
            pixels.fillRect(0, 0, SIZE, SIZE, 0);
            for (int i = 0; i < covered; i++) {
                if (gone[i]) continue;
                int p = entry.order[i];
                int x = p % SIZE;
                int y = p / SIZE;
                int frame = (int) Math.min(frames - 1, Math.max(0, gameTime - entry.startTick[i]) / FRAME_TIME);
                pixels.setPixelRGBA(x, y, source.getPixelRGBA(x, frame * SIZE + y));
            }
            entry.texture.upload();
            entry.drawnAt = gameTime;
            entry.covered = covered;
            entry.removed = removed;
        }
        return entry.id;
    }

    /** Frees a player's textures once their coverage is back to 0. */
    static void release(UUID uuid) {
        for (String suffix : new String[]{"_slim", "_wide"}) {
            Entry entry = ENTRIES.remove(uuid + suffix);
            if (entry != null) Minecraft.getInstance().getTextureManager().release(entry.id);
        }
    }

    @Nullable
    private static NativeImage source(ResourceLocation id) {
        if (SOURCES.containsKey(id)) return SOURCES.get(id);
        NativeImage image = null;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(id);
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    image = NativeImage.read(in);
                }
            }
        } catch (Exception e) {
            RollMod.LOGGER.warn("Could not load sculk overlay texture {}", id, e);
        }
        SOURCES.put(id, image);
        if (image != null) SHOWN_FRAMES.put(id, shownFrames(image));
        return image;
    }

    /** Frames up to and including the last one that holds any sculk. */
    private static int shownFrames(NativeImage image) {
        int frames = Math.max(1, image.getHeight() / SIZE);
        for (int f = frames - 1; f > 0; f--) {
            for (int y = f * SIZE; y < f * SIZE + SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (((image.getPixelRGBA(x, y) >>> 24) & 0xFF) != 0) return f + 1;
                }
            }
        }
        return 1;
    }

    /** A scattered (not outward) vanishing order: a seeded random moment per covered pixel. */
    private static float[] vanishAt(UUID uuid, int count) {
        Random random = new Random(~(uuid.getMostSignificantBits() * 31 + uuid.getLeastSignificantBits()));
        float[] at = new float[count];
        for (int i = 0; i < count; i++) at[i] = random.nextFloat();
        return at;
    }

    /** Pixels that are drawn in any frame, in covering order for this player. */
    private static int[] order(UUID uuid, NativeImage source) {
        int frames = Math.max(1, source.getHeight() / SIZE);
        List<Integer> eligible = new ArrayList<>();
        for (int p = 0; p < SIZE * SIZE; p++) {
            int x = p % SIZE;
            int y = p / SIZE;
            for (int f = 0; f < frames; f++) {
                if (((source.getPixelRGBA(x, f * SIZE + y) >>> 24) & 0xFF) != 0) {
                    eligible.add(p);
                    break;
                }
            }
        }
        if (eligible.isEmpty()) return new int[0];

        Random random = new Random(uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits());
        int[] seeds = new int[SEEDS];
        for (int i = 0; i < SEEDS; i++) seeds[i] = eligible.get(random.nextInt(eligible.size()));

        int n = eligible.size();
        double[] distance = new double[n];
        Integer[] index = new Integer[n];
        for (int i = 0; i < n; i++) {
            int p = eligible.get(i);
            double best = Double.MAX_VALUE;
            for (int seed : seeds) {
                double dx = (p % SIZE) - (seed % SIZE);
                double dy = (p / SIZE) - (seed / SIZE);
                best = Math.min(best, Math.sqrt(dx * dx + dy * dy));
            }
            distance[i] = best + random.nextDouble() * 3.0;
            index[i] = i;
        }
        Arrays.sort(index, (a, b) -> Double.compare(distance[a], distance[b]));
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = eligible.get(index[i]);
        return order;
    }
}
