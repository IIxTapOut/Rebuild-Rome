package io.github.iixtapout.rebuildrome.rome.affairs;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;

import java.util.ArrayList;
import java.util.List;

/**
 * One way to deal with an affair: what it needs, what it costs and everything that comes of it. All of it is data, so that the
 * player reads exactly what will happen before he chooses.
 */
public final class Option {
    /** What a line of an option is about. */
    public enum Kind {
        // needs
        NEEDS_STANDING, NEEDS_REGARD, NEEDS_CITY,
        // costs
        COST, GOODS,
        // what comes of it
        STANDING, FAVOUR, REGARD, RIVAL, RIVAL_REGARD, MONEY, PRICES, RELATION, MEN, LENT, STEPS, GLORY, ESCAPED, RAID, CHEER, DEED, FOLLOW,
        // for the province the affair is about
        UNREST, LOYALTY, MILD, RECALL,
        // for him who marches on Rome, and for an emperor
        CROSS, LISTS, DAGGERS,
        // for the best man of his school of gladiators
        FREED, SOLD
    }

    /** @param what party, figure, item, deed or affair, depending on the kind; {@code by} the number, {@code more} days */
    public record Line(Kind kind, String what, int by, int more) {}

    public final String id;
    public final List<Line> lines = new ArrayList<>();
    /** For {@link Kind#DEED}: what comes of it when it is done in time, and when it is not. */
    public final List<Line> done = new ArrayList<>(), failed = new ArrayList<>();
    private List<Line> to = lines;

    private Option(String id) { this.id = id; }

    static Option of(String id) { return new Option(id); }

    private Option add(Kind k, String what, int by, int more) { to.add(new Line(k, what, by, more)); return this; }

    Option needs(int standing) { return add(Kind.NEEDS_STANDING, "", standing, 0); }
    Option needs(Figure f, int regard) { return add(Kind.NEEDS_REGARD, f.id(), regard, 0); }
    Option needsCity() { return add(Kind.NEEDS_CITY, "", 0, 0); }
    Option cost(int denarii) { return add(Kind.COST, "", denarii, 0); }
    Option goods(String item, int count) { return add(Kind.GOODS, "minecraft:" + item, count, 0); }
    Option standing(int by) { return add(Kind.STANDING, "", by, 0); }
    Option favour(Party p, int by) { return add(Kind.FAVOUR, p.name(), by, 0); }
    Option regard(Figure f, int by) { return add(Kind.REGARD, f.id(), by, 0); }
    /** The rival's strength. */
    Option rival(int by) { return add(Kind.RIVAL, "", by, 0); }
    /** What the rival thinks of the player. */
    Option rivalRegard(int by) { return add(Kind.RIVAL_REGARD, "", by, 0); }
    Option money(int denarii) { return add(Kind.MONEY, "", denarii, 0); }
    /** Prices of Rome's merchants for some days, in percent. */
    Option prices(int percent, int days) { return add(Kind.PRICES, "", percent, days); }
    /** With the realm the affair is about. */
    Option relation(int by) { return add(Kind.RELATION, "", by, 0); }
    Option men(int count) { return add(Kind.MEN, "", count, 0); }
    /** The rival does not stand in the next election. */
    Option steps() { return add(Kind.STEPS, "", 0, 0); }
    Option glory(int by) { return add(Kind.GLORY, "", by, 0); }
    /** Gladiators who have to be caught; what follows is for him who does it. */
    Option escaped(int men) { add(Kind.ESCAPED, "", men, 0); to = done; return this; }
    /** Legionaries for some days, as the senate lends them. */
    Option lent(int count) { return add(Kind.LENT, "", count, 0); }
    /** An attack on the player's city is on its way. */
    Option raid() { return add(Kind.RAID, "", 0, 0); }
    /** The citizens of his cities are glad for some days. */
    Option cheer(int days) { return add(Kind.CHEER, "", 0, days); }
    Option unrest(int by) { return add(Kind.UNREST, "", by, 0); }
    Option loyalty(int by) { return add(Kind.LOYALTY, "", by, 0); }
    /** The province pays only half of its taxes from now on. */
    Option mild() { return add(Kind.MILD, "", 0, 0); }
    /** Its governor comes home. */
    Option recall() { return add(Kind.RECALL, "", 0, 0); }
    /** War with Rome. */
    Option cross() { return add(Kind.CROSS, "", 0, 0); }
    /** Proscriptions: somebody will want revenge. */
    Option lists() { return add(Kind.LISTS, "", 0, 0); }
    /** Murderers come at night. */
    Option daggers(int men) { return add(Kind.DAGGERS, "", men, 0); }
    /** The best known gladiator of his school is set free, or goes to somebody else. */
    Option star(boolean free) { return add(free ? Kind.FREED : Kind.SOLD, "", 0, 0); }
    Option follow(String affair, int days) { return add(Kind.FOLLOW, affair, 0, days); }

    /** He promises a deed ({@link io.github.iixtapout.rebuildrome.skill.Deeds}) within some days; what follows belongs to success until {@link #orElse}. */
    Option promise(String deed, int days) { add(Kind.DEED, deed, 1, days); to = done; return this; }
    Option orElse() { to = failed; return this; }
}
