# Smart Reminders

An independent RuneLite plugin by GrimSQL. Open the gold bell in the sidebar to find a rule by activity or name. The RuneLite settings cog opens global options for row counts, search, duplicate checks and the pause shortcut. Use Open reminder settings there to jump to the bell editor.

![Five styles](docs/styles.png)

## Smart Reminders 1.0

Open **Profiles and tools** and choose **Quick setup**. Standard uses your existing rules. Auto follows supported raid and Nightmare Zone areas, recent combat style and skilling XP. Melee, Magic and Ranged narrow combat rules to that style. Raid presets can enable local timers. AFK keeps vitals, Slayer and higher priorities. Custom starts empty. Use **Live status and snooze** to set a rule to On, Off or Inherit for an activity. The category count, group actions and dropdown use the base settings. The selected rule shows the effective status.

* Live status explains the latest decision, including missing items, combat filters, timers, snooze or dismissal. It reports the intended alert state, not the pixels on screen. Select a reminder or category to snooze it for 30 seconds to 10 minutes, until combat ends, the next bank visit or logout. Resume clears the snooze. Quiet mode keeps priorities 4 and 5.
* Enable **Prefer one potion** to rank overlapping combat, ranged or magic potions from 0 to 9. The highest rank wins, with catalogue order breaking ties. Enable fallback to skip unavailable items. Active Divine effects can hide alternatives. Dose warnings remain independent.
* Use **Pack for** to check carried items after leaving the bank. Click the missing-items banner to dismiss it. The supply estimate uses the interval between two observed uses, so changes in pace will affect the result. Last-seen charge readings include their age.
* Choose a Prayer threshold in points or estimated seconds. Built-in audio effects and personal WAV files are selectable in Sound. Use **Test sound** separately from the visual preview.
* Search Favourites, Recently used or Modified reminders. Recently used lists the last 20 distinct rules that became due. Optional session history retains 50 transitions in memory. Logout, world changes, death and Reset alerts clear session data.
* **Setting sources** lists edits first and can reset one field. Export and import use JSON text with profiles, checklists, favourites, rule overrides, shared settings and display options. Import replaces those settings. Review exports before sharing because custom messages and sound filenames are included. WAV contents, the pause shortcut and session data are excluded.

![Activity tools](docs/tools.png)

## Local development build

For Windows with JDK 21, run `.\gradlew.bat clean test jar`, then `.\gradlew.bat run`. On other platforms use `./gradlew`. The development client has a separate home under `test-profile`. Do not copy credentials or profile files into the repository. The plain plugin jar cannot be installed by dropping it into a normal RuneLite plugins folder.

## Using the sidebar

Open **Global defaults** to share conditions, delivery, sound and appearance. Only fields you change override the built-in settings. Individual edits take priority for that field. Choose the inherited value again to follow future global changes. Rule thresholds, text and enabled status stay local. Restore rule defaults clears individual edits for one reminder. Restore global defaults removes shared changes and keeps individual edits. Preview stack shows a sample for about six seconds with the configured flash and no sound or chat.

**Global defaults > Delivery > Party Pete dance** shows Party Pete dancing next to your character when a carried potion is due. It starts off. Choose 25% to 250% size and Auto, Left or Right placement. For each potion, Party Pete can follow Global or be set to On or Off independently. Use Preview stack in Global defaults to see it. Early warnings, passive timers and low supplies do not trigger it.

