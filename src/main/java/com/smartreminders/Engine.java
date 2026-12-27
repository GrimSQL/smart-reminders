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
        boolean armed, active;
        int start, sent, phase;
    }

    static final class Input
    {
        int value = UNKNOWN, seconds = -1, icon;
        boolean present, valid = true, allowed = true, evidence, usedLast;
        String detail = "";
    }

    static final class Alert
    {
        final Rule rule;
        final Options options;
        final String text, detail;
        final int icon, start;
        final boolean notify, passive;
        Alert(Rule r, Options o, String text, String detail, int icon, int start, boolean notify)
        {
            this(r, o, text, detail, icon, start, notify, false);
        }
        Alert(Rule r, Options o, String text, String detail, int icon, int start, boolean notify, boolean passive)
        {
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

    void reset() { history.clear(); }
    void forget(Rule r) { history.remove(r.id); }
    static int ticks(int seconds) { return (seconds * 5 + 2) / 3; }

    Alert update(Rule r, Options o, Input in, int tick)
    {
        if (!o.enabled || !in.valid)
        {
            forget(r);
            return null;
        }
        State s = history.computeIfAbsent(r.id, k -> new State());
        boolean timer = r.type == Type.TIMER;
        boolean last = timer && o.lastDose && in.usedLast && !in.present;
        if (o.inventory && !in.present && !last)
        {
            forget(r);
            return null;
        }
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
            String value = in.seconds / 60 + ":" + (in.seconds % 60 < 10 ? "0" : "") + in.seconds % 60;
            return new Alert(r, o, o.message.isEmpty() ? r.title : o.message, value,
                in.icon > 0 ? in.icon : r.icon, tick, false, true);
        }
        if (!due || (o.previous && !s.armed))
        {
            s.active = false;
            return null;
        }
        if (!in.allowed) return null;
        int phase = early ? 1 : 2;
        boolean first = !s.active || s.phase != phase;
        if (first)
        {
            s.active = true;
            s.phase = phase;
            s.start = tick;
        }
        int lifetime = last ? 6 : o.duration;
        if (lifetime > 0 && tick - s.start >= ticks(lifetime)) return null;
        boolean send = first || (!last && o.repeat > 0 && tick - s.sent >= ticks(o.repeat));
        if (send) s.sent = tick;
        String text = o.message.isEmpty() ? r.title : o.message;
        String detail = in.detail;
        if (timer)
            detail = early ? (o.countdown ? in.seconds + "s" : "Soon") :
                last ? "Last dose" : r.ready ? "Ready" : s.armed ? "Expired" : "Not active";
        else if (r.type == Type.BOOST && o.limit == 0 && !r.item.isEmpty())
            detail = "Not boosted";
        else if (detail.isEmpty() && r.type != Type.EVENT)
            detail = Integer.toString(in.value);
        return new Alert(r, o, text, detail, in.icon > 0 ? in.icon : r.icon, s.start, send);
    }
}
