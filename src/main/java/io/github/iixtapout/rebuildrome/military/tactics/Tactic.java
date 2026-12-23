package io.github.iixtapout.rebuildrome.military.tactics;

import java.util.Locale;
import java.util.Optional;

/**
 * Signature tactics (docs/systeme/taktiken.md). Which people knows which tactic is data: {@code tactics} in the culture
 * JSON. Numbers are blocks per tick (speed) and degrees per tick (turn). Pure.
 */
public enum Tactic {
    /** No formation: everybody fights on his own. */
    LOOSE(1, 0, 0),
    /** Locked shields, two ranks: strong in front, weak in the back. */
    SHIELDWALL(4, 0.115, 3.0),
    /** The tortoise: shields in front, at the sides and overhead. Nearly arrow-proof, slow, poor at fighting. */
    TESTUDO(6, 0.075, 2.0),
    /** Deep block of levelled spears: unbeatable from the front, helpless in flank and rear. */
    PHALANX(6, 0.095, 1.4),
    /** The wedge (cuneus), on foot or on horseback: made for attacking, breaks lines, open at the sides. */
    WEDGE(5, 0.17, 4.5);

    /** Fewest men the tactic works with. */
    public final int minMen;
    /** Marching speed of the whole block in blocks per tick. */
    public final double speed;
    /** How fast the block wheels, in degrees per tick. */
    public final double turn;

    Tactic(int minMen, double speed, double turn) {
        this.minMen = minMen;
        this.speed = speed;
        this.turn = turn;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Tactic> byId(String id) {
        for (Tactic t : values()) if (t.id().equals(id)) return Optional.of(t);
        return Optional.empty();
    }
}
