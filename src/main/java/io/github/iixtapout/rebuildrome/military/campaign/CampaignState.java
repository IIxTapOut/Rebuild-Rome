package io.github.iixtapout.rebuildrome.military.campaign;

import io.github.iixtapout.rebuildrome.road.RoadRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Armies in the field (stored with the overworld). Entities exist only near players and are not part of the save. */
public final class CampaignState extends SavedData {
    private static final String NAME = "rebuildrome_campaigns";

    public enum Phase { MARCH, CAMP, ASSAULT, RETURN }

    public static final class Campaign {
        public final UUID id, attacker;
        /** Target: a settlement, or null for the player's colony {@link #colony}. */
        public final UUID target;
        public final int colony, tier;
        public final String targetName;
        /** Way from home to the target, x/z. */
        public final List<double[]> route;
        public final double length;
        public final boolean road;
        public int men, full;
        /** Blocks from home to the head of the column. */
        public double done;
        public Phase phase = Phase.MARCH, afterCamp = Phase.MARCH;
        public long since;
        public boolean sighted, byPlayer;
        public ArmyCamp.Built camp;

        // ---- only while the army is there in person (not saved)
        public boolean materialized;
        /** Tests: stays in the world without a player near. */
        public boolean pinned;
        public final Set<UUID> soldiers = new LinkedHashSet<>(), train = new LinkedHashSet<>();
        /** Seconds until the men return to the ranks after a fight. */
        public int halt;
        public boolean closedUp = true;
        /** Riders and foot soldiers when the army appeared (order of the column). */
        public int riders, foot;
        /** Game time of the last fight. */
        public long lastFight;

        public Campaign(UUID id, UUID attacker, UUID target, int colony, String targetName, int tier, int men, List<double[]> route, boolean road) {
            this.id = id;
            this.attacker = attacker;
            this.target = target;
            this.colony = colony;
            this.targetName = targetName;
            this.tier = tier;
            this.men = this.full = men;
            this.route = route;
            this.road = road;
            this.length = Math.max(1, RoadRules.length(route));
        }

        public double[] at(double distance) { return RoadRules.pointAt(route, distance / length); }
        public double[] position() { return at(done); }
        public boolean marching() { return phase == Phase.MARCH || phase == Phase.RETURN; }
        /** Moves along its route: on the march, and in the attack on a settlement (through the gate to the plaza). */
        public boolean advancing() { return marching() || phase == Phase.ASSAULT && target != null; }
        public int direction() { return (phase == Phase.CAMP ? afterCamp : phase) == Phase.RETURN ? -1 : 1; }
        public double pace() { return road ? CampaignRules.PACE_ROAD : CampaignRules.PACE_FIELD; }

        public void enter(Phase p, long now) {
            phase = p;
            since = now;
        }
    }

    private final List<Campaign> campaigns = new ArrayList<>();
    /** Camps whose army is gone but whose ground could not be restored yet (chunks not loaded). */
    private final List<ArmyCamp.Built> abandoned = new ArrayList<>();

    public static CampaignState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CampaignState::new, CampaignState::load, null), NAME);
    }

    public List<Campaign> campaigns() { return campaigns; }
    public List<ArmyCamp.Built> abandoned() { return abandoned; }
    public void add(Campaign c) { campaigns.add(c); setDirty(); }
    public void remove(Campaign c) { if (campaigns.remove(c)) setDirty(); }

    public Campaign byId(String id) {
        for (Campaign c : campaigns) if (c.id.toString().equals(id)) return c;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Campaign c : campaigns) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putUUID("attacker", c.attacker);
            if (c.target != null) t.putUUID("target", c.target);
            t.putInt("colony", c.colony);
            t.putString("targetName", c.targetName);
            t.putInt("tier", c.tier);
            t.putInt("men", c.men);
            t.putInt("full", c.full);
            t.putBoolean("road", c.road);
            t.putDouble("done", c.done);
            t.putString("phase", c.phase.name());
            t.putString("after", c.afterCamp.name());
            t.putLong("since", c.since);
            t.putBoolean("sighted", c.sighted);
            t.putBoolean("byPlayer", c.byPlayer);
            int[] r = new int[c.route.size() * 2];
            for (int k = 0; k < c.route.size(); k++) {
                r[2 * k] = (int) Math.round(c.route.get(k)[0] * 8);
                r[2 * k + 1] = (int) Math.round(c.route.get(k)[1] * 8);
            }
            t.putIntArray("route", r);
            if (c.camp != null) t.put("camp", c.camp.save());
            l.add(t);
        }
        tag.put("campaigns", l);
        ListTag a = new ListTag();
        abandoned.forEach(b -> a.add(b.save()));
        tag.put("abandoned", a);
        return tag;
    }

    private static CampaignState load(CompoundTag tag, HolderLookup.Provider registries) {
        CampaignState s = new CampaignState();
        for (Tag e : tag.getList("campaigns", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            int[] r = t.getIntArray("route");
            List<double[]> route = new ArrayList<>();
            for (int k = 0; k + 1 < r.length; k += 2) route.add(new double[]{r[k] / 8.0, r[k + 1] / 8.0});
            if (route.isEmpty()) continue;
            Campaign c = new Campaign(t.getUUID("id"), t.getUUID("attacker"), t.hasUUID("target") ? t.getUUID("target") : null,
                    t.getInt("colony"), t.getString("targetName"), t.getInt("tier"), t.getInt("men"), route, t.getBoolean("road"));
            c.full = t.getInt("full");
            c.done = t.getDouble("done");
            c.phase = Phase.valueOf(t.getString("phase"));
            c.afterCamp = Phase.valueOf(t.getString("after"));
            c.since = t.getLong("since");
            c.sighted = t.getBoolean("sighted");
            c.byPlayer = t.getBoolean("byPlayer");
            if (t.contains("camp")) c.camp = ArmyCamp.Built.load(t.getCompound("camp"), registries);
            s.campaigns.add(c);
        }
        for (Tag e : tag.getList("abandoned", Tag.TAG_COMPOUND)) s.abandoned.add(ArmyCamp.Built.load((CompoundTag) e, registries));
        return s;
    }

    static BlockPos block(double[] p) {
        return BlockPos.containing(p[0], 0, p[1]);
    }
}
