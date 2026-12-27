package io.github.iixtapout.rebuildrome.town;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Rotation;

/** The building that rises on a site, course by course, as fast as the work is done; one can stand beside it and watch. */
final class Construction {
    /** Blocks set in one go at most when there is a lot to catch up with. */
    private static final int CATCH_UP = 260;

    final BlueprintPlacer.Placement placement;
    private final int blocks;
    private int set;

    private Construction(BlueprintPlacer.Placement placement, int blocks) {
        this.placement = placement;
        this.blocks = Math.max(1, blocks);
    }

    /** Null if the blueprint is gone. */
    static Construction of(ServerLevel level, TownState.Site s) {
        Blueprint bp = BlueprintLocator.load(s.house.blueprint(s.level) + ".blueprint").orElse(null);
        if (bp == null) return null;
        Construction c = new Construction(place(level, bp, s.house), Math.max(1, BuildCost.of(s.house.blueprint(s.level), s.upgrade() ? s.house.blueprint(s.house.level) : null).blocks()));
        c.placement.seek(s.cursor);
        c.set = (int) (c.placement.share() * c.blocks);
        return c;
    }

    /** Puts a blueprint so that its anchor lies on that of the house. */
    static BlueprintPlacer.Placement place(ServerLevel level, Blueprint bp, TownState.House h) {
        Rotation rot = Rotation.values()[h.turns & 3];
        int[] a = BlueprintPlacer.rotate(bp.anchor()[0], bp.anchor()[2], bp, rot);
        return BlueprintPlacer.prepare(level, bp, new BlockPos(h.anchor.getX() - a[0], h.anchor.getY() - bp.anchor()[1] + bp.groundLevel(), h.anchor.getZ() - a[1]), rot);
    }

    static boolean loaded(ServerLevel level, TownState.House h) {
        for (int x = h.low.getX() >> 4; x <= h.high.getX() >> 4; x++) for (int z = h.low.getZ() >> 4; z <= h.high.getZ() >> 4; z++) if (!Chunks.ready(level, x, z)) return false;
        return true;
    }

    /** Sets what should stand by now; true = finished. */
    boolean step(ServerLevel level, TownState.Site s) {
        double part = s.done / Math.max(1, s.needs);
        int due = part >= 1 ? Integer.MAX_VALUE : (int) (part * blocks), n = Math.min(CATCH_UP, due - set);
        if (n > 0) {
            BlockPos last = placement.lay(level, n);
            set += n;
            s.cursor = placement.cursor();
            if (last != null) effects(level, last);
        }
        return part >= 1 && placement.isDone();
    }

    private static void effects(ServerLevel level, BlockPos at) {
        var state = level.getBlockState(at);
        if (state.isAir() || level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 40, false) == null) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.4, 0.3, 0.4, 0.02);
        if (level.getGameTime() % 8 < 2) level.playSound(null, at, state.getSoundType(level, at, null).getPlaceSound(), SoundSource.BLOCKS, 0.5f, 0.8f + level.random.nextFloat() * 0.3f);
    }
}
