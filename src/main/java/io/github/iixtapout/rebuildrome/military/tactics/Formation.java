package io.github.iixtapout.rebuildrome.military.tactics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One block of men: where it stands, where it is going, who stands where. Moved by {@link FormationService}. */
public final class Formation {
    public enum Mode { HOLD, MARCH, FOLLOW }

    public final UUID id;
    /** The commanding player, null for AI commanders. */
    public final UUID owner;
    public Tactic tactic;
    public Mode mode = Mode.HOLD;
    /** Middle of the front rank and facing (Minecraft yaw). */
    public double x, y, z, yaw;
    /** Facing the block wheels to. */
    public double wantYaw;
    /** Goal of a march. */
    public double targetX, targetY, targetZ;
    public final List<UUID> men = new ArrayList<>();
    /** Archers, skirmishers and riders that stay near the block but fight their own way. */
    public final List<UUID> support = new ArrayList<>();

    // ---- runtime only
    final Map<UUID, FormationLayout.Slot> places = new HashMap<>();
    final Map<UUID, FormationLayout.Kind> kinds = new HashMap<>();
    double cohesion;
    int maxFiles = Integer.MAX_VALUE;
    long narrowUntil, supportAt, pathAt, lastEnemy, lastContact, created;
    double supportX = Double.NaN, supportZ;
    boolean dirtyLayout = true, contact;
    /** Ticks the enemy has been working on flank and rear with nobody in front. */
    int flanked;
    List<double[]> path = List.of();
    int pathIndex;
    float sentCohesion = -1;

    public Formation(UUID id, UUID owner, Tactic tactic, double x, double y, double z, double yaw) {
        this.id = id;
        this.owner = owner;
        this.tactic = tactic;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = TacticRules.wrap(yaw);
        this.wantYaw = this.yaw;
    }

    /** Share of men in their places, 0…1. */
    public double cohesion() {
        return cohesion;
    }

    /** True while an enemy stands right in front of the block. */
    public boolean inContact() {
        return contact;
    }

    /** True if the enemy got round the block. */
    public boolean flanked() {
        return flanked >= 20;
    }

    public FormationLayout.Slot place(UUID man) {
        return places.get(man);
    }

    public void march(double tx, double ty, double tz) {
        mode = Mode.MARCH;
        targetX = tx;
        targetY = ty;
        targetZ = tz;
        path = List.of();
        pathAt = 0;
    }

    public void hold() {
        mode = Mode.HOLD;
        path = List.of();
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        if (owner != null) t.putUUID("owner", owner);
        t.putString("tactic", tactic.id());
        t.putString("mode", mode.name());
        t.putDouble("x", x);
        t.putDouble("y", y);
        t.putDouble("z", z);
        t.putDouble("yaw", yaw);
        t.putDouble("tx", targetX);
        t.putDouble("ty", targetY);
        t.putDouble("tz", targetZ);
        t.put("men", ids(men));
        t.put("support", ids(support));
        return t;
    }

    private static ListTag ids(List<UUID> list) {
        ListTag l = new ListTag();
        for (UUID u : list) l.add(NbtUtils.createUUID(u));
        return l;
    }

    static Formation load(CompoundTag t) {
        Formation f = new Formation(t.getUUID("id"), t.hasUUID("owner") ? t.getUUID("owner") : null,
                Tactic.byId(t.getString("tactic")).orElse(Tactic.SHIELDWALL),
                t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getDouble("yaw"));
        if (t.getString("mode").equals("MARCH")) f.march(t.getDouble("tx"), t.getDouble("ty"), t.getDouble("tz"));
        else if (t.getString("mode").equals("FOLLOW")) f.mode = Mode.FOLLOW;
        for (Tag u : t.getList("men", Tag.TAG_INT_ARRAY)) f.men.add(NbtUtils.loadUUID(u));
        for (Tag u : t.getList("support", Tag.TAG_INT_ARRAY)) f.support.add(NbtUtils.loadUUID(u));
        return f;
    }
}
