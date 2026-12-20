package io.github.iixtapout.rebuildrome.api;

import net.minecraft.world.entity.Entity;

import java.util.Optional;

/**
 * Factions and diplomacy as seen by the core. Implemented by integration/recruits.
 * Every foreign settlement and the player's empire are backed by one faction.
 */
public interface FactionAccess {

    enum Relation { ALLY, NEUTRAL, ENEMY }

    /** Creates (or returns the existing) AI-led faction for a generated settlement. */
    Optional<String> createAiFaction(String name, String cultureId);

    boolean factionExists(String factionId);

    /** Sets the relation in both directions. */
    void setRelation(String factionA, String factionB, Relation relation);

    Relation getRelation(String factionA, String factionB);

    /** Puts an entity (soldier, citizen) into a faction. */
    void assignToFaction(Entity entity, String factionId);

    /** The player's own faction: their existing Recruits faction, or a new "imperium" led by them. */
    default Optional<String> ensurePlayerFaction(net.minecraft.server.level.ServerPlayer player) { return Optional.empty(); }

    FactionAccess NONE = new FactionAccess() {
        @Override public Optional<String> createAiFaction(String name, String cultureId) { return Optional.empty(); }
        @Override public boolean factionExists(String factionId) { return false; }
        @Override public void setRelation(String a, String b, Relation r) {}
        @Override public Relation getRelation(String a, String b) { return Relation.NEUTRAL; }
        @Override public void assignToFaction(Entity entity, String factionId) {}
    };
}
