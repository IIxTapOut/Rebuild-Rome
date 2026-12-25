package io.github.iixtapout.rebuildrome.rome.civil;

import io.github.iixtapout.rebuildrome.military.campaign.ArmyCamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What every player has with the generals of Rome, and his civil war (stored with the overworld). Men exist only near players and are not part of the save. */
public final class CivilState extends SavedData {
    private static final String NAME = "rebuildrome_civil";

    /** What a general and the player have with each other. */
    public static final class Tie {
        /** What the player has done for him or to him. */
        public double own;
        public int gifts;
        public long letter = -99;
        /** He has been promised what he wants; day it is due once the war is won (−1 = not yet), kept, broken. */
        public boolean promised, kept;
        public long due = -1;
        /** Men of his legion who are left. */
        public int men;
        /** The side he had when the player heard of it last. */
        public CivilRules.Side known;
    }

    /** An army that stands somewhere and waits for the player. */
    public static final class Army {
        public BlockPos at = BlockPos.ZERO;
        public General captain;
        public int men, full;
        /** Faction of a usurper; empty = the army of Rome. */
        public String faction = "";
        /** Day it took the field; the place has been looked for in the land itself; the player has seen it; it stands before Rome. */
        public long since;
        public boolean settled, seen, near;
        public ArmyCamp.Built camp;
        // ---- only while it is there in person
        public boolean here;
        public final Set<UUID> soldiers = new LinkedHashSet<>();
        public UUID leader;
        public long fought;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("at", at.asLong());
            t.putString("captain", captain == null ? "" : captain.id());
            t.putInt("men", men);
            t.putInt("full", full);
            t.putString("faction", faction);
            t.putLong("since", since);
            t.putBoolean("settled", settled);
            t.putBoolean("seen", seen);
            t.putBoolean("near", near);
            if (camp != null) t.put("camp", camp.save());
            return t;
        }

