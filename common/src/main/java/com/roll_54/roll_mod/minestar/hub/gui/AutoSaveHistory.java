package com.roll_54.roll_mod.minestar.hub.gui;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayDeque;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Saving as you go for a Moderation editor that sends its whole state at once (daily rewards, tasks): each tick it
 * compares what the editor would send with what was last sent, and sends it once the edits have rested for a moment, so
 * a number typed digit by digit goes as one. Every sent state can be stepped back to (undo) and forward again (redo).
 */
final class AutoSaveHistory {

    private static final long DELAY_MS = 600;
    private static final int LIMIT = 64;

    private final Supplier<CompoundTag> current;
    private final Consumer<CompoundTag> restore;
    private final Consumer<CompoundTag> send;
    private final ArrayDeque<CompoundTag> undo = new ArrayDeque<>();
    private final ArrayDeque<CompoundTag> redo = new ArrayDeque<>();
    private CompoundTag sent;
    private CompoundTag seen;
    private long changedAt;

    /**
     * @param current what the editor would send now
     * @param restore puts a state back into the editor (and rebuilds it)
     * @param send    sends a state to the server
     */
    AutoSaveHistory(Supplier<CompoundTag> current, Consumer<CompoundTag> restore, Consumer<CompoundTag> send) {
        this.current = current;
        this.restore = restore;
        this.send = send;
    }

    /** The editor now shows the server's state: that is what counts as sent. History is kept. */
    void synced() {
        sent = current.get();
        seen = sent;
    }

    /** Whether an edit is still waiting to be sent. */
    boolean pending() {
        return sent != null && !current.get().equals(sent);
    }

    void tick() {
        if (sent == null) return;
        CompoundTag now = current.get();
        long time = System.currentTimeMillis();
        if (!now.equals(seen)) {
            seen = now;
            changedAt = time;
        }
        if (!now.equals(sent) && time - changedAt >= DELAY_MS) commit(now);
    }

    private void commit(CompoundTag now) {
        undo.push(sent);
        while (undo.size() > LIMIT) undo.removeLast();
        redo.clear();
        sent = now;
        seen = now;
        send.accept(now.copy());
    }

    boolean canUndo() {
        return !undo.isEmpty() || pending();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void undo() {
        if (sent == null) return;
        if (pending()) commit(current.get());
        if (undo.isEmpty()) return;
        redo.push(sent);
        go(undo.pop());
    }

    void redo() {
        if (sent == null || redo.isEmpty()) return;
        if (pending()) commit(current.get());
        undo.push(sent);
        go(redo.pop());
    }

    private void go(CompoundTag state) {
        restore.accept(state.copy());
        sent = current.get();
        seen = sent;
        send.accept(sent.copy());
    }
}
