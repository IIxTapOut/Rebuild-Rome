package io.github.iixtapout.rebuildrome.military.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Throwing spear for the player: hold right click like a trident, release to throw. */
public class PilumItem extends Item {
    private final double damage;

    public PilumItem(Properties p, double damage) {
        super(p);
        this.damage = damage;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.SPEAR; }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (!(user instanceof Player player) || getUseDuration(stack, user) - timeLeft < 10) return;
        if (!level.isClientSide) {
            PilumEntity p = throwFrom(level, player, stack.copyWithCount(1), damage, 2.2f, 1.0f);
            p.setXRot(player.getXRot());
            if (player.getAbilities().instabuild) p.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            else stack.shrink(1);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    /** Throws a pilum in the look direction of {@code thrower}. */
    public static PilumEntity throwFrom(Level level, LivingEntity thrower, ItemStack stack, double damage, float speed, float spread) {
        PilumEntity p = new PilumEntity(level, thrower, stack);
        p.setBaseDamage(damage);
        p.shootFromRotation(thrower, thrower.getXRot(), thrower.getYRot(), 0.0f, speed, spread);
        level.addFreshEntity(p);
        level.playSound(null, thrower, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0f, 0.9f);
        return p;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rebuildrome.pilum.tip").withStyle(ChatFormatting.GRAY));
    }
}
