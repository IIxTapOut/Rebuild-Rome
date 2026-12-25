package io.github.iixtapout.rebuildrome.rome.places;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** What a player has from the scrolls he has read and from the god who is with him; added to his abilities ({@code SkillService.value}). */
public final class Boons {
    private Boons() {}

    private record Kept(long until, Map<String, Double> values) {}

    private static final Map<Player, Kept> KEPT = new WeakHashMap<>();

    public static double value(Player p, String effect) {
        if (!(p instanceof ServerPlayer s) || !RRConfig.ROME_PLACES.get()) return 0;
        long now = s.server.getTickCount();
        Kept k = KEPT.get(p);
        if (k == null || now >= k.until || now < k.until - 100) {
            PlaceState.Guest g = PlaceState.get(s.server.overworld()).of(p.getUUID());
            KEPT.put(p, k = new Kept(now + 100, PlaceRules.boons(g.read, s.server.overworld().getDayTime() < g.until ? g.god : null)));
        }
        return k.values.getOrDefault(effect, 0.0);
    }

    static void changed(Player p) { KEPT.remove(p); }

    /** The best of the members of a colony who are online. */
    public static double best(ServerLevel level, int colony, String effect) {
        double v = 0;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            double x = value(p, effect);
            if (x > v && Integrations.colonies().isMember(level, colony, p)) v = x;
        }
        return v;
    }

    /** "+8 % damage of your soldiers", … */
    public static MutableComponent text(String effect, double amount) {
        return Component.translatable("rebuildrome.boon." + effect, amount < 1 ? Math.round(amount * 100) : Math.round(amount));
    }

    public static MutableComponent text(Map<String, Double> effects) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (String k : effects.keySet().stream().sorted().toList()) {
            if (!first) out.append(", ");
            out.append(text(k, effects.get(k)));
            first = false;
        }
        return out;
    }
}
