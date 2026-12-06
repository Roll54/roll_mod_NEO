package com.roll_54.roll_mod.compat.argicraft;

import com.agricraft.agricraft.api.config.CompatConfig;
import com.agricraft.agricraft.api.config.CoreConfig;
import com.agricraft.agricraft.api.config.IrrigationConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import org.jetbrains.annotations.Nullable;

/**
 * The server-side numbers {@link CrossBreedOdds} needs and a client doesn't have on its own: the
 * {@code randomTickSpeed} game rule (clients only see the default) and the AgriCraft config entries
 * that steer breeding and sprinklers (each side reads its own file). Sent on login and whenever they
 * change ({@code CropOddsSync}); until then the client falls back to its own copy.
 */
public record CropOddsSettings(
        int randomTickSpeed,
        double mutationChanceMultiplier,
        boolean onlyFertileCropsSpread,
        boolean disableWeeds,
        boolean mysticalAgricultureCloning,
        int sprinklerInterval,
        double sprinklerGrowthChance
) {

    public static final StreamCodec<ByteBuf, CropOddsSettings> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                ByteBufCodecs.VAR_INT.encode(buf, s.randomTickSpeed);
                ByteBufCodecs.DOUBLE.encode(buf, s.mutationChanceMultiplier);
                ByteBufCodecs.BOOL.encode(buf, s.onlyFertileCropsSpread);
                ByteBufCodecs.BOOL.encode(buf, s.disableWeeds);
                ByteBufCodecs.BOOL.encode(buf, s.mysticalAgricultureCloning);
                ByteBufCodecs.VAR_INT.encode(buf, s.sprinklerInterval);
                ByteBufCodecs.DOUBLE.encode(buf, s.sprinklerGrowthChance);
            },
            buf -> new CropOddsSettings(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf)));

    /** What the server sent, or null before it has (or on a server without roll_mod). */
    @Nullable
    private static volatile CropOddsSettings synced;

    public static void setSynced(@Nullable CropOddsSettings settings) {
        synced = settings;
    }

    /** The server's numbers when known, else this side's config and the default tick speed. */
    public static CropOddsSettings current() {
        CropOddsSettings settings = synced;
        return settings != null ? settings : fromConfig(3);
    }

    public static CropOddsSettings fromServer(MinecraftServer server) {
        return fromConfig(server.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
    }

    private static CropOddsSettings fromConfig(int randomTickSpeed) {
        return new CropOddsSettings(
                randomTickSpeed,
                CoreConfig.mutationChanceMultiplier,
                CoreConfig.onlyFertileCropsSpread,
                CoreConfig.disableWeeds,
                CompatConfig.enableMysticalAgriculture && CompatConfig.allowMysticalAgricultureCloning,
                IrrigationConfig.sprinklerInterval,
                IrrigationConfig.sprinklerGrowthChance);
    }
}
