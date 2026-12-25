package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Click a wall: the ladder reaches from the ground to its top, and the player's soldiers near by go up if a siege is on. */
public final class ScalingLadderItem extends Item {
    public ScalingLadderItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel level) || !(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var face = c.getClickedFace();
        String army = DiplomacyState.get(level).playerFaction(p.getUUID());
        var ladder = face.getAxis().isVertical() ? java.util.Optional.<Scaling.Ladder>empty()
                : Scaling.raise(level, c.getClickedPos().relative(face), face.getOpposite(), army, p.getUUID());
        if (ladder.isEmpty()) {
            p.displayClientMessage(Component.translatable("rebuildrome.ladder.no_wall", Scaling.HIGHEST).withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (!p.hasInfiniteMaterials()) c.getItemInHand().shrink(1);
        boolean siege = army != null && SiegeWorks.besieged(level, ladder.get().foot, army);
        p.displayClientMessage(Component.translatable(siege ? "rebuildrome.ladder.up" : "rebuildrome.ladder.stands").withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) out.add(Component.translatable("item.rebuildrome.scaling_ladder.hint" + i, Scaling.HIGHEST).withStyle(ChatFormatting.GRAY));
    }
}
