package io.github.iixtapout.rebuildrome.rome.life;

/** The week of Rome (docs/systeme/rom-lebt.md): eight days as in antiquity, each with something to go to. Pure, unit-tested. */
public final class Calendar {
    private Calendar() {}

    public static final int DAY = 24000;

    /** What goes on, between which hours of the day (ticks, 0 = 6 a.m.). */
    public enum Event {
        /** Merchants of all peoples on the cattle market. */
        MARKET(400, 11600),
        /** The senate meets in the Curia. */
        SENATE(1600, 5600),
        /** Fights in the Colosseum. */
        GAMES(6600, 11400),
        /** A sacrifice and a speech from the Rostra. */
        FORUM(2000, 5200),
        /** Chariot races in the Circus Maximus. */
        RACES(2400, 11600);

        public final int from, to;

        Event(int from, int to) { this.from = from; this.to = to; }

        public String key() { return "rebuildrome.rome.day." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** The eight days, beginning with the day a world begins. */
    private static final Event[] WEEK = {Event.MARKET, Event.SENATE, Event.GAMES, Event.FORUM, Event.RACES, Event.SENATE, Event.GAMES, Event.RACES};

    public static final int DAYS = WEEK.length;

    public static Event of(long day) { return WEEK[(int) Math.floorMod(day, (long) DAYS)]; }

    /** Is it on at this time of the world, on a day that is its own? */
    public static boolean open(Event e, long time) {
        long t = Math.floorMod(time, (long) DAY);
        return t >= e.from && t < e.to;
    }

    /** Ticks until it next begins by the calendar, 0 while it is on. */
    public static long until(Event e, long time) {
        long day = Math.floorDiv(time, (long) DAY), t = Math.floorMod(time, (long) DAY);
        for (int k = 0; k <= DAYS; k++) {
            if (of(day + k) != e) continue;
            if (k == 0 && t >= e.to) continue;
            return Math.max(0, k * (long) DAY + e.from - t);
        }
        return Long.MAX_VALUE;
    }

    /** Hour of the day as people say it: "8:30". */
    public static String clock(int ticks) {
        int m = (int) (((ticks + 6000L) * 60 / 1000) % 1440);
        return m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60;
    }
}
