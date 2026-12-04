package com.roll_54.roll_mod.earlywindow;

import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.earlydisplay.SimpleFont;
import org.lwjgl.stb.STBTTAlignedQuad;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTTPackContext;
import org.lwjgl.stb.STBTTPackRange;
import org.lwjgl.stb.STBTTPackedchar;
import org.lwjgl.system.MemoryUtil;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL32C.*;
import static org.lwjgl.stb.STBTruetype.*;

/**
 * The loading screen's text font: the same Monocraft, size and metrics as NeoForge's early-window
 * {@link SimpleFont}, but baked with more than ASCII. NeoForge's bakes only codes 32-126 and drops
 * everything else, so Cyrillic captions came out blank. Monocraft itself has the Cyrillic block
 * (Russian and Ukrainian letters except Ґ/ґ, which are drawn as Г/г).
 *
 * <p>Must be created and used on the render thread (it makes a GL texture). Drawn with the element
 * shader's FONT type, which takes the texture's red channel as coverage — what this texture holds.
 */
final class EarlyFont {

    /** NeoForge's early window font, at the root of its earlydisplay jar (read as NeoForge does: its class loader). */
    private static final String FONT_FILE = "Monocraft.ttf";
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("roll_mod-earlywindow");
    /** As {@link SimpleFont}: glyphs are baked at 24 px, in framebuffer pixels. */
    private static final int FONT_SIZE = 24;
    /** Code point ranges to bake, first and last inclusive; the ones Monocraft lacks draw as '?'. */
    private static final int[][] RANGES = {
            {0x0020, 0x007E}, // ASCII
            {0x00A0, 0x00FF}, // Latin-1: « » ° · and accented letters
            {0x0400, 0x045F}, // Cyrillic: Ukrainian, Russian, Belarusian ...
            {0x2010, 0x2026}, // dashes, ‘ ’ “ ” quotes, …
            {0x2116, 0x2116}, // №
    };

    private record Glyph(int advance, int x0, int y0, int x1, int y1, float s0, float t0, float s1, float t1) {}

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final int texture;
    private final int lineSpacing;
    private final Glyph fallback;

    private EarlyFont(int texture, int lineSpacing, Map<Integer, Glyph> glyphs) {
        this.texture = texture;
        this.lineSpacing = lineSpacing;
        this.glyphs.putAll(glyphs);
        this.fallback = glyphs.get((int) '?');
    }

    /** Bakes the font, or null if Monocraft is not where NeoForge keeps it or will not pack. */
    @Nullable
    static EarlyFont bake() {
        byte[] bytes;
        ClassLoader loader = SimpleFont.class.getClassLoader();
        try (InputStream in = loader == null ? null : loader.getResourceAsStream(FONT_FILE)) {
            if (in == null) {
                LOGGER.warn("{} not found next to NeoForge's early display", FONT_FILE);
                return null;
            }
            bytes = in.readAllBytes();
        } catch (IOException e) {
            LOGGER.warn("Could not read {}", FONT_FILE, e);
            return null;
        }
        ByteBuffer ttf = MemoryUtil.memAlloc(bytes.length);
        try {
            ttf.put(bytes).flip();
            STBTTFontinfo info = STBTTFontinfo.malloc();
            try {
                if (!stbtt_InitFont(info, ttf)) {
                    LOGGER.warn("{} is not a font stb can read", FONT_FILE);
                    return null;
                }
                float[] ascent = new float[1], descent = new float[1], gap = new float[1];
                stbtt_GetScaledFontVMetrics(ttf, 0, FONT_SIZE, ascent, descent, gap);
                int lineSpacing = (int) (ascent[0] - descent[0] + gap[0]);
                // Only code points the font has: stb reports a range with any missing one as not packed.
                List<Integer> present = new ArrayList<>();
                for (int[] range : RANGES) {
                    for (int cp = range[0]; cp <= range[1]; cp++) {
                        if (cp == ' ' || stbtt_FindGlyphIndex(info, cp) != 0) present.add(cp);
                    }
                }
                int[] codepoints = present.stream().mapToInt(Integer::intValue).toArray();
                for (int size = 512; size <= 2048; size *= 2) {
                    EarlyFont font = pack(ttf, codepoints, size, lineSpacing);
                    if (font != null) return font;
                }
                LOGGER.warn("{} glyphs do not fit a 2048x2048 texture", FONT_FILE);
                return null;
            } finally {
                info.free();
            }
        } finally {
            MemoryUtil.memFree(ttf);
        }
    }

