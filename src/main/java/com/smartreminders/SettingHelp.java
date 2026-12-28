package com.smartreminders;

final class SettingHelp
{
    static String rule(Rule r)
    {
        String description;
        switch (r.title)
        {
            case "Prayer": description = "Points left and estimated seconds based on active prayers, equipment and Prayer regeneration. Enemy drains can shorten this."; break;
            case "Imbued heart": case "Saturated heart": description = "Shows the reuse cooldown in minutes and seconds. Ready appears in magic combat even before the first use."; break;
            case "Task complete": description = "Slayer task completion. Appears for about seven seconds when the remaining kill count drops from a positive number to zero. A cancelled task can also reset the counter."; break;
            case "Task remaining": description = "Warn when the remaining kills on your Slayer task reach the selected limit."; break;
            case "Prayer depleted": description = "The game reported that your prayer points ran out. Manually switching prayers off does not trigger this."; break;
            case "Cannon low": description = "Show the number of cannonballs left. Set the warning threshold under At or below. The default is five remaining. The empty alert takes over at zero."; break;
            case "Cannon empty": description = "Default 0 warns when empty. Set a higher value for an extra critical alert before zero. Keep it below Cannon low. Reloading clears the warning."; break;
            case "Special attack": description = "Notify when your special attack energy reaches the chosen percentage."; break;
            default:
                switch (r.type)
                {
                    case STOCK: description = "Counts remaining supplies in your inventory. The warning uses the number of doses or items left, independently of any active effect."; break;
                    case TIMER: description = r.ready ? "Alerts when this cooldown finishes and the action is ready again." : "Tracks the duration of this effect and warns at expiry. Set Warn early for advance notice."; break;
                    case CHARGES: description = "Warn when the last reported charge count reaches your threshold. Use Check on the item to refresh."; break;
                    case BOOST: description = "Tracks your " + r.skill.getName() + " boost. Warn at a chosen level or percentage of the observed boost."; break;
                    case HIGH: description = "Warn when the value reaches or exceeds your threshold."; break;
                    case LOW: description = "Warn when the value falls to or below your threshold."; break;
                    default: description = r.group.equals("Random events") ? "Notify only when this visitor targets you." : "Notify when this event is detected.";
                }
        }
        if (r.title.startsWith("Divine ") && r.type == Rule.Type.TIMER)
            description = "Lasts five minutes. Uses the in-game effect timer, independent of the current level boost.";
        return "<html><body width='155'><b>" + RulePicker.name(r) + "</b><br>" + RulePicker.group(r) +
            "<br>" + description + "<br>Default " + (r.enabled ? "On" : "Off") + "</body></html>";
    }

