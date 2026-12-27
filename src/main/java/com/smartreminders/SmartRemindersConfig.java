package com.smartreminders;

import net.runelite.client.config.*;

@ConfigGroup(Preferences.GROUP)
public interface SmartRemindersConfig extends Config
{
    @ConfigItem(keyName="pauseKey", name="Pause or resume", description="Edit individual reminders in the bell sidebar.")
    default Keybind pauseKey() { return Keybind.NOT_SET; }
}
