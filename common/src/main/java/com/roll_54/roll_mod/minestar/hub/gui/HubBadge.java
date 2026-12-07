package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.hub.warp.ClientWarpCache;
import com.roll_54.roll_mod.minestar.hub.warp.Warp;
import com.roll_54.roll_mod.minestar.hub.warp.WarpApproval;
import com.roll_54.roll_mod.economy.vendingblock.client.ClientAuctionCache;
import com.roll_54.roll_mod.minestar.hub.home.ClientHomeCache;
import com.roll_54.roll_mod.minestar.hub.home.HomeView;
import com.roll_54.roll_mod.minestar.moderation.ClientModerationCache;
import com.roll_54.roll_mod.minestar.moderation.ClientPlayerStatusCache;
import com.roll_54.roll_mod.minestar.tpa.ClientTpaCache;
import com.roll_54.roll_mod.minestar.tpa.TpaRequest;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * The "needs your attention" mark: one overlay drawn at the top-right of whatever icon it belongs
 * to — a hub bookmark, the inventory's hub button — rather than a second copy of every icon with the
 * mark baked in. One asset serves every badge, and changing its look is one file.
 *
 * <p>The art is {@code textures/gui/hub/exclamation_mark.png}. Until it exists the badge falls back
 * to the gold dot the hub button used to draw, so a missing file never shows the pink-and-black
 * checkerboard.
 */
public final class HubBadge {

    public static final ResourceLocation TEXTURE = RollMod.id("textures/gui/hub/exclamation_mark.png");

    /** Drawn size, in GUI pixels. */
    public static final int SIZE = 8;

    public static final int DOT_FILL = 0xFFE8A317;
    public static final int DOT_RIM = 0xFF3A2600;

    private static Boolean present;

    private HubBadge() {}

    /** Whether the PNG is there to draw. Asked once per session; off the client, never. */
    public static boolean hasTexture() {
        if (present == null) {
            present = FMLEnvironment.dist.isClient() && ClientCheck.exists(TEXTURE);
        }
        return present;
    }

    /** The badge: the white body in the notification colour with its "!" over it ({@link #coloured}). */
    public static IGuiTexture texture() {
        return IGuiTexture.dynamic(HubBadge::coloured);
    }

    /**
     * The badge drawn straight with {@code graphics}, for the places outside LdLib (the chat buttons, the inventory's
     * hub button): the body tinted to the notification colour, then the mark. Replaces the old red exclamation mark.
     */
    public static void draw(net.minecraft.client.gui.GuiGraphics graphics, int x, int y, int size) {
        // In its own colours: the theme's recolour turned its white mark and tinted body into the theme's dark greys
        // (the chat channel buttons' badge read as a dark blot).
        com.roll_54.roll_mod.minestar.theme.GuiRecolor.withoutRecolor(() -> drawRaw(graphics, x, y, size));
    }

    private static void drawRaw(net.minecraft.client.gui.GuiGraphics graphics, int x, int y, int size) {
        // Its round body's transparent corners must stay transparent, whatever the caller left blending at.
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        int argb = HubNotifications.color().argb();
        graphics.setColor(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, 1f);
        graphics.blit(BADGE_BODY, x, y, 0, 0, size, size, size, size);
        graphics.setColor(1f, 1f, 1f, 1f);
        graphics.blit(BADGE_MARK, x, y, 0, 0, size, size, size, size);
    }

    /** The moderation tab wants attention while a warp waits for a verdict or has been reported, or a ticket waits. */
    public static boolean moderationPending() {
        if (!HubNotifications.enabled(HubNotifications.Kind.MODERATION)) return false;
        if (!ClientModerationCache.ALLOWED) return false;
        return warpsPending() || ticketsPending();
    }

    /** A warp waits for a verdict or has been reported: the moderation tab's Warps mode. */
    public static boolean warpsPending() {
        for (Warp warp : ClientWarpCache.WARPS) {
            if (warp.approval() == WarpApproval.NOT_YET || !warp.reports().isEmpty()) return true;
        }
        return false;
    }

    /** A player's ticket is still open (not answered or closed yet): the moderation tab's Tickets mode. */
    public static boolean ticketsPending() {
        net.minecraft.nbt.CompoundTag data = com.roll_54.roll_mod.minestar.staff.ClientStaffCache.get("tickets");
        for (net.minecraft.nbt.CompoundTag ticket : StaffUi.compounds(data, "tickets")) {
            if ("OPEN".equals(ticket.getString("status"))) return true;
        }
        return false;
    }