    /** Packs {@code codepoints} into a {@code size}x{@code size} texture; null when they do not fit. */
    @Nullable
    private static EarlyFont pack(ByteBuffer ttf, int[] codepoints, int size, int lineSpacing) {
        ByteBuffer bitmap = MemoryUtil.memCalloc(size * size);
        IntBuffer list = MemoryUtil.memAllocInt(codepoints.length);
        STBTTPackedchar.Buffer chars = STBTTPackedchar.malloc(codepoints.length);
        STBTTPackRange.Buffer ranges = STBTTPackRange.malloc(1);
        try {
            list.put(codepoints).flip();
            ranges.get(0).set(FONT_SIZE, 0, list, codepoints.length, chars, (byte) 1, (byte) 1);
            try (STBTTPackContext pc = STBTTPackContext.malloc()) {
                if (!stbtt_PackBegin(pc, bitmap, size, size, 0, 1, MemoryUtil.NULL)) return null;
                stbtt_PackSetOversampling(pc, 1, 1);
                boolean packed = stbtt_PackFontRanges(pc, ttf, 0, ranges);
                stbtt_PackEnd(pc);
                if (!packed) return null;
            }

            Map<Integer, Glyph> glyphs = new HashMap<>();
            try (STBTTAlignedQuad q = STBTTAlignedQuad.malloc()) {
                float[] x = new float[1], y = new float[1];
                for (int i = 0; i < codepoints.length; i++) {
                    x[0] = 0f;
                    y[0] = FONT_SIZE;
                    stbtt_GetPackedQuad(chars, size, size, i, x, y, q, true);
                    glyphs.put(codepoints[i], new Glyph((int) x[0], (int) q.x0(), (int) q.y0(), (int) q.x1(), (int) q.y1(),
                            q.s0(), q.t0(), q.s1(), q.t1()));
                }
            }

            int texture = glGenTextures();
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texture);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RED, size, size, 0, GL_RED, GL_UNSIGNED_BYTE, bitmap);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glBindTexture(GL_TEXTURE_2D, 0);
            return new EarlyFont(texture, lineSpacing, glyphs);
        } finally {
            chars.free();
            ranges.free();
            MemoryUtil.memFree(list);
            MemoryUtil.memFree(bitmap);
        }
    }

    int texture() {
        return texture;
    }

    int lineSpacing() {
        return lineSpacing;
    }

    int stringWidth(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            Glyph g = glyph(cp);
            if (g != null) width += g.advance();
        }
        return width;
    }

    /** Adds the text's quads, from its top-left corner {@code x, y}, to {@code bb} (begun as POS_TEX_COLOR quads). */
    void addText(SimpleBufferBuilder bb, int x, int y, String text, int abgr) {
        int pen = x;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            Glyph g = glyph(cp);
            if (g == null) continue;
            if (g.x1() > g.x0()) {
                int x0 = pen + g.x0(), x1 = pen + g.x1(), y0 = y + g.y0(), y1 = y + g.y1();
                bb.pos(x0, y0).tex(g.s0(), g.t0()).colour(abgr).endVertex();
                bb.pos(x1, y0).tex(g.s1(), g.t0()).colour(abgr).endVertex();
                bb.pos(x0, y1).tex(g.s0(), g.t1()).colour(abgr).endVertex();
                bb.pos(x1, y1).tex(g.s1(), g.t1()).colour(abgr).endVertex();
            }
            pen += g.advance();
        }
    }

    @Nullable
    private Glyph glyph(int cp) {
        if (cp == '\n' || cp == '\r' || cp == '\t') return glyphs.get((int) ' ');
        Glyph g = glyphs.get(cp);
        if (g != null) return g;
        // Monocraft has no Ґ/ґ: the letter it grew out of is the nearest.
        if (cp == 0x0490) return glyphs.getOrDefault(0x0413, fallback);
        if (cp == 0x0491) return glyphs.getOrDefault(0x0433, fallback);
        return fallback;
    }
}
