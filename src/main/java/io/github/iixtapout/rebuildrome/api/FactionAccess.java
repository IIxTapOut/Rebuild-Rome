package io.github.iixtapout.rebuildrome.api;

import java.util.Optional;

/**
 * Factions and diplomacy as seen by the core. Implemented by integration/recruits.
 * Every foreign settlement and every player empire is backed by one faction.
 */
public interface FactionAccess {

    enum Relation { ALLY, NEUTRAL, ENEMY }

    /** Creates an AI-led faction for a generated settlement. Returns its id, if supported. */
    Optional<String> createAiFaction(String name, String cultureId);

    void setRelation(String factionA, String factionB, Relation relation);

    Relation getRelation(String factionA, String factionB);

    FactionAccess NONE = new FactionAccess() {
        @Override public Optional<String> createAiFaction(String name, String cultureId) { return Optional.empty(); }
        @Override public void setRelation(String a, String b, Relation r) {}
        @Override public Relation getRelation(String a, String b) { return Relation.NEUTRAL; }
    };
}
