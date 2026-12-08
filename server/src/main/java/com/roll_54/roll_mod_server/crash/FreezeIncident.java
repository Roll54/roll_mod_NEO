package com.roll_54.roll_mod_server.crash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Why a chunk was frozen: recorded by {@link ChunkFreezer} at the moment it freezes one, saved with the freeze
 * ({@link FrozenChunksData}) and shown by the client's freeze details screen ({@code FreezeIncidentScreen}, which reads
 * the tag {@link #toTag} writes — the two sides share only this NBT shape, since :common can't see this class).
 *
 * <pre>
 * {dim, x, z, millis, tick, cause: "EXCEPTION" | "ENTITY_OVERLOAD" | "MANUAL", data: {…}}
 *   EXCEPTION       data: {class, message, trace: [line…], frames, truncated, target?: {kind, id, x, y, z, phase}}
 *   ENTITY_OVERLOAD data: {total, limit, top: [{id, count}…]}
 *   MANUAL          data: {name, uuid?}            (no uuid: the console)
 * </pre>
 */
public record FreezeIncident(String dimension, int chunkX, int chunkZ, long millis, long gameTime, Cause cause) {

    /** Stack frames kept at most, over the whole cause chain. */
    static final int MAX_FRAMES = 64;
    static final int MAX_MESSAGE = 2000;
    static final int TOP_TYPES = 10;

    public sealed interface Cause permits Exception, EntityOverload, Manual {
        String type();

        CompoundTag toTag();
    }

    /** What was ticking when it threw. {@code kind}: ENTITY, BLOCK_ENTITY, BLOCK or FLUID. */
    public record Target(String kind, String id, BlockPos pos, String phase) {
        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("kind", kind);
            tag.putString("id", id);
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            tag.putString("phase", phase);
            return tag;
        }

        static Target fromTag(CompoundTag tag) {
            return new Target(tag.getString("kind"), tag.getString("id"),
                    new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")), tag.getString("phase"));
        }
    }

    public record Exception(String className, String message, List<String> trace, int totalFrames, boolean truncated,
                            @Nullable Target target) implements Cause {
        @Override
        public String type() {
            return "EXCEPTION";
        }

        /** {@code t} as {@code printStackTrace} would write it (frames and "Caused by:" lines), at most {@link #MAX_FRAMES} frames. */
        static Exception of(Throwable t, @Nullable Target target) {
            List<String> lines = new ArrayList<>();
            int kept = 0, total = 0;
            Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Throwable cur = t; cur != null && seen.add(cur); cur = cur.getCause()) {
                if (cur != t) lines.add("Caused by: " + cur);
                for (StackTraceElement frame : cur.getStackTrace()) {
                    total++;
                    if (kept < MAX_FRAMES) {
                        lines.add("\tat " + frame);
                        kept++;
                    }
                }
            }
            String message = t.getMessage() == null ? "" : t.getMessage();
            if (message.length() > MAX_MESSAGE) message = message.substring(0, MAX_MESSAGE) + "…";
            return new Exception(t.getClass().getName(), message, List.copyOf(lines), total, kept < total, target);
        }

        @Override
        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("class", className);
            tag.putString("message", message);
            ListTag lines = new ListTag();
            trace.forEach(line -> lines.add(StringTag.valueOf(line)));
            tag.put("trace", lines);
            tag.putInt("frames", totalFrames);
            tag.putBoolean("truncated", truncated);
            if (target != null) tag.put("target", target.toTag());
            return tag;
        }

        static Exception fromTag(CompoundTag tag) {
            ListTag list = tag.getList("trace", Tag.TAG_STRING);
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) lines.add(list.getString(i));
            return new Exception(tag.getString("class"), tag.getString("message"), List.copyOf(lines),
                    tag.getInt("frames"), tag.getBoolean("truncated"),
                    tag.contains("target", Tag.TAG_COMPOUND) ? Target.fromTag(tag.getCompound("target")) : null);
        }
    }

    public record TypeCount(String id, int count) {}

    /** {@code top}: the most common entity types in the chunk, most first, at most {@link #TOP_TYPES}. */
    public record EntityOverload(int total, List<TypeCount> top, int limit) implements Cause {
        @Override
        public String type() {
            return "ENTITY_OVERLOAD";
        }

        @Override
        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("total", total);
            tag.putInt("limit", limit);
            ListTag list = new ListTag();
            for (TypeCount type : top) {
                CompoundTag row = new CompoundTag();
                row.putString("id", type.id());
                row.putInt("count", type.count());
                list.add(row);
            }
            tag.put("top", list);
            return tag;
        }

        static EntityOverload fromTag(CompoundTag tag) {
            ListTag list = tag.getList("top", Tag.TAG_COMPOUND);
            List<TypeCount> top = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                CompoundTag row = list.getCompound(i);
                top.add(new TypeCount(row.getString("id"), row.getInt("count")));
            }
            return new EntityOverload(tag.getInt("total"), List.copyOf(top), tag.getInt("limit"));
        }
    }

    /** Paused by staff; {@code uuid} is null for the console. */
    public record Manual(String name, @Nullable UUID uuid) implements Cause {
        @Override
        public String type() {
            return "MANUAL";
        }

        @Override
        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("name", name);
            if (uuid != null) tag.putUUID("uuid", uuid);
            return tag;
        }

        static Manual fromTag(CompoundTag tag) {
            return new Manual(tag.getString("name"), tag.hasUUID("uuid") ? tag.getUUID("uuid") : null);
        }
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", dimension);
        tag.putInt("x", chunkX);
        tag.putInt("z", chunkZ);
        tag.putLong("millis", millis);
        tag.putLong("tick", gameTime);
        tag.putString("cause", cause.type());
        tag.put("data", cause.toTag());
        return tag;
    }

    /** The incident in {@code tag}, or null when there is none or it can't be read: the details screen then says legacy. */
    @Nullable
    public static FreezeIncident fromTag(@Nullable CompoundTag tag) {
        if (tag == null || !tag.contains("cause", Tag.TAG_STRING) || !tag.contains("data", Tag.TAG_COMPOUND)) return null;
        try {
            CompoundTag data = tag.getCompound("data");
            Cause cause = switch (tag.getString("cause").toUpperCase(Locale.ROOT)) {
                case "EXCEPTION" -> Exception.fromTag(data);
                case "ENTITY_OVERLOAD" -> EntityOverload.fromTag(data);
                case "MANUAL" -> Manual.fromTag(data);
                default -> null;
            };
            return cause == null ? null : new FreezeIncident(tag.getString("dim"), tag.getInt("x"), tag.getInt("z"),
                    tag.getLong("millis"), tag.getLong("tick"), cause);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
