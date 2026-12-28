package com.smartreminders;

import java.util.HashMap;
import java.util.Map;
import static com.smartreminders.Rule.*;

final class Engine
{
    static final int UNKNOWN = Integer.MIN_VALUE;
    private final Map<String, State> history = new HashMap<>();

    static final class State
    {
        boolean armed, active, dismissed, passiveDismissed;
        int start, sent, phase;
        long startedAt;
    }

    static final class Input
    {
        int value = UNKNOWN, seconds = -1, icon;
        boolean present, valid = true, allowed = true, evidence, usedLast;
        String detail = "", reason = "", restriction = "Activity does not match";
    }

    enum Cue { NORMAL, POTION, LOW_AMMO, EMPTY, EXPIRED }

    static final class Alert
    {
        final Rule rule;
        final Options options;
        final String text, detail;
        final int icon, start;
        final boolean notify, passive;
        final Cue cue;
        final long startedAt;
        Alert(Rule r, Options o, String text, String detail, int icon, int start, boolean notify)
        {
            this(r, o, text, detail, icon, start, notify, false);
        }
        Alert(Rule r, Options o, String text, String detail, int icon, int start, boolean notify, boolean passive)
        {
            this(r, o, text, detail, icon, start, notify, passive, Cue.NORMAL, 0);
        }
        Alert(Rule r, Options o, String text, String detail, int icon, int start, boolean notify,
            boolean passive, Cue cue, long startedAt)
        {
            this.cue = cue;
            this.startedAt = startedAt;
            this.passive = passive;
            this.rule = r;
            this.options = o;
            this.text = text;
            this.detail = detail;
            this.icon = icon;
            this.start = start;
            this.notify = notify;
        }
    }

    void dismiss(Alert alert)
    {
        State state = history.get(alert.rule.id);
        if (state == null) return;
        if (alert.passive) state.passiveDismissed = true;
        else if (state.active && state.start == alert.start) state.dismissed = true;
    }

    void reset() { history.clear(); }
    void forget(Rule r) { history.remove(r.id); }
    static int ticks(int seconds) { return (seconds * 5 + 2) / 3; }

    Alert update(Rule r, Options o, Input in, int tick)
    {
        in.reason = !o.enabled ? "Disabled" : "Outside area, spellbook or effect context";
        if (!o.enabled || !in.valid)
        {
            forget(r);
            return null;
        }
        State s = history.computeIfAbsent(r.id, k -> new State());
        boolean timer = r.type == Type.TIMER;
        boolean last = timer && o.lastDose && in.usedLast && !in.present;
        in.reason = "Item not carried";
        if (o.inventory && !in.present && !last)
        {
            forget(r);
            return null;
        }
        in.reason = "Waiting for a reading";
        if (in.value == UNKNOWN) { s.active = false; return null; }
        if (in.evidence || (timer && in.value > 0) || (r.type == Type.STOCK && in.value > 0))
            s.armed = true;
        boolean early = timer && in.value > 0 && o.warn > 0 && in.seconds > 0 && in.seconds <= o.warn;
        boolean due;
        switch (r.type)
        {
            case TIMER: due = early || in.value == 0; break;
            case EVENT: due = in.value > 0; break;
            case HIGH: due = in.value >= o.limit; break;
            default: due = in.value <= (o.percentage ? Math.min(100, o.limit) : o.limit);
        }
        if (!due && timer && o.showActive && in.allowed && in.seconds > 0 && !last)
        {
            s.active = false;
            if (s.passiveDismissed) { in.reason = "Timer dismissed"; return null; }
            String value = in.seconds / 60 + ":" + (in.seconds % 60 < 10 ? "0" : "") + in.seconds % 60;
            return new Alert(r, o, o.message.isEmpty() ? r.title : o.message, value,
                in.icon > 0 ? in.icon : r.icon, tick, false, true);
        }
        if (due) s.passiveDismissed = false;
        in.reason = !in.allowed ? in.restriction : !due ? (timer ? "Effect active" : "Threshold not reached") : "Waiting for first use";
        if (!due || (o.previous && !s.armed))
        {
            s.active = false;
            return null;
        }
        if (!in.allowed) return null;
        int phase = early ? 1 : r.title.equals("Cannon empty") && in.value == 2 ? 3 : 2;
        boolean first = !s.active || s.phase != phase;
        if (first)
        {
            s.active = true;
            s.phase = phase;
            s.start = tick;
            s.startedAt = System.nanoTime();
            s.dismissed = false;
        }
        if (s.dismissed) { in.reason = "Dismissed this time"; return null; }
        int lifetime = last ? 6 : o.duration;
        in.reason = "Display time elapsed";
        if (lifetime > 0 && tick - s.start >= ticks(lifetime)) return null;
        boolean send = first || (!last && o.repeat > 0 && tick - s.sent >= ticks(o.repeat));
        if (send) s.sent = tick;
        String text = o.message.isEmpty() ? r.title : o.message;
        String detail = in.detail;
        if (r.title.equals("Cannon low")) detail = in.value + " left";
        else if (r.title.equals("Cannon empty"))
        {
            if (in.value == 2 && o.message.isEmpty()) text = "Cannon critical";
        }
        else if (early)
            detail = o.countdown ? in.seconds + "s" : "Soon";
        else if (timer)
        {
            detail = last ? "Last dose" : r.ready ? "Ready" : !s.armed ? "Not active" :
                in.present && PotionParty.potion(r) ? "Pot now" : "Expired";
            if (s.armed && r.timed() && o.countdown && o.warn > 0 && tick == s.start)
                detail = "0s - " + detail;
        }
        else if (r.type == Type.BOOST && (o.limit == 0 || (o.percentage && in.value == 0)) && !r.item.isEmpty())
            detail = "Not boosted";
        else if (detail.isEmpty() && r.type != Type.EVENT)
            detail = Integer.toString(in.value);
        Cue cue = Cue.NORMAL;
        if (r.cannonAmmo())
            cue = r.title.equals("Cannon empty") && in.value == 1 ? Cue.EMPTY : Cue.LOW_AMMO;
        else if (early && PotionParty.potion(r)) cue = Cue.POTION;
        else if (timer && !early && s.armed && !r.ready && r.timed()) cue = Cue.EXPIRED;
        return new Alert(r, o, text, detail, in.icon > 0 ? in.icon : r.icon, s.start, send, false, cue, s.startedAt);
    }
}
