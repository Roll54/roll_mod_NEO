package com.roll_54.roll_mod.compat.createcybernetics.sculk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Per-player sculk storage of the Sculk Powered Regeneration Unit, and the skin overlay's coverage
 * (the last hit after reduction ÷ max HP, 0..100). Points at 0 always mean no coverage.
 */
public final class SculkStorageData {

    public static final Codec<SculkStorageData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("points", 0).forGetter(SculkStorageData::getPoints),
            Codec.FLOAT.optionalFieldOf("coverage", 0F).forGetter(SculkStorageData::getCoverage),
            Codec.LONG.optionalFieldOf("last_hit_tick", 0L).forGetter(SculkStorageData::getLastHitTick)
    ).apply(i, SculkStorageData::new));

    public static final StreamCodec<ByteBuf, SculkStorageData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SculkStorageData::getPoints,
            ByteBufCodecs.FLOAT, SculkStorageData::getCoverage,
            ByteBufCodecs.VAR_LONG, SculkStorageData::getLastHitTick,
            SculkStorageData::new);

    private int points;
    private float coverage;
    /**
     * Game time of the last absorbed hit. The client times the overlay's animation and dissolve from
     * it, so a player first seen long after their hit shows nothing, and every new hit replays.
     */
    private long lastHitTick;

    public SculkStorageData() {}

    private SculkStorageData(int points, float coverage, long lastHitTick) {
        setPoints(points);
        if (this.points > 0) setCoverage(coverage);
        this.lastHitTick = lastHitTick;
    }

    public long getLastHitTick() {
        return lastHitTick;
    }

    public void markHit(long gameTime) {
        lastHitTick = gameTime;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = Math.max(0, Math.min(SculkRegenConstants.MAX_SCULK_POINTS, points));
        if (this.points == 0) coverage = 0F;
    }

    public float getCoverage() {
        return coverage;
    }

    public void setCoverage(float coverage) {
        this.coverage = Math.max(0F, Math.min(100F, coverage));
    }
}
