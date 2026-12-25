package io.github.iixtapout.rebuildrome.siege;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A rung of a scaling ladder: leans against anything, also a palisade, and is gone after a while. */
public final class ScalingLadderBlock extends LadderBlock {
    public ScalingLadderBlock(Properties p) { super(p); }

    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) { return true; }

    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) { return s; }

    @Override protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) { level.destroyBlock(pos, false); }
}
