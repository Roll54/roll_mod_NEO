package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.roll_54.roll_mod.cosmetics.ItemSkinDefinition;
import com.roll_54.roll_mod.cosmetics.ItemSkinRegistry;
import com.roll_54.roll_mod.minestar.battlepass.BattlePassReward;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The column beside the Moderation tab's panel where a reward's item or skin is picked: a search field over a
 * scrolling grid. It takes a third of the tab while a reward editor shows it ({@link BattlePassRewardEditor}), so the
 * editor itself needs no scroll; skins are shown as their icons, like items. One per opened Moderation tab, reached
 * through {@link #current()} so every reward editor (battle pass, daily rewards, task icons) uses it.
 */
final class RewardSidePicker {

    private static final int CELL = 18;
    private static final int GRID_MAX = 400;
    private static List<Item> sorted;
    @Nullable
    private static RewardSidePicker current;

    final UIElement root = new UIElement();
    private final TextField search = new TextField();
    private final ScrollerView scroller = StaffUi.scroller();
    private final UIElement grid = new UIElement();

    private enum Mode { NONE, ITEMS, SKINS }

    private Mode mode = Mode.NONE;
    private String selected = "";
    private Consumer<String> onPick = s -> {};

    /** @param client the tab's client copy; the one a singleplayer server builds in the same JVM stays unused */
    RewardSidePicker(boolean client) {
        root.layout(l -> l.flexDirection(FlexDirection.COLUMN).heightPercent(100).gapRow(3));
        search.layout(l -> l.widthPercent(100).height(StaffUi.ROW_H).flexShrink(0));
        search.setTextResponder(t -> fill());
        grid.layout(l -> l.flexDirection(FlexDirection.ROW).flexWrap(FlexWrap.WRAP).widthPercent(100));
        grid.setOverflowVisible(true);
        scroller.addScrollViewChild(grid);
        root.addChildren(search, scroller);
        if (client) current = this;
    }

    /** The picker of the Moderation tab open now; null when none is. */
    @Nullable
    static RewardSidePicker current() {
        return current;
    }

    boolean isShown() {
        return mode != Mode.NONE;
    }

    /** Lists every item; {@code pick} gets the chosen item's id. {@code selectedId} is outlined. */
    void showItems(String selectedId, Consumer<String> pick) {
        open(Mode.ITEMS, selectedId, pick);
    }

    /** Lists a random skin and every skin as its icon; {@code pick} gets the reward spec ({@code skin:<id>}). */
    void showSkins(String selectedSpec, Consumer<String> pick) {
        open(Mode.SKINS, selectedSpec, pick);
    }

    private void open(Mode mode, String selected, Consumer<String> pick) {
        boolean same = this.mode == mode;
        this.mode = mode;
        this.selected = selected == null ? "" : selected;
        this.onPick = pick;
        if (!same) {
            search.setText("");
            scroller.verticalScroller.setValue(0f);
        }
        fill();
    }

    void hide() {
        mode = Mode.NONE;
        onPick = s -> {};
        grid.clearAllChildren();
    }

    private void fill() {
        grid.clearAllChildren();
        String q = search.getText().strip().toLowerCase(Locale.ROOT);
        if (mode == Mode.ITEMS) {
            int shown = 0;
            for (Item item : items()) {
                if (shown >= GRID_MAX) break;
                ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
                if (!q.isEmpty() && !key.toString().contains(q)
                        && !item.getDescription().getString().toLowerCase(Locale.ROOT).contains(q)) continue;
                shown++;
                ItemStack stack = new ItemStack(item);
                UIElement icon = new UIElement();
                icon.style(s -> s.background(new ItemStackTexture(stack)));
                grid.addChild(cell(icon, key.toString().equals(selected), List.of(stack.getHoverName(),
                        Component.literal(key.toString()).withStyle(ChatFormatting.DARK_GRAY)), key.toString()));
            }
        } else if (mode == Mode.SKINS) {
            Component random = Component.translatable("gui.roll_mod.battlepass.reward.random_skin");
            if (q.isEmpty() || random.getString().toLowerCase(Locale.ROOT).contains(q)) {
                UIElement icon = new UIElement();
                icon.style(s -> s.background(BattlePassRewardEditor.icon(BattlePassReward.SKIN + "random")));
                grid.addChild(cell(icon, selected.equals(BattlePassReward.SKIN + "random"), List.of(random),
                        BattlePassReward.SKIN + "random"));
            }
            for (ItemSkinDefinition skin : ItemSkinRegistry.all()) {
                Component name = skin.displayName();
                if (!q.isEmpty() && !name.getString().toLowerCase(Locale.ROOT).contains(q)
                        && !skin.skinId().toString().contains(q)) continue;
                String value = BattlePassReward.SKIN + skin.skinId();
                UIElement icon = SkinDollElement.Icon.skin(skin, false, () -> false);
                grid.addChild(cell(icon, selected.equals(value), List.of(name,
                        Component.literal(skin.skinId().toString()).withStyle(ChatFormatting.DARK_GRAY)), value));
            }
        }
    }

    /** One 18px cell around a 16px picture; gold when it is the current value. */
    private UIElement cell(UIElement icon, boolean picked, List<Component> tooltip, String value) {
        UIElement cell = new UIElement();
        cell.layout(l -> l.width(CELL).height(CELL).paddingAll(1));
        cell.style(s -> s.background(new ColorRectTexture(picked ? 0x80FFC040 : 0x30000000)));
        icon.layout(l -> l.width(16).height(16));
        icon.setAllowHitTest(false);
        cell.addChild(icon);
        cell.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> e.hoverTooltips = new HoverTooltips(tooltip, null, null,
                ItemStack.EMPTY));
        cell.addEventListener(UIEvents.CLICK, e -> {
            selected = value;
            onPick.accept(value);
        });
        return cell;
    }

    /** Every item, roll_mod's first, then Modern Industrialization's, then vanilla, then the rest; built once. */
    static List<Item> items() {
        if (sorted == null) {
            List<Item> all = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) if (item != Items.AIR) all.add(item);
            all.sort(Comparator.<Item>comparingInt(i -> rank(BuiltInRegistries.ITEM.getKey(i).getNamespace()))
                    .thenComparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
            sorted = List.copyOf(all);
        }
        return sorted;
    }

    private static int rank(String namespace) {
        return switch (namespace) {
            case "roll_mod" -> 0;
            case "modern_industrialization" -> 1;
            case "minecraft" -> 2;
            default -> 3;
        };
    }
}
