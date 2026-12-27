# Smart Reminders

An independent RuneLite plugin by GrimSQL. Open the gold bell in the sidebar to find a rule by activity or name. The RuneLite settings cog opens global options for row counts, search, duplicate checks and the pause shortcut. Use Open reminder settings there to jump to the bell editor.

![Five styles](docs/styles.png)

## Test build

The first build is for playtesting. No Plugin Hub release has been submitted. For Windows with JDK 21, run `.\gradlew.bat clean test jar`, then `.\gradlew.bat run`. On other platforms use `./gradlew`. The development client has a separate home under `test-profile`. Do not copy credentials or profile files into the repository. The plain plugin jar cannot be installed by dropping it into a normal RuneLite plugins folder.

## Using the sidebar

Hover over a label to see its help. Type directly over the selected name or open the arrow to browse alphabetically. Use the arrow keys and Enter to choose. The dropdown shows On or Off per reminder. Set Dropdown rows to 4 through 16 in RuneLite settings.

Choose a category such as ToA, CoX or Random events. Enable group and Disable group affect only that category, including matches hidden by your current search. Each action asks for confirmation. Individual rule settings remain separate.

![Divine super combat settings](docs/help.png)

* Fuzzy search starts on for each profile. It uses RuneLite's search matching and lists literal matches first. Disable it for a case-insensitive phrase search.
* Search by item or activity. A stock entry monitors remaining doses. A timer entry monitors the effect. A boost entry monitors the current skill level. See the [complete rule list](docs/rules.md) for individual defaults.
* Each rule supports a banner, custom text, chat, RuneLite notification, WAV, a single screen flash and item highlighting where an item is known. Sound and flashes start off. A RuneLite notification can also play the global notification sound.
* For a custom WAV, put a short PCM file directly in `.runelite/notifications` under the running client's home. Use Open folder and Choose WAV to pick a different sound per rule. Choose WAV enables playback for the selected rule. Copy sound to group copies the sound toggle, file and volume after confirmation. Maximum 5 seconds and 4 MB. Use simple ASCII filenames. Volume depends on mixer gain support. Sounds play in order. The queue retains up to eight waiting sounds and drops requests older than six seconds.
* Drag the stack with Alt. Set a limit of 1 to 12 rows. Additional pages rotate every six game ticks. Higher priorities appear first. Set a lifetime of zero for a persistent row or a repeat interval of zero for one notification. Preview generates a temporary row while logged in. Item images come from the client. The bell is the fallback.
* Default, Compact, Parchment and Bold use RuneLite charcoal. Custom allows background, opacity, text colour and size. The sample above shows each style in order, with bell placeholders.
* Random events start off individually. Both surface and underwater variants of the same visitor share one rule. The plugin checks who the visitor targets and ignores a visitor you initiate a conversation with.
* The possible duplicates view checks selected active plugins and their settings, including Cannon, Random Events, Idle Notifier, All-in-One Reminders, Item Charges and Nightmare Zone. It cannot inspect arbitrary rules a player wrote in other tools. It never writes to those plugins.

## How to read an alert

Combat style uses recent XP and weapon names. A quick switch can take several ticks to settle. Matching, combat-only, inventory, previous use, bank and idle options can be changed independently where applicable. Combat inactivity defaults to 15 seconds, thieving to 30 and skill activity to 60. Hide when idle adds a general activity check. Changing raid context resets prior observations. With Require previous use off, a carried potion can trigger a missing effect alert before the first sip. Saved settings retain the previous choice. Super combat potion monitors Strength. A placed cannon cannot change a melee weapon match through incidental Ranged XP. The first server tick showing expiry starts the alert. Timers and boosts pulse gently by default while due. Show for 0 keeps the alert visible while its conditions hold. Goading is excluded inside raids.

For boosted skills an absolute threshold triggers at or below the selected level, with zero meaning the base level. Percentage mode uses the peak actually observed. Generic skill targets cover food and stew boosts. Disable previous use if the target should apply without an observed boost. A final dose can produce a short expiry notice if consumption was observed and Last dose notice was selected.

Special attack is under Vitals. It starts off. Set the slider from 1 to 100 percent. Reaching or exceeding the threshold produces one alert until energy falls below it, unless repeats are enabled.

## Limits to verify in game

* Timers use client variables when possible. Chat-only effects, item use and charge checks depend on English game messages, inventory changes and available client data. Reconnecting partway through an effect may lose its start. Between coarse server updates the countdown uses elapsed game ticks. It waits for the server to confirm expiry. Early warning times are approximate, especially when joining mid-effect.
* A count marked Seen is the last reported item count. Check the item to refresh it. The plugin does not infer a precise remaining charge count from combat. Data is cleared at the bank and when an item disappears. Some check messages and item variants may not match. The quiver and equipment limits still need game verification.
* The rune check is an optional key-rune filter. Staff substitutions, special spell sources and all cast requirements are not modelled. Corruption uses a shared cooldown. NPC aggression estimates the ten-minute window from observed positions. It cannot know the prior area on login.
* Supply-bag and chugging barrel support requires a populated secondary inventory and its parent item. The barrel count assumes quantities represent doses. Storage presets alone never establish current contents.
* Local character effects and optional status timers have not been reviewed by Plugin Hub. Validate the status rules and plugin eligibility before any public submission. There is no input automation.

## Development

The build targets Java 11 bytecode. Tests exercise sampled game state with mocks, plugin lifecycle, notification deduplication, category defaults, inventory and sidebar rendering. They do not connect to a player session. To regenerate the rule index and screenshots run the tests and copy the files from build/screens to docs.

Consulted [RuneLite](https://github.com/runelite/runelite/tree/188cf9ea33a66a2e47582f8c0ff746c28b57e7a9/runelite-client/src/main/java/net/runelite/client/plugins) for game variables, timings, notification keys and visitor IDs. The original [All-in-One Reminders](https://github.com/Ratbag24/Heart-reminder) inspired the use case. [Weapon Charges](https://github.com/geheur/weapon-charges) provides examples of the messages the game sends. Smart Reminders has its own engine, UI and configuration.
