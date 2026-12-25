package io.github.iixtapout.rebuildrome.siege;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of a closed town gate: heavy planks, every other row with an iron band. It is part of a {@link TownGate} and gives way only with all of it. */
public final class TownGateBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty BAND = BooleanProperty.create("band");
    public static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, 3);
    private static final VoxelShape ALONG_X = box(0, 0, 5, 16, 16, 11), ALONG_Z = box(5, 0, 0, 11, 16, 16);

    public TownGateBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(BAND, false).setValue(WEAR, 0));
    }

    /** {@code AXIS}: the way the wall runs. */
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AXIS, BAND, WEAR); }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return s.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z; }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(AXIS, c.getHorizontalDirection().getClockWise().getAxis()).setValue(BAND, c.getClickedPos().getY() % 2 == 0);
    }

    /** People of the town let themselves out: the gate opens for a moment. */
    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!(level instanceof ServerLevel l) || !(p instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return GateService.knock(l, pos, sp) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** Whoever hacks at it wears the whole gate down. */
    @Override protected void attack(BlockState s, Level level, BlockPos pos, Player p) {
        if (level instanceof ServerLevel l && !p.isCreative()) GateService.chop(l, pos, p);
    }

    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter level, BlockPos pos) { return true; }
}
