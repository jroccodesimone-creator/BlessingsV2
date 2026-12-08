# Blessings (Paper 1.21.11)

## Build
Requires JDK 21 and Maven (or let GitHub Actions build it - see the build.yml workflow).

    mvn clean package

Drop `target/Blessings-1.0.0.jar` into your server's `plugins/` folder.

## Icons (resource pack)
`Blessings-ResourcePack.zip` gives every blessing and curse its own vanilla-style 16x16 pixel-art icon (on the items and in the menus).
Host the zip somewhere with a direct download link, then either:
- fill in `resource-pack.url` and `resource-pack.sha1` in `plugins/Blessings/config.yml`, or
- set `resource-pack` and `resource-pack-sha1` in `server.properties`.
SHA-1 of the zip shipped with this build: cbb51f7d441d21dac947503062e2f514e153ebc3
Without the pack everything still works, items just look like their vanilla fallback materials.

## Slots
Every player has two slots. A slot holds a blessing, a curse, or nothing. Your slots are shown on the
action bar above your hotbar at all times (turn off with `actionbar.enabled: false`). `/blessings` opens a menu.

## Rules
- Every player starts with 1 random blessing (first join only).
- Killing a player steals one of their blessings. If you can't take it (no empty slot, you already hold it,
  or Recklessness vs Vitality) it drops as a glowing item. Curses can never be stolen.
- Right-click a blessing item to redeem it into an empty slot. If both slots are full, a menu lets you pick which
  blessing to replace (the old one comes back as an item). A slot holding a curse can't be replaced this way.
- Dying loses your blessings. Curses stay in their slot.
- `/blessings withdraw <1|2>` (or click a blessing in the menu) turns a blessing into a tradeable item.
  Curses can't be withdrawn.
- `/blessings swap` swaps slot 1 and slot 2.

## Rerolling
- `/blessings reroll [slot]` replaces whatever is in a slot with a new random blessing. No cooldown.
  With no slot given it picks a cursed slot first, otherwise slot 1.
- 3% chance the reroll "backfires" and a curse takes that slot instead. A curse stays until you reroll its slot.
- A reroll can't fill an empty second slot - that only comes from kills or trades.
- **Reroll Totem** (craftable): right-click it to reroll; with both slots filled a menu asks which one. Consumed on use.
  Recipe (D = diamond, G = golden apple, T = totem of undying):

        D G D
        G T G
        D G D

  Set `reroll.command-enabled: false` in config.yml to make the totem the only way to reroll.

## The 12 blessings
Swiftness (Speed I) | Prospector (Haste I + Hero of the Village I) | Leaper (no fall damage) |
Phantom (permanent invisibility; below 5 hearts: full invisibility incl. armor for 15s, 2 min cooldown) |
Fire Walker (Fire Resistance) | Sea Born (Water Breathing + Dolphin's Grace) | Vitality (+3 hearts) |
Lifeblood (Regeneration for 15s after every kill) | Resilience (Resistance I) | Berserker (Strength II) |
Longarm (+1 block reach) | Fortune (Luck II)

## The 3 curses (each trades something for a power)
- Recklessness: -3 hearts, permanent Strength III. You can't hold Vitality (an existing Vitality is returned as an item).
- Famine: permanent Hunger, permanent Speed III.
- Bloodthirst: permanent Weakness I. Every player kill grants a permanent heart, stacking up to 20 hearts total.
  The hearts are lost on death or when the curse is removed. (`bloodthirst.player-kills-only: false` makes mobs count too.)

## Commands
/blessings - open the menu | /blessings info | list | withdraw <1|2> | swap | reroll [1|2]
/blessings admin give <player> <blessing> [slot] | item <player> <blessing> | curse <player> <curse|none> [slot]
             | clear <player> | phantom <player> (test full invisibility) | reload

Permissions: blessings.use (default true), blessings.admin (op), blessings.reroll.bypass (op, skips the optional reroll cost).
Everything tunable is in config.yml. Player data lives in each player's persistent data container.

## Testing Phantom's full invisibility
1. `/blessings admin give <you> phantom`
2. `/blessings admin phantom <you>` - starts full invisibility immediately.
3. Have a second player look at you: armor, held items and name tag should be gone for 15 seconds.
   If something is wrong, look for a "Phantom:" warning in the server log.
