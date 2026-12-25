package io.github.iixtapout.rebuildrome.rome.affairs;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;

import java.util.List;

import static io.github.iixtapout.rebuildrome.rome.affairs.Option.of;
import static io.github.iixtapout.rebuildrome.rome.figures.Figure.*;
import static io.github.iixtapout.rebuildrome.senate.SenateRules.Party.*;

/**
 * What happens in Rome and asks for the player's decision (docs/systeme/ereignisse.md). Each has several ways out, the last one is
 * what happens if he does nothing. Texts: {@code rebuildrome.affair.<id>.title/text}, {@code .<option>} and {@code .<option>.done}.
 */
public enum Affair {
    /** The ship with the grain is lost. */
    GRAIN(GALLUS,
            of("wheat").goods("wheat", 64).favour(POPULARES, 12).regard(GALLUS, 10).standing(4),
            of("ship").cost(45).favour(POPULARES, 6).regard(AURELIA, 10).standing(2),
            of("granary").needs(35).favour(POPULARES, 8).favour(OPTIMATES, -8).regard(RULLUS, -8).regard(GALLUS, 6),
            of("nothing").favour(POPULARES, -8).prices(25, 4).follow("RIOT", 2)),
    /** Fire in the Subura. */
    FIRE(APOLLONIOS,
            of("pay").cost(60).favour(POPULARES, 10).regard(GALLUS, 8).standing(3),
            of("timber").goods("oak_log", 48).goods("bricks", 32).favour(POPULARES, 8).regard(APOLLONIOS, 10).standing(3),
            of("buy").money(70).favour(POPULARES, -14).regard(CORVUS, 10).regard(GALLUS, -15),
            of("nothing").favour(POPULARES, -5)),
    /** The rival takes the player to court. */
    ACCUSED(null,
            of("speak").needs(40).standing(3).rival(-10).rivalRegard(-8),
            of("advocate").cost(40).regard(NASO, 6).rival(-5).standing(1),
            of("silence").cost(65).rival(8),
            of("nothing").standing(-8).favour(OPTIMATES, -6).rival(6)),
    /** Envoys of another people. */
    ENVOY(RULLUS,
            of("gifts").cost(30).relation(20).favour(OPTIMATES, 5).regard(RULLUS, 4),
            of("tribute").money(60).relation(-18).favour(MILITARES, 5).regard(VARRO, 4),
            of("nothing").relation(-8).favour(MILITARES, 2)),
    /** An unfriendly people gathers men. */
    BORDER(MESSALLA,
            of("men").needs(25).lent(8).favour(MILITARES, 4).regard(MESSALLA, 5),
            of("gold").cost(50).relation(12).favour(MILITARES, -5),
            of("nothing").raid()),
    /** Gladiators have broken out. */
    ESCAPE(BROCCHUS,
            of("hunt").escaped(4).regard(BROCCHUS, 10).favour(MILITARES, 5).money(40),
            of("pay").cost(35).regard(BROCCHUS, 8),
            of("free").favour(POPULARES, 10).regard(BROCCHUS, -20).men(2),
            of("nothing").regard(BROCCHUS, -5).favour(OPTIMATES, -5)),
    /** Old soldiers want what they were promised. */
    VETERANS(VARRO,
            of("land").needsCity().cost(20).men(3).favour(MILITARES, 10).regard(MESSALLA, 6),
            of("coin").cost(55).favour(MILITARES, 8).standing(2),
            of("nothing").favour(MILITARES, -12)),
    /** The fire of Vesta has gone out. */
    OMEN(CORNELIA,
            of("candles").goods("candle", 8).goods("honey_bottle", 2).regard(CORNELIA, 15).favour(OPTIMATES, 6).standing(2),
            of("coin").cost(40).regard(CORNELIA, 10).favour(OPTIMATES, 5),
            of("nothing").regard(CORNELIA, -15).favour(OPTIMATES, -8)),
    /** A crack in the water main. */
    AQUEDUCT(APOLLONIOS,
            of("stone").goods("stone_bricks", 64).regard(APOLLONIOS, 10).favour(POPULARES, 6).standing(4),
            of("coin").cost(55).regard(APOLLONIOS, 8).standing(4),
            of("blame").needs(30).rival(-8).rivalRegard(-12).favour(OPTIMATES, -2),
            of("nothing").favour(POPULARES, -7)),
    /** Everybody wants to know where he stands. */
    BANQUET(LIVILLA,
            of("optimates").favour(OPTIMATES, 14).favour(POPULARES, -6).regard(RULLUS, 6),
            of("populares").favour(POPULARES, 14).favour(OPTIMATES, -6).regard(GALLUS, 6),
            of("militares").favour(MILITARES, 14).favour(OPTIMATES, -3).favour(POPULARES, -3).regard(VARRO, 6),
            of("nothing").regard(LIVILLA, -6).standing(1)),
    /** The rival offers a truce. */
    TRUCE(null,
            of("accept").steps().rivalRegard(18).rival(8),
            of("publish").rival(-14).rivalRegard(-25).favour(POPULARES, 5),
            of("nothing").rivalRegard(-4)),
    /** Robbers on the roads. */
    ROBBERS(AURELIA,
            of("camp").promise("camps", 6).standing(5).regard(AURELIA, 14).money(55).favour(MILITARES, 4).orElse().standing(-4).regard(AURELIA, -8),
            of("escort").cost(35).regard(AURELIA, 7),
            of("nothing").regard(AURELIA, -5).prices(15, 4)),
    /** The people have had enough. */
    RIOT(GALLUS,
            of("speak").needs(GALLUS, 10).favour(POPULARES, 10).standing(3).regard(GALLUS, 6),
            of("bread").goods("bread", 48).favour(POPULARES, 14).standing(2),
            of("soldiers").favour(MILITARES, 6).favour(POPULARES, -16).regard(GALLUS, -14).regard(VARRO, 5),
            of("nothing").standing(-5).prices(20, 3)),
    /** An old man without children has left him everything. */
    LEGACY(NASO,
            of("keep").money(90).favour(POPULARES, -3),
            of("temple").favour(OPTIMATES, 8).regard(CORNELIA, 12).standing(2),
            of("poor").favour(POPULARES, 12).regard(GALLUS, 8).cheer(2),
            of("nothing").money(30)),
    /** A province is close to a revolt. */
    UPRISING(MESSALLA,
            of("go").promise("pacify", 3).unrest(-40).loyalty(4).standing(3).favour(MILITARES, 4).orElse().unrest(10).standing(-2),
            of("bread").cost(40).unrest(-22).favour(POPULARES, 3),
            of("remit").mild().unrest(-18).favour(OPTIMATES, -4),
            of("force").unrest(-32).loyalty(-12).favour(MILITARES, 5).favour(POPULARES, -6),
            of("nothing").unrest(6)),
    /** The governor has filled his own pockets. */
    EXTORTION(NASO,
            of("recall").recall().unrest(-14).loyalty(8).favour(OPTIMATES, -5).regard(CORVUS, -15).standing(3),
            of("repay").cost(50).unrest(-16).loyalty(6).favour(POPULARES, 4),
            of("share").needs(30).money(75).unrest(12).loyalty(-8).favour(POPULARES, -8).regard(CORVUS, 8),
            of("nothing").unrest(8).favour(POPULARES, -4)),
    /** Envoys of a province that is content. */
    DELEGATION(RULLUS,
            of("rights").cost(35).loyalty(14).favour(POPULARES, 5).favour(OPTIMATES, -4),
            of("gifts").money(60).loyalty(-2),
            of("sons").men(2).loyalty(5).favour(MILITARES, 4),
            of("nothing").unrest(4)),
    /** The senate wants the consul to dismiss his army. */
    ULTIMATUM(RULLUS,
            of("obey").standing(5).favour(OPTIMATES, 10).favour(MILITARES, -14),
            of("wait").needs(60).favour(OPTIMATES, -4).favour(MILITARES, 2),
            of("refuse").cross(),
            of("nothing").standing(-5).favour(OPTIMATES, -9)),
    /** Rome has fallen. What becomes of those who fought against him? */
    VICTORY(MESSALLA,
            of("mercy").favour(OPTIMATES, 14).favour(POPULARES, 8).regard(RULLUS, 15).regard(NASO, 10).rivalRegard(20),
            of("lists").money(260).favour(OPTIMATES, -28).favour(POPULARES, -8).regard(RULLUS, -25).regard(LIVILLA, -15).lists(),
            of("feast").cost(80).favour(POPULARES, 18).favour(MILITARES, 6),
            of("nothing").favour(OPTIMATES, 3)),
    /** Somebody has seen men with daggers. */
    CONSPIRACY(LIVILLA,
            of("guards").cost(60).favour(MILITARES, 4).favour(OPTIMATES, -3),
            of("talk").needs(NASO, 15).favour(OPTIMATES, 10).regard(NASO, 4),
            of("arrest").favour(OPTIMATES, -14).favour(POPULARES, -4).favour(MILITARES, 3),
            of("nothing").daggers(4)),
    /** The people want to see a gladiator of the player's free. */
    STAR(BROCCHUS,
            of("free").star(true).standing(4).regard(BROCCHUS, 4),
            of("sell").money(150).star(false).favour(POPULARES, -9).regard(CORVUS, 8),
            of("feast").cost(45).favour(POPULARES, 5),
            of("nothing").favour(POPULARES, -6));

    /** Who brings the news; null = it comes from the rival. */
    public final Figure from;
    public final List<Option> options;

    Affair(Figure from, Option... options) {
        this.from = from;
        this.options = List.of(options);
    }

    public String key(String what) { return "rebuildrome.affair." + name().toLowerCase(java.util.Locale.ROOT) + "." + what; }

    /** What happens if he does nothing. */
    public Option last() { return options.getLast(); }

    public Option option(String id) { return options.stream().filter(o -> o.id.equals(id)).findFirst().orElse(null); }

    /** Only comes after another one. */
    public boolean later() { return this == RIOT || provincial() || civil(); }

    /** Belongs to the civil war and to what comes after it. */
    public boolean civil() { return this == ULTIMATUM || this == VICTORY || this == CONSPIRACY; }

    /** About a province of the player's; comes when things there are so far. */
    public boolean provincial() { return this == UPRISING || this == EXTORTION || this == DELEGATION; }

    /** Between the player and his rival. */
    public boolean rivalry() { return from == null; }
}
