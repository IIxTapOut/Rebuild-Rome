package io.github.iixtapout.rebuildrome.rome.ludus;

import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Craft;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Grade;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Terms;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The schools of gladiators of all players: men, teacher, chest, who is for hire and who has challenged them. */
public final class LudusState extends SavedData {
    private static final String NAME = "rebuildrome_ludus";

    /** One gladiator. {@code skill}: power, guard, show (0–100, see {@link Craft}). */
    public static final class Man {
        public int id;
        /** {@code kind}: his way of fighting (a gladiator of the data); {@code from}: his people, empty = a free man under contract. */
        public String name = "", kind = "thraex", from = "";
        public final double[] skill = new double[3];
        public double fame;
        public int talent, wins, losses;
        public Craft craft = Craft.POWER;
        /** Day on which he is well again; day of his last fight. */
        public long hurt, fought = -99;
        /** He takes part in the public games. */
        public boolean games = true;
        /** What he costs, on the market. */
        public int price;

        public double skill(Craft c) { return skill[c.ordinal()]; }

        public Grade grade() { return LudusRules.grade(skill[0], skill[1], skill[2], wins); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("name", name);
            t.putString("kind", kind);
            t.putString("from", from);
            for (Craft c : Craft.values()) t.putDouble(c.id(), skill(c));
            t.putDouble("fame", fame);
            t.putIntArray("record", new int[]{talent, wins, losses, price});
            t.putString("craft", craft.name());
            t.putLong("hurt", hurt);
            t.putLong("fought", fought);
            t.putBoolean("games", games);
            return t;
        }

        static Man load(CompoundTag t) {
            Man m = new Man();
            m.id = t.getInt("id");
            m.name = t.getString("name");
            m.kind = t.getString("kind");
            m.from = t.getString("from");
            for (Craft c : Craft.values()) m.skill[c.ordinal()] = t.getDouble(c.id());
            m.fame = t.getDouble("fame");
            int[] r = t.getIntArray("record");
            if (r.length >= 4) { m.talent = r[0]; m.wins = r[1]; m.losses = r[2]; m.price = r[3]; }
            m.craft = java.util.Arrays.stream(Craft.values()).filter(c -> c.name().equals(t.getString("craft"))).findFirst().orElse(Craft.POWER);
            m.hurt = t.getLong("hurt");
            m.fought = t.getLong("fought");
            m.games = t.getBoolean("games");
            return m;
        }
    }

    /** Another school wants to see its men fight his. */
    public static final class Offer {
        public int id, purse;
        public Terms terms = Terms.DUEL;
        /** Number of the school, −1 = that of the player's rival. */
        public int school;
        public record Foe(String kind, String name, double skill) {}
        public final List<Foe> foes = new ArrayList<>();

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("is", new int[]{id, purse, school});
            t.putString("terms", terms.name());
            ListTag l = new ListTag();
            for (Foe f : foes) {
                CompoundTag c = new CompoundTag();
                c.putString("kind", f.kind);
                c.putString("name", f.name);
                c.putDouble("skill", f.skill);
                l.add(c);
            }
            t.put("foes", l);
            return t;
        }

        static Offer load(CompoundTag t) {
            Offer o = new Offer();
            int[] is = t.getIntArray("is");
            if (is.length >= 3) { o.id = is[0]; o.purse = is[1]; o.school = is[2]; }
            o.terms = java.util.Arrays.stream(Terms.values()).filter(c -> c.name().equals(t.getString("terms"))).findFirst().orElse(Terms.DUEL);
            for (Tag e : t.getList("foes", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) e; o.foes.add(new Foe(c.getString("kind"), c.getString("name"), c.getDouble("skill"))); }
            return o;
        }
    }

    public static final class School {
        /** 0 = he has none yet; 1–3. */
        public int stage;
        /** Denarii in the chest of the school. */
        public int chest;
        /** Who teaches them, empty = an old hand of Brocchus; how good he is, 0–3. */
        public String teacher = "";
        public double lessons;
        public final List<Man> men = new ArrayList<>(), market = new ArrayList<>();
        public final List<Offer> offers = new ArrayList<>();
        public long marketed = -99, offered = -99, games = -99, thanked = -99;
        public int next = 1, wins, freed;

        public Man man(int id) { return men.stream().filter(m -> m.id == id).findFirst().orElse(null); }

        /** Whom the people love most. */
        public Man star() { return men.stream().max(java.util.Comparator.comparingDouble(m -> m.fame)).orElse(null); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("is", new int[]{stage, chest, next, wins, freed});
            t.putString("teacher", teacher);
            t.putDouble("lessons", lessons);
            t.putLongArray("days", new long[]{marketed, offered, games, thanked});
            ListTag a = new ListTag(), b = new ListTag(), c = new ListTag();
            men.forEach(m -> a.add(m.save()));
            market.forEach(m -> b.add(m.save()));
            offers.forEach(o -> c.add(o.save()));
            t.put("men", a);
            t.put("market", b);
            t.put("offers", c);
            return t;
        }

        static School load(CompoundTag t) {
            School s = new School();
            int[] is = t.getIntArray("is");
            if (is.length >= 5) { s.stage = is[0]; s.chest = is[1]; s.next = is[2]; s.wins = is[3]; s.freed = is[4]; }
            s.teacher = t.getString("teacher");
            s.lessons = t.getDouble("lessons");
            long[] d = t.getLongArray("days");
            if (d.length >= 4) { s.marketed = d[0]; s.offered = d[1]; s.games = d[2]; s.thanked = d[3]; }
            for (Tag e : t.getList("men", Tag.TAG_COMPOUND)) s.men.add(Man.load((CompoundTag) e));
            for (Tag e : t.getList("market", Tag.TAG_COMPOUND)) s.market.add(Man.load((CompoundTag) e));
            for (Tag e : t.getList("offers", Tag.TAG_COMPOUND)) s.offers.add(Offer.load((CompoundTag) e));
            return s;
        }
    }

    private final Map<UUID, School> all = new HashMap<>();

    public static LudusState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(LudusState::new, LudusState::load, null), NAME);
    }

    public School of(UUID player) { return all.computeIfAbsent(player, k -> new School()); }

    public Map<UUID, School> all() { return all; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        all.forEach((id, s) -> t.put(id.toString(), s.save()));
        tag.put("schools", t);
        return tag;
    }

    public static LudusState load(CompoundTag tag, HolderLookup.Provider registries) {
        LudusState st = new LudusState();
        CompoundTag t = tag.getCompound("schools");
        for (String k : t.getAllKeys()) st.all.put(UUID.fromString(k), School.load(t.getCompound(k)));
        return st;
    }
}
