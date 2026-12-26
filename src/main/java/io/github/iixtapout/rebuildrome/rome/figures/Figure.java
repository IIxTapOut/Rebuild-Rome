package io.github.iixtapout.rebuildrome.rome.figures;

import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;

/**
 * The people of Rome one knows by name (docs/systeme/roemer.md): who they are, whom they follow, where one meets them and what
 * pleases them. Their words stand in the language files under {@code rebuildrome.figure.<id>.*}.
 *
 * <p>{@link #votes}: senators who vote as he does; {@link #haunts}: buildings in the morning, at midday and in the evening;
 * {@link #likes}: a gift he is really pleased with, {@link #amount} of it.
 */
public enum Figure {
    /** A general who has everything but the highest office. */
    VARRO(Party.MILITARES, 16, Wardrobe.TOGA, 3, "minecraft:iron_sword", 1, "rome:forum/forum_romanum", "urbs:military/campus", "rome:campus/thermae_maximae"),
    /** Head of an old family; nothing may change. */
    RULLUS(Party.OPTIMATES, 18, Wardrobe.ELDER, 1, "minecraft:writable_book", 1, "rome:forum/basilica_aemilia", "rome:forum/aedes_saturni", "rome:palatin/horti_maecenatis"),
    /** Tribune of the people, loved in the Subura. */
    GALLUS(Party.POPULARES, 16, Wardrobe.TOGA, 7, "minecraft:bread", 24, "urbs:civic/macellum", "rome:forum/forum_romanum", "urbs:officina/caupona"),
    /** Lends money to half the senate. */
    CORVUS(Party.OPTIMATES, 10, Wardrobe.TOGA, 10, "minecraft:gold_ingot", 3, "urbs:civic/moneta", "rome:forum/basilica_julia", "rome:campus/thermae_maximae"),
    /** An old soldier who has nothing left to win and likes to give advice. */
    MESSALLA(Party.MILITARES, 10, Wardrobe.ELDER, 5, "minecraft:honey_bottle", 3, "rome:forum/capitolium", "rome:forum/aedes_castoris", "rome:campus/thermae_maximae"),
    /** Speaks for anybody, for a price. */
    NASO(Party.POPULARES, 8, Wardrobe.TOGA, 12, "minecraft:feather", 24, "rome:forum/basilica_julia", "rome:campus/basilica_nova", "urbs:officina/thermopolium"),
    /** A rich widow at whose table elections are decided. */
    LIVILLA(Party.OPTIMATES, 8, Wardrobe.WOMAN, 4, "minecraft:amethyst_shard", 12, "rome:campus/aedes_veneris_et_romae", "rome:campus/forum_traiani", "rome:palatin/horti_maecenatis"),
    /** Merchant with ships of her own. */
    AURELIA(null, 0, Wardrobe.WOMAN, 9, "minecraft:lapis_lazuli", 24, "rome:campus/forum_boarium", "urbs:civic/mercatus", "urbs:industry/horreum"),
    /** Master of the gladiators. */
    BROCCHUS(null, 0, Wardrobe.MAN, 6, "minecraft:cooked_beef", 16, "rome:ludi/ludus_magnus", "rome:ludi/colosseum", "urbs:officina/caupona"),
    /** Eldest of the Vestals. */
    CORNELIA(null, 0, Wardrobe.WOMAN, 0, "minecraft:candle", 6, "rome:forum/atrium_vestae", "rome:forum/capitolium", "rome:forum/atrium_vestae"),
    /** Greek master builder. */
    APOLLONIOS(null, 0, Wardrobe.MAN, 11, "minecraft:quartz", 24, "urbs:officina/architectus", "urbs:officina/marmorarius", "rome:campus/pantheum"),
    /** One eye, and a shield with a hundred and twenty holes: he may become the player's shield guard ({@link Oaths}). */
    SCAEVA(null, 0, Wardrobe.SOLDIER, 0, "minecraft:leather", 12, "rome:campus/thermae_maximae", "urbs:officina/caupona", "urbs:officina/caupona"),
    /** Never beaten, never wounded in the back: the player's swordsman, if he can win him over. */
    DENTATUS(null, 0, Wardrobe.SOLDIER, 1, "minecraft:wheat_seeds", 32, "urbs:military/campus", "rome:forum/aedes_castoris", "rome:campus/thermae_maximae"),
    /** Keeps the tavern where everybody talks. */
    SYRUS(null, 0, Wardrobe.MAN, 2, "minecraft:sweet_berries", 32, "urbs:officina/caupona", "urbs:officina/caupona", "urbs:officina/caupona");

    public final Party party;
    public final int votes, face, amount;
    public final Wardrobe wardrobe;
    public final String likes;
    final String[] haunts;

    Figure(Party party, int votes, Wardrobe wardrobe, int face, String likes, int amount, String... haunts) {
        this.party = party;
        this.votes = votes;
        this.wardrobe = wardrobe;
        this.face = face;
        this.likes = likes;
        this.amount = amount;
        this.haunts = haunts;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public String key(String what) { return "rebuildrome.figure." + id() + (what.isEmpty() ? "" : "." + what); }

    /** Who wants the same offices as the player and may become his rival. */
    public static final Figure[] AMBITIOUS = {VARRO, GALLUS, CORVUS};

    public static Figure of(String id) {
        for (Figure f : values()) if (f.id().equals(id)) return f;
        return null;
    }
}
