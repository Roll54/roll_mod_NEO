package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SimpleBinding;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.utils.UIElementProvider;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Switch;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.roll_54.roll_mod.minestar.deathlog.ClientDeathLogCache;
import com.roll_54.roll_mod.minestar.kits.ClientKitNamesCache;
import com.roll_54.roll_mod.minestar.hub.warp.ClientWarpCache;
import com.roll_54.roll_mod.minestar.letters.ClientLetterCache;
import com.roll_54.roll_mod.minestar.letters.LetterView;
import com.roll_54.roll_mod.minestar.hub.warp.Warp;
import com.roll_54.roll_mod.minestar.hub.warp.WarpApproval;
import com.roll_54.roll_mod.minestar.moderation.ClientModerationCache;
import com.roll_54.roll_mod.minestar.moderation.ModerationPermissions;
import com.roll_54.roll_mod.minestar.moderation.ModerationRow;
import com.roll_54.roll_mod.minestar.moderation.ModerationService;
import com.roll_54.roll_mod.minestar.moderation.Rule;
import com.roll_54.roll_mod.minestar.moderation.RulesStore;
import com.roll_54.roll_mod.minestar.moderation.TpsMonitor;
import com.roll_54.roll_mod.minestar.moderation.invsee.InvSeeLayout;
import com.roll_54.roll_mod.network.packet.InvSeePackets;
import com.roll_54.roll_mod.network.packet.ModerationActionPacket;
import com.roll_54.roll_mod.network.packet.ModerationActionPacket.Action;
import com.roll_54.roll_mod.network.packet.WarpActionPacket;
import com.roll_54.roll_mod.util.Durations;
import com.roll_54.roll_mod.util.LegacyText;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import org.appliedenergistics.yoga.YogaPositionType;

