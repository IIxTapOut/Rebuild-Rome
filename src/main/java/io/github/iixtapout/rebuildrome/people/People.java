package io.github.iixtapout.rebuildrome.people;

import io.github.iixtapout.rebuildrome.bandits.BanditService;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.trade.SettlementMarket;
import io.github.iixtapout.rebuildrome.trade.market.CityMarket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Which people a soldier or merchant belongs to, so that the client can give him the right face, hair and clothes
 * (docs/systeme/volksmodelle.md). Nothing is saved: it follows from the marks everybody has anyway.
 */
public final class People {
    private People() {}

    /** Looks there are textures for ({@code tools/peoples.py}); each in this many variants. */
    public static final List<String> LOOKS = List.of("roman", "greek", "gallic", "germanic", "thracian", "scythian", "illyrian", "carthaginian", "egyptian", "bandit", "gladiator", "guard", "king", "senator");
    public static final int VARIANTS = 8;

    /** Persistent mark for pictures of somebody who is not in the world (the menu of the retinue). */
    public static final String KEY = "rebuildrome_look";

    /** {@code greek}, or {@code guard#3} for somebody with a face of his own; empty for everybody who has nothing to do with this mod. */
    public static String of(Entity e) {
        String s = e.getExistingData(RRRegistries.PEOPLE.get()).orElse("");
        return s.isEmpty() ? e.getPersistentData().getString(KEY) : s;
    }

    /** Carries the mark of a people. */
    public static boolean marked(Entity e) { return !of(e).isEmpty(); }

    public static void set(Entity e, String look) {
        if (!e.getExistingData(RRRegistries.PEOPLE.get()).orElse("").equals(look)) e.setData(RRRegistries.PEOPLE.get(), look);
    }

    /** Texture: which look and which of its variants. The same man always has the same face. */
    public record Face(String look, int variant) {}

    public static Face face(Entity e) {
        String s = of(e);
        int own = s.indexOf('#');
        if (own > 0) return new Face(s.substring(0, own), Integer.parseInt(s.substring(own + 1)) % VARIANTS);
        long u = e.getUUID().getLeastSignificantBits();
        return new Face(LOOKS.contains(s) ? s : "roman", (int) Math.floorMod(u ^ u >>> 23, (long) VARIANTS));
    }

    /** What the marks on somebody say. */
    static String guess(ServerLevel level, Entity e) {
        var data = e.getPersistentData();
        var companion = io.github.iixtapout.rebuildrome.retinue.RetinueService.of(e);
        if (companion != null) return io.github.iixtapout.rebuildrome.retinue.RetinueService.look(companion);
        String culture = data.getCompound(UnitOutfitter.UNIT_KEY).getString("culture");
        if (!culture.isEmpty()) return look(culture);
        if (data.contains(BanditService.TAG)) return "bandit";
        if (e.getTags().contains(io.github.iixtapout.rebuildrome.arena.ArenaMatch.TAG)) return "gladiator";
        String own = data.getString(KEY);
        if (own.isEmpty() && e instanceof WanderingTrader) own = io.github.iixtapout.rebuildrome.capital.RulerService.look(level, e);
        if (!own.isEmpty()) return own;
        if (e instanceof WanderingTrader) {
            if (data.contains(CityMarket.KEY)) return "roman";
            if (data.hasUUID(SettlementMarket.KEY)) return SettlementManager.get(level).get(data.getUUID(SettlementMarket.KEY)).map(s -> look(s.culture())).orElse("roman");
            return "";
        }
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("recruits") ? "roman" : "";
    }

    /** {@code rebuildrome:greek} → {@code greek}; peoples without faces of their own look Roman. */
    public static String look(String culture) {
        String p = culture.substring(culture.indexOf(':') + 1);
        return LOOKS.contains(p) ? p : "roman";
    }

    private static final List<Mob> NEW = new ArrayList<>();

    /** Marks are put on after somebody has appeared: he is looked at when the tick is over. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob m && (m instanceof WanderingTrader || BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace().equals("recruits"))) NEW.add(m);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (NEW.isEmpty()) return;
        var now = List.copyOf(NEW);                                             // a look at somebody can load a chunk, and with it the next ones come
        NEW.clear();
        for (Mob m : now) if (!m.isRemoved() && m.level() instanceof ServerLevel level) {
            String look = guess(level, m);
            if (!look.isEmpty()) set(m, look);
        }
    }
}