    static String explain(String name, Rule r)
    {
        switch (name)
        {
            case "Activity": return "Auto follows raids, Nightmare Zone, recent combat style and skilling. Standard uses your own rules. Custom starts empty.";
            case "Use seconds left": case "Time left (s)": return "Estimate the time until Prayer runs out at the current drain rate. No countdown when nothing is draining.";
            case "Prefer one potion": return "Pick one enabled potion per boost family. Rank each potion in Live status and snooze. Higher numbers win.";
            case "Use next if missing": return "Skip higher-ranked potions that are not in your inventory.";
            case "Hide covered boosts": return "Suppress equivalent boost reminders while a Divine effect is running.";
            case "Favourite": return "Include this rule in the Favourites category.";
            case "Keep 50 events": return "Keep recent alert changes in memory until logout, a world hop or Reset alerts.";
            case "Quiet (priority 4-5)": return "Temporarily hide alerts with priority below four.";
            case "Play sound": case "Sound": return "Select a built-in effect or a WAV file from the Smart Reminders sounds folder.";
            case "Smart Reminders": return "Pick a category and search by name. On and Off show the status of each rule. Changes save automatically. Pause affects all rules. Reset alerts clears tracking without changing your settings.";
            case "Fuzzy search": return "Find similar spellings and words in any order. Try goadign for Goading potion. Exact text matches come first. Turn off to require the typed phrase in the name or category.";
            case "Stack rows": return "Show 1 to 12 rows at once. Higher priorities appear first. Extra pages rotate every six game ticks. Hold Alt to drag the stack.";
            case "Check other plugins": return "Choose Possible duplicates to see which known plugins may also alert you. Review their settings before turning anything off. This check never changes another plugin.";
            case "Base enabled": return "Your standard rule. Activity overrides can enable or disable this separately.";
            case "Enabled": return "Turn this rule on or off. All selected conditions must be met." +
                (r.group.equals("Random events") ? " Each visitor starts off. Only visitors targeting you count." : "");
            case "Use % boost remaining": return "Compare the remaining boost to the highest observed boost. Changing units resets the threshold to 0.";
            case "Remaining %": return "With a peak boost of +10, a limit of 30 alerts at +3 or less. Set 0 to wait until the boost runs out.";
            case "Level (0 = base)": return "Use 0 for your normal skill level, or enter an absolute level up to " + r.max + ". For example, 95 alerts at level 95 or lower.";
            case "At or above":
                if (r.title.equals("Special attack")) return "Alert once when special attack energy reaches or exceeds this percentage. Range 1 to 100. Default 100.";
                return "Alert at this value or higher. Range 0 to " + r.max + ". Default " + r.threshold + ".";
            case "At or below": return "Alert at this value or lower" +
                ". Range 0 to " + r.max + ". Default " + r.threshold + "." +
                (r.type == Rule.Type.CHARGES ? " Uses the last reported count. Use Check on the item to refresh it." : "");
            case "Warn early (s)": return "Start the countdown this many seconds before expiry. Set 0 for expiry only.";
            case "Only in combat": return "Require recent combat, such as a hit or Hitpoints XP. Idle timeout sets how long that evidence counts.";
            case "Hide when idle": return "Hide the alert after a period without movement, animation, actions, XP or combat. The effect timer continues to run.";
            case "Idle timeout (s)": return "How long recent activity counts for this rule. Match activity, Only in combat and Hide when idle use this window. For example, 30 keeps a match for 30 seconds after the last signal.";
            case "Hide at bank": return "Suppress this reminder while the bank is open. The rule is checked again after you close it.";
            case "Require item": return "Only track this rule while you carry the matching item. For stock alerts at zero, turn this off so the last item can leave your inventory.";
            case "Last dose notice": return "Allow a brief expiry alert after using your last dose, even with Require item on. It lasts up to six seconds.";
            case "Check key runes": return "Check selected runes for this spell. Other requirements may still prevent casting.";
            case "Require previous use": return r.type == Rule.Type.STOCK ?
                "Wait until you have carried some of this supply before warning about low stock." :
                "On waits for an observed use or active effect. Turn off to remind you when the item is in your inventory but the boost is missing.";
            case "Pulse alert slowly": return "Pulse the row during countdown and briefly at expiry. Low ammo pulses yellow and empty pulses red. Custom styles keep your colour.";
            case "Show on screen": return "Show this reminder as a row on the game screen. Hold Alt to drag the stack. Turn off for just sound or chat.";
            case "Show icon": return "Show an item image beside the alert when available. Otherwise the bell is used.";
            case "Show seconds": return "Show seconds remaining during the early warning. Turn off to display Soon.";
            case "Show timer while active": return "Display a quiet countdown before the warning. It does not send an extra notification.";
            case "Highlight item": return "Highlight the matching item in your inventory when one is available.";
            case "Match activity": return "Use each rule's activity filter, such as melee or thieving, where available.";
            case "Colours by type": return "Use separate flash colours for combat, Prayer and Hitpoints. Custom screen flash on a reminder overrides these colours. Other alerts use Flash colour.";
            case "Pete size (%)": return "Scale the dance from 25% to 250%. The default is 100%.";
            case "Pete side": return "Choose the left or right side of your character. Auto moves Pete left near the right edge.";
            case "Party Pete": return "Global follows the shared switch. On or Off overrides it only for this potion.";
            case "Cooldown infobox": return "Show minutes and seconds until the heart is ready in the RuneLite infobox area. An existing Timers & Buffs heart timer takes priority.";
            case "Party Pete dance": return "Party Pete dances beside you when a carried potion is due. Try Preview stack here. Early warnings and active timers stay quiet.";
            case "Flash for all reminders": return "Apply a screen flash to all notifications unless the rule has a custom flash or ignores it.";
            case "Custom screen flash": return "Use this rule's flash instead of the global style. Try Preview stack in game to test it.";
            case "Ignore global flash": return "Keep this rule quiet visually even when Flash for all reminders is on.";
            case "Strength (%)": return "Adjust the flash intensity. The full-screen tint is capped so the game stays visible.";
            case "Length (ms)": return "How long the flash lasts. 1000 milliseconds equals one second.";
            case "Border width (px)": return "Width in pixels for Border and Border + fade.";
            case "RuneLite notification": return "Use RuneLite's notification settings. Its sound can play alongside Custom WAV. Choose one sound source to avoid duplicates.";
            case "Chat message": return "Print the reminder locally in your game chat. Other players cannot see it.";
            case "Priority (5 high)": return "Order simultaneous alerts from 5 to 1. Give urgent reminders a higher number to put them on the first page.";
            case "Repeat (s)": return "Send again at this interval while the alert is active. Set 0 for one notification per phase. Show for must be longer than the interval or 0.";
            case "Show for (s)": return "Set 0 to keep the alert until resolved. A positive duration also stops repeats once that time has passed.";
            case "Custom WAV": return "Play a local sound for this rule. Simultaneous sounds queue in order. Use Test sound to check the file and volume.";
            case "WAV filename": return "Use Choose WAV to import a PCM WAV into the sounds folder. Enter just the filename, for example prayer.wav. Maximum 5 seconds and 4 MB.";
            case "Volume (%)": return "Adjust this WAV only. Some audio mixers do not support volume changes.";
            case "Custom text": return "Replace the rule title with your own wording. Leave blank for the original title. Choose Custom below to edit colours, font size and opacity.";
            case "Font size": return "Choose a size from 11 to 22 for this rule. Use Preview stack in game to check longer titles.";
            case "Opacity": return "Higher values hide more of the game behind the row. Use 255 for a solid background.";
            case "Match thieving": return "Require a recent pickpocket, theft action or Thieving XP. With a 30 second timeout, Shadow veil hides after 30 seconds away from thieving.";
            case "Match skill": return "Require recent XP in the relevant skill. Idle timeout controls how long the match lasts.";
            case "Match running": return "Require recent running within the idle timeout.";
            case "Match combat": return "Require combat within the idle timeout. Turn this and Only in combat off to allow reminders between fights.";
            case "Match melee":
            case "Match ranged":
            case "Match magic": return "Require recent combat. The last detected style takes priority for five ticks, then your weapon is used. An unknown style still allows a reminder.";
            default: return "Adjust " + name + " for the selected reminder.";
        }
    }
}