    /** The home tab shows the player's standing; a mute they have not looked at yet wants attention. */
    public static boolean homePending() {
        return ClientPlayerStatusCache.muteUnseen();
    }

    /** A daily task finished but not collected, or the all-complete bonus waiting. */
    public static boolean dailyPending() {
        return ClientPlayerStatusCache.DAILY_CLAIMABLE > 0 && HubNotifications.enabled(HubNotifications.Kind.DAILIES);
    }

    /** Someone is waiting on an answer to a teleport request. */
    public static boolean tpaPending() {
        if (!HubNotifications.enabled(HubNotifications.Kind.TELEPORTS)) return false;
        long now = System.currentTimeMillis();
        for (TpaRequest request : ClientTpaCache.INCOMING) {
            if (request.remainingMillis(now) > 0L) return true;
        }
        return false;
    }

    /**
     * The player interactions tab: a teleport request, a friend request or money — an offer to take
     * or a request to pay — waiting on this player's answer.
     */
    public static boolean interactionsPending() {
        return tpaPending()
                || (HubNotifications.enabled(HubNotifications.Kind.FRIEND_REQUESTS)
                        && !com.roll_54.roll_mod.minestar.friends.ClientFriendsCache.INCOMING.isEmpty())
                || (HubNotifications.enabled(HubNotifications.Kind.MONEY)
                        && com.roll_54.roll_mod.economy.network.client.ClientMoneyCache.anyIncoming());
    }

    /** Unread letters, unless Settings → Notifications turned mail off. */
    public static boolean mailPending() {
        return ClientPlayerStatusCache.UNREAD_LETTERS > 0 && HubNotifications.enabled(HubNotifications.Kind.MAIL);
    }

    /**
     * The tab mark in the colour from Settings → Notifications: the usual mark on "Theme", a dot in that colour
     * otherwise.
     */
    public static IGuiTexture coloured() {
        int argb = HubNotifications.color().argb();
        if (argb == tintedFor && tinted != null) return tinted;
        // The white body in the notification colour, the "!" over it untinted. Built once per colour, not per frame.
        tintedFor = argb;
        // Blended: drawn over an item icon (a letter's custom icon), the item renderer had left blending off, and the
        // badge came out a solid square in the notification colour without its "!".
        tinted = HubIcons.blended(new GuiTextureGroup(SpriteTexture.of(BADGE_BODY).setColor(argb), SpriteTexture.of(BADGE_MARK)));
        return tinted;
    }

    /** The badge's white body and its "!" (copies of {@code exclamation_mark.png}, which stays red for warnings). */
    static final ResourceLocation BADGE_BODY = RollMod.id("textures/gui/hub/notification_badge.png");
    static final ResourceLocation BADGE_MARK = RollMod.id("textures/gui/hub/notification_badge_mark.png");
    private static IGuiTexture tinted;
    private static int tintedFor;

    /** Auction items — expired, cancelled or won — waiting in the claim list. */
    public static boolean auctionPending() {
        return !ClientAuctionCache.CLAIMS.isEmpty() && HubNotifications.enabled(HubNotifications.Kind.AUCTION);
    }

    /** Someone invited this player to a home and is waiting on the answer. */
    public static boolean homeInvitePending() {
        if (!HubNotifications.enabled(HubNotifications.Kind.HOME_INVITES)) return false;
        for (HomeView home : ClientHomeCache.HOMES) {
            if (home.relation() == HomeView.Relation.INVITED) return true;
        }
        return false;
    }

    /**
     * Whether the inventory's hub button should wear the badge: anything any tab would badge.
     *
     * <p>TPA, auction and homes come from caches the server fills once the hub has been opened this
     * session; before that they read empty and simply do not contribute, while the status-packet
     * sources (daily rewards, letters, mute) work from login.
     */
    public static boolean hubButton() {
        return mailPending() || dailyPending() || homePending() || moderationPending() || interactionsPending()
                || auctionPending() || homeInvitePending();
    }

    /** Isolated so the dedicated server never resolves the client's resource manager. */
    private static final class ClientCheck {
        static boolean exists(ResourceLocation location) {
            return net.minecraft.client.Minecraft.getInstance().getResourceManager()
                    .getResource(location).isPresent();
        }
    }
}
