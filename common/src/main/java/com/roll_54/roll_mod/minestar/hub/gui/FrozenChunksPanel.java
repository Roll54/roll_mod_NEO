package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.roll_54.roll_mod.minestar.staff.ClientStaffCache;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * The moderation tab's Frozen chunks mode: every chunk the server's freezer has stopped (a crash in it, too many
 * entities, a staff pause), with why and for how long, and buttons to teleport there, unfreeze it, or unfreeze all.
 * Data from {@code StaffService} ("frozen/get"), which asks the dedicated server's freezer (FrozenChunksBridge).
 */
final class FrozenChunksPanel {

    private final boolean client;
    private final ScrollerView list = StaffUi.scroller();
    private int version = -1;

    FrozenChunksPanel(UIElement pane, boolean client) {
        this.client = client;
        UIElement top = StaffUi.row();
        top.layout(l -> l.marginTop(0));
        top.addChildren(
                StaffUi.button("gui.roll_mod.frozen.refresh", 0, () -> StaffUi.send("frozen/get")),
                StaffUi.button("gui.roll_mod.frozen.unfreeze_all", 0, () -> StaffUi.send("frozen/unfreeze_all")));
        pane.addChildren(top, list);
    }

    /** The mode was switched to: ask for the list. */
    void enter() {
        if (client) StaffUi.send("frozen/get");
    }

    void tick() {
        if (!client) return;
        int v = ClientStaffCache.version("frozen");
        if (v == version) return;
        version = v;
        list.clearAllScrollViewChildren();
        CompoundTag data = ClientStaffCache.get("frozen");
        if (data == null) data = new CompoundTag();
        if (data.contains("available") && !data.getBoolean("available")) {
            list.addScrollViewChild(StaffUi.dim("gui.roll_mod.frozen.unavailable"));
            return;
        }
        List<CompoundTag> chunks = StaffUi.compounds(data, "chunks");
        if (chunks.isEmpty()) {
            list.addScrollViewChild(StaffUi.dim("gui.roll_mod.frozen.none"));
            return;
        }
        long now = System.currentTimeMillis();
        for (CompoundTag chunk : chunks) list.addScrollViewChild(row(chunk, now));
    }

    private static UIElement row(CompoundTag chunk, long now) {
        String dim = chunk.getString("dim");
        int x = chunk.getInt("x");
        int z = chunk.getInt("z");
        String reason = chunk.getString("reason").toLowerCase(Locale.ROOT);
        long minutes = Math.max(0L, (now - chunk.getLong("since")) / 60_000L);

        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100).paddingAll(3).marginBottom(2));
        row.style(s -> s.background(new ColorRectTexture(StaffUi.COLOR_ROW)));
        row.addChild(StaffUi.text(Component.literal("[" + x + ", " + z + "] ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(dim).withStyle(ChatFormatting.GRAY))));
        row.addChild(StaffUi.text(Component.translatable("gui.roll_mod.frozen.reason." + reason)
                .withStyle(reason.equals("crash") ? ChatFormatting.RED : ChatFormatting.GOLD)
                .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("gui.roll_mod.frozen.minutes", minutes).withStyle(ChatFormatting.GRAY))));
        String detail = chunk.getString("detail");
        if (!detail.isBlank()) {
            row.addChild(StaffUi.text(Component.literal(detail).withStyle(style -> style.withColor(0xD8D8D8))));
        }
        UIElement actions = StaffUi.row();
        actions.addChildren(
                StaffUi.button("gui.roll_mod.frozen.tp", 70, () -> StaffUi.send("frozen/tp", args(dim, x, z))),
                StaffUi.button("gui.roll_mod.frozen.unfreeze", 70, () -> StaffUi.send("frozen/unfreeze", args(dim, x, z))));
        row.addChild(actions);
        return row;
    }

    private static CompoundTag args(String dim, int x, int z) {
        CompoundTag args = new CompoundTag();
        args.putString("dim", dim);
        args.putInt("x", x);
        args.putInt("z", z);
        return args;
    }
}
