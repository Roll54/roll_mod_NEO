package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.roll_54.roll_mod.minestar.battlepass.BattlePassConfig;
import com.roll_54.roll_mod.minestar.battlepass.BattlePassService;
import com.roll_54.roll_mod.minestar.battlepass.ClientBattlePassCache;
import com.roll_54.roll_mod.minestar.hub.QuestGate;
import com.roll_54.roll_mod.network.packet.BattlePassPackets;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The Moderation tab's battle pass editor, on two pages switched from the tab's top row: the points settings, and
 * every reward — shown a block at a time, free or Prime, each opening an editor (item, money, skin or a choice). Each
 * change is sent on its own (a number once its typing stops), with undo and redo; the server checks the ban
 * permission and writes {@code battlepass.json}. The block quests come from the quest stage table and are not shown.
 */
final class BattlePassAdminPanel {

    private static final String[] NUMBERS = {"pointsPerLevel", "pointsPerPrimeLevel", "pointsDaily", "pointsEasy",
            "pointsHard", "pointsPrimeTask", "easyMultiplier", "hardMultiplier"};

    private final boolean client;
    private final QuestPicker picker;
    private final ScrollerView body = StaffUi.scroller();
    private CompoundTag numbers = new CompoundTag();
    private final List<String> gates = new ArrayList<>();
    /** Per block, the quest the stage table puts there instead ("" where the pass's own setting counts). */
    private final List<String> tableGates = new ArrayList<>();
    private final List<String> free = new ArrayList<>();
    private final List<String> prime = new ArrayList<>();
    private int block;
    private boolean primeTrack;
    private int shownVersion = -1;
    private boolean rebuild;
    /** The reward being edited in place of the list: which track and level, or null for none. */
    private List<String> editTrack;
    private int editIndex = -1;

    /** Which page is shown: the points settings or the rewards. */
    static final int PAGE_POINTS = 0, PAGE_REWARDS = 1;
    private int page = PAGE_REWARDS;

    /**
     * Every change is sent on its own, a moment after the last keystroke so a number typed digit by digit goes as one;
     * {@code sendAt} is when, 0 while nothing waits. Undo and redo step through whole states.
     */
    private long sendAt;
    private static final long SEND_DELAY_MS = 600;
    private final ArrayDeque<State> undo = new ArrayDeque<>();
    private final ArrayDeque<State> redo = new ArrayDeque<>();
    /** Whether the state before the current burst of edits is already on the undo stack. */
    private boolean burstSaved;
    private static final int HISTORY = 64;

    /** The list's scroll, kept while a reward is edited, put back once the list is shown again. */
    private float savedScroll;
    private int restoreScrollIn = -1;

    private record State(CompoundTag numbers, List<String> free, List<String> prime) {}

    BattlePassAdminPanel(UIElement pane, QuestPicker picker, boolean client) {
        this.client = client;
        this.picker = picker;
        pane.addChild(body);
    }

    void enter() {
        if (!client) return;
        PacketDistributor.sendToServer(new BattlePassPackets.Act("admin/get", new CompoundTag()));
    }

    int page() {
        return page;
    }

