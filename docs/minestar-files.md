# The `minestar/` folder

Everything this mod keeps for an operator to read or change by hand lives in `<game dir>/minestar/`.
All of it is JSON. (The server rules moderators cite are not here: they are hardcoded in
`RulesStore`, with their wording in the lang files as `rule.roll_mod.<id>`.)
Edit a file, run `/rollmod reload`, and the change is live — no restart.

These replace what FTB Essentials used to hold. That mod is no longer a dependency; the only thing
still read from it is the homes it left in `<world>/ftbessentials/playerdata/*.snbt`, which the
homes tab offers to bring across. Those files are never written to.

| File | What it holds | Written when |
|------|---------------|--------------|
| `kits/<name>.json` | One kit: its cooldown, its permission node and its items | `/kit create`, `/kit delete` |
| `kits/cooldowns.json` | `{ "<player uuid>": { "<kit>": <epoch millis> } }` | A kit is claimed |
| `teleports.json` | Per player: the `/back` position, and when they last used `/rtp` | Any teleport, and on death |
| `mutes.json` | Per player: `until` (0 = indefinite), `by`, `reason` | `/mute`, `/unmute`, the moderation tab |
| `operators.json` | Who is an operator, and who may say so | A switch is flipped, `/rollmod op set` |
| `migrated_homes.json` | Which FTB Essentials homes have already been brought across | A home is migrated |
| `warns.json` | Per player: their name, and every warning ever given | A warning is issued |
| `prohibited_offences.json` | Per player: their name and how many times a prohibited letter (rule 2.1) stopped their message — their step on the mute ladder 15m → 1h → 6h → 1d → 3d → 7d, then a 1-day ban for every offence after. Never resets on its own: delete an entry and `/rollmod reload` for a clean slate. Offences while already muted are blocked but not counted | An offence is caught |
| `bans.json` | Per player: `until` (0 = permanent), `by`, `rule`, `reason`, `name` | A ban is issued or lifted |
| `whitelist.json` | Whether the server is closed, and the message it closes with | The toggle is flipped |
| `deathlog/<uuid>.json` | One player's last deaths (newest first, `deathlog.maxPerPlayer` in the config): when, where, the cause, every inventory slot, worn curios, the full Create Cybernetics state, and each restore | The player dies, a moderator restores a death |
| `deathlog/index.json` | `{ "<player uuid>": { name, deaths, lastDeath } }` — the moderation tab's player list; rebuilt from the player files if deleted | Alongside the player file |
| `letters.json` | Every staff letter still in date: text, rewards, who has accepted it | A letter is sent, withdrawn or accepted |
| `moderation.log` | One line per mute, warning, ban, whitelist change, letter and letter command, with who did it | Append-only; never read back |
| `tps.log` | One line each time the server drops below 15 TPS (rate-limited) | Append-only; never read back |
| `chunk_freeze.log` | One line each time a chunk is frozen (overload or crash), resumes, or is unfrozen by command — chunk and block coords, dimension, why (see `server-crash-protection.md`) | Append-only; never read back |
| `logs/currency_logs.txt` | Two lines per money change — the request and its result — with who did it, the other side, the reason and the Java code that called | Append-only; never read back |
| `logs/chat_global.txt`, `chat_local.txt`, `chat_friends.txt`, `chat_trade.txt`, `chat_pm.txt`, `chat_team.txt` | One line per chat message, one file per channel: sender (name, UUID), the text and who received it; Global and Local also give the dimension and position. Discord lines go to `chat_global.txt` tagged `[DISCORD]`; local spectator messages are tagged `SPECTATOR_SILENT`, local messages nobody heard `NOBODY_HEARD`, PMs the receiver ignores `IGNORED_BY_TARGET`, and messages stopped by the prohibited-letter filter (rule 2.1) are still written, with the full command typed, tagged `BLOCKED` with the offence number and the mute or ban given | Append-only; never read back |

Cooldown **durations** are ticks (20 = one second) everywhere — kit files, `/kit create`, the
LuckPerms meta overrides. Cooldown **stamps** are epoch millis, because a tick count restarts with
the server and would hand everyone a free round of kits after every reboot.

## Money audit log

`logs/currency_logs.txt` records every call that changes a balance: deposit, withdraw, set,
transfer, wipe, and offer hold, claim and expiry. Reads (balances, leaderboards) are not logged. The
lines are written by the currency repositories themselves, the layer every money API goes through,
so nothing can move money without a line here.

```
[2026-10-04 12:00:00.123] #1042 REQ DEPOSIT main +250 target=Steve(uuid) initiator=PLAYER Alex(uuid) sender=Alex(uuid) reason=AUCTION_SALE caller=com.roll_54.roll_mod.economy.vendingblock.auction.AuctionManager.creditSeller:501 detail="sale 3x minecraft:diamond"
[2026-10-04 12:00:00.131] #1042 RES OK
```

- `REQ` is written before the database is touched, so a failed or interrupted attempt is still on
  record. The matching `RES` carries the same `#number`: `OK`, `REFUSED` (not enough money, offer
  already answered), or `FAILED <exception>`.
