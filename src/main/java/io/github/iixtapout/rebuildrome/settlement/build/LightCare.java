package io.github.iixtapout.rebuildrome.settlement.build;

import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Black patches in new places: a client that gets a chunk shortly after something was built there can be left with half-finished
 * light, and the game tells it nothing more (light changes only go to players at the edge of the view). For ten minutes after a
 * place was built, everybody who comes to see one of its chunks gets the light once more, three seconds later.
 */
public final class LightCare {
    private LightCare() {}

    private static final int REMEMBER = 20 * 60 * 10, LATER = 60, PER_TICK = 16;

    private record Area(ServerLevel level, int x0, int z0, int x1, int z1, long until) {}
    private record Letter(ServerLevel level, UUID player, ChunkPos chunk, long due) {}

    private static final List<Area> AREAS = new ArrayList<>();
    private static final ArrayDeque<Letter> LETTERS = new ArrayDeque<>();

    /** Chunk coordinates, both corners included. */
    static void built(ServerLevel level, int x0, int z0, int x1, int z1) {
        long now = level.getGameTime();
        AREAS.removeIf(a -> a.level == level && now > a.until);
        AREAS.add(new Area(level, x0, z0, x1, z1, now + REMEMBER));
    }

    public static void onSent(ChunkWatchEvent.Sent event) {
        if (AREAS.isEmpty()) return;
        ServerLevel level = event.getLevel();
        ChunkPos c = event.getPos();
        long now = level.getGameTime();
        for (Area a : AREAS)
            if (a.level == level && now <= a.until && c.x >= a.x0 && c.x <= a.x1 && c.z >= a.z0 && c.z <= a.z1) {
                LETTERS.add(new Letter(level, event.getPlayer().getUUID(), c, now + LATER));
                return;
            }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (int n = 0; n < PER_TICK && !LETTERS.isEmpty() && LETTERS.peek().due <= LETTERS.peek().level.getGameTime(); n++) {
            Letter l = LETTERS.poll();
            if (l.level.getPlayerByUUID(l.player) instanceof ServerPlayer p) send(l.level, l.chunk, List.of(p));
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        AREAS.clear();
        LETTERS.clear();
    }

    /** To those of the players who have the chunk. */
    static void send(ServerLevel level, ChunkPos chunk, List<ServerPlayer> players) {
        List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(chunk, false).stream().filter(players::contains).toList();
        if (watching.isEmpty()) return;
        var packet = new ClientboundLightUpdatePacket(chunk, level.getLightEngine(), null, null);
        watching.forEach(p -> p.connection.send(packet));
    }
}