import javax.annotation.Nullable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The staff tab: players down the left, and on the right either the selected player's standing or
 * the warp queue, switched by the mode drop-down beside the live TPS readout.
 *
 * <p><b>Built for everyone.</b> {@code HubUI}'s tree has to be the same for every player on both
 * sides, so a non-moderator gets this tab too; they simply never see it, because {@code HubUI} hides
 * its bookmark while {@link ClientModerationCache#ALLOWED} is false, and every action is re-checked
 * on the server by {@code ModerationActionPacket} regardless.
 *
 * <p><b>Exactly one sync value</b>, the TPS on {@code modeRow}. Everything else comes through
 * {@code SyncModerationPacket} and {@code ClientWarpCache}. Sync ids are handed out in attachment
 * order, so a value created anywhere inside a rebuild would get an id the other side never
 * allocates and silently blank some other tab's binding — keep it that way.
 *
 * <p>Every rebuild is driven from the one TICK on the tab root and guarded by a signature string,
 * the {@link WarpTab} idiom. The two panes are stacked absolutely and switched by height, not
 * {@code setDisplay}, so nothing in them ever stops ticking.
 */
public final class ModerationTab {

    private static final int PADDING = 6;
    private static final int LIST_W = 130;
    private static final int ROW_H = 16;
    private static final int LINE_H = 12;
    private static final int MARK = 16;
    private static final int GAP = 3;

    private static final int POPUP_W = 250;
    private static final int POPUP_H = 214;

    private static final int COLOR_PANEL = 0x40000000;
    private static final int COLOR_ROW = 0x30FFFFFF;
    private static final int COLOR_ROW_SELECTED = 0x60FFFFFF;

    private static final int MODE_PLAYERS = 0;
    private static final int MODE_WARPS = 1;
    private static final int MODE_LETTERS = 2;
    private static final int MODE_KITS = 3;
    private static final int MODE_DEATHS = 4;
    /** The server's settings for what was ported from Eden (join history, mentions) and the chat's other knobs. */
    private static final int MODE_SETTINGS = 5;
    /** The command blocker (ported from Eden_LD), the staff's polls and the players' tickets. */
    private static final int MODE_COMMANDS = 6;
    private static final int MODE_POLLS = 7;
    private static final int MODE_TICKETS = 8;
    /** The battle pass editor: points, block quests, every reward. */
    private static final int MODE_BATTLEPASS = 9;
    /** What the daily tasks pay: the reward pool and the stage ingots. */
    private static final int MODE_DAILIES = 10;
    /**
     * The task editor's own mode, before it became the second page of {@link #MODE_DAILIES}.
     * @deprecated not offered any more; kept, not deleted.
     */
    @Deprecated
    private static final int MODE_TASKS = 11;
    private static final String[] MODE_KEYS = {
            "gui.roll_mod.hub.moderation.mode.players",
            "gui.roll_mod.hub.moderation.mode.warps",
            "gui.roll_mod.hub.moderation.mode.letters",
            "gui.roll_mod.hub.moderation.mode.kits",
            "gui.roll_mod.hub.moderation.mode.deaths",
            "gui.roll_mod.hub.moderation.mode.settings",
            "gui.roll_mod.hub.moderation.mode.commands",
            "gui.roll_mod.hub.moderation.mode.polls",
            "gui.roll_mod.hub.moderation.mode.tickets",
            "gui.roll_mod.hub.moderation.mode.battlepass",
            "gui.roll_mod.hub.moderation.mode.dailies",
            "gui.roll_mod.hub.moderation.mode.tasks",
            "gui.roll_mod.hub.moderation.mode.frozen"};
    /** Chunks the server's freezer stopped (crashes, overloads, staff pauses): see FrozenChunksPanel. */
    private static final int MODE_FROZEN = 12;
    private static final int MODE_W = 110;

    /** The player list's presence filter, cycled by its button. */
    private static final int PRESENCE_ALL = 0;
    private static final int PRESENCE_ONLINE = 1;
    private static final int PRESENCE_OFFLINE = 2;
    private static final String[] PRESENCE_KEYS = {
            "gui.roll_mod.hub.moderation.filter.all",
            "gui.roll_mod.hub.moderation.filter.online",
            "gui.roll_mod.hub.moderation.filter.offline"};
    private static final String[] SEARCH_KEYS = {
            "gui.roll_mod.hub.moderation.search.tip",
            "gui.roll_mod.hub.moderation.search.warps",
            "gui.roll_mod.hub.moderation.search.letters",
            "gui.roll_mod.hub.moderation.search.kits",
            "gui.roll_mod.hub.moderation.search.deaths",
            "gui.roll_mod.hub.moderation.search.settings",
            "gui.roll_mod.hub.moderation.search.settings",
            "gui.roll_mod.hub.moderation.search.settings",
            "gui.roll_mod.hub.moderation.search.settings",
            "gui.roll_mod.hub.moderation.search.settings",
            "gui.roll_mod.hub.moderation.search.settings"};

    private ModerationTab() {}

    /** What a punishment popup is for. */
    private enum Kind { MUTE, WARN, BAN }

    public static UIElement build(Player player, Consumer<Boolean> inventory) {
        ServerPlayer server = player instanceof ServerPlayer sp ? sp : null;

        UIElement root = new UIElement();
        root.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100).heightPercent(100)
                .paddingAll(PADDING));

        HubSection.Info section = HubSection.info("moderation");
        // One "are you sure?" window for the actions that cannot be taken back lightly.
        HubConfirm confirmer = new HubConfirm();

        // Per-viewer client state.
        int[] mode = {MODE_PLAYERS};
        UUID[] selectedPlayer = {null};
        UUID[] selectedWarp = {null};
        String[] filter = {""};
        // The player list's own filters, kept across mode switches: who is shown by presence, and
        // whether only those with a record are.
        int[] presence = {PRESENCE_ALL};
        boolean[] punishedOnly = {false};

        /* ---------------------------------------- left: players ---------------------------------------- */

        UIElement left = new UIElement();
        left.layout(l -> l.flexDirection(FlexDirection.COLUMN).width(LIST_W).heightPercent(100)
                .gapRow(GAP));

        TextField search = new TextField();
        search.setText("");
        search.layout(l -> l.widthPercent(100).height(ROW_H));
        search.setTextResponder(text -> filter[0] = text == null ? "" : text.strip().toLowerCase());
        // The hint follows the mode: what the box searches is whatever the list is showing.
        search.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> e.hoverTooltips = new HoverTooltips(
                // Bounded: a mode added without its own hint falls back to the last one rather than crashing the screen.
                List.of(Component.translatable(SEARCH_KEYS[Math.min(mode[0], SEARCH_KEYS.length - 1)])), null, null, ItemStack.EMPTY));

        ScrollerView players = scroller();

        // Players-mode filters, under the search: a presence cycle (all, online, offline) and a
        // "punished" toggle. Squashed to nothing in the other modes — height, not setDisplay, as the
        // panes are. Client state only, so no sync value.
        UIElement filters = new UIElement();
        // 2px more above and below than the column's gap: on AE2 and Ore the buttons' faces reach a pixel past their
        // box, and ran into the search field.
        filters.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H)
                .gapColumn(GAP).marginTop(2).marginBottom(2));
        filters.setOverflowVisible(true);
        Button presenceButton = new Button();
        presenceButton.layout(l -> l.flexGrow(1).flexBasis(0).height(ROW_H));
        presenceButton.text.layout(l -> l.marginTop(1)); // the caption 1px lower
        presenceButton.setText(presenceLabel(presence[0]));
        presenceButton.setOnClick(e -> {
            presence[0] = (presence[0] + 1) % PRESENCE_KEYS.length;
            presenceButton.setText(presenceLabel(presence[0]));
        });
        hint(presenceButton, "gui.roll_mod.hub.moderation.filter.presence.tip");
        Button punishedButton = new Button();
        punishedButton.layout(l -> l.flexGrow(1).flexBasis(0).height(ROW_H));
        punishedButton.text.layout(l -> l.marginTop(1)); // the caption 1px lower
        punishedButton.setText(punishedLabel(false));
        punishedButton.setOnClick(e -> {
            punishedOnly[0] = !punishedOnly[0];
            punishedButton.setText(punishedLabel(punishedOnly[0]));
        });
        hint(punishedButton, "gui.roll_mod.hub.moderation.filter.punished.tip");
        filters.addChildren(presenceButton, punishedButton);

        left.addChildren(search, filters, players);

        /* ---------------------------------------- right: modes ----------------------------------------- */

        UIElement right = new UIElement();
        right.layout(l -> l.flexDirection(FlexDirection.COLUMN).flexGrow(1).heightPercent(100)
                .gapRow(GAP));

        // The tab's one sync value: hundredths of a TPS, zero for anyone who may not moderate so the
        // number is not handed to players who cannot see it anyway.
        SimpleBinding<Integer> tps = DataBindingBuilder.intValS2C((Supplier<Integer>) () ->
                        server == null || !ModerationPermissions.canModerate(server)
                                ? 0 : TpsMonitor.tpsHundredths())
                .initialValue(2000).build();

        UIElement modeRow = new UIElement();
        // 2px clear of the pane under it, which otherwise covered the drop-down's bottom edge.
        modeRow.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H)
                .gapColumn(GAP).marginBottom(2));
        modeRow.setOverflowVisible(true);
        modeRow.addSyncValue(tps.getSyncValue());

        // A drop-down of the modes. Letters is only offered to those who may write them, Kits to those
        // who may rename kits — the tick
        // below keeps the list in step with that permission, so it only ever holds what the viewer
        // can actually do. No sync value, so the candidates may differ between sides.
        Selector<Integer> modeSelector = new Selector<>();
        // Null-safe: setCandidateUIProvider re-renders the current value, and there is none yet.
        modeSelector.setCandidateUIProvider(ModerationTab::modeCandidate);
        modeSelector.setCandidates(modes(ClientModerationCache.MAY_WRITE_LETTERS, ClientKitNamesCache.ALLOWED,
                ClientModerationCache.MAY_DEATHLOG));
        modeSelector.setSelected(MODE_PLAYERS, false);
        modeSelector.layout(l -> l.width(MODE_W).height(ROW_H));
        // Every mode at once, no scroll bar.
        modeSelector.selectorStyle(st -> st.maxItemCount(MODE_KEYS.length));
        modeSelector.scrollerView.scrollerStyle(st -> st.verticalScrollDisplay(
                com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay.NEVER));
        modeSelector.setOnValueChanged(m -> {
            if (m != null) mode[0] = m;
        });
        hint(modeSelector, "gui.roll_mod.hub.moderation.mode.tip");

        Label tpsLabel = new Label();
        tpsLabel.layout(l -> l.flexGrow(1).height(ROW_H));
        tpsLabel.textStyle(t -> t.textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER).textShadow(com.roll_54.roll_mod.minestar.theme.RollUi.textShadow()));
        hint(tpsLabel, "gui.roll_mod.hub.moderation.tps.tip");

        // The tasks mode has two pages — what the dailies pay, and the tasks themselves — switched here, right of the TPS.
        int[] dailiesPage = {0};
        UIElement dailiesSwitch = new UIElement();
        dailiesSwitch.layout(l -> l.flexDirection(FlexDirection.ROW).gapColumn(3).height(ROW_H).flexShrink(0));
        dailiesSwitch.setOverflowVisible(true);
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button rewardsPage = StaffUi.button(
                "gui.roll_mod.hub.moderation.tasks_page.rewards", 70, () -> dailiesPage[0] = 0);
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button tasksPage = StaffUi.button(
                "gui.roll_mod.hub.moderation.tasks_page.tasks", 70, () -> dailiesPage[0] = 1);
        boolean[] dUndo = {false}, dRedo = {false};
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button dailiesUndo = StaffUi.button(
                Component.literal("↶"), 20, () -> dUndo[0] = true);
        hint(dailiesUndo, "gui.roll_mod.battlepass.admin.undo");
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button dailiesRedo = StaffUi.button(
                Component.literal("↷"), 20, () -> dRedo[0] = true);
        hint(dailiesRedo, "gui.roll_mod.battlepass.admin.redo");
        dailiesSwitch.addChildren(dailiesUndo, dailiesRedo, rewardsPage, tasksPage);
        dailiesSwitch.setDisplay(false);

        // The battle pass mode's pages (points, rewards) and its undo / redo, in the same place.
        UIElement battlePassSwitch = new UIElement();
        battlePassSwitch.layout(l -> l.flexDirection(FlexDirection.ROW).gapColumn(3).height(ROW_H).flexShrink(0));
        battlePassSwitch.setOverflowVisible(true);
        int[] bpPageClick = {-1};
        boolean[] bpUndo = {false}, bpRedo = {false};
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button bpUndoButton = StaffUi.button(
                Component.literal("↶"), 20, () -> bpUndo[0] = true);
        hint(bpUndoButton, "gui.roll_mod.battlepass.admin.undo");
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button bpRedoButton = StaffUi.button(
                Component.literal("↷"), 20, () -> bpRedo[0] = true);
        hint(bpRedoButton, "gui.roll_mod.battlepass.admin.redo");
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button bpPointsPage = StaffUi.button(
                "gui.roll_mod.battlepass.admin.page.points", 60, () -> bpPageClick[0] = BattlePassAdminPanel.PAGE_POINTS);
        com.lowdragmc.lowdraglib2.gui.ui.elements.Button bpRewardsPage = StaffUi.button(
                "gui.roll_mod.battlepass.admin.page.rewards", 70, () -> bpPageClick[0] = BattlePassAdminPanel.PAGE_REWARDS);
        battlePassSwitch.addChildren(bpUndoButton, bpRedoButton, bpPointsPage, bpRewardsPage);
        battlePassSwitch.setDisplay(false);
        modeRow.addChildren(modeSelector, tpsLabel, dailiesSwitch, battlePassSwitch);

        // Both panes live in one box and are stacked on top of each other; the inactive one is
        // squashed to nothing. See the class javadoc for why not setDisplay.
        UIElement stack = new UIElement();
        stack.layout(l -> l.widthPercent(100).flexBasis(0).flexGrow(1));
        stack.setOverflowVisible(false);

        UIElement playerPane = pane();
        UIElement warpPane = pane();
        LetterComposer composer = new LetterComposer(inventory);
        UIElement kitPane = pane();
        KitItemsEditor kitItems = new KitItemsEditor(player, inventory);
        KitNamesPanel kits = new KitNamesPanel(kitPane, confirmer, kitItems::open);
        // Back from a kit's items chest: straight to Kits mode, on that kit. Read on the client only —
        // in singleplayer the server builds this tab in the same JVM and must not use it up — and once.
        String returningKit = player.level().isClientSide() ? KitNamesPanel.takeReturnTo() : null;
        if (returningKit != null) {
            mode[0] = MODE_KITS;
            modeSelector.setSelected(MODE_KITS, false);
            kits.selected[0] = returningKit;
        }
        UIElement deathPane = pane();
        DeathLogPanel deaths = new DeathLogPanel(deathPane, confirmer, player.level().isClientSide());
        UIElement settingsPane = pane();
        QuestPicker chapterPicker = new QuestPicker(id -> {});
        settingsPane.addChild(ModerationSettings.build(player.level().isClientSide(), chapterPicker));
        UIElement commandsPane = pane();
        UIElement pollsPane = pane();
        UIElement ticketsPane = pane();
        StaffModerationPanels staffPanels = new StaffModerationPanels(player.level().isClientSide(),
                commandsPane, pollsPane, ticketsPane);
        // Where a reward's item or skin is picked, beside the panel (see RewardSidePicker).
        RewardSidePicker sidePicker = new RewardSidePicker(player.level().isClientSide());
        UIElement pickerColumn = sidePicker.root;
        pickerColumn.layout(l -> l.widthPercent(33).flexShrink(0).marginRight(GAP));
        pickerColumn.setDisplay(false);
        UIElement battlePassPane = pane();
        QuestPicker battlePassPicker = new QuestPicker(id -> {});
        BattlePassAdminPanel battlePass = new BattlePassAdminPanel(battlePassPane, battlePassPicker,
                player.level().isClientSide());
        UIElement dailiesPane = pane();
        DailyRewardsAdminPanel dailies = new DailyRewardsAdminPanel(dailiesPane, player.level().isClientSide());
        UIElement tasksPane = pane();
        TasksAdminPanel tasks = new TasksAdminPanel(tasksPane, player.level().isClientSide());
        UIElement frozenPane = pane();
        FrozenChunksPanel frozen = new FrozenChunksPanel(frozenPane, player.level().isClientSide());
        stack.addChildren(playerPane, warpPane, composer.pane, kitPane, deathPane, settingsPane,
                commandsPane, pollsPane, ticketsPane, battlePassPane, dailiesPane, tasksPane, frozenPane);

        right.addChildren(modeRow, stack);

        /* ------------------------------------------ player pane ---------------------------------------- */

        // Rebuilt on change: who is selected and what they are serving.
        UIElement detail = new UIElement();
        detail.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100)
                .flexBasis(0).flexGrow(1).paddingAll(PADDING));
        detail.style(s -> s.background(new ColorRectTexture(COLOR_PANEL)));

        // Built once, so a message being typed survives the detail's once-a-second rebuilds.
        UIElement whitelist = new UIElement();
        // 1px off the pane's bottom edge, which clips: the Save button's face reaches a pixel below its box on AE2 and Ore.
        whitelist.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H)
                .gapColumn(GAP).marginBottom(1));

        Switch whitelistSwitch = new Switch();
        whitelistSwitch.layout(l -> l.width(26).height(ROW_H));
        // Not sent on the flip: the switch goes back to what the server says, and the change is sent
        // only once it is confirmed — a whitelist switched by a stray click locks everyone out.
        whitelistSwitch.setOnSwitchChanged(on -> {
            whitelistSwitch.setOn(!on, false);
            confirmer.ask(Component.translatable(on
                            ? "gui.roll_mod.hub.confirm.whitelist.on" : "gui.roll_mod.hub.confirm.whitelist.off"),
                    Component.translatable(on
                            ? "gui.roll_mod.hub.confirm.whitelist.on.button" : "gui.roll_mod.hub.confirm.whitelist.off.button"),
                    () -> PacketDistributor.sendToServer(ModerationActionPacket.whitelist(on)));
        });
        hint(whitelistSwitch, "gui.roll_mod.hub.moderation.whitelist.tip");

        Label whitelistLabel = new Label();
        whitelistLabel.layout(l -> l.width(70).height(ROW_H));
        whitelistLabel.textStyle(t -> t.textAlignVertical(Vertical.CENTER));

        TextField whitelistMessage = new TextField();
        whitelistMessage.setText("");
        whitelistMessage.layout(l -> l.flexGrow(1).height(ROW_H));
        hint(whitelistMessage, "gui.roll_mod.hub.moderation.whitelist.message.tip");

        Button whitelistSave = new Button();
        whitelistSave.setText(Component.translatable("gui.roll_mod.hub.moderation.save"));
        whitelistSave.layout(l -> l.width(34).height(ROW_H));
        whitelistSave.setOnClick(e -> PacketDistributor.sendToServer(
                ModerationActionPacket.whitelistMessage(whitelistMessage.getText())));

        whitelist.addChildren(whitelistSwitch, whitelistLabel, whitelistMessage, whitelistSave);
        playerPane.addChildren(detail, whitelist);

        /* ------------------------------------------- warp pane ----------------------------------------- */

        // The warps themselves are listed on the left; this is the selected one.
        UIElement warpDetail = new UIElement();
        warpDetail.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100)
                .flexBasis(0).flexGrow(1).paddingAll(PADDING));
        warpDetail.style(s -> s.background(new ColorRectTexture(COLOR_PANEL)));

        UIElement warpActions = new UIElement();
        warpActions.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100).gapRow(GAP));

        // Shown instead of warpDetail while "Edit" is on.
        WarpEditor warpEditor = new WarpEditor();
        boolean[] editingWarp = {false};
        warpEditor.box.setDisplay(false);

        warpPane.addChildren(warpDetail, warpEditor.box, warpActions);

        /* -------------------------------------------- popups ------------------------------------------- */

        Punish mute = punishPopup(Kind.MUTE, confirmer);
        Punish warn = punishPopup(Kind.WARN, confirmer);
        Punish ban = punishPopup(Kind.BAN, confirmer);

        /* --------------------------------------------- tree -------------------------------------------- */

        UIElement body = new UIElement();
        body.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).flexBasis(0)
                .flexGrow(1).gapColumn(1));
        // The divider between the list and the panel: drag to resize, double-click to reset.
        UIElement splitHandle = HubSplit.handle("moderation", left, LIST_W, player.level().isClientSide());
        body.addChildren(left, splitHandle, pickerColumn, right);

        // Overlays last, so they cover everything.
        root.addChildren(HubSection.header("moderation", section), body,
                section.overlay(), mute.floating.root(), warn.floating.root(), ban.floating.root(),
                composer.popup.root(), warpEditor.picker.popup.root(), chapterPicker.popup.root(),
                battlePassPicker.popup.root(), confirmer.root(),
                kitItems.popup.root());
        root.addEventListener(UIEvents.TICK, e -> kitItems.sync());

        /* --------------------------------------------- tick -------------------------------------------- */

        String[] listSig = {null};
        String[] detailSig = {null};
        String[] warpSig = {null};
        int[] leftMode = {-1};
        int[] shownMode = {-1};
        int[] shownPage = {-1};
        int[] pendingShown = {-1};
        boolean[] lettersOffered = {ClientModerationCache.MAY_WRITE_LETTERS};
        boolean[] kitsOffered = {ClientKitNamesCache.ALLOWED};
        boolean[] deathsOffered = {ClientModerationCache.MAY_DEATHLOG};
        boolean[] settingsOffered = {ClientModerationCache.MAY_BAN};
        int[] whitelistVersion = {-1};

        root.addEventListener(UIEvents.TICK, e -> {
            long now = System.currentTimeMillis();
            List<ClientModerationCache.Row> rows = ClientModerationCache.ROWS;

            // TPS, colour decided here from the same thresholds the server alerts on.
            Integer hundredths = tps.getSyncValue().getValue();
            double value = hundredths == null ? 20.0 : hundredths / 100.0;
            tpsLabel.setText(Component.translatable("gui.roll_mod.hub.moderation.tps",
                    Component.literal(TpsMonitor.format(value)).withStyle(TpsMonitor.colour(value))));

            // Lost the letters permission while in letters mode: fall back rather than strand them.
            if (!ClientModerationCache.MAY_WRITE_LETTERS && mode[0] == MODE_LETTERS) mode[0] = MODE_PLAYERS;
            if (!ClientKitNamesCache.ALLOWED && mode[0] == MODE_KITS) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_DEATHLOG && mode[0] == MODE_DEATHS) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_BAN && mode[0] == MODE_SETTINGS) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_BAN && mode[0] == MODE_COMMANDS) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_BAN && mode[0] == MODE_BATTLEPASS) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_BAN && mode[0] == MODE_DAILIES) mode[0] = MODE_PLAYERS;
            if (!ClientModerationCache.MAY_BAN && mode[0] == MODE_FROZEN) mode[0] = MODE_PLAYERS;
            // A mode that gained or lost its "!" is drawn again (the candidates are built once, when set).
            int pendingNow = pendingModes();
            if (pendingNow != pendingShown[0]) {
                pendingShown[0] = pendingNow;
                modeSelector.setCandidates(modes(lettersOffered[0], kitsOffered[0], deathsOffered[0]));
                modeSelector.setSelected(mode[0], false);
            }
            if (lettersOffered[0] != ClientModerationCache.MAY_WRITE_LETTERS
                    || kitsOffered[0] != ClientKitNamesCache.ALLOWED
                    || deathsOffered[0] != ClientModerationCache.MAY_DEATHLOG
                    || settingsOffered[0] != ClientModerationCache.MAY_BAN) {
                settingsOffered[0] = ClientModerationCache.MAY_BAN;
                lettersOffered[0] = ClientModerationCache.MAY_WRITE_LETTERS;
                kitsOffered[0] = ClientKitNamesCache.ALLOWED;
                deathsOffered[0] = ClientModerationCache.MAY_DEATHLOG;
                modeSelector.setCandidates(modes(lettersOffered[0], kitsOffered[0], deathsOffered[0]));
                modeSelector.setSelected(mode[0], false);
            }

            if (shownMode[0] != mode[0]) {
                // A new mode starts clean: the search and the selections belonged to the old list.
                if (shownMode[0] != -1) {
                    search.setText("");
                    filter[0] = "";
                    selectedPlayer[0] = null;
                    selectedWarp[0] = null;
                    kits.selected[0] = null;
                    editingWarp[0] = false;
                }
                shownMode[0] = mode[0];
                sidePicker.hide();
                // Only the modes that list something have the left column; letters only in their own mode.
                boolean hasList = mode[0] == MODE_PLAYERS || mode[0] == MODE_WARPS || mode[0] == MODE_LETTERS
                        || mode[0] == MODE_KITS || mode[0] == MODE_DEATHS;
                left.setDisplay(hasList);
                splitHandle.setDisplay(hasList);
                boolean playersMode = mode[0] == MODE_PLAYERS;
                filters.layout(l -> l.height(playersMode ? ROW_H : 0));
                // Clipped only while squashed: shown, the buttons' bevelled edges (drawn a pixel past their box on
                // AE2 and Ore) must not be cut off.
                filters.setOverflowVisible(playersMode);
                show(playerPane, mode[0] == MODE_PLAYERS);
                show(warpPane, mode[0] == MODE_WARPS);
                show(composer.pane, mode[0] == MODE_LETTERS);
                show(kitPane, mode[0] == MODE_KITS);
                show(deathPane, mode[0] == MODE_DEATHS);
                show(settingsPane, mode[0] == MODE_SETTINGS);
                show(commandsPane, mode[0] == MODE_COMMANDS);
                show(pollsPane, mode[0] == MODE_POLLS);
                show(ticketsPane, mode[0] == MODE_TICKETS);
                show(frozenPane, mode[0] == MODE_FROZEN);
                if (mode[0] == MODE_FROZEN) frozen.enter();
                show(battlePassPane, mode[0] == MODE_BATTLEPASS);
                if (mode[0] == MODE_BATTLEPASS) battlePass.enter();
                shownPage[0] = -1; // the tasks mode's page is (re)shown below
                staffPanels.enter(mode[0] == MODE_COMMANDS, mode[0] == MODE_POLLS, mode[0] == MODE_TICKETS);
                if (mode[0] == MODE_DEATHS) deaths.enter();
                if (!Integer.valueOf(mode[0]).equals(modeSelector.getValue())) {
                    modeSelector.setSelected(mode[0], false);
                }
            }
            composer.tick(mode[0] == MODE_LETTERS);
            if (mode[0] == MODE_KITS) kits.tick();
            staffPanels.tick(mode[0] == MODE_COMMANDS, mode[0] == MODE_POLLS, mode[0] == MODE_TICKETS);
            if (mode[0] == MODE_FROZEN) frozen.tick();
            // The battle pass: its page buttons, undo / redo, and the panel.
            boolean bpMode = mode[0] == MODE_BATTLEPASS;
            if (battlePassSwitch.isDisplayed() != bpMode) battlePassSwitch.setDisplay(bpMode);
            if (bpMode) {
                if (bpPageClick[0] >= 0) {
                    battlePass.showPage(bpPageClick[0]);
                    bpPageClick[0] = -1;
                }
                if (bpUndo[0]) battlePass.undo();
                if (bpRedo[0]) battlePass.redo();
                battlePass.tick();
                bpPointsPage.setText(Component.translatable("gui.roll_mod.battlepass.admin.page.points")
                        .withStyle(battlePass.page() == BattlePassAdminPanel.PAGE_POINTS ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
                bpRewardsPage.setText(Component.translatable("gui.roll_mod.battlepass.admin.page.rewards")
                        .withStyle(battlePass.page() == BattlePassAdminPanel.PAGE_REWARDS ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
                bpUndoButton.setText(Component.literal("↶").withStyle(battlePass.canUndo() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
                bpRedoButton.setText(Component.literal("↷").withStyle(battlePass.canRedo() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
            }
            bpUndo[0] = false;
            bpRedo[0] = false;
            // The item / skin column beside the panel, while a reward editor uses it.
            if (pickerColumn.isDisplayed() != sidePicker.isShown()) pickerColumn.setDisplay(sidePicker.isShown());
            // The tasks mode: its page switch, and whichever page is shown.
            boolean tasksMode = mode[0] == MODE_DAILIES;
            if (dailiesSwitch.isDisplayed() != tasksMode) dailiesSwitch.setDisplay(tasksMode);
            int page = tasksMode ? dailiesPage[0] : -2;
            if (page != shownPage[0]) {
                shownPage[0] = page;
                show(dailiesPane, page == 0);
                show(tasksPane, page == 1);
                if (page == 0) dailies.enter();
                if (page == 1) tasks.enter();
                rewardsPage.setText(net.minecraft.network.chat.Component.translatable("gui.roll_mod.hub.moderation.tasks_page.rewards")
                        .withStyle(page == 0 ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.WHITE));
                tasksPage.setText(net.minecraft.network.chat.Component.translatable("gui.roll_mod.hub.moderation.tasks_page.tasks")
                        .withStyle(page == 1 ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.WHITE));
            }
            // Undo / redo act on the page shown.
            if (page == 0 && dUndo[0]) dailies.undo();
            if (page == 0 && dRedo[0]) dailies.redo();
            if (page == 1 && dUndo[0]) tasks.undo();
            if (page == 1 && dRedo[0]) tasks.redo();
            dUndo[0] = false;
            dRedo[0] = false;
            if (page == 0) dailies.tick();
            if (page == 1) tasks.tick();
            if (page == 0 || page == 1) {
                boolean u = page == 0 ? dailies.canUndo() : tasks.canUndo();
                boolean r = page == 0 ? dailies.canRedo() : tasks.canRedo();
                dailiesUndo.setText(Component.literal("↶").withStyle(u ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
                dailiesRedo.setText(Component.literal("↷").withStyle(r ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
            }
            if (mode[0] == MODE_DEATHS) deaths.tick();

            // Left list: whatever the mode is about.
            List<Warp> allWarps = ClientWarpCache.WARPS;
            StringBuilder sig = new StringBuilder().append(mode[0]).append('|').append(filter[0]).append('|');
            switch (mode[0]) {
                case MODE_PLAYERS -> {
                    List<ClientModerationCache.Row> shown = matching(rows, filter[0], presence[0],
                            punishedOnly[0], now);
                    sig.append(selectedPlayer[0]).append('|').append(presence[0])
                            .append(punishedOnly[0] ? 'p' : '_').append('|').append(ClientModerationCache.MAY_INV_SEE)
                            .append(ClientModerationCache.MAY_INV_EDIT).append('|');
                    for (ClientModerationCache.Row row : shown) {
                        sig.append(row.row().id()).append(row.row().online() ? '+' : '-')
                                .append(row.row().warns()).append('/').append(row.row().autoWarns())
                                .append(row.muted(now) ? 'm' : '_')
                                .append(row.banned(now) ? 'b' : '_').append(';');
                    }
                    if (!sig.toString().equals(listSig[0])) {
                        listSig[0] = sig.toString();
                        rebuildPlayers(players, shown, now, selectedPlayer, filter[0],
                                presence[0] != PRESENCE_ONLINE, confirmer);
                    }
                }
                case MODE_WARPS -> {
                    List<Warp> shown = matchingWarps(allWarps, filter[0]);
                    sig.append(selectedWarp[0]).append('|');
                    for (Warp w : shown) {
                        sig.append(w.id()).append('/').append(w.approval().id()).append('/')
                                .append(w.questLocked()).append('/')
                                .append(w.reports().size()).append(';');
                    }
                    if (!sig.toString().equals(listSig[0])) {
                        listSig[0] = sig.toString();
                        rebuildWarps(players, shown, selectedWarp);
                    }
                }
                case MODE_KITS -> {
                    sig.append(ClientKitNamesCache.VERSION).append('|').append(kits.selected[0]);
                    if (!sig.toString().equals(listSig[0])) {
                        listSig[0] = sig.toString();
                        KitNamesPanel.rebuildList(players, filter[0], kits.selected);
                    }
                }
                case MODE_DEATHS -> {
                    sig.append(ClientDeathLogCache.VERSION).append('|').append(deaths.victim[0]);
                    if (!sig.toString().equals(listSig[0])) {
                        listSig[0] = sig.toString();
                        DeathLogPanel.rebuildVictims(players, filter[0], deaths.victim);
                    }
                }
                case MODE_LETTERS -> {
                    // Minutes, not seconds: rows show times of day, and the only thing the clock
                    // changes on its own is a letter crossing into "expired".
                    sig.append(ClientLetterCache.VERSION).append('|').append(composer.editingId())
                            .append('|').append(now / 60_000L);
                    if (!sig.toString().equals(listSig[0])) {
                        listSig[0] = sig.toString();
                        rebuildLetters(players, ClientLetterCache.LETTERS, filter[0], now, composer);
                    }
                }
                default -> {
                    // No list in this mode: the left column is hidden.
                }
            }

            // Player detail. Seconds, not millis, in the signature: a running countdown rebuilds
            // once a second rather than every frame.
            ClientModerationCache.Row current = find(rows, selectedPlayer[0]);
            String dSig = ClientModerationCache.VERSION + ":" + selectedPlayer[0] + ":"
                    + (current == null ? "" : now / 1000L) + ":" + ClientModerationCache.MAY_BAN
                    + ":" + ClientModerationCache.MAY_INV_SEE + ":" + ClientModerationCache.MAY_INV_EDIT;
            if (!dSig.equals(detailSig[0])) {
                detailSig[0] = dSig;
                detail.clearAllChildren();
                buildDetail(detail, current, now, mute, warn, ban);
            }

            // Whitelist row: state follows the server, the message only when nobody is typing it.
            if (whitelistVersion[0] != ClientModerationCache.VERSION) {
                whitelistVersion[0] = ClientModerationCache.VERSION;
                boolean mayBan = ClientModerationCache.MAY_BAN;
                // height(0) rather than setDisplay: see the class javadoc.
                whitelist.layout(l -> l.height(mayBan ? ROW_H : 0));
                // Clipped only while squashed: shown, the Save button's bevelled edge must not be cut off.
                whitelist.setOverflowVisible(mayBan);
                whitelistSwitch.setOn(ClientModerationCache.WHITELIST, false);
                whitelistLabel.setText(Component.translatable(ClientModerationCache.WHITELIST
                        ? "gui.roll_mod.hub.moderation.whitelist.on"
                        : "gui.roll_mod.hub.moderation.whitelist.off")
                        .withStyle(ClientModerationCache.WHITELIST
                                ? ChatFormatting.RED : ChatFormatting.GREEN));
                if (!whitelistMessage.isFocused()) {
                    whitelistMessage.setText(ClientModerationCache.WHITELIST_MESSAGE);
                }
            }

            // Warp detail and actions.
            Warp currentWarp = findWarp(allWarps, selectedWarp[0]);
            String wSig = selectedWarp[0] + ":" + editingWarp[0] + ":" + (currentWarp == null ? ""
                    : currentWarp.approval().id() + "/" + currentWarp.reports().size() + "/"
                            + currentWarp.visitorsToday() + "/" + currentWarp.visitsTotal() + "/"
                            + currentWarp.name() + "/" + currentWarp.description() + "/" + currentWarp.price() + "/"
                            + currentWarp.x() + "," + currentWarp.y() + "," + currentWarp.z() + "/"
                            + currentWarp.requiredQuest());
            if (!wSig.equals(warpSig[0])) {
                warpSig[0] = wSig;
                warpDetail.clearAllChildren();
                buildWarpDetail(warpDetail, currentWarp);
                rebuildWarpActions(warpActions, currentWarp, confirmer, editingWarp);
            }
            boolean editing = editingWarp[0] && currentWarp != null;
            if (warpDetail.isDisplayed() == editing) {
                warpDetail.setDisplay(!editing);
                warpEditor.box.setDisplay(editing);
            }
            warpEditor.tick(currentWarp);
        });

        return root;
    }

    /**
     * The modes the drop-down offers: letters only to those who may write them, kits to those who may
     * rename them, deaths to those who may restore them.
     */
    private static List<Integer> modes(boolean letters, boolean kits, boolean deaths) {
        List<Integer> out = new ArrayList<>(List.of(MODE_PLAYERS, MODE_WARPS));
        if (letters) out.add(MODE_LETTERS);
        if (kits) out.add(MODE_KITS);
        if (deaths) out.add(MODE_DEATHS);
        // Server settings: for those who may ban, as the server checks too (ServerSettingPacket).
        if (ClientModerationCache.MAY_BAN) out.add(MODE_SETTINGS);
        // The command blocker wants the stricter node, as the server checks; polls and tickets are any moderator's.
        if (ClientModerationCache.MAY_BAN) out.add(MODE_COMMANDS);
        if (ClientModerationCache.MAY_BAN) out.add(MODE_BATTLEPASS);
        if (ClientModerationCache.MAY_BAN) out.add(MODE_DAILIES);
        out.add(MODE_POLLS);
        out.add(MODE_TICKETS);
        // Unfreezing a chunk is an operator's call, like the command blocker.
        if (ClientModerationCache.MAY_BAN) out.add(MODE_FROZEN);
        return out;
    }

    /* ------------------------------------------ player list ------------------------------------------- */

    private static List<ClientModerationCache.Row> matching(List<ClientModerationCache.Row> rows,
                                                            String filter, int presence,
                                                            boolean punishedOnly, long now) {
        if (filter.isEmpty() && presence == PRESENCE_ALL && !punishedOnly) return rows;
        List<ClientModerationCache.Row> matches = new ArrayList<>();
        for (ClientModerationCache.Row row : rows) {
            if (!filter.isEmpty() && !row.row().name().toLowerCase().contains(filter)) continue;
            if (presence == PRESENCE_ONLINE && !row.row().online()) continue;
            if (presence == PRESENCE_OFFLINE && row.row().online()) continue;
            if (punishedOnly && !punished(row, now)) continue;
            matches.add(row);
        }
        return matches;
    }

    /** Has a record: at least one warning, or a mute or ban still running. */
    private static boolean punished(ClientModerationCache.Row row, long now) {
        return row.row().warns() > 0 || row.row().autoWarns() > 0 || row.muted(now) || row.banned(now);
    }

    private static Component presenceLabel(int presence) {
        return Component.translatable(PRESENCE_KEYS[presence]).withStyle(switch (presence) {
            case PRESENCE_ONLINE -> ChatFormatting.GREEN;
            case PRESENCE_OFFLINE -> ChatFormatting.GRAY;
            default -> ChatFormatting.WHITE;
        });
    }

    private static Component punishedLabel(boolean on) {
        return Component.translatable("gui.roll_mod.hub.moderation.filter.punished")
                .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY);
    }

    private static void rebuildPlayers(ScrollerView list, List<ClientModerationCache.Row> rows,
                                       long now, UUID[] selected, String filter, boolean offerOffline,
                                       HubConfirm confirmer) {
        list.clearAllScrollViewChildren();
        // The list holds everyone with saved data in this world, but it is capped and can be a
        // second stale. A search that finds nobody may still be a player who has been here, so
        // offer their saved inventory by the typed name. The server looks the name up and says so
        // if there is no such player or no saved data.
        if (rows.isEmpty() && offerOffline && !filter.isBlank() && ClientModerationCache.MAY_INV_SEE
                && filter.matches("[a-z0-9_]{1,16}")) {
            Button lookup = offlineAction(null, filter, confirmer, "gui.roll_mod.hub.moderation.invsee.offline.named");
            lookup.layout(l -> l.widthPercent(100).height(ROW_H).flexGrow(0));
            list.addScrollViewChild(lookup);
        }
        for (ClientModerationCache.Row entry : rows) {
            ModerationRow row = entry.row();
            boolean isSelected = row.id().equals(selected[0]);

            UIElement item = new UIElement();
            item.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H)
                    .marginBottom(2).paddingHorizontal(HubSection.ROW_INSET));
            item.style(s -> s.background(new ColorRectTexture(
                    isSelected ? COLOR_ROW_SELECTED : COLOR_ROW)));
            // Clicking the selected row again clears it, which is also how the warp filter is lifted.
            item.addEventListener(UIEvents.CLICK, e ->
                    selected[0] = row.id().equals(selected[0]) ? null : row.id());

            MutableComponent text = Component.literal(row.name())
                    .withStyle(row.online() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            if (row.warns() > 0) {
                text.append(Component.literal(" ⚠" + row.warns()).withStyle(
                        row.warns() >= ModerationService.WARNS_BEFORE_BAN - 1
                                ? ChatFormatting.RED : ChatFormatting.GOLD));
            }
            if (row.autoWarns() > 0) {
                // Automatic warnings: "A" for auto, in aqua so they never read as the ban-bound ones.
                text.append(Component.literal(" A" + row.autoWarns()).withStyle(ChatFormatting.AQUA));
            }
            if (entry.muted(now)) text.append(Component.literal(" M").withStyle(ChatFormatting.YELLOW));
            if (entry.banned(now)) text.append(Component.literal(" B").withStyle(ChatFormatting.DARK_RED));

            Label name = new Label();
            name.setText(text);
            name.layout(l -> l.flexGrow(1).height(ROW_H));
            name.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
            item.addChild(name);

            list.addScrollViewChild(item);
        }
    }

    /* ----------------------------------------- player detail ------------------------------------------ */

    /** Bit per mode with something waiting (see {@link #modePending}), to tell when the drop-down needs redrawing. */
    private static int pendingModes() {
        int bits = 0;
        for (int m = 0; m < MODE_KEYS.length; m++) {
            if (modePending(m)) bits |= 1 << m;
        }
        return bits;
    }

    /** Whether a mode has something waiting for staff: a warp to judge, an open ticket. */
    private static boolean modePending(int mode) {
        return switch (mode) {
            case MODE_WARPS -> HubBadge.warpsPending();
            case MODE_TICKETS -> HubBadge.ticketsPending();
            default -> false;
        };
    }

    /** A mode in the drop-down: its name, and the hub's "!" mark at the right when something waits there. */
    private static UIElement modeCandidate(@Nullable Integer m) {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(10).gapColumn(2));
        Label label = new Label();
        label.setText(m == null ? Component.empty() : Component.translatable(MODE_KEYS[m]));
        label.textStyle(t -> t.textWrap(TextWrap.HOVER_ROLL).textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        label.layout(l -> l.flexGrow(1).flexBasis(0).heightPercent(100));
        label.setOverflowVisible(false);
        row.addChild(label);
        if (m != null && modePending(m)) {
            UIElement mark = new UIElement();
            mark.layout(l -> l.width(HubBadge.SIZE).height(HubBadge.SIZE).flexShrink(0).marginTop(1));
            mark.style(st -> st.background(HubBadge.texture()));
            row.addChild(mark);
        }
        return row;
    }

    private static void buildDetail(UIElement detail, @Nullable ClientModerationCache.Row entry, long now,
                                    Punish mute, Punish warn, Punish ban) {
        if (entry == null) {
            Label empty = new Label();
            empty.setText(Component.translatable(ClientModerationCache.ROWS.isEmpty()
                            ? "gui.roll_mod.hub.moderation.empty"
                            : "gui.roll_mod.hub.moderation.pick")
                    .withStyle(ChatFormatting.GRAY));
            empty.layout(l -> l.widthPercent(100).height(LINE_H));
            empty.textStyle(t -> t.textAlignHorizontal(Horizontal.CENTER));
            detail.addChild(empty);
            return;
        }
        ModerationRow row = entry.row();

        Label title = new Label();
        title.setText(Component.literal(row.name()).append(Component.literal("  ")).append(
                Component.translatable(row.online()
                                ? "gui.roll_mod.hub.moderation.online"
                                : "gui.roll_mod.hub.moderation.offline")
                        .withStyle(row.online() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        title.layout(l -> l.widthPercent(100).height(LINE_H + 2));
        title.textStyle(t -> t.textAlignHorizontal(Horizontal.CENTER).textShadow(com.roll_54.roll_mod.minestar.theme.RollUi.textShadow()));
        detail.addChild(title);

        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.warns",
                Component.literal(String.valueOf(row.warns())).withStyle(row.warns() > 0
                        ? ChatFormatting.GOLD : ChatFormatting.WHITE),
                ModerationService.WARNS_BEFORE_BAN), 4));
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.autoWarns",
                Component.literal(String.valueOf(row.autoWarns())).withStyle(row.autoWarns() > 0
                        ? ChatFormatting.AQUA : ChatFormatting.WHITE),
                com.roll_54.roll_mod.util.Durations.format(ModerationService.autoWarnMuteMillis(row.autoWarns() + 1))), 0));

        long muteLeft = ClientModerationCache.Row.left(entry.muteUntil(), now);
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.mute",
                !entry.muted(now)
                        ? Component.translatable("gui.roll_mod.hub.moderation.none")
                                .withStyle(ChatFormatting.WHITE)
                        : state(muteLeft, ChatFormatting.YELLOW)), 0));

        long banLeft = ClientModerationCache.Row.left(entry.banUntil(), now);
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.ban",
                !entry.banned(now)
                        ? Component.translatable("gui.roll_mod.hub.moderation.none")
                                .withStyle(ChatFormatting.WHITE)
                        : state(banLeft, ChatFormatting.RED)), 0));
        if (entry.banned(now) && (!row.banRule().isBlank() || !row.banReason().isBlank())) {
            Label reason = new Label();
            MutableComponent why = RulesStore.label(row.banRule()).copy();
            if (!row.banRule().isBlank() && !row.banReason().isBlank()) why.append(" — ");
            reason.setText(why.append(row.banReason()).withStyle(ChatFormatting.GRAY));
            reason.layout(l -> l.widthPercent(100).marginLeft(6));
            reason.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
            detail.addChild(reason);
        }

        // Inventory and implants, above the punishments. Live and offline are separate buttons on
        // purpose, never one button that picks: editing a player who is here and rewriting the file
        // of one who is not are different acts. Both are marked "!", since both change another
        // player's items; the server refuses either if the player's state no longer matches.
        boolean invRow = ClientModerationCache.MAY_INV_SEE;
        if (invRow) {
            UIElement inventory = new UIElement();
            inventory.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H)
                    .marginTopAuto().marginBottom(GAP).gapColumn(GAP));
            boolean edit = ClientModerationCache.MAY_INV_EDIT;
            if (row.online()) {
                inventory.addChild(warnAction("gui.roll_mod.hub.moderation.invsee.inventory",
                        edit ? "gui.roll_mod.hub.moderation.invsee.live.tip"
                                : "gui.roll_mod.hub.moderation.invsee.view.tip",
                        () -> PacketDistributor.sendToServer(InvSeePackets.Open.online(row.id(),
                                InvSeeLayout.Page.INVENTORY))));
                if (ModList.get().isLoaded("createcybernetics")) {
                    inventory.addChild(warnAction("gui.roll_mod.hub.moderation.invsee.implants",
                            edit ? "gui.roll_mod.hub.moderation.invsee.live.tip"
                                    : "gui.roll_mod.hub.moderation.invsee.view.tip",
                            () -> PacketDistributor.sendToServer(InvSeePackets.Open.online(row.id(),
                                    InvSeeLayout.Page.IMPLANTS))));
                }
            } else {
                inventory.addChild(offlineAction(row.id(), row.name(), ban.confirmer,
                        "gui.roll_mod.hub.moderation.invsee.offline"));
            }
            detail.addChild(inventory);
        }

        // Actions, pinned to the bottom. Mute and warn need the player here to hear it — the server
        // refuses them otherwise — so they are only offered when that is true.
        UIElement actions = new UIElement();
        actions.layout(l -> {
            l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H).gapColumn(GAP);
            if (!invRow) l.marginTopAuto();
        });

        if (row.online()) {
            if (entry.muted(now)) {
                actions.addChild(action("gui.roll_mod.hub.moderation.unmute", () ->
                        PacketDistributor.sendToServer(ModerationActionPacket.of(
                                Action.UNMUTE, row.id(), 0L, "", ""))));
            } else {
                actions.addChild(action("gui.roll_mod.hub.moderation.mute.button",
                        () -> mute.open(row)));
            }
            actions.addChild(action("gui.roll_mod.hub.moderation.warn.button", () -> warn.open(row)));
        }
        // Built only for those who may: the rebuilt detail carries no sync values, so varying it by
        // permission is safe here in a way it would not be in the tab's fixed skeleton.
        if (ClientModerationCache.MAY_BAN) {
            if (entry.banned(now)) {
                actions.addChild(action("gui.roll_mod.hub.moderation.unban", () ->
                        ban.confirmer.ask(Component.translatable("gui.roll_mod.hub.confirm.unban", row.name()),
                                Component.translatable("gui.roll_mod.hub.confirm.unban.button"),
                                () -> PacketDistributor.sendToServer(ModerationActionPacket.of(
                                        Action.UNBAN, row.id(), 0L, "", "")))));
            } else {
                actions.addChild(action("gui.roll_mod.hub.moderation.ban.button", () -> ban.open(row)));
            }
            // Clearing moderators' warnings undoes the count toward a ban, so it sits with ban (canBan) and asks first.
            if (row.warns() > 0) {
                actions.addChild(action("gui.roll_mod.hub.moderation.clearWarns", () ->
                        ban.confirmer.ask(Component.translatable("gui.roll_mod.hub.confirm.clearWarns",
                                        row.name(), row.warns()),
                                Component.translatable("gui.roll_mod.hub.confirm.clearWarns.button"),
                                () -> PacketDistributor.sendToServer(ModerationActionPacket.of(
                                        Action.CLEAR_WARNS, row.id(), 0L, "", "")))));
            }
        }
        // Automatic warnings lead to a mute at most, so any moderator may clear them (still asked first).
        if (row.autoWarns() > 0) {
            actions.addChild(action("gui.roll_mod.hub.moderation.clearAutoWarns", () ->
                    ban.confirmer.ask(Component.translatable("gui.roll_mod.hub.confirm.clearAutoWarns",
                                    row.name(), row.autoWarns()),
                            Component.translatable("gui.roll_mod.hub.confirm.clearWarns.button"),
                            () -> PacketDistributor.sendToServer(ModerationActionPacket.of(
                                    Action.CLEAR_AUTO_WARNS, row.id(), 0L, "", "")))));
        }
        detail.addChild(actions);
    }

    /** "for 1:23:45" or "no end", in the given colour. */
    private static Component state(long left, ChatFormatting color) {
        return left < 0L
                ? Component.translatable("gui.roll_mod.hub.moderation.forever").withStyle(color)
                : Component.literal(Durations.format(left)).withStyle(color);
    }

    /* ------------------------------------------- warp pane -------------------------------------------- */

    private static void rebuildWarps(ScrollerView list, List<Warp> warps, UUID[] selected) {
        list.clearAllScrollViewChildren();
        for (Warp warp : warps) {
            boolean isSelected = warp.id().equals(selected[0]);

            UIElement row = new UIElement();
            row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(MARK + 4)
                    .marginBottom(2).paddingAll(2).paddingHorizontal(HubSection.ROW_INSET).gapColumn(GAP));
            row.style(s -> s.background(new ColorRectTexture(
                    isSelected ? COLOR_ROW_SELECTED : COLOR_ROW)));
            row.addEventListener(UIEvents.CLICK, e -> selected[0] = warp.id());

            UIElement badge = new UIElement();
            badge.layout(l -> l.width(MARK).height(MARK));
            // Behind a quest: the lock, as in the players' list.
            boolean gated = warp.questLocked();
            badge.style(s -> s.background(gated ? WarpTab.LOCKED_ICON : warp.approval().icon()));
            List<Component> tip = gated
                    ? List.of(warp.approval().line(), WarpTab.questLine(warp))
                    : List.of(warp.approval().line());
            badge.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> e.hoverTooltips = new HoverTooltips(
                    tip, null, null, ItemStack.EMPTY));

            MutableComponent text = Component.empty().append(LegacyText.display(warp.name()))
                    .append(Component.literal("  " + warp.ownerName()).withStyle(ChatFormatting.GRAY));
            if (!warp.reports().isEmpty()) {
                text.append(Component.literal("  ⚑" + warp.reports().size())
                        .withStyle(ChatFormatting.RED));
            }
            Label name = new Label();
            name.setText(text);
            name.layout(l -> l.flexGrow(1).height(MARK));
            name.textStyle(t -> t.textAlignVertical(Vertical.CENTER));

            row.addChildren(badge, name);
            list.addScrollViewChild(row);
        }
    }

    /**
     * The verdicts on one row, then Teleport and Delete — or a hint when nothing is selected. The
     * verdict the warp already has is greyed: nothing to press.
     */
    private static void rebuildWarpActions(UIElement bar, @Nullable Warp warp, HubConfirm confirmer,
                                           boolean[] editing) {
        bar.clearAllChildren();
        if (warp == null) return;
        UIElement verdicts = actionRow();
        for (WarpApproval approval : List.of(WarpApproval.APPROVED, WarpApproval.DISAPPROVED,
                WarpApproval.ADMIN, WarpApproval.NOT_YET)) {
            Button b = action("gui.roll_mod.hub.moderation.warps." + approval.id(), () ->
                    PacketDistributor.sendToServer(WarpActionPacket.setApproval(warp.id(), approval)));
            b.setActive(warp.approval() != approval);
            verdicts.addChild(b);
        }
        UIElement other = actionRow();
        other.addChildren(
                action(editing[0] ? "gui.roll_mod.hub.moderation.warps.edit.done"
                        : "gui.roll_mod.hub.moderation.warps.edit", () -> editing[0] = !editing[0]),
                action("gui.roll_mod.hub.moderation.warps.teleport", () ->
                        PacketDistributor.sendToServer(WarpActionPacket.teleport(warp.id()))),
                action("gui.roll_mod.hub.moderation.warps.delete", () ->
                        confirmer.ask(Component.translatable("gui.roll_mod.hub.confirm.warpDelete",
                                        LegacyText.display(warp.name())),
                                Component.translatable("gui.roll_mod.hub.confirm.warpDelete.button"),
                                () -> PacketDistributor.sendToServer(WarpActionPacket.delete(warp.id())))));
        bar.addChildren(verdicts, other);
    }

    private static UIElement actionRow() {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H).gapColumn(GAP));
        return row;
    }

    /** Everything a moderator needs to judge a warp without going there. */
    private static void buildWarpDetail(UIElement detail, @Nullable Warp warp) {
        if (warp == null) {
            Label hint = new Label();
            hint.setText(Component.translatable("gui.roll_mod.hub.moderation.warps.pick")
                    .withStyle(ChatFormatting.GRAY));
            hint.layout(l -> l.widthPercent(100).height(LINE_H));
            hint.textStyle(t -> t.textAlignHorizontal(Horizontal.CENTER));
            detail.addChild(hint);
            return;
        }
        Label title = new Label();
        title.setText(LegacyText.display(warp.name()));
        title.layout(l -> l.widthPercent(100).height(LINE_H + 2));
        title.textStyle(t -> t.textAlignHorizontal(Horizontal.CENTER).textShadow(com.roll_54.roll_mod.minestar.theme.RollUi.textShadow()));
        detail.addChild(title);

        Label verdict = new Label();
        verdict.setText(Component.empty()
                .append(warp.approval().line().copy().withStyle(ChatFormatting.BOLD))
                .append(" — ").append(warp.approval().note())
                .withStyle(style -> style.withColor(warp.approval().color())));
        verdict.layout(l -> l.widthPercent(100).marginTop(2));
        verdict.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
        detail.addChild(verdict);
        if (!warp.moderator().isEmpty()) {
            detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.warps.by",
                    Component.literal(warp.moderator()).withStyle(ChatFormatting.WHITE)), 0));
        }
        if (warp.questLocked()) {
            Label quest = new Label();
            quest.setText(WarpTab.questLine(warp));
            quest.layout(l -> l.widthPercent(100).marginTop(2));
            quest.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
            detail.addChild(quest);
        }

        detail.addChild(line(Component.translatable("gui.roll_mod.hub.warp.owner",
                Component.literal(warp.ownerName()).withStyle(ChatFormatting.WHITE)), 4));
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.warp.coordinates",
                Component.literal(String.valueOf((int) warp.x())).withStyle(ChatFormatting.AQUA),
                Component.literal(String.valueOf((int) warp.y())).withStyle(ChatFormatting.AQUA),
                Component.literal(String.valueOf((int) warp.z())).withStyle(ChatFormatting.AQUA)), 0));
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.warp.world",
                Component.literal(warp.dimension().toString()).withStyle(ChatFormatting.AQUA)), 0));
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.warps.reports",
                Component.literal(String.valueOf(warp.reports().size())).withStyle(
                        warp.reports().isEmpty() ? ChatFormatting.WHITE : ChatFormatting.RED)), 4));
        detail.addChild(line(Component.translatable("gui.roll_mod.hub.moderation.warps.visits",
                Component.literal(String.valueOf(warp.visitorsToday())).withStyle(ChatFormatting.WHITE),
                Component.literal(String.valueOf(warp.visitsTotal())).withStyle(ChatFormatting.WHITE)), 0));

        if (!warp.description().isBlank()) {
            Label description = new Label();
            description.setText(LegacyText.display(warp.description()));
            description.layout(l -> l.widthPercent(100).marginTop(4));
            description.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
            detail.addChild(description);
        }
    }

    /** Warps whose name or owner matches the search; an empty search matches all. */
    private static List<Warp> matchingWarps(List<Warp> warps, String filter) {
        if (filter.isEmpty()) return warps;
        List<Warp> out = new ArrayList<>();
        for (Warp warp : warps) {
            if (LegacyText.plain(warp.name()).toLowerCase().contains(filter)
                    || warp.ownerName().toLowerCase().contains(filter)) {
                out.add(warp);
            }
        }
        return out;
    }

    /* -------------------------------------------- letters --------------------------------------------- */

    /**
     * "+ New letter", then the letters grouped Due · Active · Expired. Picking one opens it in the
     * composer; the composer owns which one that is, so the highlight reads it back from there.
     */
    private static void rebuildLetters(ScrollerView list, List<LetterView> letters, String filter,
                                       long now, LetterComposer composer) {
        list.clearAllScrollViewChildren();
        UUID editing = composer.editingId();

        list.addScrollViewChild(letterRow(Component.translatable("gui.roll_mod.hub.moderation.letters.new")
                .withStyle(ChatFormatting.GREEN), editing == null, composer::clear, null));

        List<LetterView> due = new ArrayList<>();
        List<LetterView> active = new ArrayList<>();
        List<LetterView> expired = new ArrayList<>();
        for (LetterView letter : letters) {
            if (letter.personal()) continue; // a server notice to this moderator, not a letter they manage
            if (!filter.isEmpty() && !LegacyText.plain(letter.title()).toLowerCase().contains(filter)) continue;
            (letter.due(now) ? due : letter.expired(now) ? expired : active).add(letter);
        }
        SimpleDateFormat when = new SimpleDateFormat("dd.MM HH:mm");
        addGroup(list, "gui.roll_mod.hub.moderation.letters.group.due", due, editing, composer,
                v -> Component.literal("⏳ " + when.format(new Date(v.sendAt()))).withStyle(ChatFormatting.AQUA));
        addGroup(list, "gui.roll_mod.hub.moderation.letters.group.active", active, editing, composer,
                v -> Component.literal("✔" + v.acceptedCount()).withStyle(ChatFormatting.GREEN));
        addGroup(list, "gui.roll_mod.hub.moderation.letters.group.expired", expired, editing, composer,
                v -> Component.literal("✖").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void addGroup(ScrollerView list, String key, List<LetterView> letters, @Nullable UUID editing,
                                 LetterComposer composer,
                                 java.util.function.Function<LetterView, Component> marker) {
        if (letters.isEmpty()) return;
        Label header = new Label();
        header.setText(Component.translatable(key, letters.size()).withStyle(ChatFormatting.GRAY));
        header.layout(l -> l.widthPercent(100).height(LINE_H).marginTop(3).paddingHorizontal(3));
        list.addScrollViewChild(header);
        for (LetterView letter : letters) {
            Component text = Component.empty().append(marker.apply(letter)).append(" ")
                    .append(LegacyText.display(letter.title()));
            list.addScrollViewChild(letterRow(text, letter.id().equals(editing), () -> composer.load(letter),
                    letter.icon()));
        }
    }

    /** {@code icon} is the letter's {@link LetterIcons icon}, or {@code null} for a row that is no letter. */
    private static UIElement letterRow(Component text, boolean selected, Runnable onClick, @Nullable String icon) {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).widthPercent(100).height(ROW_H).marginBottom(2)
                .paddingHorizontal(icon == null ? HubSection.ROW_INSET : 0).paddingRight(HubSection.ROW_INSET).gapColumn(3));
        row.style(s -> s.background(new ColorRectTexture(selected ? COLOR_ROW_SELECTED : COLOR_ROW)));
        row.addEventListener(UIEvents.CLICK, e -> onClick.run());
        // Staff see what readers see, but never the unread mark: it would be about the moderator.
        if (icon != null) row.addChild(LetterIcons.element(icon, false));
        Label label = new Label();
        label.setText(text);
        label.layout(l -> l.flexGrow(1).height(ROW_H));
        label.textStyle(t -> t.textAlignVertical(Vertical.CENTER));
        label.setAllowHitTest(false);
        row.addChild(label);
        return row;
    }

    /* -------------------------------------------- popups ---------------------------------------------- */

    /**
     * One punishment form: target line, duration (not for a warning), rule picker, note, confirm.
     * Built once with the tab; {@link #open} points it at a player and resets it.
     */
    private static final class Punish {
        final Kind kind;
        HubSection.Floating floating;
        final ModerationRow[] target = {null};
        /** The rules picked for this punishment, in the order they were clicked. Several allowed. */
        final Set<String> chosenRules = new LinkedHashSet<>();
        Label who;
        Label warnsLine;
        TextField duration;
        TextField note;
        ScrollerView rules;
        Button confirm;
        final HubConfirm confirmer;

        Punish(Kind kind, HubConfirm confirmer) {
            this.kind = kind;
            this.confirmer = confirmer;
        }

        void open(ModerationRow row) {
            target[0] = row;
            chosenRules.clear();
            note.setText("");
            if (duration != null) duration.setText(kind == Kind.MUTE ? "30m" : "1d");
            who.setText(Component.translatable("gui.roll_mod.hub.moderation."
                    + kind.name().toLowerCase() + ".who", row.name()));
            if (warnsLine != null) {
                int next = row.warns() + 1;
                boolean bans = next >= ModerationService.WARNS_BEFORE_BAN;
                warnsLine.setText(Component.translatable("gui.roll_mod.hub.moderation.warn.count",
                        row.warns()).withStyle(bans ? ChatFormatting.RED : ChatFormatting.GRAY));
                confirm.setText(Component.translatable(bans
                        ? "gui.roll_mod.hub.moderation.warn.confirmBan"
                        : "gui.roll_mod.hub.moderation.confirm"));
            }
            rebuildRules();
            floating.open();
        }

        void rebuildRules() {
            rules.clearAllScrollViewChildren();
            for (Rule r : RulesStore.all()) {
                boolean chosen = chosenRules.contains(r.id());
                Label item = new Label();
                item.setText(r.label().withStyle(chosen ? ChatFormatting.YELLOW : ChatFormatting.WHITE)
                        .append(Component.literal(" [").append(r.severity().label()).append("]")));
                item.layout(l -> l.widthPercent(100).paddingHorizontal(2).marginBottom(1));
                item.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
                item.style(s -> s.background(new ColorRectTexture(chosen ? COLOR_ROW_SELECTED : 0)));
                item.addEventListener(UIEvents.CLICK, e -> {
                    if (!chosenRules.remove(r.id())) chosenRules.add(r.id());
                    rebuildRules();
                });
                rules.addScrollViewChild(item);
            }
        }

        void submit() {
            ModerationRow row = target[0];
            if (row == null) return;
            long millis = 0L;
            if (duration != null) {
                millis = Durations.parse(duration.getText());
                if (millis < 0L) {
                    // Refused rather than guessed: a typo must never become a permanent ban.
                    duration.setText("");
                    return;
                }
            }
            Action action = switch (kind) {
                case MUTE -> Action.MUTE;
                case WARN -> Action.WARN;
                case BAN -> Action.BAN;
            };
            ModerationActionPacket packet = ModerationActionPacket.of(action, row.id(), millis,
                    RulesStore.join(chosenRules), note.getText());
            floating.close();

            // A ban — asked for, or the warning that tips into one — is confirmed in a window of its
            // own first. Everything it sends was read above, so the form closing changes nothing.
            boolean bans = kind == Kind.BAN
                    || (kind == Kind.WARN && row.warns() + 1 >= ModerationService.WARNS_BEFORE_BAN);
            if (!bans) {
                PacketDistributor.sendToServer(packet);
                return;
            }
            Component term = millis <= 0L
                    ? Component.translatable("gui.roll_mod.hub.moderation.forever")
                    : Component.literal(Durations.format(millis));
            confirmer.ask(kind == Kind.BAN
                            ? Component.translatable("gui.roll_mod.hub.confirm.ban", row.name(), term)
                            : Component.translatable("gui.roll_mod.hub.confirm.warnBan", row.name(),
                                    row.warns() + 1),
                    Component.translatable("gui.roll_mod.hub.confirm.ban.button"),
                    () -> PacketDistributor.sendToServer(packet));
        }
    }

    private static Punish punishPopup(Kind kind, HubConfirm confirmer) {
        Punish p = new Punish(kind, confirmer);
        p.floating = HubSection.popup(
                Component.translatable("gui.roll_mod.hub.moderation." + kind.name().toLowerCase()
                        + ".title"),
                POPUP_W, POPUP_H, body -> {
                    p.who = new Label();
                    p.who.layout(l -> l.widthPercent(100).height(LINE_H));
                    body.addChild(p.who);

                    if (kind == Kind.WARN) {
                        p.warnsLine = new Label();
                        p.warnsLine.layout(l -> l.widthPercent(100));
                        p.warnsLine.textStyle(t -> t.textWrap(TextWrap.WRAP).adaptiveHeight(true));
                        body.addChild(p.warnsLine);
                    } else {
                        p.duration = new TextField();
                        p.duration.setText("");
                        p.duration.layout(l -> l.widthPercent(100).height(ROW_H));
                        hint(p.duration, "gui.roll_mod.hub.moderation.duration.tip");
                        body.addChild(p.duration);
                    }

                    Label ruleCaption = new Label();
                    ruleCaption.setText(Component.translatable("gui.roll_mod.hub.moderation.rule")
                            .withStyle(ChatFormatting.GRAY));
                    ruleCaption.layout(l -> l.widthPercent(100).height(LINE_H));
                    body.addChild(ruleCaption);

                    p.rules = scroller();
                    p.rules.style(s -> s.background(new ColorRectTexture(COLOR_PANEL)));
                    body.addChild(p.rules);

                    p.note = new TextField();
                    p.note.setText("");
                    p.note.layout(l -> l.widthPercent(100).height(ROW_H));
                    hint(p.note, "gui.roll_mod.hub.moderation.note.tip");
                    body.addChild(p.note);

                    p.confirm = new Button();
                    p.confirm.setText(Component.translatable("gui.roll_mod.hub.moderation.confirm"));
                    p.confirm.layout(l -> l.widthPercent(100).height(ROW_H));
                    p.confirm.setOnClick(e -> p.submit());
                    body.addChild(p.confirm);
                });
        return p;
    }

    /* ------------------------------------------- plumbing --------------------------------------------- */

    /** One of the two stacked mode panes. */
    private static UIElement pane() {
        UIElement pane = new UIElement();
        pane.layout(l -> l.positionType(YogaPositionType.ABSOLUTE).left(0).top(0)
                .widthPercent(100).heightPercent(100).flexDirection(FlexDirection.COLUMN).gapRow(GAP));
        pane.setOverflowVisible(false);
        return pane;
    }

    private static void show(UIElement pane, boolean shown) {
        pane.layout(l -> l.heightPercent(shown ? 100 : 0));
    }

    /**
     * A vertical list that actually scrolls: {@code flexBasis(0)} so it takes the leftover space
     * rather than its content's height, and a COLUMN container so the content height is measured —
     * the two gotchas {@code HubSection.overlay} documents.
     */
    private static ScrollerView scroller() {
        ScrollerView view = new ScrollerView();
        // Kept off the list's themed frame, so the first line does not run into it.
        view.viewPort(v -> v.layout(l -> l.paddingAll(4)));
        view.layout(l -> l.widthPercent(100).flexBasis(0).flexGrow(1));
        view.scrollerStyle(s -> s.mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO)
                .horizontalScrollDisplay(ScrollDisplay.NEVER));
        view.viewContainer(c -> c.layout(l -> l.flexDirection(FlexDirection.COLUMN).widthPercent(100)));
        return view;
    }

    private static Button action(String key, Runnable onClick) {
        Button button = new Button();
        button.setText(Component.translatable(key));
        button.layout(l -> l.flexGrow(1).height(ROW_H));
        button.setOnClick(e -> onClick.run());
        return button;
    }

    /** An action that changes another player's items: a red "!" in front, and what it does on hover. */
    private static Button warnAction(String key, String tip, Runnable onClick) {
        Button button = new Button();
        button.setText(Component.literal("! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.translatable(key).withStyle(ChatFormatting.RESET)));
        button.layout(l -> l.flexGrow(1).height(ROW_H));
        button.setOnClick(e -> onClick.run());
        hint(button, tip);
        return button;
    }

    /**
     * The offline option: opens the player's saved file. For a moderator who may edit, it asks first,
     * because what they change is written straight into a file the player will load next time.
     *
     * @param id the player, or {@code null} for one known only by the name typed in the search
     */
    private static Button offlineAction(@Nullable UUID id, String name, HubConfirm confirmer, String key) {
        boolean edit = ClientModerationCache.MAY_INV_EDIT;
        Runnable open = () -> PacketDistributor.sendToServer(InvSeePackets.Open.offline(id, name));
        Button button = new Button();
        button.setText(Component.literal("! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.translatable(key, name).withStyle(ChatFormatting.RESET)));
        button.layout(l -> l.flexGrow(1).height(ROW_H));
        button.setOnClick(e -> {
            if (!edit) {
                open.run();
                return;
            }
            confirmer.ask(Component.translatable("gui.roll_mod.hub.confirm.invsee.offline", name),
                    Component.translatable("gui.roll_mod.hub.confirm.invsee.offline.button"), open);
        });
        hint(button, edit ? "gui.roll_mod.hub.moderation.invsee.offline.tip"
                : "gui.roll_mod.hub.moderation.invsee.view.tip");
        return button;
    }

    private static Label line(Component text, int marginTop) {
        Label line = new Label();
        line.setText(text.copy().withStyle(ChatFormatting.GRAY));
        line.layout(l -> l.widthPercent(100).height(LINE_H).marginTop(marginTop));
        return line;
    }

    private static void hint(UIElement element, String key) {
        element.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> e.hoverTooltips = new HoverTooltips(
                List.of(Component.translatable(key)), null, null, ItemStack.EMPTY));
    }

    @Nullable
    private static ClientModerationCache.Row find(List<ClientModerationCache.Row> rows, @Nullable UUID id) {
        if (id == null) return null;
        for (ClientModerationCache.Row row : rows) {
            if (row.row().id().equals(id)) return row;
        }
        return null;
    }

    @Nullable
    private static Warp findWarp(List<Warp> warps, @Nullable UUID id) {
        if (id == null) return null;
        for (Warp warp : warps) {
            if (warp.id().equals(id)) return warp;
        }
        return null;
    }
}
