package io.github.iixtapout.rebuildrome.integration.recruits;

import io.github.iixtapout.rebuildrome.api.FactionAccess;

import java.util.Optional;

/**
 * Adapter Villager Recruits → {@link FactionAccess}. Only class-loaded when Recruits is present.
 *
 * M1 spike: Recruits exposes RecruitsFactionManager, RecruitsDiplomacyManager, RecruitsTreatyManager and
 * RecruitsClaimManager (com.talhanation.recruits.world). Verify that factions without a real player leader
 * work, then implement the methods below against those managers. Recruits is "All Rights Reserved":
 * use its classes as a dependency only, never copy code.
 */
public final class RecruitsIntegration implements FactionAccess {

    private RecruitsIntegration() {}

    public static FactionAccess create() {
        return new RecruitsIntegration();
    }

    @Override
    public Optional<String> createAiFaction(String name, String cultureId) {
        return Optional.empty(); // TODO(M1)
    }

    @Override
    public void setRelation(String factionA, String factionB, Relation relation) {
        // TODO(M1)
    }

    @Override
    public Relation getRelation(String factionA, String factionB) {
        return Relation.NEUTRAL; // TODO(M1)
    }
}
