package com.smartreminders;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static com.smartreminders.Rule.*;
import static com.smartreminders.Engine.*;

final class ReminderSession
{
    enum Snooze
    {
        Resume(0), Seconds30(30), Minute1(60), Minutes5(300), Minutes10(600), CombatEnd(-1), Bank(-2), Logout(-3);
        final int seconds;
        Snooze(int seconds) { this.seconds = seconds; }
        @Override public String toString()
        {
            switch (this)
            {
                case CombatEnd: return "Until combat ends";
                case Bank: return "Until next bank";
                case Logout: return "Until logout";
                case Resume: return "Resume";
                default: return seconds < 60 ? "30 seconds" : seconds/60 + " min";
            }
        }
    }

    private final Map<String,Integer> snoozed = new ConcurrentHashMap<>();
    private final Map<String,Integer> lastUse = new HashMap<>(), interval = new HashMap<>();
    private final Deque<String> events = new ArrayDeque<>(), recent = new ArrayDeque<>();
    private final Set<String> due = new HashSet<>();
    private final Map<String,Rule> preferred = new HashMap<>();
    private final Set<String> boosted = new HashSet<>();
    private final Map<String,Integer> amounts = new HashMap<>();
    private volatile int now;
    private boolean banking;
    private ActivityProfiles.Mode bankMode = ActivityProfiles.Mode.Standard;
    volatile Rule inspect;
    volatile String status = "Waiting for game data";
    volatile String missing = "";
    volatile boolean logging;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    synchronized void reset()
    {
        snoozed.clear(); lastUse.clear(); interval.clear(); events.clear(); recent.clear(); due.clear();
        banking = false;
        missing = "";
        status = "Waiting for game data";
    }

    synchronized void record(String text)
    {
        if (!logging) return;
        events.addFirst(LocalTime.now().format(CLOCK) + "  " + text);
        while (events.size() > 50) events.removeLast();
    }

    synchronized String history() { return String.join("\n",events); }
    synchronized int rank(Rule r) { return new ArrayList<>(recent).indexOf(r.id); }
    synchronized void used(Rule r)
    {
        recent.remove(r.id);
        recent.addFirst(r.id);
        while (recent.size() > 20) recent.removeLast();
    }

    void snooze(Rule r,Snooze choice)
    {
        if (choice == Snooze.Resume) snoozed.remove(r.id);
        else snoozed.put(r.id,choice.seconds > 0 ? now + ticks(choice.seconds) : choice.seconds);
    }

    static String family(Rule r)
    {
        if (r.type == Type.STOCK) return "";
        switch (r.title)
        {
            case "Divine ranging potion": case "Ranging potion": case "Bastion potion":
            case "Divine bastion potion": return "Ranged";
            case "Magic potion": case "Divine magic potion": case "Divine battlemage potion":
            case "Battlemage potion": return "Magic";
            case "Super combat potion": case "Divine super combat potion": case "Combat potion": return "Melee";
            default: return "";
        }
    }

    void begin(Tracker t,ActivityProfiles profiles)
    {
        now = t.tick;
        boolean left = banking && !t.banking;
        banking = t.banking;
        snoozed.entrySet().removeIf(e -> e.getValue() > 0 ? e.getValue() <= now :
            (e.getValue() == -1 && now-t.signals.combat > 25) || (e.getValue() == -2 && banking));
        preferred.clear(); boosted.clear();
        logging = profiles.data.history;
        if (!logging) synchronized (this) { events.clear(); }
        amounts.clear();
        amounts.putAll(t.bag.amounts);
        if (banking) { bankMode = profiles.active; lastUse.clear(); interval.clear(); missing = ""; }
        if (left || !missing.isEmpty())
        {
            List<String> absent = new ArrayList<>();
            for (String item : profiles.data.checklist.getOrDefault(bankMode,Collections.emptySet()))
                if (!t.bag.ids.containsKey(item)) absent.add(item);
            missing = String.join(", ",absent);
            if (left && !missing.isEmpty()) record("Missing: " + missing);
        }
        t.signals.uses.forEach((name,at) -> {
            Integer prior = lastUse.put(name,at);
            if (prior != null && at > prior) interval.put(name,at-prior);
        });
    }

    void consider(Rule r,Options o,Input in,ActivityProfiles.Data data,Preferences prefs)
    {
        String group = family(r);
        if (group.isEmpty() || !data.prioritise || !in.valid) return;
        if (data.hideActive && r.type == Type.TIMER && in.value > 0) boosted.add(group);
        if (snoozed.containsKey(r.id) || (data.quiet && o.priority < 4)) return;
        if (data.fallback && !in.present) return;
        Rule other = preferred.get(group);
        if (other == null || prefs.get(other).preference < o.preference) preferred.put(group,r);
    }

    String filter(Rule r,Options o,Input in,ActivityProfiles.Data data)
    {
        Integer until = snoozed.get(r.id);
        if (until != null)
            return "Snoozed " + (until > 0 ? Math.max(0,(int)Math.ceil((until-now)*0.6))+"s" :
                until == -1 ? "until combat ends" : until == -2 ? "until bank" : "until logout");
        if (data.quiet && o.priority < 4) return "Quiet mode (priority below 4)";
        Rule winner = preferred.get(family(r));
        if (winner != null && in.present)
        {
            if (boosted.contains(family(r)))
            {
                if (r.type != Type.TIMER || in.value <= 0) return "Equivalent Divine boost active";
            }
            else if (winner != r) return "Preferred: " + winner.title;
        }
        return "";
    }

    void inactive(Rule r)
    {
        if (due.remove(r.id)) record(RulePicker.name(r)+" ended");
    }

    void observe(Rule r,Options o,Input in,Alert a,Tracker t)
    {
        if (a != null && !a.passive)
        {
            if (due.add(r.id)) { record(RulePicker.name(r) + " due"); used(r); }
        }
        else if (due.remove(r.id)) record(RulePicker.name(r)+" ended");
        if (r != inspect) return;
        String line = a == null ? in.reason : (a.passive ? "Timer" : "Due") + (o.banner ? "" : " (row off)");
        if (in.seconds > 0) line += " / " + in.seconds+"s remaining";
        if (in.seconds > 0 && o.warn > 0 && in.seconds > o.warn) line += " / Warn in " + (in.seconds-o.warn) + "s";
        if (!in.detail.isEmpty()) line += " / " + in.detail;
        if (!r.item.isEmpty())
        {
            int count = amounts.getOrDefault(r.item,0);
            line += " / Carried: " + count;
            if (count > 0 && interval.containsKey(r.item))
                line += " / Last pace: ~" + Math.round(count*0.01*interval.get(r.item)) + " min supply";
            if (r.type == Type.CHARGES && in.detail.startsWith("Seen ") && t.signals.charges.containsKey(r.item))
                line += " / Checked " + Math.round((now - t.signals.chargeTick.getOrDefault(r.item,now))*0.6) + "s ago";
        }
        status = line;
    }
}
