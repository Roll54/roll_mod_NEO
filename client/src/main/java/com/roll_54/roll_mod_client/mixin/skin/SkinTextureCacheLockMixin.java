package com.roll_54.roll_mod_client.mixin.skin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.CompletableFuture;

/**
 * Serialises {@code SkinManager.TextureCache#getOrLoad}, which vanilla only ever calls from the
 * render thread and which therefore keeps its textures in a plain fastutil hash map.
 *
 * <p>CustomSkinLoader (15.x) rewrites {@code SkinManager}'s cache loader so the
 * {@code thenComposeAsync(registerTextures, ...)} step runs on its own pool instead of the
 * {@code Minecraft} executor — and on Java 21 that pool is a virtual-thread-per-task executor, its
 * {@code threadPoolSize} setting ignored. Many skin lookups at once (a hub list of offline players'
 * faces, a full tab list on join) then insert into that map from several threads, corrupting it
 * mid-rehash: {@code ArrayIndexOutOfBoundsException: Index -1} in {@code Object2ObjectOpenHashMap.rehash}
 * on the next insert (crash 2026-12-04 12:13:14).
 *
 * <p>One lock shared by the skin, cape and elytra caches, so the {@code TextureManager.register}
 * each miss makes is serialised among them too. The critical section is short: a map lookup and,
 * on a miss, registering a texture whose download itself runs asynchronously. Without
 * CustomSkinLoader every caller is the render thread and the lock is never contended.
 */
@Mixin(targets = "net.minecraft.client.resources.SkinManager$TextureCache")
public abstract class SkinTextureCacheLockMixin {

    @Unique
    private static final Object roll$LOCK = new Object();

    @WrapMethod(method = "getOrLoad")
    private CompletableFuture<ResourceLocation> roll$serialise(
            MinecraftProfileTexture texture, Operation<CompletableFuture<ResourceLocation>> original) {
        synchronized (roll$LOCK) {
            return original.call(texture);
        }
    }
}
