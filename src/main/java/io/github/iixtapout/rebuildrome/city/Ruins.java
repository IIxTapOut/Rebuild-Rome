package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/**
 * What the world generator has left on the site of a city: broken portals, deserted camps and houses. They are open
 * ground for the planner and taken down with the ring they lie in, so that no half of one is left between the houses.
 * Villages and the great buildings of the tag {@code city_stays} stay, and so does a ruin somebody keeps things in.
 */
final class Ruins {
    static final TagKey<Structure> STAYS = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "city_stays"));
    static final int NONE = Integer.MIN_VALUE;

    private Ruins() {}

    /** Highest block of a ruin above every column of the area, {@link #NONE} where there is none. All chunks must be loaded. */
    static int[] tops(ServerLevel level, int x0, int z0, int w, int d) {
        int[] top = new int[w * d];
        Arrays.fill(top, NONE);
        var names = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        HashSet<StructureStart> seen = new HashSet<>();
        List<String> found = new ArrayList<>();
        for (int cz = z0 >> 4; cz <= (z0 + d - 1) >> 4; cz++)
            for (int cx = x0 >> 4; cx <= (x0 + w - 1) >> 4; cx++)
                for (StructureStart s : level.structureManager().startsForStructure(new ChunkPos(cx, cz), k -> !names.wrapAsHolder(k).is(STAYS))) {
                    if (!s.isValid() || !seen.add(s) || kept(level, s)) continue;
                    boolean here = false;
                    for (StructurePiece p : s.getPieces()) {
                        BoundingBox b = p.getBoundingBox();
                        for (int z = Math.max(0, b.minZ() - z0); z <= Math.min(d - 1, b.maxZ() - z0); z++)
                            for (int x = Math.max(0, b.minX() - x0); x <= Math.min(w - 1, b.maxX() - x0); x++) {
                                top[z * w + x] = Math.max(top[z * w + x], b.maxY() + 1);
                                here = true;
                            }
                    }
                    if (here) found.add(names.getKey(s.getStructure()) + " at " + s.getBoundingBox().getCenter().toShortString());
                }
        if (!found.isEmpty()) RebuildRome.LOGGER.info("Old ruins on the site of the city: {}", found);
        return top;
    }

    /** Somebody has put things into a chest there. Chests the generator has filled do not count, nobody has opened them. */
    private static boolean kept(ServerLevel level, StructureStart s) {
        for (StructurePiece p : s.getPieces()) {
            BoundingBox b = p.getBoundingBox();
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++)
                for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
                    var chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) continue;
                    for (var e : chunk.getBlockEntities().entrySet()) {
                        if (!b.isInside(e.getKey()) || !(e.getValue() instanceof Container c)) continue;
                        if (c instanceof RandomizableContainer r && r.getLootTable() != null || c.isEmpty()) continue;
                        if (BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(e.getValue().getType()).getNamespace().equals("minecraft")) return true;
                    }
                }
        }
        return false;
    }

    /** Takes a ruin down to the new ground: what lies in its chests falls to the ground, everything else is rubble. */
    static void clear(ServerLevel level, BlockPos p) {
        if (level.getBlockEntity(p) instanceof Container) level.destroyBlock(p, true);
        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
}
