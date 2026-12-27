package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/** Treasures of the capitals: the chests of the palace and of the wonder are filled, and whoever empties them has to answer to the king. */
public final class CapitalLoot {
    private CapitalLoot() {}

    /** Reputation lost for every chest that is opened, in the palace and in the graves of the kings. */
    static final int THEFT = 12, GRAVE = 8;

    private static Rect palace(ServerLevel level, Capital c) {
        CityState.City city = c.settlement == null ? null : CityState.get(level).of(c.settlement);
        if (city == null || c.definition() == null) return null;
        return city.plan.lots.stream().filter(l -> l.wish().id().equals(c.definition().palace())).findFirst()
                .map(l -> new Rect(city.x0 + l.rect().minX(), city.z0 + l.rect().minZ(), city.x0 + l.rect().maxX(), city.z0 + l.rect().maxZ())).orElse(null);
    }

    private static Rect wonder(ServerLevel level, Capital c) {
        if (c.wonder == null || c.definition() == null) return null;
        CityState.City city = c.settlement == null ? null : CityState.get(level).of(c.settlement);
        var lot = city == null ? null : c.definition().wonderIn(city.plan);
        if (lot != null) return new Rect(city.x0 + lot.rect().minX(), city.z0 + lot.rect().minZ(), city.x0 + lot.rect().maxX(), city.z0 + lot.rect().maxZ());
        int r = c.definition().wonder().reach() + 8;
        return new Rect(c.wonder.getX() - r, c.wonder.getZ() - r, c.wonder.getX() + r, c.wonder.getZ() + r);
    }

    static int fillPalace(ServerLevel level, Capital c) { return fill(level, palace(level, c), Integer.MIN_VALUE); }

    /** The hoard lies high up in the wonder; what stands at its foot are offerings. */
    static int fillWonder(ServerLevel level, Capital c) { return fill(level, wonder(level, c), c.wonder == null ? 0 : c.wonder.getY() + 8); }

    /** Gives every chest there its contents, the richer ones from height {@code rich} on. */
    private static int fill(ServerLevel level, Rect r, int rich) {
        if (r == null) return 0;
        int n = 0;
        for (int cz = r.minZ() >> 4; cz <= r.maxZ() >> 4; cz++)
            for (int cx = r.minX() >> 4; cx <= r.maxX() >> 4; cx++)
                for (var e : List.copyOf(level.getChunk(cx, cz).getBlockEntities().values())) {
                    BlockPos p = e.getBlockPos();
                    if (!(e instanceof RandomizableContainerBlockEntity c) || !level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.CHEST) || !r.contains(p.getX(), p.getZ()) || c.getLootTable() != null || !c.isEmpty()) continue;
                    c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, p.getY() >= rich && rich != Integer.MIN_VALUE ? "chests/tomb_grave" : "chests/tomb")), p.asLong() ^ level.getSeed());
                    c.setChanged();
                    n++;
                }
        return n;
    }

    /** The capital an unopened chest belongs to, or null; {@code grave[0]} = it stands in the wonder. */
    public static Capital owner(ServerLevel level, BlockPos chest, boolean[] grave) {
        for (Capital c : CapitalState.get(level).all()) {
            Rect w = wonder(level, c), p = palace(level, c);
            grave[0] = w != null && w.contains(chest.getX(), chest.getZ());
            if ((grave[0] || p != null && p.contains(chest.getX(), chest.getZ())) && level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity b && b.getLootTable() != null) return c;
        }
        return null;
    }

    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || p.isShiftKeyDown()
                || !level.getBlockState(event.getPos()).is(net.minecraft.world.level.block.Blocks.CHEST)) return;
        boolean[] grave = new boolean[1];
        Capital c = owner(level, event.getPos(), grave);
        SettlementState s = c == null || c.settlement == null ? null : SettlementManager.get(level).get(c.settlement).orElse(null);
        if (s == null || s.factionId() == null) return;
        var pf = DiplomacyService.playerFaction(p);
        if (pf.isEmpty() || pf.get().equals(s.factionId())) return;                          // his own province now
        var r = DiplomacyState.get(level).relation(pf.get(), s.factionId());
        if (r.war()) return;                                                                 // plunder
        int loss = grave[0] ? GRAVE : THEFT;
        DiplomacyService.set(level, pf.get(), s.factionId(), r.withReputation(r.reputation() - loss));
        p.sendSystemMessage(Component.translatable(grave[0] ? "rebuildrome.capital.grave" : "rebuildrome.capital.theft", Component.translatable(c.definition().title()), c.ruler, loss).withStyle(ChatFormatting.RED));
    }
}
