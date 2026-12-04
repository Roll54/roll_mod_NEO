package com.roll_54.roll_mod.earlywindow;

import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The player bases shown behind the loading screen, all listed in the one file
 * {@code common/src/main/resources/assets/roll_mod/loading/slides.json} (built into the earlywindow
 * jar only), an array with one object per slide:
 * <pre>
 * [
 *   {
 *     "image": "spawn.png",            // next to slides.json; PNG or JPG
 *     "date": "Season 3",              // which ModernTech season it is from
 *     "description": "Spawn Megabase", // the building's name
 *     "authors": "Roll54, Lorp_ooo",   // who built it
 *     "winner": true                   // optional: won a build contest (default false)
 *   }
 * ]
 * </pre>
 * Keys are matched case-insensitively. The early window's font has Latin letters only.
 */
final class Slides {

    static final String DIR = "/roll_mod-loading/";
    static final String FILE = "slides.json";
    private static final Logger LOGGER = LoggerFactory.getLogger("roll_mod-earlywindow");

    /** @param winner the build won a build contest; marked on its caption */
    record Slide(String image, String date, String description, String authors, boolean winner) {}

    /** A decoded image, RGBA, ready for upload; {@link #free} once uploaded. */
    record Pixels(ByteBuffer data, int width, int height) {
        void free() {
            STBImage.stbi_image_free(data);
        }
    }

    private Slides() {}

    /** Every slide in {@link #FILE}, shuffled — a new order each launch. */
    static List<Slide> loadShuffled() {
        List<Slide> slides = new ArrayList<>();
        String json = readText(FILE);
        if (json == null) {
            LOGGER.warn("No {} in the jar; the loading screen has no slides", FILE);
            return slides;
        }
        List<Map<String, String>> entries;
        try {
            entries = parseArrayOfFlatObjects(json);
        } catch (IllegalArgumentException e) {
            LOGGER.warn("{} is not valid JSON: {}", FILE, e.getMessage());
            return slides;
        }
        for (int n = 0; n < entries.size(); n++) {
            Map<String, String> fields = entries.get(n);
            String image = fields.get("image");
            if (image == null || image.isBlank()) {
                LOGGER.warn("Loading slide #{} in {} has no \"image\"; skipped", n + 1, FILE);
                continue;
            }
            slides.add(new Slide(image.trim(), fields.getOrDefault("date", ""),
                    fields.getOrDefault("description", ""), fields.getOrDefault("authors", ""),
                    "true".equalsIgnoreCase(fields.getOrDefault("winner", "").trim())));
        }
        Collections.shuffle(slides);
        return slides;
    }

    /** Decodes an image from the jar, or null if it is missing or not a PNG/JPG stb can read. */
    @Nullable
    static Pixels decode(String file) {
        byte[] bytes = readBytes(file);
        if (bytes == null) {
            LOGGER.warn("Loading image {} is not in the jar", file);
            return null;
        }
        ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
        try {
            encoded.put(bytes).flip();
            int[] w = new int[1], h = new int[1], channels = new int[1];
            ByteBuffer data = STBImage.stbi_load_from_memory(encoded, w, h, channels, 4);
            if (data == null) {
                LOGGER.warn("Loading image {} could not be decoded: {}", file, STBImage.stbi_failure_reason());
                return null;
            }
            return new Pixels(data, w[0], h[0]);
        } finally {
            MemoryUtil.memFree(encoded);
        }
    }

    @Nullable
    private static String readText(String file) {
        byte[] bytes = readBytes(file);
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }

    @Nullable
    private static byte[] readBytes(String file) {
        try (InputStream in = Slides.class.getResourceAsStream(DIR + file)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            LOGGER.warn("Could not read {}", file, e);
            return null;
        }
    }

    /**
     * A JSON array of objects with string values — all the slide list is. No JSON library is
     * reachable this early, and this one shape does not need one. Non-string values are kept as
     * their raw text.
     */
    static List<Map<String, String>> parseArrayOfFlatObjects(String json) {
        List<Map<String, String>> out = new ArrayList<>();
        int[] i = {0};
        skipSpace(json, i);
        expect(json, i, '[');
        skipSpace(json, i);
        if (peek(json, i) == ']') {
            next(json, i);
        } else {
            while (true) {
                skipSpace(json, i);
                out.add(parseFlatObject(json, i));
                skipSpace(json, i);
                char c = next(json, i);
                if (c == ']') break;
                if (c != ',') throw new IllegalArgumentException("expected ',' or ']' at " + (i[0] - 1));
            }
        }
        skipSpace(json, i);
        if (i[0] < json.length()) throw new IllegalArgumentException("unexpected text after ']' at " + i[0]);
        return out;
    }

    private static Map<String, String> parseFlatObject(String json, int[] i) {
        Map<String, String> out = new HashMap<>();
        expect(json, i, '{');
        skipSpace(json, i);
        if (peek(json, i) == '}') {
            next(json, i);
            return out;
        }
        while (true) {
            skipSpace(json, i);
            String key = readString(json, i);
            skipSpace(json, i);
            expect(json, i, ':');
            skipSpace(json, i);
            String value;
            if (peek(json, i) == '"') {
                value = readString(json, i);
            } else {
                int start = i[0];
                while (i[0] < json.length() && ",}".indexOf(json.charAt(i[0])) < 0) i[0]++;
                value = json.substring(start, i[0]).trim();
            }
            out.put(key.toLowerCase(java.util.Locale.ROOT), value);
            skipSpace(json, i);
            char c = next(json, i);
            if (c == '}') return out;
            if (c != ',') throw new IllegalArgumentException("expected ',' or '}' at " + (i[0] - 1));
        }
    }

    private static String readString(String s, int[] i) {
        expect(s, i, '"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = next(s, i);
            if (c == '"') return sb.toString();
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = next(s, i);
            switch (e) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    if (i[0] + 4 > s.length()) throw new IllegalArgumentException("bad \\u escape");
                    sb.append((char) Integer.parseInt(s.substring(i[0], i[0] + 4), 16));
                    i[0] += 4;
                }
                default -> sb.append(e);
            }
        }
    }

    private static void skipSpace(String s, int[] i) {
        while (i[0] < s.length() && Character.isWhitespace(s.charAt(i[0]))) i[0]++;
    }

    private static char peek(String s, int[] i) {
        if (i[0] >= s.length()) throw new IllegalArgumentException("unexpected end");
        return s.charAt(i[0]);
    }

    private static char next(String s, int[] i) {
        char c = peek(s, i);
        i[0]++;
        return c;
    }

    private static void expect(String s, int[] i, char c) {
        if (next(s, i) != c) throw new IllegalArgumentException("expected '" + c + "' at " + (i[0] - 1));
    }
}
