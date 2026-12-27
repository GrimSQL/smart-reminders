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

    enum FlashStyle
    {
        BORDER("Border"), FADE("Border + fade"), FULL("Full screen");
        private final String label;
        FlashStyle(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    @ConfigItem(position=6,keyName="flashAll",name="Flash for all reminders",
        description="Flash for all enabled reminders. Individual flash settings override this style.")
    default boolean flashAll() { return false; }

    @ConfigItem(position=7,keyName="flashStyle",name="Global flash style",
        description="Choose a border, a fading border with a light tint, or a full-screen flash.")
    default FlashStyle flashStyle() { return FlashStyle.BORDER; }

    @ConfigItem(position=8,keyName="flashRgb",name="Flash colour",description="Global flash colour")
    default java.awt.Color flashRgb() { return new java.awt.Color(0xffaa33); }

    @Range(min=1,max=100)
    @ConfigItem(position=9,keyName="flashStrength",name="Flash strength (%)",description="Full-screen tint is limited to keep the game visible.")
    default int flashStrength() { return 30; }

    @Range(min=200,max=3000)
    @ConfigItem(position=10,keyName="flashMillis",name="Flash length (ms)",description="Duration of one flash in milliseconds.")
    default int flashMillis() { return 900; }

    @Range(min=1,max=30)
    @ConfigItem(position=11,keyName="flashWidth",name="Border width (px)",description="Width of the border in pixels.")
    default int flashWidth() { return 6; }

    @ConfigItem(position=5,keyName="pauseKey", name="Pause or resume", description="Toggle all reminders.")
    default Keybind pauseKey() { return Keybind.NOT_SET; }
}
