package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.roll_54.roll_mod.minestar.theme.RollUi;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Why one chunk is frozen: opened by {@code /rollmod admin chunkfreeze info} through
 * {@link com.roll_54.roll_mod.network.packet.FreezeIncidentPacket}. On the left the chunk's own freeze incident (where
 * and when, the cause and its data, the stack trace with Copy); on the right what the server's tick guards caught since
 * it froze, newest first — picking one shows its trace below the list.
 *
 * <p>Reads the tags {@code roll_mod_server}'s {@code FreezeIncident} and {@code TickGuardLog} write; a freeze saved
 * without an incident (or with one that can't be read) is shown as UNKNOWN (legacy) with what the freeze itself kept.
 */
@OnlyIn(Dist.CLIENT)
public final class FreezeIncidentScreen extends ModularUIScreen {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final ResourceLocation MONO = ResourceLocation.parse("ldlib2:jetbrains_mono_bold");
    /** Keeps {@code UiFont}'s picked font off the stack traces. */
    private static final String NO_FONT_OVERRIDE = "__roll_mod_font_never__";
    private static final String K = "gui.roll_mod.freeze_incident.";

    private final CompoundTag data;
    private final List<CompoundTag> guard = new ArrayList<>();
    /** The guard entry's trace, under the list; rebuilt on every pick. */
    private final UIElement guardDetail = new UIElement();
    private int picked = -1;

    public static void open(CompoundTag data) {
        Minecraft.getInstance().setScreen(new FreezeIncidentScreen(data, new UIElement()));
    }

    private FreezeIncidentScreen(CompoundTag data, UIElement root) {
        super(ModularUI.of(UI.of(root, RollUi.sheets(), size -> size)), Component.translatable(K + "title"));
        this.data = data;
        ListTag list = data.getList("guard", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) guard.add(list.getCompound(i));
        build(root);
    }

    /* ------------------------------------------------------ layout ------------------------------------------------------ */

    private void build(UIElement root) {
        root.layout(l -> l.widthPercent(100).heightPercent(100).flexDirection(FlexDirection.COLUMN)
                .alignItems(AlignItems.CENTER).justifyContent(dev.vfyjxf.taffy.style.AlignContent.CENTER));
        UIElement panel = new UIElement();
        panel.addClass("panel_bg");
        panel.layout(l -> l.widthPercent(94).heightPercent(92).flexDirection(FlexDirection.COLUMN).paddingAll(7).gapRow(3));
        panel.setOverflowVisible(true);
        root.addChild(panel);

        // Title, with Close on the right.
        UIElement top = row();
        Label title = line(getTitle().copy().withStyle(ChatFormatting.WHITE));
        title.layout(l -> l.flexBasis(0).flexGrow(1));
        top.addChildren(title, StaffUi.button(K + "close", 60, this::onClose));
        panel.addChild(top);

        // Where and when.
        int x = data.getInt("x"), z = data.getInt("z");
        CompoundTag incident = data.contains("incident", Tag.TAG_COMPOUND) ? data.getCompound("incident") : null;
        String cause = incident == null ? "" : incident.getString("cause");
        boolean known = incident != null && incident.contains("data", Tag.TAG_COMPOUND)
                && List.of("EXCEPTION", "ENTITY_OVERLOAD", "MANUAL").contains(cause);
        panel.addChild(StaffUi.text(Component.translatable(K + "header", data.getString("dim"), x, z, x * 16 + 8, z * 16 + 8)
                .withStyle(ChatFormatting.WHITE)));
        long millis = known ? incident.getLong("millis") : data.getLong("since");
        panel.addChild(StaffUi.text(known
                ? Component.translatable(K + "when", TIME.format(Instant.ofEpochMilli(millis)), incident.getLong("tick")).withStyle(StaffUi.MUTED)
                : Component.translatable(K + "when.legacy", TIME.format(Instant.ofEpochMilli(millis))).withStyle(StaffUi.MUTED)));

        UIElement columns = new UIElement();
        columns.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).flexBasis(0).flexGrow(1).gapColumn(6));
        columns.setOverflowVisible(true);
        panel.addChild(columns);

        UIElement left = column();
        UIElement right = column();
        columns.addChildren(left, right);

        Component causeName = Component.translatable(K + "cause." + (known ? cause.toLowerCase(Locale.ROOT) : "unknown"));
        left.addChild(StaffUi.text(Component.translatable(K + "cause", causeName.copy().withStyle(ChatFormatting.YELLOW))
                .withStyle(ChatFormatting.WHITE)));
        if (!known) {
            legacy(left);
        } else {
            CompoundTag d = incident.getCompound("data");
            switch (cause) {
                case "EXCEPTION" -> exception(left, d);
                case "ENTITY_OVERLOAD" -> overload(left, d);
                default -> manual(left, d);
            }
        }

        guardList(right);
    }

    private void legacy(UIElement into) {
        into.addChild(StaffUi.dim(K + "legacy"));
        into.addChild(field("legacy.reason", data.getString("reason").toLowerCase(Locale.ROOT)));
        into.addChild(field("legacy.detail", data.getString("detail")));
    }

    private void exception(UIElement into, CompoundTag d) {
        into.addChild(field("exception.class", d.getString("class")));
        if (!d.getString("message").isEmpty()) into.addChild(field("exception.message", d.getString("message")));
        if (d.contains("target", Tag.TAG_COMPOUND)) {
            CompoundTag t = d.getCompound("target");
            into.addChild(StaffUi.text(Component.translatable(K + "exception.target",
                    Component.translatable(K + "target." + t.getString("kind").toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.WHITE),
                    Component.literal(t.getString("id")).withStyle(ChatFormatting.WHITE),
                    t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getString("phase")).withStyle(StaffUi.MUTED)));
        } else {
            into.addChild(StaffUi.dim(K + "exception.no_target"));
        }
        trace(into, d);
    }

    private void overload(UIElement into, CompoundTag d) {
        into.addChild(StaffUi.text(Component.translatable(K + "overload.total",
                Component.literal(String.valueOf(d.getInt("total"))).withStyle(ChatFormatting.WHITE),
                Component.literal(String.valueOf(d.getInt("limit"))).withStyle(ChatFormatting.WHITE)).withStyle(StaffUi.MUTED)));
        into.addChild(StaffUi.dim(K + "overload.top"));
        ScrollerView list = StaffUi.scroller();
        ListTag top = d.getList("top", Tag.TAG_COMPOUND);
        for (int i = 0; i < top.size(); i++) {
            CompoundTag type = top.getCompound(i);
            list.addScrollViewChild(countRow(entityName(type.getString("id")), type.getInt("count")));
        }
        into.addChild(list);
    }

    private void manual(UIElement into, CompoundTag d) {
        boolean console = !d.hasUUID("uuid");
        into.addChild(field("manual.by", console ? Component.translatable(K + "manual.console").getString() : d.getString("name")));
        if (!console) into.addChild(field("manual.uuid", d.getUUID("uuid").toString()));
        into.addChild(StaffUi.dim(K + "manual.reason"));
    }

    /* ------------------------------------------------------ tick guard ------------------------------------------------------ */

    private void guardList(UIElement into) {
        into.addChild(StaffUi.text(Component.translatable(K + "guard.title", guard.size()).withStyle(ChatFormatting.WHITE)));
        if (guard.isEmpty()) {
            into.addChild(StaffUi.dim(K + "guard.none"));
            return;
        }
        ScrollerView list = StaffUi.scroller();
        for (int i = 0; i < guard.size(); i++) {
            CompoundTag entry = guard.get(i);
            CompoundTag ex = entry.getCompound("exception");
            int at = i;
            UIElement row = new UIElement();
            row.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100).paddingAll(3).marginBottom(2));
            row.style(s -> s.background(IGuiTexture.dynamic(() ->
                    new ColorRectTexture(at == picked ? StaffUi.COLOR_ROW_SELECTED : StaffUi.COLOR_ROW))));
            row.addChild(line(Component.translatable(K + "guard.row", CLOCK.format(Instant.ofEpochMilli(entry.getLong("last"))),
                    entry.getInt("count"), entry.getString("source")).withStyle(StaffUi.MUTED)));
            String message = ex.getString("message");
            row.addChild(line(Component.literal(shortClass(ex.getString("class")) + (message.isEmpty() ? "" : ": " + message))
                    .withStyle(ChatFormatting.WHITE)));
            row.addEventListener(UIEvents.MOUSE_DOWN, e -> pick(at));
            list.addScrollViewChild(row);
        }
        into.addChild(list);
        guardDetail.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100).flexBasis(0).flexGrow(1));
        guardDetail.setOverflowVisible(true);
        into.addChild(guardDetail);
        guardDetail.addChild(StaffUi.dim(K + "guard.pick"));
    }

    private void pick(int index) {
        picked = index;
        guardDetail.clearAllChildren();
        CompoundTag ex = guard.get(index).getCompound("exception");
        guardDetail.addChild(field("exception.class", ex.getString("class")));
        trace(guardDetail, ex);
    }

    /* ------------------------------------------------------ pieces ------------------------------------------------------ */

    /** "Stack trace" with Copy beside it, then the trace in monospace in its own scroller. */
    private static void trace(UIElement into, CompoundTag ex) {
        ListTag lines = ex.getList("trace", Tag.TAG_STRING);
        if (lines.isEmpty()) {
            into.addChild(StaffUi.dim(ex.contains("trace") ? K + "trace.none" : K + "trace.not_sent"));
            return;
        }
        StringBuilder text = new StringBuilder(ex.getString("class"));
        if (!ex.getString("message").isEmpty()) text.append(": ").append(ex.getString("message"));
        for (int i = 0; i < lines.size(); i++) text.append('\n').append(lines.getString(i).replace("\t", "    "));
        if (ex.getBoolean("truncated")) {
            int kept = 0;
            for (int i = 0; i < lines.size(); i++) if (lines.getString(i).startsWith("\tat ")) kept++;
            text.append('\n').append(Component.translatable(K + "trace.truncated", kept, ex.getInt("frames")).getString());
        }
        String full = text.toString();

        UIElement head = row();
        Label label = line(Component.translatable(K + "trace").withStyle(ChatFormatting.WHITE));
        label.layout(l -> l.flexBasis(0).flexGrow(1));
        Button copy = StaffUi.button(K + "copy", 60, () -> {});
        copy.setOnClick(e -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(full);
            copy.setText(Component.translatable(K + "copied"));
        });
        head.addChildren(label, copy);
        into.addChild(head);

        ScrollerView scroller = StaffUi.scroller();
        Label body = StaffUi.text(Component.literal(full).withStyle(ChatFormatting.WHITE));
        body.addClass(NO_FONT_OVERRIDE);
        body.textStyle(t -> t.font(MONO));
        scroller.addScrollViewChild(body);
        into.addChild(scroller);
    }

    /** "Label: value", the label muted and the value white, wrapping. */
    private static Label field(String key, String value) {
        return StaffUi.text(Component.translatable(K + key, Component.literal(value).withStyle(ChatFormatting.WHITE))
                .withStyle(StaffUi.MUTED));
    }

    /** One line that may not fit: cut at the edge. */
    private static Label line(Component text) {
        Label label = new Label();
        label.setText(text);
        label.layout(l -> l.widthPercent(100).height(10).flexShrink(0));
        label.textStyle(t -> t.textWrap(TextWrap.HIDE).adaptiveWidth(false).textAlignVertical(Vertical.CENTER));
        return label;
    }

    /** A name on the left and its count on the right, both {@link HubSection#ROW_INSET} in from the row's edges. */
    private static UIElement countRow(Component name, int count) {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(StaffUi.ROW_H)
                .paddingHorizontal(HubSection.ROW_INSET).marginBottom(2).alignItems(AlignItems.CENTER));
        row.style(s -> s.background(new ColorRectTexture(StaffUi.COLOR_ROW)));
        Label left = line(name.copy().withStyle(ChatFormatting.WHITE));
        left.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
        Label right = new Label();
        right.setText(Component.literal(String.valueOf(count)).withStyle(ChatFormatting.WHITE));
        right.layout(l -> l.height(StaffUi.ROW_H).flexShrink(0).marginLeft(3));
        right.textStyle(t -> t.adaptiveWidth(true).textAlignHorizontal(Horizontal.RIGHT).textAlignVertical(Vertical.CENTER));
        row.addChildren(left, right);
        return row;
    }

    private static MutableComponent entityName(String id) {
        return EntityType.byString(id).map(type -> type.getDescription().copy().append(" (" + id + ")"))
                .orElseGet(() -> Component.literal(id));
    }

    private static String shortClass(String className) {
        int dot = className.lastIndexOf('.');
        return dot < 0 ? className : className.substring(dot + 1);
    }

    private static UIElement row() {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(StaffUi.ROW_H).flexShrink(0)
                .gapColumn(3).alignItems(AlignItems.CENTER));
        row.setOverflowVisible(true);
        return row;
    }

    private static UIElement column() {
        UIElement column = new UIElement();
        column.layout(l -> l.flexDirection(FlexDirection.COLUMN).flexBasis(0).flexGrow(1).heightPercent(100).gapRow(3));
        column.setOverflowVisible(true);
        return column;
    }
}