        static Army load(CompoundTag t, HolderLookup.Provider registries) {
            Army a = new Army();
            a.at = BlockPos.of(t.getLong("at"));
            a.captain = General.of(t.getString("captain"));
            a.men = t.getInt("men");
            a.full = t.getInt("full");
            a.faction = t.getString("faction");
            a.since = t.getLong("since");
            a.settled = t.getBoolean("settled");
            a.seen = t.getBoolean("seen");
            a.near = t.getBoolean("near");
            if (t.contains("camp")) a.camp = ArmyCamp.Built.load(t.getCompound("camp"), registries);
            return a;
        }
    }

    public static final class War {
        public final UUID player;
        public final Map<General, Tie> ties = new EnumMap<>(General.class);
        /** The war is on; battles won and lost, day of the next march on the player's city. */
        public boolean on;
        public int won, lost;
        public long begun, strike;
        /** Rome's army before the city, or a usurper's; null = there is none (or no longer one). */
        public Army army;
        /** Gate, street, forum: how many of the three have fallen, and the men of each who are left. */
        public int section;
        public int[] city = {};
        /** Day the player was last in the battle for the city. */
        public long fight = -1;
        // ---- the emperor
        public long crowned = -1, trouble;
        public int tax = 1, dole = 1, pay = 1, court = 1;
        public final double[] mood = new double[3];
        public boolean lists;
        /** Murderers on their way, and the day from which on they strike. */
        public int daggers;
        public long night;
        /** Day of the last ultimatum. */
        public long asked = -99;

        // ---- only while they are there in person
        /** The city's men by section. */
        public final Map<Integer, Set<UUID>> guards = new java.util.HashMap<>();
        public int gate = -1;
        /** Where they stand on the forum. */
        public BlockPos square;
        public UUID leader;
        /** The men of the generals on the player's side. */
        public final Set<UUID> allies = new LinkedHashSet<>();
        public int came;
        public final Set<UUID> murderers = new LinkedHashSet<>();

        War(UUID player) { this.player = player; }

        public Tie tie(General g) {
            return ties.computeIfAbsent(g, k -> {
                Tie t = new Tie();
                t.men = g.men;
                return t;
            });
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", player);
            CompoundTag l = new CompoundTag();
            ties.forEach((g, q) -> {
                CompoundTag c = new CompoundTag();
                c.putDouble("own", q.own);
                c.putInt("gifts", q.gifts);
                c.putLong("letter", q.letter);
                c.putBoolean("promised", q.promised);
                c.putBoolean("kept", q.kept);
                c.putLong("due", q.due);
                c.putInt("men", q.men);
                if (q.known != null) c.putString("known", q.known.name());
                l.put(g.id(), c);
            });
            t.put("ties", l);
            t.putBoolean("on", on);
            t.putInt("won", won);
            t.putInt("lost", lost);
            t.putLong("begun", begun);
            t.putLong("strike", strike);
            if (army != null) t.put("army", army.save());
            t.putInt("section", section);
            t.putIntArray("city", city);
            t.putLong("fight", fight);
            t.putLong("crowned", crowned);
            t.putLong("trouble", trouble);
            t.putIntArray("rule", new int[]{tax, dole, pay, court});
            for (int i = 0; i < 3; i++) t.putDouble("mood" + i, mood[i]);
            t.putBoolean("lists", lists);
            t.putInt("daggers", daggers);
            t.putLong("night", night);
            t.putLong("asked", asked);
            return t;
        }

        static War load(CompoundTag t, HolderLookup.Provider registries) {
            War w = new War(t.getUUID("player"));
            CompoundTag l = t.getCompound("ties");
            for (String k : l.getAllKeys()) {
                General g = General.of(k);
                if (g == null) continue;
                CompoundTag c = l.getCompound(k);
                Tie q = w.tie(g);
                q.own = c.getDouble("own");
                q.gifts = c.getInt("gifts");
                q.letter = c.getLong("letter");
                q.promised = c.getBoolean("promised");
                q.kept = c.getBoolean("kept");
                q.due = c.getLong("due");
                q.men = c.getInt("men");
                if (c.contains("known")) q.known = CivilRules.Side.valueOf(c.getString("known"));
            }
            w.on = t.getBoolean("on");
            w.won = t.getInt("won");
            w.lost = t.getInt("lost");
            w.begun = t.getLong("begun");
            w.strike = t.getLong("strike");
            if (t.contains("army")) w.army = Army.load(t.getCompound("army"), registries);
            w.section = t.getInt("section");
            w.city = t.getIntArray("city");
            w.fight = t.getLong("fight");
            w.crowned = t.getLong("crowned");
            w.trouble = t.getLong("trouble");
            int[] r = t.getIntArray("rule");
            if (r.length == 4) { w.tax = r[0]; w.dole = r[1]; w.pay = r[2]; w.court = r[3]; }
            for (int i = 0; i < 3; i++) w.mood[i] = t.getDouble("mood" + i);
            w.lists = t.getBoolean("lists");
            w.daggers = t.getInt("daggers");
            w.night = t.getLong("night");
            w.asked = t.getLong("asked");
            return w;
        }
    }

    private final Map<UUID, War> wars = new LinkedHashMap<>();
    /** Camps whose army is gone but whose ground has not been put back yet. */
    public final java.util.List<ArmyCamp.Built> left = new java.util.ArrayList<>();

    public static CivilState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CivilState::new, CivilState::load, null), NAME);
    }

    public War of(UUID player) { return wars.computeIfAbsent(player, k -> { setDirty(); return new War(k); }); }

    public java.util.Collection<War> all() { return java.util.List.copyOf(wars.values()); }

    /** Everything is forgotten (tests, a pardon keeps the ties). */
    public void forget(UUID player) { if (wars.remove(player) != null) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        wars.values().forEach(w -> l.add(w.save()));
        tag.put("wars", l);
        ListTag c = new ListTag();
        left.forEach(b -> c.add(b.save()));
        tag.put("left", c);
        return tag;
    }

    public static CivilState load(CompoundTag tag, HolderLookup.Provider registries) {
        CivilState s = new CivilState();
        for (Tag e : tag.getList("wars", Tag.TAG_COMPOUND)) {
            War w = War.load((CompoundTag) e, registries);
            s.wars.put(w.player, w);
        }
        for (Tag e : tag.getList("left", Tag.TAG_COMPOUND)) s.left.add(ArmyCamp.Built.load((CompoundTag) e, registries));
        return s;
    }
}