The optional dance uses a supplied [Party Pete](https://oldschool.runescape.wiki/w/Party_Pete) portrait (game artwork © Jagex Ltd) with custom poses based on the 2017 Birthday event.

![Shared settings](docs/global.png)

Hover over a label to see its help. Type directly over the selected name or open the arrow to browse alphabetically. Use the arrow keys and Enter to choose. The dropdown shows On or Off per reminder. Set Dropdown rows to 4 through 16 in RuneLite settings.

Search for a category using its full name or a shortcut like ToA, CoX or NMZ. Type SCB or DSCP in the reminder field to find a potion. The category count includes every member, even while filtering. Hover over the selected name or a dropdown row for a description. The left label shows whether the rule is enabled now. The right label shows its original state. See the [search index](docs/aliases.md) for aliases and keywords. Enable group and Disable group affect only that category, including matches hidden by your current search. Each action asks for confirmation. Individual rule settings remain separate.

![Divine super combat settings](docs/help.png)

* Fuzzy search starts on for each profile. It uses RuneLite's search matching and lists literal matches first. Disable it for a case-insensitive phrase search.
* Search by item or activity. Dose warnings track remaining quantities separately. For example, Nightmare Zone contains the Overload timer and Dose warnings contains the low supply alert. A timer entry monitors the effect. A boost entry monitors the current skill level. See the [complete rule list](docs/rules.md) for individual defaults.
* Each rule supports a banner, custom text, chat, RuneLite notification, WAV, a single screen flash and item highlighting where an item is known. Sound and flashes start off. A RuneLite notification can also play the global notification sound.
* For a custom WAV, use **Choose WAV** to select a short PCM file. Files outside the plugin sounds folder are copied only after confirmation and existing files are never overwritten. If you used the development version, select each old file from `.runelite/notifications` once to import it under the same name. Use Show path to view and copy the folder location. Choose WAV opens the file picker in that folder. Choose WAV enables playback for the selected rule. Copy sound to group copies the sound toggle, file and volume after confirmation. Use a mono or stereo PCM WAV up to 5 seconds and 4 MB. RuneLite AudioPlayer handles playback. Use simple ASCII filenames. Volume depends on mixer gain support. Sounds play in order. The queue retains up to eight waiting sounds and drops requests older than six seconds.
* Drag the stack with Alt. Set a limit of 1 to 12 rows. Additional pages rotate every six game ticks. Higher priorities appear first. Set a lifetime of zero for a persistent row or a repeat interval of zero for one notification. Preview generates a temporary row while logged in. Item images come from the client. The bell is the fallback.
* Choose Default, Compact, Parchment, Bold or Minimal. Custom allows background, opacity, text colour and size. The sample above shows each style in order, with bell placeholders.
* Random events start off individually. Both surface and underwater variants of the same visitor share one rule. The plugin checks who the visitor targets and ignores a visitor you initiate a conversation with.
* The possible duplicates view checks selected active plugins and their settings, including Cannon, Random Events, Idle Notifier, All-in-One Reminders, Item Charges and Nightmare Zone. It cannot inspect arbitrary rules a player wrote in other tools. It never writes to those plugins.

## How to read an alert

Combat style uses recent XP and weapon names. A quick switch can take several ticks to settle. Matching, combat-only, inventory, previous use, bank and idle options can be changed independently where applicable. Combat inactivity defaults to 15 seconds, thieving to 30 and skill activity to 60. Hide when idle adds a general activity check. Changing raid context resets prior observations. With Require previous use off, a carried potion can trigger a missing effect alert before the first sip. Old profile snapshots with the former previous-use requirement for Prayer regeneration and both hearts now allow first-use reminders. Explicit overrides in the newer format are preserved. Super combat potion monitors Strength. A placed cannon cannot change a melee weapon match through incidental Ranged XP. The first server tick showing expiry starts the alert. Potion countdowns use a lightened tint from the item icon when available. Timed effects pulse red once at expiry. Cannon rows pulse yellow while low and red when empty. Custom styles keep their accent. Turn off **Pulse alert slowly** to disable row animation. Screen flashes remain opt-in. Show for 0 keeps the alert visible while its conditions hold. Goading is excluded inside raids.

For boosted skills an absolute threshold triggers at or below the selected level, with zero meaning the base level. Percentage mode uses the peak actually observed. Generic skill targets cover food and stew boosts. Disable previous use if the target should apply without an observed boost. A final dose can produce a short expiry notice if consumption was observed and Last dose notice was selected.

Special attack is under Vitals. It starts off. Set the slider from 1 to 100 percent. Reaching or exceeding the threshold produces one alert until energy falls below it, unless repeats are enabled.

## Alerts and defaults

* Click an alert to dismiss its current occurrence. A new effect, a later expiry phase or a fresh low-ammo cycle can alert again. Alt-drag still moves the stack.
* Alerts remain until resolved, dismissed or filtered by activity. A positive Show for value limits visibility. Temporary game events can end independently. Pause turns Resume yellow. Reset alerts asks for confirmation.
* Imbued and Saturated heart have a separate cooldown infobox. It follows the shared reuse timer and defers to the RuneLite Timers & Buffs heart infobox if present. It does not predict the Magic level decay.
* Low Prayer shows points and estimated seconds based on current prayers, gear and Prayer regeneration. Enemy drains, future prayer switches and timing within a drain cycle can affect the estimate.
* Screen flashes start off. In Global defaults > Delivery, enable Flash for all reminders and Colours by type for separate combat, Prayer and HP colours. Choose a global style, colour, strength, duration and border width in the RuneLite settings. In Delivery, Custom screen flash overrides those values for one reminder. Ignore global flash opts one rule out. Use Preview stack in game to try the selected effect.
* Timed reminders count down in one row from 5s to 1s by default. At expiry the row shows 0s with the action, then keeps the action visible. For a carried potion this reads **Pot now**. Adjust **Warn early (s)** or set it to 0 for expiry only. Cannon despawn and Nightmare Zone retain their longer warnings. Level-based boosts do not have a fixed expiry time.
* Cannon alerts show the current count only. Change **At or below** under **Conditions**. Cannon low defaults to 5 balls. Cannon empty defaults to 0. Increase the latter for a separate critical phase, keeping it below the low threshold. Zero still triggers a fresh alert. Prayer depleted responds to the English out-of-prayer game message.
* Potion effects start enabled. Previously saved choices are preserved. Ordinary melee, ranged and magic potions use 70% of the observed peak boost as a starting point. Skill boosts use base level. All eight Divine timers follow the game's five-minute effect state. Low Prayer starts enabled at 15 points. The best refresh point depends on equipment, enemy, supply cost and skill goals. See [Ranging potion](https://oldschool.runescape.wiki/w/Ranging_potion), [Maximum melee hit](https://oldschool.runescape.wiki/w/Maximum_melee_hit) and [Divine super combat potion](https://oldschool.runescape.wiki/w/Divine_super_combat_potion).
* Developer mode logs changes in Divine super combat eligibility, weapon category, cannon placement and intended alert state. This does not confirm the pixels appeared on screen.

## Limits to verify in game

* Timers use client variables when possible. Chat-only effects, item use and charge checks depend on English game messages, inventory changes and available client data. Reconnecting partway through an effect may lose its start. Between coarse server updates the countdown uses elapsed game ticks. It waits for the server to confirm expiry. Early warning times are approximate, especially when joining mid-effect.
* A count marked Seen is the last reported item count. Check the item to refresh it. The plugin does not infer a precise remaining charge count from combat. Data is cleared at the bank and when an item disappears. Some check messages and item variants may not match. The quiver and equipment limits still need game verification.
* The rune check is an optional key-rune filter. Staff substitutions, special spell sources and all cast requirements are not modelled. Corruption uses a shared cooldown. NPC aggression estimates the ten-minute window from observed positions. It cannot know the prior area on login.
* Supply-bag and chugging barrel support requires a populated secondary inventory and its parent item. The barrel count assumes quantities represent doses. Storage presets alone never establish current contents.
* Local character effects and optional status timers have not been reviewed by Plugin Hub. Validate the status rules and plugin eligibility before any public submission. There is no input automation.

## Development

The build targets Java 11 bytecode. Tests exercise sampled game state with mocks, plugin lifecycle, notification deduplication, category defaults, inventory and sidebar rendering. They do not connect to a player session. To regenerate the rule index and screenshots run the tests and copy the files from build/screens to docs.

Consulted [RuneLite](https://github.com/runelite/runelite/tree/188cf9ea33a66a2e47582f8c0ff746c28b57e7a9/runelite-client/src/main/java/net/runelite/client/plugins) for game variables, timings, notification keys and visitor IDs. The original [All-in-One Reminders](https://github.com/Ratbag24/Heart-reminder) inspired the use case. [Weapon Charges](https://github.com/geheur/weapon-charges) provides examples of the messages the game sends. Smart Reminders has its own engine, UI and configuration.
