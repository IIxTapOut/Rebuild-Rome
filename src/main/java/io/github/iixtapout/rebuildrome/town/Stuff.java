package io.github.iixtapout.rebuildrome.town;

/** What a town is built of. Every good in the storehouse counts as so and so many pieces of one of them ({@link Materials}). */
public enum Stuff {
    WOOD, STONE, BRICK, MARBLE;

    public String key() { return "rebuildrome.town.stuff." + name().toLowerCase(java.util.Locale.ROOT); }
}
