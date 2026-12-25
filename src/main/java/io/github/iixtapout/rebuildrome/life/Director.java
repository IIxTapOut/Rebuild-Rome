package io.github.iixtapout.rebuildrome.life;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Whoever moves townspeople: the {@link Crowd} of a town, or a scene in one of its buildings (rome/stage/Troupe). */
public interface Director {
    boolean has(Townsman t);

    /** One tick of one person. */
    void drive(Townsman t);

    /** A player speaks to him. */
    void addressed(Townsman t, ServerPlayer p);

    /** Somebody has raised a hand against him. */
    default void scare(ServerLevel level, Townsman who) {}
}