    void showPage(int page) {
        if (this.page == page) return;
        this.page = page;
        editTrack = null;
        RewardSidePicker side = RewardSidePicker.current();
        if (side != null) side.hide();
        body.verticalScroller.setValue(0f);
        rebuild = true;
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void undo() {
        if (undo.isEmpty()) return;
        flush();
        redo.push(snapshot());
        apply(undo.pop());
    }

    void redo() {
        if (redo.isEmpty()) return;
        flush();
        undo.push(snapshot());
        apply(redo.pop());
    }

    private void apply(State state) {
        numbers = state.numbers().copy();
        free.clear();
        free.addAll(state.free());
        prime.clear();
        prime.addAll(state.prime());
        burstSaved = false;
        send();
        keepScroll();
        rebuild = true;
    }

    private State snapshot() {
        return new State(numbers.copy(), List.copyOf(free), List.copyOf(prime));
    }

    /** Before a change: remember the state for undo (once per burst of edits) and drop what could be redone. */
    private void beforeChange() {
        if (burstSaved) return;
        undo.push(snapshot());
        while (undo.size() > HISTORY) undo.removeLast();
        redo.clear();
        burstSaved = true;
    }

    /** After a change: send it once the typing stops. */
    private void changed() {
        sendAt = System.currentTimeMillis() + SEND_DELAY_MS;
    }

    private void flush() {
        if (sendAt != 0) send();
    }

    private void send() {
        sendAt = 0;
        burstSaved = false;
        CompoundTag args = new CompoundTag();
        args.put("numbers", numbers.copy());
        args.put("gates", strings(gates));
        args.put("free", strings(free));
        args.put("prime", strings(prime));
        PacketDistributor.sendToServer(new BattlePassPackets.Act("admin/set", args));
    }

    /** Rebuilds keep the list where it was scrolled to. */
    private void keepScroll() {
        Float value = body.verticalScroller.getValue();
        savedScroll = value == null ? 0f : value;
        restoreScrollIn = 2;
    }

    void tick() {
        if (!client) return;
        if (sendAt != 0 && System.currentTimeMillis() >= sendAt) send();
        if (ClientBattlePassCache.ADMIN_VERSION != shownVersion) {
            shownVersion = ClientBattlePassCache.ADMIN_VERSION;
            // The server's copy, unless an edit of ours is still on its way or the copy is what we already show:
            // a rebuild would take the focus from the field being typed in.
            if (sendAt == 0 && !same(ClientBattlePassCache.ADMIN)) {
                load(ClientBattlePassCache.ADMIN);
                keepScroll();
                rebuild = true;
            }
        }
        if (restoreScrollIn > 0 && --restoreScrollIn == 0) body.verticalScroller.setValue(savedScroll);
        if (!rebuild) return;
        rebuild = false;
        build();
    }

    private boolean same(CompoundTag tag) {
        return tag.getCompound("numbers").equals(numbers) && strings(free).equals(tag.getList("free", Tag.TAG_STRING))
                && strings(prime).equals(tag.getList("prime", Tag.TAG_STRING));
    }

    private void load(CompoundTag tag) {
        numbers = tag.getCompound("numbers").copy();
        copy(tag, "gates", gates, BattlePassConfig.BLOCKS);
        copy(tag, "tableGates", tableGates, BattlePassConfig.BLOCKS);
        copy(tag, "free", free, BattlePassConfig.FREE_LEVELS);
        copy(tag, "prime", prime, BattlePassConfig.PRIME_LEVELS);
    }

    private static void copy(CompoundTag tag, String key, List<String> into, int size) {
        into.clear();
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < size; i++) into.add(i < list.size() ? list.getString(i) : "");
    }

