package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditService;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Random;

/** Bandit camps: built, manned by aggressive bandits with loot in the chests; cleared when the last bandit falls. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BanditGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void bandit_camp_is_manned_and_can_be_cleared(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(22, 1, 22));
        var camp = BanditService.found(level, at, new Random(7)).orElse(null);
        helper.assertTrue(camp != null, "no camp built on flat ground");
        try {
            var bandits = level.getEntitiesOfClass(Mob.class, new AABB(camp.center).inflate(40),
                    m -> m.getPersistentData().getCompound(BanditService.TAG).getString("camp").equals(camp.id.toString()));
            helper.assertTrue(bandits.size() >= 5, "only " + bandits.size() + " bandits");
            helper.assertTrue(bandits.stream().anyMatch(m -> m.getPersistentData().getCompound(BanditService.TAG).getBoolean("leader")), "no leader");
            CompoundTag nbt = bandits.get(0).saveWithoutId(new CompoundTag());
            helper.assertTrue(nbt.getInt("AggroState") == 1, "bandits not aggressive: " + nbt.getInt("AggroState"));
            int chests = 0;
            for (BlockPos p : BlockPos.betweenClosed(camp.center.offset(-14, -2, -14), camp.center.offset(14, 4, 14)))
                if (level.getBlockEntity(p) instanceof ChestBlockEntity c && c.getLootTable() != null) chests++;
            helper.assertTrue(chests >= 2, "loot chests: " + chests);
            RebuildRome.LOGGER.info("[GameTest] bandit camp: {} bandits, {} loot chests", bandits.size(), chests);

            BanditService.update(level);
            helper.assertTrue(!camp.cleared, "camp cleared while bandits live");
            bandits.forEach(m -> m.discard());
            BanditService.update(level);
            helper.assertTrue(camp.cleared, "camp not cleared after the last bandit");
            var ch = DiplomacyState.get(level).chronicle();
            helper.assertTrue(!ch.isEmpty() && ch.get(ch.size() - 1).key().equals("rebuildrome.chronicle.bandits_cleared"), "no chronicle entry");
            helper.succeed();
        } finally {
            BanditState.get(level).remove(camp.id);
            level.getEntitiesOfClass(Mob.class, new AABB(camp.center).inflate(40),
                    m -> !m.getPersistentData().getCompound(BanditService.TAG).isEmpty()).forEach(Mob::discard);
        }
    }
}
