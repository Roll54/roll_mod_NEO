package com.roll_54.roll_mod_server.mixin.perf;

import com.roll_54.roll_mod_server.perf.AutosaveSpreader;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * The chunk half of {@link AutosaveSpreader}. During the autosave, the non-flushing {@code saveAllChunks} queues the
 * positions of the chunks it would have written; {@code tick(BooleanSupplier)} (the level's chunk-unload step, where
 * vanilla already writes unloading chunks) writes queued chunks through vanilla's own {@code saveChunkIfNeeded} until
 * the tick's budget is spent.
 *
 * <p>The queue is only touched by the thread that owns this level: the Server thread during the autosave, and the
 * level's tick thread (a DimThreads worker on the live server) afterwards, never at the same time.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapAutosaveMixin {

    @Shadow @Final ServerLevel level;
    @Shadow private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;

    @Shadow protected abstract boolean saveChunkIfNeeded(ChunkHolder holder);

    @Unique
    private final LongLinkedOpenHashSet rollmodserver$pendingSaves = new LongLinkedOpenHashSet();

    /** Ticks spent writing the current queue, for the debug line when it empties. */
    @Unique
    private int rollmodserver$drainTicks;

    @Inject(method = "saveAllChunks", at = @At("HEAD"), cancellable = true)
    private void rollmodserver$deferAutosave(boolean flush, CallbackInfo ci) {
        if (flush || !AutosaveSpreader.deferring()) return;
        // Same filter saveChunkIfNeeded starts with: anything else would not be written now either.
        for (var entry : this.visibleChunkMap.long2ObjectEntrySet()) {
            if (entry.getValue().wasAccessibleSinceLastSave()) {
                this.rollmodserver$pendingSaves.add(entry.getLongKey());
            }
        }
        AutosaveSpreader.logQueued(this.level, this.rollmodserver$pendingSaves.size());
        ci.cancel();
    }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("TAIL"))
    private void rollmodserver$writeQueued(BooleanSupplier hasMoreTime, CallbackInfo ci) {
        if (this.rollmodserver$pendingSaves.isEmpty() || this.level.noSave()) return;
        long deadline = System.nanoTime() + AutosaveSpreader.budgetNanos();
        do {
            ChunkHolder holder = this.visibleChunkMap.get(this.rollmodserver$pendingSaves.removeFirstLong());
            if (holder != null) {
                this.saveChunkIfNeeded(holder);
            }
        } while (!this.rollmodserver$pendingSaves.isEmpty() && System.nanoTime() < deadline);
        this.rollmodserver$drainTicks++;
        if (this.rollmodserver$pendingSaves.isEmpty()) {
            AutosaveSpreader.logWritten(this.level, this.rollmodserver$drainTicks);
            this.rollmodserver$drainTicks = 0;
        }
    }
}