    private void build() {
        body.clearAllScrollViewChildren();
        if (editTrack != null) {
            List<String> track = editTrack;
            int index = editIndex;
            UIElement holder = new UIElement();
            holder.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100));
            holder.setOverflowVisible(true);
            body.addScrollViewChild(holder);
            new BattlePassRewardEditor(holder, Component.translatable(track == prime
                    ? "gui.roll_mod.battlepass.level.prime" : "gui.roll_mod.battlepass.level", index + 1),
                    track.get(index), true, spec -> {
                if (!spec.equals(track.get(index))) {
                    beforeChange();
                    track.set(index, spec);
                    burstSaved = false;
                    send();
                }
                editTrack = null;
                restoreScrollIn = 2;
                rebuild = true;
            }, () -> {
                editTrack = null;
                restoreScrollIn = 2;
                rebuild = true;
            }).show();
            return;
        }
        if (page == PAGE_POINTS) buildPoints();
        else buildRewards();
    }

    private void buildPoints() {
        body.addScrollViewChild(StaffUi.header("gui.roll_mod.battlepass.admin.points"));
        for (String key : NUMBERS) {
            UIElement row = StaffUi.row();
            Label label = StaffUi.text(Component.translatable("gui.roll_mod.battlepass.admin.n." + key));
            label.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
            label.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
            TextField field = new TextField();
            field.setText(String.valueOf(numbers.getInt(key)));
            field.layout(l -> l.width(70).height(StaffUi.ROW_H));
            field.setTextResponder(t -> {
                try {
                    int value = Integer.parseInt(t.strip());
                    if (value == numbers.getInt(key)) return;
                    beforeChange();
                    numbers.putInt(key, value);
                    changed();
                } catch (NumberFormatException ignored) {
                }
            });
            row.addChildren(label, field);
            body.addScrollViewChild(row);
        }
        // The free track's first levels, cheaper than the rest: their costs in order, comma-separated.
        UIElement row = StaffUi.row();
        Label label = StaffUi.text(Component.translatable("gui.roll_mod.battlepass.admin.n.firstLevelCosts"));
        label.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
        label.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
        TextField field = new TextField();
        StringBuilder text = new StringBuilder();
        for (int cost : numbers.getIntArray("firstLevelCosts")) text.append(text.isEmpty() ? "" : ",").append(cost);
        field.setText(text.toString());
        field.layout(l -> l.width(70).height(StaffUi.ROW_H));
        field.setTextResponder(t -> {
            List<Integer> costs = new ArrayList<>();
            for (String part : t.split(",")) {
                if (part.isBlank()) continue;
                try {
                    costs.add(Math.max(1, Integer.parseInt(part.strip())));
                } catch (NumberFormatException e) {
                    return;
                }
            }
            int[] array = costs.stream().mapToInt(Integer::intValue).toArray();
            if (java.util.Arrays.equals(array, numbers.getIntArray("firstLevelCosts"))) return;
            beforeChange();
            numbers.putIntArray("firstLevelCosts", array);
            changed();
        });
        row.addChildren(label, field);
        body.addScrollViewChild(row);
    }

    private void buildRewards() {
        // A block at a time, free or Prime.
        UIElement pickRow = StaffUi.row();
        for (int b = 0; b < BattlePassConfig.BLOCKS; b++) {
            int index = b;
            Button blockButton = StaffUi.button(Component.literal(String.valueOf(b + 1))
                    .withStyle(b == block ? ChatFormatting.YELLOW : ChatFormatting.WHITE), 20, () -> {
                block = index;
                body.verticalScroller.setValue(0f);
                rebuild = true;
            });
            pickRow.addChild(blockButton);
        }
        pickRow.setOverflowVisible(true);
        body.addScrollViewChild(pickRow);
        // The track toggle on a row of its own: beside the eight block buttons it ran into the last one.
        UIElement trackRow = StaffUi.row();
        trackRow.setOverflowVisible(true);
        trackRow.addChild(StaffUi.button(Component.translatable(primeTrack ? "gui.roll_mod.battlepass.admin.track.prime"
                : "gui.roll_mod.battlepass.admin.track.free"), 140, () -> {
            primeTrack = !primeTrack;
            body.verticalScroller.setValue(0f);
            rebuild = true;
        }));
        body.addScrollViewChild(trackRow);

        List<String> track = primeTrack ? prime : free;
        int per = primeTrack ? BattlePassConfig.PRIME_PER_BLOCK : BattlePassConfig.FREE_PER_BLOCK;
        for (int i = block * per; i < (block + 1) * per && i < track.size(); i++) {
            int index = i;
            UIElement row = StaffUi.row();
            Label level = StaffUi.text(Component.literal(String.valueOf(i + 1))
                    .withStyle(primeTrack ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.WHITE));
            level.layout(l -> l.width(26).height(StaffUi.ROW_H).flexShrink(0));
            level.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
            UIElement preview = new UIElement();
            preview.layout(l -> l.width(16).height(16).flexShrink(0));
            preview.style(s -> s.background(BattlePassRewardEditor.icon(
                    com.roll_54.roll_mod.minestar.battlepass.BattlePassReward.options(track.get(index)).stream().findFirst().orElse(""))));
            // The reward itself, as a button: it opens the editor (an item, money, a skin, or a choice of several).
            Button reward = StaffUi.button(com.roll_54.roll_mod.minestar.battlepass.BattlePassReward.describe(track.get(i)), 0, () -> {
                Float value = body.verticalScroller.getValue();
                savedScroll = value == null ? 0f : value;
                editTrack = track;
                editIndex = index;
                rebuild = true;
            });
            reward.layout(l -> l.flexBasis(0).flexGrow(1));
            StaffUi.leftCaption(reward);
            row.setOverflowVisible(true);
            row.addChildren(level, preview, reward);
            body.addScrollViewChild(row);
        }
    }

    private static ListTag strings(List<String> values) {
        ListTag list = new ListTag();
        values.forEach(v -> list.add(StringTag.valueOf(v == null ? "" : v)));
        return list;
    }

    private static long parse(String hex) {
        if (hex == null || hex.isBlank()) return 0;
        try {
            return Long.parseUnsignedLong(hex.strip(), 16);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
