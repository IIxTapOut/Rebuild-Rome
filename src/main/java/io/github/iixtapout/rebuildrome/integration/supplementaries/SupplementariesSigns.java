package io.github.iixtapout.rebuildrome.integration.supplementaries;

import io.github.iixtapout.rebuildrome.api.SignAccess;
import net.mehvahdjukaar.moonlight.api.set.wood.VanillaWoodTypes;
import net.mehvahdjukaar.supplementaries.common.block.tiles.SignPostBlockTile;
import net.mehvahdjukaar.supplementaries.reg.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Way signs of Supplementaries ({@code supplementaries:way_sign}) used as road signposts. */
public final class SupplementariesSigns implements SignAccess {
    public static SignAccess create() { return new SupplementariesSigns(); }

    @Override
    public boolean placeWaySign(ServerLevel level, BlockPos pos, BlockState post, Arm up, Arm down) {
        BlockState state = ModRegistry.WAY_SIGN.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof SignPostBlockTile tile)) return false;
        tile.setHeldBlock(post, 0);
        arm(tile.getSignUp(), pos, up);
        arm(tile.getSignDown(), pos, down);
        tile.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        return true;
    }

    private static void arm(SignPostBlockTile.Sign sign, BlockPos pos, Arm arm) {
        if (arm == null) return;
        sign.setActive(true);
        sign.setWoodType(VanillaWoodTypes.SPRUCE);
        sign.setLeft(false);
        sign.pointToward(pos, arm.target());
        sign.text.setMessage(0, Component.literal(arm.text()));
    }
}
