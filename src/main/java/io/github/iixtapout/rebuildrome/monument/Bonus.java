package io.github.iixtapout.rebuildrome.monument;

/** What a finished prestige building gives its colony. Percent bonuses are capped so they cannot stack absurdly. */
public enum Bonus {
    /** + soldiers allowed in the legion. */
    ARMY_LIMIT("army_limit", 30),
    /** − percent denarii when recruiting. */
    RECRUIT_DISCOUNT("recruit_discount", 50),
    /** − percent on merchant prices (and + when selling to them). */
    TRADE_BONUS("trade_bonus", 30),
    /** − percent food per ration handed out by the Annona. */
    RATION_SAVING("ration_saving", 60),
    /** + reputation per in-game day with every realm. */
    REPUTATION("reputation", 5),
    /** Gold ingots the mint works up per day (see MintRules). */
    MINT("mint", 16),
    /** Prestige points (shown on the board; grow with the city's splendour). */
    PRESTIGE("prestige", Integer.MAX_VALUE);

    private final String key;
    private final int cap;

    Bonus(String key, int cap) {
        this.key = key;
        this.cap = cap;
    }

    public String key() { return key; }

    public int cap() { return cap; }

    public static Bonus byKey(String key) {
        for (Bonus b : values()) if (b.key.equals(key)) return b;
        return null;
    }
}
