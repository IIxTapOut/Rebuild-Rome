package io.github.iixtapout.rebuildrome.military.field;

import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.List;

/**
 * The legion's eagle standard. Carried in hand (main or off hand) it inspires the own soldiers around the bearer
 * (strength and resistance). If the bearer falls, the eagle is lost: the soldiers around lose heart (weakness,
 * slowness) and the chronicle records the disgrace. Used inside an own camp or colony it lists the places the
 * legion can march to (field camps, colonies).
 */
public class AquilaItem extends Item {
    public AquilaItem(Properties p) { super(p); }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer p) || sl.getGameTime() % 40 != 0) return;
        boolean held = selected || p.getOffhandItem() == stack;
        if (!held) return;
        List<Mob> own = sl.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(CastraRules.AQUILA_RADIUS),
                m -> Integrations.units().isOwnedBy(m, p.getUUID()));
        for (Mob m : own) {
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0, true, true));
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 0, true, true));
        }
        if (!own.isEmpty()) sl.sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY() + 2.6, p.getZ(), 3, 0.3, 0.2, 0.3, 0.01);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) CastraService.showDestinations(sp);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rebuildrome.aquila.tip1").withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("item.rebuildrome.aquila.tip2").withStyle(ChatFormatting.GRAY));
    }

    /** The bearer fell: the eagle is lost. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        boolean carried = p.getInventory().items.stream().anyMatch(s -> s.getItem() instanceof AquilaItem)
                || p.getOffhandItem().getItem() instanceof AquilaItem;
        if (!carried) return;
        ServerLevel level = p.serverLevel();
        var own = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> Integrations.units().isOwnedBy(m, p.getUUID()));
        for (Mob m : own) {
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 0));
        }
        level.players().forEach(o -> o.sendSystemMessage(Component.translatable("rebuildrome.aquila.lost", p.getGameProfile().getName())
                .withStyle(ChatFormatting.DARK_RED)));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.aquila_lost", p.getGameProfile().getName());
    }
}
