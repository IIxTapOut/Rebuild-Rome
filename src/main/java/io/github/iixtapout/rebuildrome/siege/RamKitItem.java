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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Beams, wheels and hides: puts up a battering ram on the ground before the player. */
public final class RamKitItem extends Item {
    public RamKitItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel level) || !(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var at = c.getClickedPos().relative(c.getClickedFace());
        Vec3 foot = at.getBottomCenter();
        if (!level.noCollision(new AABB(foot.x - 0.9, foot.y + 0.1, foot.z - 0.9, foot.x + 0.9, foot.y + 2.2, foot.z + 0.9))) {
            p.displayClientMessage(Component.translatable("rebuildrome.ram.no_room").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        String army = DiplomacyState.get(level).playerFaction(p.getUUID());
        if (army == null) army = io.github.iixtapout.rebuildrome.integration.Integrations.factions().ensurePlayerFaction(p).orElse("");
        if (BatteringRam.place(level, foot, p.getYRot(), p.getUUID(), army, BatteringRam.Mode.FOLLOW) == null) return InteractionResult.FAIL;
        if (!p.hasInfiniteMaterials()) c.getItemInHand().shrink(1);
        p.displayClientMessage(Component.translatable("rebuildrome.ram.follow", SiegeRules.LEAST).withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag flag) {
        for (int i = 1; i <= 3; i++) out.add(Component.translatable("item.rebuildrome.ram_kit.hint" + i, SiegeRules.LEAST, SiegeRules.CREW).withStyle(ChatFormatting.GRAY));
    }
}