- `initiator` is who started it: `PLAYER` (with uuid), `CONSOLE` (the command source's name),
  or `SYSTEM` (a named job such as `playtime`, `auction-expiry`, `offer-expiry`, `daily-tasks`).
  The money API has no way to change a balance without saying which.
- `sender` is the other side of the movement, when there is one (the buyer paying a seller, the
  owner of a vending block, the sender of an offer).
- `caller` is the first stack frame outside the money API: the class, method and line that asked.
- A transfer shows `from=` / `to=`. A wipe or an expiry sweep shows `target=ALL`. A sweep adds one
  `...` line per refunded offer.

## Bans

Deliberately **not** mirrored into vanilla's `banned-players.json`. Mirroring would get the login
rejection for free, at the cost of two sources of truth that drift apart the moment someone types
`/pardon`. One file, one answer. `until` is epoch millis, `0` means permanent, and a ban that has
run out is dropped the moment anything asks about it — there is no sweeper and none is needed.

## Warnings

Two kinds of warnings, counted apart (`"auto": true` in the file marks the automatic ones; older entries by
`server` with an `auto:` note count as automatic):

- a moderator's: the third earns a day's ban, and that ban clears them;
- automatic ones (the chat filter): never a ban; each mutes, longer every time — a minute, then 6 min, 12, 24, 48,
  96, 192 and 6 h — and the one that reaches 6 h clears them, so the next starts from the minute again.

Warnings do not expire with time. A moderator's warning mutes the player for a minute, or an hour for a second one
within five minutes. Otherwise only an operator clears them —
`/rollmod admin warn clear <player>` (both kinds), the "Clear warns" / "Clear auto" buttons on the hub's moderation
tab, or editing the file.

## Whitelist

Not vanilla's whitelist and not a wrapper over it. Vanilla's is an allow-list of names; this is a
single toggle whose allow-list is a permission — operators and holders of `rollmod.moderation.use`
get in, everybody else is turned away with `kickMessage`. That message carries `&` colour codes and
`\n` line breaks, like every other operator-facing string in this mod.

## Kits

```json
{
  "name": "starter",
  "cooldownTicks": 72000,
  "permission": "rollmod.kit.starter",
  "items": [
    { "id": "minecraft:stone_sword", "count": 1 },
    { "id": "minecraft:bread", "count": 16 }
  ]
}
```

`/kit create <name> <cooldownTicks>` writes one of these from the creator's main inventory and
hotbar — armour and the offhand are what they are wearing, not part of the kit. Items use the
vanilla item format, so enchantments and other components round-trip; an item whose id no longer
exists is dropped on load and the rest of the kit still works.

A player sees a kit in the F4 screen, and may claim it, only if they hold its permission node
(`rollmod.kit.<name>` unless the file names another). Without LuckPerms installed, operators get
everything — a single-player world is no place to enforce ranks.

## Operators

```json
{
  "administrators": ["roll_54"],
  "players": [
    { "name": "helper_1", "uuid": "", "op": true, "level": 4 }
  ]
}
```

The file is the authority: it is applied when the server starts and again whenever a listed player
joins, so an `/op` typed by hand lasts only until that player's next login. Leave `uuid` blank and
it is filled in the first time the server sees that name.

Only the names in `administrators` see the switchboard in the F4 screen, and none of them can be
switched off from in game — a permission that can revoke itself is one click away from locking
everybody out. Add or remove an anchor by editing this list.

## LuckPerms keys

See `LUCKPERMS_VALUE_PERMISSIONS.md` for the full table. In short:

| Key | Kind | Effect |
|-----|------|--------|
| `rollmod.kit.<name>` | permission | May claim that kit |
| `rollmod.rtp.bypasscooldown` | permission | The `/rtp` wait does not apply |
| `rollmod.rtp.cooldown` | meta, ticks | Wait between random teleports |

A kit's cooldown is not in that table and has no key of its own: it is the kit file's `cooldownTicks`
for everyone, with no way around it. Give a rank a shorter wait by giving it a separate kit.

`/rtp`'s dimension blacklist and its radius, tries and default cooldown live in the mod config
(`config/roll_mod.json5`, section `rtp`) rather than here, because they describe the world rather
than the people in it.

## Letters

A letter has **no recipient list**: it is for every player who has ever joined and everyone who joins
later, from `sendAt` until `expiresAt` (epoch millis; `expiresAt` `0` = never). `sendAt` in the future
makes it a **scheduled** letter: only staff see it until then, and it is announced in chat the moment it
goes out. A missing `sendAt` (files written before scheduling existed) means it went out when written. Each entry in `accepted` is a reader's UUID and
when they took it — a player is offered a letter for as long as they are absent from that map, and a
letter pays each reader once. Expired letters are kept as history — staff can reopen one by saving it
with a new expiry, or send it again as a fresh letter — and pruned on load **30 days after they
expire**, which is what keeps `accepted` from growing forever. Editing a letter keeps `accepted`, so
nobody who already took it is paid twice.

`icon` (optional) is what the letter shows in the list: an item id (`minecraft:diamond`, `create:wrench`)
or a texture path ending in `.png` from any mod or resource pack (`create:textures/item/wrench.png`).
Missing or blank means the default envelope. An unknown item id is dropped when the letter is saved,
and a texture the client does not have shows the envelope.

`rewards` is an array of `{"type":"money","currency":"main","amount":500}`,
`{"type":"item","item":{…}}` (vanilla's item-stack JSON, components included) or
`{"type":"command","command":"give @s diamond 3"}`. A command runs **as the reader at permission level
4** when they accept, so `@s` is always them — and anyone holding `rollmod.moderation.letters` can
therefore run any command as any player. Every run is written to `moderation.log`.

An unreadable reward (a removed mod's item, an unknown currency) is skipped and the rest of the letter
still loads. A letter whose `body` or `title` uses `&` colour codes and `\n` line breaks renders them.

