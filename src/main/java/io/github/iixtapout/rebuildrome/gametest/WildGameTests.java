package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.wild.WildService;
import io.github.iixtapout.rebuildrome.wild.WildState;
import io.github.iixtapout.rebuildrome.wild.WildType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The small places of the empty country: every kind can be built on uneven ground, has its chest filled and its beasts, and stands on the ground. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WildGameTests {
    private WildGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 12000, batch = "wild")
    public static void every_small_place_can_be_built(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<WildType> kinds = new ArrayList<>(WildType.Registry.INSTANCE.all().values());
        if (kinds.size() < 20) throw new IllegalStateException("only " + kinds.size() + " kinds");
        int ground = level.getSeaLevel() + 8, step = 80, x0 = 47000, z0 = -47000;
        for (WildType t : kinds) {
            Blueprint bp = BlueprintLocator.load(t.blueprint()).orElseThrow(() -> new IllegalStateException(t.id() + ": no blueprint"));
            for (var b : bp.palette()) if (!b.getString("Name").startsWith("structurize:") && BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(b.getString("Name"))).isEmpty()) throw new IllegalStateException(t.id() + ": unknown block " + b.getString("Name"));
            for (String a : t.animals().keySet()) if (BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(a)).isEmpty()) throw new IllegalStateException(t.id() + ": unknown beast " + a);
        }
        List<WildState.Place> places = new ArrayList<>();
        for (int k = 0; k < kinds.size(); k++) {
            int x = x0 + k * step;
            for (int cz = (z0 - 32) >> 4; cz <= (z0 + 32) >> 4; cz++) for (int cx = (x - 32) >> 4; cx <= (x + 32) >> 4; cx++) level.setChunkForced(cx, cz, true);
            for (int dx = -30; dx <= 30; dx++) for (int dz = -30; dz <= 30; dz++) {
                int h = ground + (int) Math.round(1.1 * Math.sin(dx / 9.0) + 0.9 * Math.cos(dz / 8.0));
                for (int y = ground - 8; y <= ground + 26; y++)
                    level.setBlock(new BlockPos(x + dx, y, z0 + dz), y > h ? Blocks.AIR.defaultBlockState() : y == h ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
            }
            for (var e : level.getEntities(null, new AABB(new BlockPos(x, ground, z0)).inflate(34))) if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
            String id = kinds.get(k).id();
            places.add(WildService.found(level, new BlockPos(x, 0, z0), new Random(11 + k), id).orElseThrow(() -> new IllegalStateException(id + " was not built")));
        }
        boolean[] asked = {false};
        helper.succeedWhen(() -> {
            helper.assertTrue(PlacementQueue.pending() == 0, "still building");
            for (int k = 0; k < kinds.size(); k++) {
                WildType t = kinds.get(k);
                BlockPos at = places.get(k).at();
                int chests = 0, blocks = 0, hanging = 0;
                String what = "";
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-18, -1, -18), at.offset(18, 24, 18))) {
                    var s = level.getBlockState(p);
                    if (s.isAir() || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT)) continue;
                    blocks++;
                    if (s.is(Blocks.CHEST)) {
                        chests++;
                        if (!(level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) || c.getLootTable() == null) throw new IllegalStateException(t.id() + ": empty chest");
                    }
                    if (!s.is(net.minecraft.tags.BlockTags.LEAVES) && level.getBlockState(p.below()).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.north()).isAir() && level.getBlockState(p.south()).isAir()
                            && level.getBlockState(p.east()).isAir() && level.getBlockState(p.west()).isAir()) { hanging++; what = s + " " + p.subtract(at).toShortString(); }
                }
                if (blocks < 30) throw new IllegalStateException(t.id() + ": only " + blocks + " blocks stand");
                if (hanging > 0) throw new IllegalStateException(t.id() + ": " + hanging + " blocks hang in the air, " + what);
                int beasts = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, new AABB(at).inflate(26)).size(), want = t.animals().values().stream().mapToInt(Integer::intValue).sum();
                if (beasts < Math.min(1, want)) throw new IllegalStateException(t.id() + ": no beasts");
                if (!asked[0]) RebuildRome.LOGGER.info("[GameTest] {}: {} blocks, {} chests, {} of {} beasts", t.id(), blocks, chests, beasts, want);
            }
            asked[0] = true;
        });
    }
}
