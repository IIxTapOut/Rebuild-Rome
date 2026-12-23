package io.github.iixtapout.rebuildrome.tomb;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** An old map, bought or taken from robbers: read once, it marks the nearest tomb that nobody has found. */
public final class OldMapItem extends Item {
    private static final String[] WINDS = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};

    public OldMapItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(s, true);
        var at = TombService.reveal(p);
        if (at.isEmpty()) {
            p.displayClientMessage(Component.translatable("rebuildrome.old_map.nothing").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(s);
        }
        BlockPos t = at.get();
        double dx = t.getX() - p.getX(), dz = t.getZ() - p.getZ();
        int wind = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8);
        p.sendSystemMessage(Component.translatable("rebuildrome.old_map.read", (int) (Math.round(Math.hypot(dx, dz) / 10) * 10), Component.translatable("rebuildrome.compass." + WINDS[wind]), t.getX(), t.getZ()).withStyle(ChatFormatting.GOLD));
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.8f);
        s.consume(1, p);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) {
        out.add(Component.translatable("item.rebuildrome.old_map.hint").withStyle(ChatFormatting.GRAY));
    }
}
