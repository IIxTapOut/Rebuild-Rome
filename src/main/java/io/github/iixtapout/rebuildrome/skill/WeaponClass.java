package io.github.iixtapout.rebuildrome.skill;

/** Kinds of weapons the player grows better with by using them. Goes by the item's name, so it knows the weapons of every mod. Pure. */
public enum WeaponClass {
    SWORD, SPEAR, AXE, BOW;

    private static final String[] SPEARS = {"spear", "pilum", "javelin", "doru", "sarissa", "pike", "lance", "halberd", "trident", "hasta", "partisan", "ranseur",
            "glaive", "guisarme", "verutum", "spiess", "pitchfork"};
    private static final String[] AXES = {"axe", "mace", "hammer", "club", "falx", "rhomphaia", "sagaris", "morgenstern", "morning_star", "flail", "labrys"};
    private static final String[] SWORDS = {"sword", "gladius", "spatha", "falcata", "kopis", "xiphos", "sica", "blade", "dagger", "pugio", "stiletto", "estoc",
            "claymore", "zweihander", "flamberge", "katzbalger", "seax", "machaira", "makhaira", "stylet"};

    public String deed() { return "practice_" + name().toLowerCase(java.util.Locale.ROOT); }

    public String effect() { return "mastery_" + name().toLowerCase(java.util.Locale.ROOT); }

    /** @param path registry path of the item ("iron_gladius"); null if it is no weapon */
    public static WeaponClass of(String path) {
        if (path.contains("pickaxe") || path.contains("hoe") || path.contains("shovel")) return null;
        for (String s : SPEARS) if (path.contains(s)) return s.equals("pike") && path.contains("spike") ? null : SPEAR;
        for (String s : AXES) if (path.contains(s)) return AXE;
        for (String s : SWORDS) if (path.contains(s)) return SWORD;
        return path.endsWith("bow") ? BOW : null;
    }
}
