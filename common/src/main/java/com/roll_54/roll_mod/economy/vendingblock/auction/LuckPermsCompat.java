package com.roll_54.roll_mod.economy.vendingblock.auction;

import com.roll_54.roll_mod.economy.vendingblock.Config;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Soft LuckPerms integration. The actual LuckPerms API is only touched from the nested {@link Lp}
 * class, which is never loaded unless {@link #LOADED} is true — so the mod runs fine without
 * LuckPerms installed (the API is a {@code compileOnly} dependency).
 *
 * <ul>
 *   <li>Permission {@code rollmod.ah.prime} &rarr; longer listing duration cap (config
 *       "ahPrimeDays").
 *   <li>Meta {@code rollmod.ah.positions} (integer) &rarr; per-player max active listings.
 *   <li>Meta {@code rollmod.warps.max} (integer) &rarr; per-player warp allowance.
 *   <li>Meta {@code rollmod.homes.max} (integer) &rarr; per-player home allowance.
 *   <li>Permission {@code rollmod.warps.bypasswarmup} &rarr; warps travel without the warm-up.
 *   <li>Permission {@code rollmod.kit.<name>} &rarr; may claim that kit.
 *   <li>Permission {@code rollmod.rtp.bypasscooldown} &rarr; no wait between random teleports.
 *   <li>Meta {@code rollmod.rtp.cooldown} (ticks) &rarr; per-player wait between random teleports.
 *   <li>Permission {@code rollmod.fly.use} &rarr; may use {@code /fly}.
 *   <li>Permission {@code rollmod.heal.use} &rarr; may use {@code /heal}.
 *   <li>Permission {@code rollmod.heal.bypasscooldown} &rarr; no wait between heals.
 *   <li>Meta {@code rollmod.heal.cooldown} (ticks) &rarr; per-player wait between heals.
 *   <li>Permission {@code rollmod.moderation.use} &rarr; may open the moderation tab, and is let
 *       past the whitelist.
 *   <li>Permission {@code rollmod.moderation.ban} &rarr; may ban, unban and close the server.
 *   <li>Permission {@code rollmod.moderation.letters} &rarr; may write letters to players.
 *   <li>Permission {@code rollmod.moderation.deathlog} &rarr; may read the death log and restore
 *       what a player died with.
 *   <li>Permission {@code rollmod.moderation.invsee} &rarr; may look into a player's inventory,
 *       curios and implants from the moderation tab.
 *   <li>Permission {@code rollmod.moderation.invedit} &rarr; may also change them, online or in an
 *       offline player's saved data.
 *   <li>Meta {@code rollmod.dailytasks.freererolls} (integer) &rarr; daily-task rerolls a player
 *       gets for free each day before the Starcoins price applies.
 *   <li>Permission {@code rollmod.minprice.bypass} &rarr; may list on the auction and set shop
 *       positions below the minimal price.
 * </ul>
 */
public final class LuckPermsCompat {

  public static final boolean LOADED = ModList.get().isLoaded("luckperms");

  private static final String PRIME_PERMISSION = "rollmod.ah.prime";
  private static final String POSITIONS_META = "rollmod.ah.positions";
  private static final String WARPS_META = "rollmod.warps.max";
  private static final String MODERATE_PERMISSION = "rollmod.warps.moderate";
  private static final String BYPASS_WARMUP_PERMISSION = "rollmod.warps.bypasswarmup";
  private static final String KIT_PERMISSION_PREFIX = "rollmod.kit.";
  private static final String RTP_BYPASS_PERMISSION = "rollmod.rtp.bypasscooldown";
  private static final String RTP_COOLDOWN_META = "rollmod.rtp.cooldown";
  private static final String HOMES_META = "rollmod.homes.max";
  private static final String FLY_PERMISSION = "rollmod.fly.use";
  private static final String HEAL_PERMISSION = "rollmod.heal.use";
  private static final String HEAL_BYPASS_PERMISSION = "rollmod.heal.bypasscooldown";
  private static final String HEAL_COOLDOWN_META = "rollmod.heal.cooldown";
  private static final String DAILY_FREE_REROLLS_META = "rollmod.dailytasks.freererolls";
  private static final String MODERATION_PERMISSION = "rollmod.moderation.use";
  private static final String MODERATION_BAN_PERMISSION = "rollmod.moderation.ban";
  private static final String MODERATION_LETTERS_PERMISSION = "rollmod.moderation.letters";
  private static final String MODERATION_DEATHLOG_PERMISSION = "rollmod.moderation.deathlog";
  private static final String MODERATION_INVSEE_PERMISSION = "rollmod.moderation.invsee";
  private static final String MODERATION_INVEDIT_PERMISSION = "rollmod.moderation.invedit";
  private static final String MINPRICE_BYPASS_PERMISSION = "rollmod.minprice.bypass";

  private LuckPermsCompat() {}

  /** Max number of days {@code player} may list an item for. */
  public static int maxDurationDays(ServerPlayer player) {
    if (LOADED) {
      try {
        if (Lp.hasPermission(player, PRIME_PERMISSION)) {
          return Config.Server.AH_PRIME_DAYS.get();
        }
      } catch (Throwable ignored) {
        // LuckPerms not ready / user unloaded — fall through to default.
      }
    }
    return Config.Server.AH_MAX_DAYS.get();
  }

  /** Max number of simultaneous active listings {@code player} may hold. */
  public static int maxListings(ServerPlayer player) {
    if (LOADED) {
      try {
        Integer meta = Lp.metaInt(player, POSITIONS_META);
        if (meta != null) return Math.max(0, meta);
      } catch (Throwable ignored) {
        // fall through to default
      }
    }
    return Config.Server.AH_MAX_LISTINGS.get();
  }

  /**
   * Whether the player has the prime permission. Exposed because more than the auction house cares
   * about it now — the hub's warps grant a larger allowance to prime players.
   */
  public static boolean isPrime(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, PRIME_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * A rank's warp allowance from meta {@code rollmod.warps.max}, or {@code null} when unset — the
   * caller then falls back to its own prime/default pair. Numbers live in meta rather than in
   * permission nodes, per {@code LUCKPERMS_VALUE_PERMISSIONS.md}.
   */
  public static Integer warpLimit(ServerPlayer player) {
    if (!LOADED) return null;
    try {
      return Lp.metaInt(player, WARPS_META);
    } catch (Throwable ignored) {
      return null;
    }
  }

  /**
   * A rank's home allowance from meta {@code rollmod.homes.max}, or {@code null} when unset — the
   * caller then falls back to its own prime/default pair, exactly as {@link #warpLimit} is used.
   */
  public static Integer homeLimit(ServerPlayer player) {
    if (!LOADED) return null;
    try {
      return Lp.metaInt(player, HOMES_META);
    } catch (Throwable ignored) {
      return null;
    }
  }

  /**
   * Whether the player may act on warp reports. Lets a moderator rank that is not an operator still
   * be notified, which is what "moderation and higher" means on this server.
   */
  public static boolean canModerateWarps(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATE_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may open the moderation tab — and, because of that, is let past the
   * whitelist.
   *
   * <p>Returns false without LuckPerms rather than falling back to {@code hasPermissions(2)}, the
   * same way {@link #canModerateWarps} does. Operators are folded back in by
   * {@code ModerationPermissions}, so the "operators always count" rule lives in one place instead
   * of being half here and half there.
   */
  public static boolean canModerate(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * {@link #canModerate} or {@link #canModerateWarps} for someone who is not in the world yet, as
   * the login handshake sees them: only a UUID. Loads the user from LuckPerms storage, waiting at
   * most three seconds; false on timeout or any failure, so the later in-world check still decides.
   */
  public static boolean canModerateOffline(java.util.UUID uuid) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(uuid, MODERATION_PERMISSION) || Lp.hasPermission(uuid, MODERATE_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may ban, unban, and close the server to everyone without a bypass.
   *
   * <p>Separate from {@link #canModerate} on purpose: muting someone is a moment's inconvenience,
   * while banning them and shutting the door are the two actions that can empty a server. The
   * whitelist toggle rides this node rather than one of its own for exactly that reason.
   */
  public static boolean canBan(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_BAN_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may write letters to players.
   *
   * <p>Worth granting narrowly: a letter may carry a command, and letter commands run at permission
   * level 4 as the player who accepts them.
   */
  public static boolean canWriteLetters(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_LETTERS_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may read the death log and restore deaths from it.
   *
   * <p>Worth granting narrowly: restoring hands out items, so it can conjure anything anyone ever
   * died with.
   */
  public static boolean canUseDeathlog(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_DEATHLOG_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /** Whether the player may look into another player's inventory, curios and implants. */
  public static boolean canInvSee(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_INVSEE_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may change another player's items, live or in their saved data. Like the
   * death log, it can conjure anything, so it is a node of its own.
   */
  public static boolean canInvEdit(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MODERATION_INVEDIT_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player's warps skip the warm-up and travel at once. A rank perk, so it is a plain
   * boolean node rather than meta: there is no number to carry.
   */
  public static boolean canBypassWarmup(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, BYPASS_WARMUP_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the player may claim the named kit, through {@code rollmod.kit.<name>}.
   *
   * <p>Without LuckPerms nobody has any node, which would hide every kit, so an operator still gets
   * them: a single-player world or a server without the mod is not a place to enforce ranks.
   */
  public static boolean canUseKit(ServerPlayer player, String kit) {
    if (!LOADED) return player.hasPermissions(2);
    try {
      return Lp.hasPermission(player, KIT_PERMISSION_PREFIX + kit.toLowerCase(java.util.Locale.ROOT));
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether the wait between random teleports is waived for this player.
   *
   * <p>Random teleports only. There is deliberately no equivalent for kits: a kit cooldown is the
   * whole of what makes a kit worth anything, so nothing waives it and nothing overrides it — its
   * value comes from the kit file and from nowhere else.
   */
  public static boolean canBypassRtpCooldown(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, RTP_BYPASS_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * Whether this player may list on the auction and set shop positions below the minimal price.
   * Without LuckPerms nobody may: the floor is the point of the module, operators included.
   */
  public static boolean canBypassMinPrice(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, MINPRICE_BYPASS_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * A rank's wait between random teleports in <em>ticks</em> from meta {@code rollmod.rtp.cooldown},
   * or {@code null} when unset — the caller then falls back to the config default.
   *
   * <p>Ticks, not seconds, because that is the unit every other duration in the mod uses; only the
   * stamps written to disk are epoch millis.
   */
  public static Integer rtpCooldownTicks(ServerPlayer player) {
    return meta(player, RTP_COOLDOWN_META);
  }

  /**
   * Whether the player may use {@code /fly}: the configured group ({@code media} by default, or one inheriting it),
   * an operator, or anyone holding {@code rollmod.fly.use} — the node the shop's 30-day flight grants with
   * {@code permission settemp}, so it lasts exactly as long as LuckPerms keeps it.
   */
  public static boolean canFly(ServerPlayer player) {
    var config = com.roll_54.roll_mod.config.MyConfig.INSTANCE;
    if (inGroup(player, config == null ? "media" : config.back.flyGroup)) return true;
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, FLY_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /** Whether the player may use {@code /heal}. */
  public static boolean canHeal(ServerPlayer player) {
    return gated(player, HEAL_PERMISSION);
  }

  /**
   * Whether the wait between heals is waived for this player. A perk on top of a perk, so unlike
   * {@link #canHeal} it grants nothing of its own: a rank still needs {@code rollmod.heal.use}.
   */
  public static boolean canBypassHealCooldown(ServerPlayer player) {
    if (!LOADED) return false;
    try {
      return Lp.hasPermission(player, HEAL_BYPASS_PERMISSION);
    } catch (Throwable ignored) {
      return false;
    }
  }

  /**
   * A rank's wait between heals in <em>ticks</em> from meta {@code rollmod.heal.cooldown}, or
   * {@code null} when unset — the caller then falls back to the config, exactly as
   * {@link #rtpCooldownTicks} is used.
   */
  public static Integer healCooldownTicks(ServerPlayer player) {
    return meta(player, HEAL_COOLDOWN_META);
  }

  /**
   * How many daily-task rerolls this player gets free each day, from meta
   * {@code rollmod.dailytasks.freererolls}. Unset, or no LuckPerms, is none: every reroll is paid.
   */
  public static int dailyTaskFreeRerolls(ServerPlayer player) {
    Integer value = meta(player, DAILY_FREE_REROLLS_META);
    return value == null ? 0 : value;
  }

  /**
   * A node that decides whether a command may be run at all.
   *
   * <p>Without LuckPerms nobody holds any node, which would refuse everybody, so an operator still
   * gets it — the same rule {@link #canUseKit} follows, and for the same reason: a single-player
   * world, or a server without the mod, is not a place to enforce ranks. Where LuckPerms is
   * installed the node is the whole of the answer, and being an operator grants nothing.
   */
  /**
   * Whether the player is in LuckPerms group {@code group}, directly or through a group that inherits it (a
   * rank above Prime counts as Prime). Operators pass. Without LuckPerms only operators do.
   */
  public static boolean inGroup(ServerPlayer player, String group) {
    if (player.hasPermissions(2)) return true;
    if (!LOADED) return false;
    try {
      return Lp.inGroup(player, group);
    } catch (Throwable ignored) {
      return false;
    }
  }

  private static boolean gated(ServerPlayer player, String node) {
    if (!LOADED) return player.hasPermissions(2);
    try {
      return Lp.hasPermission(player, node);
    } catch (Throwable ignored) {
      return false;
    }
  }

  private static Integer meta(ServerPlayer player, String key) {
    if (!LOADED) return null;
    try {
      Integer value = Lp.metaInt(player, key);
      return value == null ? null : Math.max(0, value);
    } catch (Throwable ignored) {
      return null;
    }
  }

  /** Isolated holder for the LuckPerms API; only referenced when {@link #LOADED}. */
  private static final class Lp {

    static boolean inGroup(ServerPlayer player, String group) {
      net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
      net.luckperms.api.model.user.User user = lp.getUserManager().getUser(player.getUUID());
      if (user == null) return false;
      net.luckperms.api.query.QueryOptions options =
          lp.getContextManager()
              .getQueryOptions(user)
              .orElse(net.luckperms.api.query.QueryOptions.defaultContextualOptions());
      return user.getInheritedGroups(options).stream().anyMatch(g -> g.getName().equalsIgnoreCase(group));
    }

    static boolean hasPermission(ServerPlayer player, String node) {
      net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
      net.luckperms.api.model.user.User user = lp.getUserManager().getUser(player.getUUID());
      if (user == null) return false;
      net.luckperms.api.query.QueryOptions options =
          lp.getContextManager()
              .getQueryOptions(user)
              .orElse(net.luckperms.api.query.QueryOptions.defaultContextualOptions());
      return user.getCachedData().getPermissionData(options).checkPermission(node).asBoolean();
    }

    static boolean hasPermission(java.util.UUID uuid, String node) throws Exception {
      net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
      net.luckperms.api.model.user.User user =
          lp.getUserManager().loadUser(uuid).get(3, java.util.concurrent.TimeUnit.SECONDS);
      if (user == null) return false;
      return user.getCachedData()
          .getPermissionData(net.luckperms.api.query.QueryOptions.defaultContextualOptions())
          .checkPermission(node)
          .asBoolean();
    }

    static Integer metaInt(ServerPlayer player, String key) {
      net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
      net.luckperms.api.model.user.User user = lp.getUserManager().getUser(player.getUUID());
      if (user == null) return null;
      net.luckperms.api.query.QueryOptions options =
          lp.getContextManager()
              .getQueryOptions(user)
              .orElse(net.luckperms.api.query.QueryOptions.defaultContextualOptions());
      String value = user.getCachedData().getMetaData(options).getMetaValue(key);
      if (value == null) return null;
      try {
        return Integer.parseInt(value.trim());
      } catch (NumberFormatException e) {
        return null;
      }
    }
  }
}
