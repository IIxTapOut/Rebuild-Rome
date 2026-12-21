package io.github.iixtapout.rebuildrome.military.field;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Camp kit: used on the ground, the legion pitches a marching camp there (gate towards the player). */
public class CastraKitItem extends Item {
    public CastraKitItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        // the camp rises in front of the player, its main gate towards him
        var camp = CastraService.pitch(player, player.blockPosition().relative(player.getDirection(), CastraRules.RADIUS + 5));
        if (camp.isPresent() && !player.isCreative()) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext c, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rebuildrome.castra_kit.tip").withStyle(ChatFormatting.GRAY));
    }
}
