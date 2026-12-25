package io.github.iixtapout.rebuildrome.rome.figures;

import io.github.iixtapout.rebuildrome.senate.SenateRules;

/** What the people of Rome think of somebody and what follows from it: pure sums (docs/systeme/roemer.md). */
public final class FigureRules {
    private FigureRules() {}

    /** Regard runs from −100 to 100; from here on somebody is a friend, or an enemy. */
    public static final int FRIEND = 40, ENEMY = -35;

    public static int regard(int r) { return Math.clamp(r, -100, 100); }

    /** 0 an enemy, 1 cool, 2 polite, 3 a friend. */
    public static int mood(int regard) { return regard <= ENEMY ? 0 : regard < 0 ? 1 : regard < FRIEND ? 2 : 3; }

    /** Gifts please less and less the better one knows each other, and hardly at all a man who hates one. */
    public static int gift(int regard, boolean liked, int denarii) {
        double by = liked ? 9 : 3 + Math.min(6, Math.sqrt(Math.max(0, denarii)) * 0.7);
        if (regard > 20) by *= 1 - (regard - 20) / 130.0;
        if (regard < ENEMY) by *= 0.6;
        return (int) Math.max(1, Math.round(by));
    }

    /** Days between two gifts, two talks that count, two dinners, two favours asked for. */
    public static final int GIFT_DAYS = 2, TALK_DAYS = 1, DINNER_DAYS = 4, FAVOUR_DAYS = 3;
    public static final int TALK = 2, DINNER = 14;

    /** Votes somebody with so many followers brings, or takes away. */
    public static int votes(int followers, int regard) { return (int) Math.round(followers * Math.clamp(regard / 60.0, -1, 1) * 0.7); }

    /** What a deed the senate remembers means to somebody of a party; a rival is not pleased by glory that is not his. */
    public static int deed(int worth, boolean rival) { return rival ? -Math.max(1, Math.abs(worth) / 3) : (int) Math.round(worth * 0.5); }

    // ------------------------------------------------------------------ the rival

    /** Votes he takes from a man who stands for the same office. {@code power} 0–100, {@code hard} from the settings (0 = he does not stand). */
    public static int against(int office, int power, double hard) { return (int) Math.round((10 + 5 * office + power / 5.0) * hard); }

    /** How far he gets by himself: he keeps up with the player, but never overtakes him by more than one office. */
    public static int climbs(int his, int hers, int day, int since) { return his < Math.min(SenateRules.Office.CONSUL.ordinal(), hers + 1) && day - since >= 10 + 4 * his ? his + 1 : his; }

    public static int power(int p) { return Math.clamp(p, 0, 100); }
}
