package com.smartreminders;

import net.runelite.client.config.*;

@ConfigGroup(Preferences.GROUP)
public interface SmartRemindersConfig extends Config
{
    @ConfigItem(position=0,keyName="editor",name="Open reminder settings",
        description="Open the searchable editor. This switch resets when opened.")
    default boolean editor() { return false; }

    @Range(min=1,max=12)
    @ConfigItem(position=1,keyName="rows",name="On-screen rows",
        description="Maximum simultaneous alerts. Extra rows rotate every six game ticks.")
    default int rows() { return 5; }

    @Range(min=4,max=16)
    @ConfigItem(position=2,keyName="menuRows",name="Dropdown rows",
        description="How many reminders to show before the list scrolls.")
    default int menuRows() { return 8; }

    @ConfigItem(position=3,keyName="hints",name="Check other plugins",
        description="Show possible duplicate alerts. Other plugins are never changed.")
    default boolean hints() { return true; }

    @ConfigItem(position=4,keyName="fuzzySearch",name="Fuzzy search",
        description="Allow typos and words in any order in Search reminders.")
    default boolean fuzzySearch() { return true; }

    @ConfigItem(position=5,keyName="pauseKey", name="Pause or resume", description="Toggle all reminders.")
    default Keybind pauseKey() { return Keybind.NOT_SET; }
}
