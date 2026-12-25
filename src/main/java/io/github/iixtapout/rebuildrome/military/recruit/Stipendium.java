package io.github.iixtapout.rebuildrome.military.recruit;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Stipendium – the pay of the legion: every morning the men near by get a few denarii, from the warehouse first and then from
 * the purse of the city's owner. It is all or nothing. Whoever cannot pay loses nobody, but from the second day on
 * his men fight a little worse until they are paid again. Can be switched off in the settings.
 */
public final class Stipendium {
    private static final ResourceLocation GRUDGE = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "unpaid");

    private Stipendium() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 80) return;             // right after the mint
        for (ServerLevel level : event.getServer().getAllLevels()) {
            EmpireState st = EmpireState.get(level);
            long day = level.getDayTime() / 24000L;
            boolean morning = st.lastPayDay() >= 0 && st.lastPayDay() != day;
            st.setLastPayDay(day);
            for (int colony : st.colonyIds()) {
                if (morning) pay(level, colony);
                mood(level, colony);
            }
        }
    }

    /** What the men of the colony who are near by get a day. */
    public static int due(ServerLevel level, int colony) {
        int sum = 0;
        for (var id : EmpireState.get(level).army(colony)) if (level.getEntity(id) instanceof Mob m && m.isAlive()) sum += price(m);
        return StipendRules.due(sum, RRConfig.PRICE_FACTOR.get() * io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.pay(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(level, colony, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.STEWARD)));
    }

    /** What such a man costs in denarii when he is hired. */
    static int price(Mob m) {
        CompoundTag army = m.getPersistentData().getCompound(RecruitmentService.ARMY_KEY);
        boolean auxiliary = army.contains("culture");
        return (auxiliary ? AuxiliaService.culture(army.getString("culture")) : RecruitmentService.playerCulture())
                .flatMap(c -> c.unitRoles().stream().filter(r -> r.id().equals(army.getString("role"))).findFirst())
                .map(r -> auxiliary ? AuxiliaRules.price(r.role(), r.minTier(), r.elite(), false) : r.cost().denarii()).orElse(0);
    }

    /** One day's pay now; returns the denarii paid, −1 if there was not enough. Nobody of the city is there: nothing happens. */
    public static int pay(ServerLevel level, int colony) {
        return pay(level, colony, level.players().stream().filter(p -> Integrations.colonies().isMember(level, colony, p)).toList());
    }

    public static int pay(ServerLevel level, int colony, java.util.List<? extends ServerPlayer> members) {
        EmpireState st = EmpireState.get(level);
        var colonies = Integrations.colonies();
        if (!RRConfig.ARMY_PAY.get()) { st.setUnpaidDays(colony, 0); return 0; }
        int due = members.isEmpty() ? 0 : due(level, colony);
        if (due == 0) return 0;
        var coin = RRRegistries.DENARIUS.get();
        ServerPlayer owner = members.stream().filter(p -> colonies.isOwner(level, colony, p)).findFirst().map(ServerPlayer.class::cast).orElse(null);
        int store = colonies.countInStorage(level, colony, coin), purse = owner == null ? 0 : owner.getInventory().countItem(coin);
        if (store + purse < due) {
            int days = st.unpaidDays(colony) + 1;
            st.setUnpaidDays(colony, days);
            var word = StipendRules.grumbling(days) ? Component.translatable("rebuildrome.stipend.grumbling", days, (int) Math.round(StipendRules.GRUDGE * 100), due)
                    : Component.translatable("rebuildrome.stipend.missing", due, store + purse);
            members.forEach(p -> p.sendSystemMessage(word.withStyle(ChatFormatting.RED)));
            return -1;
        }
        int left = due - colonies.takeFromStorage(level, colony, coin, Math.min(due, store));
        int own = left > 0 && owner != null ? RecruitmentService.takeFromPlayer(owner, coin, left) : 0;
        st.setUnpaidDays(colony, 0);
        var word = own == 0 ? Component.translatable("rebuildrome.stipend.paid", due) : Component.translatable("rebuildrome.stipend.paid_purse", due, own);
        members.forEach(p -> p.sendSystemMessage(word.withStyle(ChatFormatting.GRAY)));
        return due;
    }

    /** Unpaid men hit less hard; men who come from unloaded land are caught up with here. */
    public static void mood(ServerLevel level, int colony) {
        EmpireState st = EmpireState.get(level);
        boolean sour = RRConfig.ARMY_PAY.get() && StipendRules.grumbling(st.unpaidDays(colony));
        for (var id : st.army(colony)) {
            if (!(level.getEntity(id) instanceof Mob m)) continue;
            var damage = m.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage == null || damage.hasModifier(GRUDGE) == sour) continue;
            if (sour) damage.addTransientModifier(new AttributeModifier(GRUDGE, -StipendRules.GRUDGE, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            else damage.removeModifier(GRUDGE);
        }
    }
}
