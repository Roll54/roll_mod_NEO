package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.roll_54.roll_mod.minestar.battlepass.BattlePassReward;
import com.roll_54.roll_mod.minestar.battlepass.ClientBattlePassCache;
import com.roll_54.roll_mod.minestar.dailytasks.DailyRewardConfig;
import com.roll_54.roll_mod.network.packet.BattlePassPackets;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Moderation tab's Dailies editor: the weighted pool the daily tasks draw their two rewards from, and the ingot
 * that stands in for iron at each quest stage (the battle pass's ingots by default). Items are picked with the same
 * editor as the battle pass's rewards. Save sends it all; the server checks the ban permission, writes
 * {@code daily_rewards.json} and sends the new pool to everyone.
 */
final class DailyRewardsAdminPanel {

    private static final String[] STAGES = {"bronze", "steel", "LV", "MV", "HV", "EV", "IV"};

    private final boolean client;
    private final ScrollerView body = StaffUi.scroller();
    /** {@code id, item*count, weight}. */
    private final List<String[]> rows = new ArrayList<>();
    private int shownVersion = -1;
    private boolean rebuild;
    private boolean dirty;
    /** The pool row whose card is open ({@code -1}: the list). */
    private int entry = -1;
    /** In that card, what the item picker is open on: {@code -1} the base item, {@code 0..6} a stage; null for none. */
    private Integer editing;

    /** One all-tasks-done bonus as the editor holds it. */
    private static final class Bonus {
        String id;
        String weight;
        /** What each line pays at the start; a blank line pays nothing until one of its stages does. */
        final List<String> payout;
        /** Per line, its value from each quest stage on (bronze … IV): blank keeps the stage before's. */
        final List<List<String>> lineStages = new ArrayList<>();

        Bonus(String id, String weight, List<String> payout) {
            this(id, weight, payout, List.of());
        }

        Bonus(String id, String weight, List<String> payout, List<List<String>> lineStages) {
            this.id = id;
            this.weight = weight;
            this.payout = new ArrayList<>(payout);
            for (int i = 0; i < this.payout.size(); i++) {
                List<String> per = new ArrayList<>(i < lineStages.size() ? lineStages.get(i) : List.of());
                while (per.size() < com.roll_54.roll_mod.minestar.dailytasks.TaskRewardPool.STAGES) per.add("");
                this.lineStages.add(per);
            }
        }

        void addLine(String spec) {
            payout.add(spec);
            List<String> per = new ArrayList<>();
            while (per.size() < com.roll_54.roll_mod.minestar.dailytasks.TaskRewardPool.STAGES) per.add("");
            lineStages.add(per);
        }

        void removeLine(int i) {
            payout.remove(i);
            lineStages.remove(i);
        }

        /** What line {@code i} pays at stage {@code stage} ({@code -1} the start, {@code 0..6} bronze … IV); "" nothing. */
        String at(int i, int stage) {
            return DailyRewardConfig.BonusEntry.withLineStages(id, 1, payout, lineStages).lineAt(i, stage + 1);
        }

        /** How many of line {@code i}'s stages set a value of their own. */
        int changes(int i) {
            int n = 0;
            for (String v : lineStages.get(i)) if (v != null && !v.isBlank()) n++;
            return n;
        }
    }

    private final List<Bonus> bonuses = new ArrayList<>();
    /** Starcoins per claimed daily task: at the start, and from each quest stage on (blank: the stage before's). */
    private String starcoins = String.valueOf(com.roll_54.roll_mod.minestar.dailytasks.TaskRewardPool.STARCOIN_AMOUNT);
    private final List<String> starcoinStages = new ArrayList<>();
    /** Where each view was scrolled to (in pixels), so coming back from a card or a picker lands where it left. */
    private final java.util.Map<String, Float> scrollByView = new java.util.HashMap<>();
    /** The view shown now: its key and depth (0 the list, 1 a card, 2 a picker). */
    private String shownView = "";
    private int shownDepth = -1;
    /** A scroll to put back once the rebuilt view has its height ({@code -1}: none), and for how many ticks more. */
    private float pendingScroll = -1;
    private int pendingTicks;
    /** The bonus whose card is open ({@code -1}: none). */
    private int bonusEntry = -1;
    /** In that card, the payout line the picker is open on ({@code -1}: a new line); null for none. */
    private Integer bonusEditing;
    /** What the picker sets on that line: {@code -1} its starting value, {@code 0..6} a stage's. */
    private int bonusPickStage = -1;
    /** The line whose stages are shown under it ({@code -1}: none; they open on a click on the line). */
    private int bonusLine = -1;

    /** Every change is sent on its own once typing rests; undo and redo step through what was sent. */
    private final AutoSaveHistory history = new AutoSaveHistory(this::args, tag -> {
        load(tag);
        rebuild = true;
    }, tag -> PacketDistributor.sendToServer(new BattlePassPackets.Act("daily/set", tag)));

    DailyRewardsAdminPanel(UIElement pane, boolean client) {
        this.client = client;
        pane.addChild(body);
    }

    boolean canUndo() {
        return history.canUndo();
    }

    boolean canRedo() {
        return history.canRedo();
    }

    void undo() {
        history.undo();
    }

    void redo() {
        history.redo();
    }

    void enter() {
        if (!client) return;
        dirty = false;
        editing = null;
        entry = -1;
        bonusEntry = -1;
        bonusEditing = null;
        bonusPickStage = -1;
        bonusLine = -1;
        PacketDistributor.sendToServer(new BattlePassPackets.Act("daily/get", new CompoundTag()));
    }

    void tick() {
        if (!client) return;
        history.tick();
        if (ClientBattlePassCache.DAILY_VERSION != shownVersion && !history.pending()) {
            shownVersion = ClientBattlePassCache.DAILY_VERSION;
            // The server's copy; rebuilt only when it differs from what is shown, so a field being typed in keeps focus.
            CompoundTag before = args();
            load(ClientBattlePassCache.DAILY);
            history.synced();
            if (!args().equals(before)) rebuild = true;
        }
        if (pendingScroll >= 0) applyScroll();
        if (!rebuild) return;
        rebuild = false;
        build();
    }

    /* ------------------------------------------------------ scroll ------------------------------------------------------ */

    /** How far the body is scrolled, in pixels. */
    private float scrollPixels() {
        float range = Math.max(0, body.getContainerHeight() - body.viewPort.getContentHeight());
        Float v = body.verticalScroller.getValue();
        return v == null ? 0 : v * range;
    }

    /**
     * Sets where {@code key} starts (the view left behind was remembered before its children went): where it was when coming
     * back to it (from a deeper view, or rebuilding it in place), the top when going deeper.
     */
    private void switchView(String key, int depth) {
        Float saved = scrollByView.get(key);
        boolean back = depth < shownDepth || key.equals(shownView);
        // A view opened from above starts at its top; a deeper one left behind starts fresh next time.
        if (depth > shownDepth) scrollByView.keySet().removeIf(k -> !k.equals(shownView) && depthOf(k) >= depth);
        shownView = key;
        shownDepth = depth;
        pendingScroll = back && saved != null ? saved : 0;
        // The layout of the new children lands over the next ticks: put the scroll back until it has settled.
        pendingTicks = 4;
        applyScroll();
    }

    private static int depthOf(String key) {
        return key.startsWith("pick") ? 2 : key.equals("list") ? 0 : 1;
    }

    private void applyScroll() {
        float range = Math.max(0, body.getContainerHeight() - body.viewPort.getContentHeight());
        body.verticalScroller.setValue(range <= 0 ? 0f : Math.min(1f, pendingScroll / range));
        if (--pendingTicks <= 0) pendingScroll = -1;
    }

    private void load(CompoundTag tag) {
        rows.clear();
        for (String[] row : DailyRewardConfig.rows(tag)) rows.add(row.clone());
        if (entry >= rows.size()) entry = -1;
        bonuses.clear();
        for (DailyRewardConfig.BonusEntry b : DailyRewardConfig.bonusRows(tag)) {
            bonuses.add(new Bonus(b.id, String.valueOf(b.weight), b.payout, b.lineStages == null ? List.of() : b.lineStages));
        }
        if (bonusEntry >= bonuses.size()) bonusEntry = -1;
        starcoins = String.valueOf(DailyRewardConfig.starcoins(tag));
        starcoinStages.clear();
        starcoinStages.addAll(DailyRewardConfig.starcoinStages(tag));
    }

    private void build() {
        // Remember the view being left before its children go.
        String key = bonusEntry >= 0 ? (bonusEditing != null ? "pick_bonus" : "bonus:" + bonusEntry)
                : entry >= 0 ? (editing != null ? "pick_entry" : "entry:" + entry) : "list";
        if (shownDepth >= 0) scrollByView.put(shownView, scrollPixels());
        body.clearAllScrollViewChildren();
        if (bonusEntry >= 0 && bonusEditing != null) {
            bonusPicker();
        } else if (bonusEntry >= 0) {
            bonusCard();
        } else if (entry >= 0 && editing != null) {
            itemPicker();
        } else if (entry >= 0) {
            card();
        } else {
            list();
        }
        switchView(key, depthOf(key));
    }

    private void list() {

        body.addScrollViewChild(StaffUi.header("gui.roll_mod.dailies.admin.title"));
        body.addScrollViewChild(StaffUi.header("gui.roll_mod.dailies.admin.pool"));
        for (int i = 0; i < rows.size(); i++) {
            int index = i;
            String[] row = rows.get(i);
            UIElement line = StaffUi.row();
            line.setOverflowVisible(true);
            line.addChild(preview(previewSpec(row[1])));
            // The reward, and how many stages change it; a click opens its card.
            int changes = 0;
            for (String st : stages(row)) if (!st.isBlank()) changes++;
            Button item = StaffUi.button(describeLine(row[1]), 0, () -> {
                entry = index;
                rebuild = true;
            });
            item.layout(l -> l.flexBasis(0).flexGrow(1));
            // A long name reads from the left and is cut at the button's edge, not spilled over the icon and the weight.
            StaffUi.leftCaption(item);
            // How many stages change it: a short tag of its own, the full sentence on hover.
            Label stagesTag = StaffUi.text(changes > 0
                    ? Component.translatable("gui.roll_mod.dailies.admin.changes_short", changes).withStyle(ChatFormatting.AQUA)
                    : Component.empty());
            stagesTag.layout(l -> l.width(28).height(StaffUi.ROW_H).flexShrink(0));
            stagesTag.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
            int shownChanges = changes;
            if (changes > 0) stagesTag.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.HOVER_TOOLTIPS,
                    e -> e.hoverTooltips = new com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips(java.util.List.of(
                            Component.translatable("gui.roll_mod.dailies.admin.changes", shownChanges)), null, null, ItemStack.EMPTY));
            Label weightLabel = StaffUi.text(Component.translatable("gui.roll_mod.dailies.admin.weight"));
            weightLabel.layout(l -> l.width(44).height(StaffUi.ROW_H).flexShrink(0));
            weightLabel.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
            TextField weight = new TextField();
            weight.setText(row[2]);
            weight.layout(l -> l.width(36).height(StaffUi.ROW_H).flexShrink(0));
            weight.setTextResponder(t -> {
                row[2] = t.strip();
                dirty = true;
            });
            Button remove = StaffUi.button(Component.literal("✕"), 16, () -> {
                rows.remove(index);
                dirty = true;
                rebuild = true;
            });
            line.addChildren(item, stagesTag, weightLabel, weight, remove);
            body.addScrollViewChild(line);
        }
        Button add = StaffUi.button("gui.roll_mod.dailies.admin.add", 120, () -> {
            rows.add(new String[]{"custom_" + System.currentTimeMillis() % 100000, "minecraft:diamond*1", "1", ""});
            dirty = true;
            entry = rows.size() - 1;
            editing = -1;
            rebuild = true;
        });
        add.layout(l -> l.marginTop(3));
        body.addScrollViewChild(add);
        bonusList();
        starcoinTable();
        body.addScrollViewChild(saveRow());
    }

    /* ---------------------------------------------- starcoins per task ---------------------------------------------- */

    /**
     * What a claimed daily task pays in starcoins: at the start, then from each quest stage on. A blank stage keeps
     * the stage before's, shown muted in its field.
     */
    private void starcoinTable() {
        UIElement header = StaffUi.header("gui.roll_mod.dailies.admin.starcoins");
        header.layout(l -> l.marginTop(6));
        body.addScrollViewChild(header);
        body.addScrollViewChild(coinRow(Component.translatable("gui.roll_mod.dailies.admin.starcoins_base"), starcoins, null,
                v -> starcoins = v));
        long carried = Math.max(0, DailyRewardConfig.starcoinValue(starcoins));
        while (starcoinStages.size() < STAGES.length) starcoinStages.add("");
        for (int st = 0; st < STAGES.length; st++) {
            int stage = st;
            String own = starcoinStages.get(st);
            body.addScrollViewChild(coinRow(Component.literal(STAGES[st]), own, String.valueOf(carried),
                    v -> starcoinStages.set(stage, v)));
            long value = DailyRewardConfig.starcoinValue(own);
            if (value >= 0) carried = value;
        }
    }

    /** One line of the starcoin table: its label and the amount, right-aligned; {@code carried} greys in a blank one. */
    private UIElement coinRow(Component labelText, String value, @javax.annotation.Nullable String carried,
                              java.util.function.Consumer<String> set) {
        UIElement line = StaffUi.row();
        line.setOverflowVisible(true);
        Label label = StaffUi.text(labelText.copy().withStyle(s -> s.withColor(MUTED)));
        label.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
        label.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
        line.addChild(preview("money:1"));
        TextField field = new TextField();
        field.setText(value == null ? "" : value);
        field.textFieldStyle(t -> t.placeholder(carried == null ? Component.empty()
                : Component.translatable("gui.roll_mod.dailies.admin.same", carried).withStyle(s -> s.withColor(MUTED))));
        field.layout(l -> l.width(90).height(StaffUi.ROW_H).flexShrink(0));
        field.setTextResponder(t -> {
            set.accept(t.strip());
            dirty = true;
        });
        line.addChildren(label, field);
        return line;
    }

    /* ---------------------------------------------- the daily bonus ---------------------------------------------- */

    /** The all-tasks-done bonus draw: one row per bonus, its payout as icons, its weight. */
    private void bonusList() {
        UIElement header = StaffUi.header("gui.roll_mod.dailies.admin.bonus");
        header.layout(l -> l.marginTop(6));
        body.addScrollViewChild(header);
        for (int i = 0; i < bonuses.size(); i++) {
            int index = i;
            Bonus bonus = bonuses.get(i);
            UIElement line = StaffUi.row();
            line.setOverflowVisible(true);
            line.addChild(preview(bonus.payout.isEmpty() ? "" : previewSpec(bonus.payout.getFirst())));
            Button open = StaffUi.button(summary(bonus.payout), 0, () -> {
                bonusEntry = index;
                bonusLine = -1;
                rebuild = true;
            });
            open.layout(l -> l.flexBasis(0).flexGrow(1));
            StaffUi.leftCaption(open);
            Label weightLabel = StaffUi.text(Component.translatable("gui.roll_mod.dailies.admin.weight"));
            weightLabel.layout(l -> l.width(44).height(StaffUi.ROW_H).flexShrink(0));
            weightLabel.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
            TextField weight = new TextField();
            weight.setText(bonus.weight);
            weight.layout(l -> l.width(36).height(StaffUi.ROW_H).flexShrink(0));
            weight.setTextResponder(t -> {
                bonus.weight = t.strip();
                dirty = true;
            });
            Button remove = StaffUi.button(Component.literal("✕"), 16, () -> {
                bonuses.remove(index);
                dirty = true;
                rebuild = true;
            });
            line.addChildren(open, weightLabel, weight, remove);
            body.addScrollViewChild(line);
        }
        Button add = StaffUi.button("gui.roll_mod.dailies.admin.bonus_add", 120, () -> {
            bonuses.add(new Bonus("bonus_" + System.currentTimeMillis() % 100000, "1", List.of()));
            dirty = true;
            bonusEntry = bonuses.size() - 1;
            bonusLine = -1;
            bonusPickStage = -1;
            bonusEditing = -1;
            rebuild = true;
        });
        add.layout(l -> l.marginTop(3));
        body.addScrollViewChild(add);
    }

    /** "8-16 × Iron Ingot, 2500 starcoins…": the bonus's payout in one line. */
    private static Component summary(List<String> payout) {
        if (payout.isEmpty()) {
            return Component.translatable("gui.roll_mod.dailies.admin.bonus_empty").withStyle(s -> s.withColor(MUTED));
        }
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        for (int i = 0; i < payout.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(describeLine(payout.get(i)));
        }
        return out;
    }

    /**
     * One bonus's card: each payout line with its amount range, and a way to add one; on the base payout, under it,
     * what it turns into at each quest stage (a click opens that stage's lines, edited the same way).
     */
    private void bonusCard() {
        Bonus bonus = bonuses.get(bonusEntry);
        UIElement top = StaffUi.row();
        top.setOverflowVisible(true);
        Label title = StaffUi.text(Component.translatable("gui.roll_mod.dailies.admin.bonus_card").withStyle(ChatFormatting.YELLOW));
        title.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
        title.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
        top.addChildren(title, StaffUi.button("gui.roll_mod.dailies.admin.back", 60, () -> {
            bonusEntry = -1;
            bonusLine = -1;
            rebuild = true;
        }));
        body.addScrollViewChild(top);

        for (int i = 0; i < bonus.payout.size(); i++) {
            int index = i;
            String spec = bonus.payout.get(i);
            boolean open = bonusLine == i;
            UIElement line = StaffUi.row();
            line.setOverflowVisible(true);
            line.addChild(preview(spec.isBlank() ? "" : previewSpec(spec)));
            // A click on the line opens (or closes) its stages under it.
            int changes = bonus.changes(i);
            net.minecraft.network.chat.MutableComponent caption = (spec.isBlank()
                    ? Component.translatable("gui.roll_mod.dailies.admin.bonus_nothing").withStyle(s -> s.withColor(MUTED))
                    : describeLine(spec).copy());
            if (changes > 0) caption.append(Component.literal(" · ").append(
                    Component.translatable("gui.roll_mod.dailies.admin.bonus_line_changes", changes)).withStyle(s -> s.withColor(MUTED)));
            Button toggle = StaffUi.button(Component.literal(open ? "▾ " : "▸ ").append(caption), 0, () -> {
                bonusLine = open ? -1 : index;
                rebuild = true;
            });
            toggle.layout(l -> l.flexBasis(0).flexGrow(1));
            StaffUi.leftCaption(toggle);
            line.addChild(toggle);
            if (BattlePassReward.kind(spec) == BattlePassReward.Kind.ITEM && !spec.isBlank()) {
                addRange(line, spec, v -> bonus.payout.set(index, v));
            }
            line.addChild(StaffUi.button("gui.roll_mod.dailies.admin.bonus_pick", 50, () -> {
                bonusEditing = index;
                bonusPickStage = -1;
                rebuild = true;
            }));
            line.addChild(StaffUi.button(Component.literal("✕"), 16, () -> {
                bonus.removeLine(index);
                if (bonusLine == index) bonusLine = -1;
                else if (bonusLine > index) bonusLine--;
                dirty = true;
                rebuild = true;
            }));
            body.addScrollViewChild(line);
            if (open) lineStages(bonus, index);
        }
        Button add = StaffUi.button("gui.roll_mod.dailies.admin.bonus_add_line", 120, () -> {
            bonusEditing = -1;
            bonusPickStage = -1;
            rebuild = true;
        });
        add.layout(l -> l.marginTop(3));
        body.addScrollViewChild(add);
        body.addScrollViewChild(saveRow());
    }

    /** Light grey for muted text on the hub's grey panels (CLAUDE.md), not GRAY / DARK_GRAY. */
    private static final int MUTED = 0xD8D8D8;

    /**
     * One payout line's stages, under it: what the line pays from each quest stage on, as the pool's card shows a
     * reward's. A stage without its own value shows, muted, what it carries over; a click there gives it one.
     */
    private void lineStages(Bonus bonus, int i) {
        Label head = StaffUi.text(Component.translatable("gui.roll_mod.dailies.admin.stages"));
        head.layout(l -> l.widthPercent(100).height(StaffUi.ROW_H).marginTop(2).paddingLeft(3));
        head.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
        body.addScrollViewChild(head);
        List<String> per = bonus.lineStages.get(i);
        for (int st = 0; st < per.size() && st < STAGES.length; st++) {
            int stage = st;
            String own = per.get(st) == null ? "" : per.get(st).strip();
            Runnable pick = () -> {
                bonusEditing = i;
                bonusPickStage = stage;
                rebuild = true;
            };
            Runnable clear = () -> {
                per.set(stage, "");
                dirty = true;
                rebuild = true;
            };
            UIElement line = StaffUi.row();
            line.setOverflowVisible(true);
            line.layout(l -> l.paddingLeft(8));
            line.addChild(stageLabel(STAGES[st]));
            if (own.isEmpty()) {
                String shown = bonus.at(i, st);
                line.addChild(preview(shown.isEmpty() ? "" : previewSpec(shown)));
                Component carried = shown.isEmpty() ? Component.translatable("gui.roll_mod.dailies.admin.bonus_nothing")
                        : describeLine(shown);
                Button same = StaffUi.button(Component.translatable("gui.roll_mod.dailies.admin.same", carried)
                        .withStyle(s -> s.withColor(MUTED)), 0, pick);
                same.layout(l -> l.flexBasis(0).flexGrow(1));
                StaffUi.leftCaption(same);
                line.addChild(same);
            } else if (DailyRewardConfig.NONE.equals(own)) {
                line.addChild(preview(""));
                Button none = StaffUi.button(Component.translatable("gui.roll_mod.dailies.admin.bonus_nothing"), 0, pick);
                none.layout(l -> l.flexBasis(0).flexGrow(1));
                StaffUi.leftCaption(none);
                line.addChildren(none, StaffUi.button(Component.literal("✕"), 16, clear));
            } else {
                line.addChild(preview(previewSpec(own)));
                Button item = StaffUi.button(describeLine(own), 0, pick);
                item.layout(l -> l.flexBasis(0).flexGrow(1));
                StaffUi.leftCaption(item);
                line.addChild(item);
                if (BattlePassReward.kind(own) == BattlePassReward.Kind.ITEM) addRange(line, own, v -> per.set(stage, v));
                line.addChild(StaffUi.button(Component.literal("✕"), 16, clear));
            }
            body.addScrollViewChild(line);
        }
    }

    /** An item line's amount from–to fields, writing the line back through {@code set} as they change. */
    private void addRange(UIElement line, String spec, java.util.function.Consumer<String> set) {
        int[] current = range(spec).clone();
        String item = itemId(spec);
        TextField min = new TextField();
        min.setText(String.valueOf(current[0]));
        min.layout(l -> l.width(28).height(StaffUi.ROW_H).flexShrink(0));
        Label dash = StaffUi.text(Component.literal("–"));
        dash.layout(l -> l.width(8).height(StaffUi.ROW_H).flexShrink(0));
        dash.textStyle(t -> t.textAlignVertical(Vertical.CENTER).textAlignHorizontal(Horizontal.CENTER));
        TextField max = new TextField();
        max.setText(String.valueOf(current[1]));
        max.layout(l -> l.width(28).height(StaffUi.ROW_H).flexShrink(0));
        min.setTextResponder(t -> {
            current[0] = parse(t, current[0]);
            set.accept(line(item, current[0], current[1]));
            dirty = true;
        });
        max.setTextResponder(t -> {
            current[1] = parse(t, current[1]);
            set.accept(line(item, current[0], current[1]));
            dirty = true;
        });
        line.addChildren(min, dash, max);
    }

    /** The picker for one payout line: an item (its range kept) or starcoins. */
    private void bonusPicker() {
        Bonus bonus = bonuses.get(bonusEntry);
        int target = bonusEditing;
        int stage = target >= 0 ? bonusPickStage : -1;
        String now = target >= 0 && target < bonus.payout.size() ? bonus.at(target, stage) : "";
        String current = now.isEmpty() ? "minecraft:diamond*1" : now;
        UIElement holder = new UIElement();
        holder.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100));
        holder.setOverflowVisible(true);
        body.addScrollViewChild(holder);
        Component heading = stage < 0 ? Component.translatable("gui.roll_mod.dailies.admin.bonus_card")
                : Component.translatable("gui.roll_mod.dailies.admin.from_stage", STAGES[stage]);
        new BattlePassRewardEditor(holder, heading, previewSpec(current), false, picked -> {
            String line = null;
            if (BattlePassReward.kind(picked) == BattlePassReward.Kind.MONEY && BattlePassReward.money(picked) > 0) {
                line = picked.strip();
            } else if (BattlePassReward.kind(picked) == BattlePassReward.Kind.ITEM && !BattlePassReward.stack(picked).isEmpty()) {
                // A new item keeps the line's range; a fresh line takes the picked count.
                int[] range = target >= 0 && !now.isEmpty() && BattlePassReward.kind(current) == BattlePassReward.Kind.ITEM
                        ? range(current) : new int[]{BattlePassReward.stack(picked).getCount(), BattlePassReward.stack(picked).getCount()};
                line = line(itemId(picked), range[0], range[1]);
            }
            if (line != null) {
                if (target < 0 || target >= bonus.payout.size()) bonus.addLine(line);
                else if (stage < 0) bonus.payout.set(target, line);
                else bonus.lineStages.get(target).set(stage, line);
                dirty = true;
            }
            bonusEditing = null;
            rebuild = true;
        }, () -> {
            bonusEditing = null;
            rebuild = true;
        }).show();
    }

    /** {@code namespace:item} of an item line. */
    private static String itemId(String spec) {
        int star = spec.lastIndexOf('*');
        return (star < 0 ? spec : spec.substring(0, star)).strip();
    }

    /** {@code {min, max}} of an item line; {@code *8} is {@code 8-8}, no count is one. */
    private static int[] range(String spec) {
        int star = spec.lastIndexOf('*');
        if (star < 0) return new int[]{1, 1};
        String amount = spec.substring(star + 1).strip();
        int dash = amount.indexOf('-');
        int min = parse(dash < 0 ? amount : amount.substring(0, dash), 1);
        int max = dash < 0 ? min : parse(amount.substring(dash + 1), min);
        return new int[]{min, Math.max(min, max)};
    }

    private static int parse(String text, int fallback) {
        try {
            return Math.max(1, Integer.parseInt(text.strip()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String line(String item, int min, int max) {
        int lo = Math.max(1, Math.min(min, max));
        int hi = Math.max(lo, max);
        return lo == hi ? item + "*" + lo : item + "*" + lo + "-" + hi;
    }

    /** A spec the battle pass's helpers read: a range collapses to its lower end. */
    private static String previewSpec(String spec) {
        if (BattlePassReward.kind(spec) != BattlePassReward.Kind.ITEM) return spec;
        return itemId(spec) + "*" + range(spec)[0];
    }

    private static Component describeLine(String spec) {
        if (BattlePassReward.kind(spec) != BattlePassReward.Kind.ITEM) return BattlePassReward.describe(spec);
        ItemStack stack = BattlePassReward.stack(previewSpec(spec));
        if (stack.isEmpty()) return Component.literal(spec).withStyle(ChatFormatting.RED);
        int[] range = range(spec);
        String amount = range[0] == range[1] ? String.valueOf(range[0]) : range[0] + "-" + range[1];
        return Component.literal(amount + " × ").append(stack.getHoverName());
    }

    /** One reward's card: its base item, then what it becomes from each quest stage on. */
    private void card() {
        String[] row = rows.get(entry);
        UIElement top = StaffUi.row();
        top.setOverflowVisible(true);
        Label title = StaffUi.text(Component.translatable("gui.roll_mod.dailies.admin.card").withStyle(ChatFormatting.YELLOW));
        title.layout(l -> l.flexBasis(0).flexGrow(1).height(StaffUi.ROW_H));
        title.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
        top.addChildren(title, StaffUi.button("gui.roll_mod.dailies.admin.back", 60, () -> {
            entry = -1;
            rebuild = true;
        }));
        body.addScrollViewChild(top);

        // As the bonus card: each line an item button and its amount from–to (rolled anew each time).
        body.addScrollViewChild(rangeLine(Component.translatable("gui.roll_mod.dailies.admin.base"), row[1],
                -1, spec -> row[1] = spec, null));

        body.addScrollViewChild(StaffUi.header("gui.roll_mod.dailies.admin.stages"));
        List<String> stages = stages(row);
        String shown = row[1];
        for (int st = 0; st < com.roll_54.roll_mod.minestar.dailytasks.TaskRewardPool.STAGES; st++) {
            int index = st;
            String own = st < stages.size() ? stages.get(st) : "";
            if (!own.isBlank()) shown = own;
            if (own.isBlank()) {
                // What it carries over from the stage before (dimmed); a click gives this stage its own.
                UIElement line = StaffUi.row();
                line.setOverflowVisible(true);
                line.addChild(stageLabel(STAGES[st]));
                line.addChild(preview(previewSpec(shown)));
                Button pick = StaffUi.button(Component.translatable("gui.roll_mod.dailies.admin.same", describeLine(shown))
                        .withStyle(s -> s.withColor(MUTED)), 0, () -> {
                    editing = index;
                    rebuild = true;
                });
                pick.layout(l -> l.flexBasis(0).flexGrow(1));
                StaffUi.leftCaption(pick);
                line.addChild(pick);
                body.addScrollViewChild(line);
            } else {
                body.addScrollViewChild(rangeLine(Component.literal(STAGES[st]), own, index,
                        spec -> setStage(row, index, spec), () -> {
                            setStage(row, index, "");
                            rebuild = true;
                        }));
            }
        }
        body.addScrollViewChild(saveRow());
    }

    private static Label stageLabel(String text) {
        Label label = StaffUi.text(Component.literal(text).withStyle(s -> s.withColor(MUTED)));
        label.layout(l -> l.width(60).height(StaffUi.ROW_H).flexShrink(0));
        label.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
        return label;
    }

    /**
     * One card line as on the bonus card: its label, the item (a click opens the picker on {@code target}), the
     * amount from–to, and ✕ when {@code remove} is given.
     */
    private UIElement rangeLine(Component labelText, String spec, int target,
                                java.util.function.Consumer<String> set, @javax.annotation.Nullable Runnable remove) {
        UIElement line = StaffUi.row();
        line.setOverflowVisible(true);
        Label label = StaffUi.text(labelText.copy().withStyle(s -> s.withColor(MUTED)));
        label.layout(l -> l.width(60).height(StaffUi.ROW_H).flexShrink(0));
        label.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
        line.addChildren(label, preview(previewSpec(spec)));
        Button pick = StaffUi.button(describeLine(spec), 0, () -> {
            editing = target;
            rebuild = true;
        });
        pick.layout(l -> l.flexBasis(0).flexGrow(1));
        StaffUi.leftCaption(pick);
        line.addChild(pick);
        int[] current = range(spec).clone();
        String item = itemId(spec);
        TextField min = new TextField();
        min.setText(String.valueOf(current[0]));
        min.layout(l -> l.width(28).height(StaffUi.ROW_H).flexShrink(0));
        Label dash = StaffUi.text(Component.literal("–"));
        dash.layout(l -> l.width(8).height(StaffUi.ROW_H).flexShrink(0));
        dash.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
        TextField max = new TextField();
        max.setText(String.valueOf(current[1]));
        max.layout(l -> l.width(28).height(StaffUi.ROW_H).flexShrink(0));
        min.setTextResponder(t -> {
            current[0] = parse(t, current[0]);
            set.accept(line(item, current[0], current[1]));
            dirty = true;
        });
        max.setTextResponder(t -> {
            current[1] = parse(t, current[1]);
            set.accept(line(item, current[0], current[1]));
            dirty = true;
        });
        line.addChildren(min, dash, max);
        if (remove != null) line.addChild(StaffUi.button(Component.literal("✕"), 16, remove));
        return line;
    }

    /** The item picker, for the card's base item or one of its stages. */
    private void itemPicker() {
        String[] row = rows.get(entry);
        int target = editing;
        List<String> stages = stages(row);
        String spec = target < 0 ? row[1] : target < stages.size() && !stages.get(target).isBlank() ? stages.get(target) : row[1];
        UIElement holder = new UIElement();
        holder.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100));
        holder.setOverflowVisible(true);
        body.addScrollViewChild(holder);
        Component heading = target < 0 ? Component.translatable("gui.roll_mod.dailies.admin.base")
                : Component.translatable("gui.roll_mod.dailies.admin.from_stage", STAGES[target]);
        new BattlePassRewardEditor(holder, heading, previewSpec(spec), false, picked -> {
            // The daily pool pays items only. A new item keeps the line's from–to.
            if (BattlePassReward.kind(picked) == BattlePassReward.Kind.ITEM && !BattlePassReward.stack(picked).isEmpty()) {
                int[] range = range(spec);
                String line = line(itemId(picked), range[0], range[1]);
                if (target < 0) row[1] = line;
                else setStage(row, target, line);
                dirty = true;
            }
            editing = null;
            rebuild = true;
        }, () -> {
            editing = null;
            rebuild = true;
        }).show();
    }

    private static List<String> stages(String[] row) {
        return row.length > 3 && !row[3].isBlank() ? new ArrayList<>(List.of(row[3].split(",", -1))) : new ArrayList<>();
    }

    private void setStage(String[] row, int stage, String spec) {
        List<String> stages = stages(row);
        while (stages.size() <= stage) stages.add("");
        stages.set(stage, spec);
        while (!stages.isEmpty() && stages.get(stages.size() - 1).isBlank()) stages.remove(stages.size() - 1);
        row[3] = String.join(",", stages);
        dirty = true;
    }

    /** Where Save and Revert were: every change is now sent on its own, with undo and redo in the tab's top row. */
    private UIElement saveRow() {
        UIElement row = new UIElement();
        row.layout(l -> l.height(0));
        return row;
    }

    /** What is sent to the server: the whole state of the editor. */
    private CompoundTag args() {
        CompoundTag args = new CompoundTag();
        ListTag list = new ListTag();
        for (String[] row : rows) list.add(StringTag.valueOf(String.join("|", row)));
        args.put("rows", list);
        ListTag bonusList = new ListTag();
        for (Bonus b : bonuses) {
            int w;
            try {
                w = Math.max(0, Integer.parseInt(b.weight.strip()));
            } catch (NumberFormatException e) {
                w = 1;
            }
            bonusList.add(StringTag.valueOf(DailyRewardConfig.bonusRowByLine(b.id, w, b.payout, b.lineStages)));
        }
        args.put("bonus", bonusList);
        long base = DailyRewardConfig.starcoinValue(starcoins);
        args.putLong("starcoins", base < 0 ? com.roll_54.roll_mod.minestar.dailytasks.TaskRewardPool.STARCOIN_AMOUNT : base);
        ListTag coinStages = new ListTag();
        for (String st : starcoinStages) {
            long v = DailyRewardConfig.starcoinValue(st);
            coinStages.add(StringTag.valueOf(v < 0 ? "" : String.valueOf(v)));
        }
        args.put("starcoinStages", coinStages);
        return args;
    }

    private static UIElement preview(String spec) {
        UIElement preview = new UIElement();
        preview.layout(l -> l.width(16).height(16).flexShrink(0));
        ItemStack stack = BattlePassReward.stack(spec);
        // Money has no item: the starcoin, as on the battle pass.
        IGuiTexture icon = !stack.isEmpty() ? new ItemStackTexture(stack)
                : BattlePassReward.kind(spec) == BattlePassReward.Kind.MONEY
                ? com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture.of(com.roll_54.roll_mod.RollMod.id("textures/item/lp.png"))
                : IGuiTexture.EMPTY;
        preview.style(s -> s.background(icon));
        return preview;
    }
}
