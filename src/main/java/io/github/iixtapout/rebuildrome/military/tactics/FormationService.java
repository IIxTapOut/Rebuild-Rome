package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Runs all formations: marches and wheels the blocks, closes gaps, enlists and releases the men. */
public final class FormationService {
    private FormationService() {}

    /** Persistent data: game time until which a pilum in the shield keeps the man from covering himself. */
    public static final String SHIELD_DOWN = "rebuildrome_shield_down";
    private static final ResourceLocation STEP = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "formation_step");
    private static final ResourceLocation STAND = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "formation_stand");

    // ------------------------------------------------------------------ queries

    /** The formation a soldier serves in, or null. */
    public static Formation of(Entity e) {
        return e instanceof Mob && e.level() instanceof ServerLevel l ? FormationState.get(l).of(e.getUUID()) : null;
    }

    /** The formation if the man stands in his place in it (only then it protects him). */
    public static Formation protecting(LivingEntity e) {
        Formation f = of(e);
        return f != null && stanceOf(e) != Stance.NONE ? f : null;
    }

    /** The player's own testudo or shield wall if he stands inside the block, or null. */
    public static Formation sheltering(ServerLevel level, net.minecraft.world.entity.player.Player p) {
        Formation f = FormationState.get(level).ownedBy(p.getUUID());
        if (f == null || f.tactic == Tactic.PHALANX || Math.abs(p.getY() - f.y) > 3) return null;
        double half = 0, depth = 0;
        for (var s : f.places.values()) { half = Math.max(half, Math.abs(s.right())); depth = Math.min(depth, s.forward()); }
        double[] l = local(f, p.getX(), p.getZ());
        return Math.abs(l[0]) <= half + 0.3 && l[1] <= 0.2 && l[1] >= depth - 0.6 ? f : null;
    }

    public static Stance stanceOf(Entity e) {
        return Stance.of(e.getExistingData(RRRegistries.STANCE.get()).orElse(0));
    }

    public static void stance(Mob mob, Stance s) {
        if (stanceOf(mob) != s) mob.setData(RRRegistries.STANCE.get(), s.ordinal());
    }

    public static FormationLayout.Kind kind(Mob m) {
        boolean shield = m.getOffhandItem().getItem() instanceof ShieldItem;
        CompoundTag t = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        if (t.getBoolean("officer")) return shield ? FormationLayout.Kind.OFFICER : FormationLayout.Kind.OTHER;
        String weapon = BuiltInRegistries.ITEM.getKey(m.getMainHandItem().getItem()).getPath();
        if (weapon.contains("sarissa") || weapon.contains("pike")) return FormationLayout.Kind.PIKE;
        boolean spear = weapon.contains("spear") || weapon.contains("doru") || weapon.contains("lance");
        return shield ? spear ? FormationLayout.Kind.SHIELD_SPEAR : FormationLayout.Kind.SHIELD
                : spear ? FormationLayout.Kind.SPEAR : FormationLayout.Kind.OTHER;
    }

    /** Foot soldiers that fight in the ranks (archers, skirmishers and riders do not). */
    public static boolean linesman(Mob m) {
        String type = UnitOutfitter.type(m);
        return type != null && !m.isPassenger() && (type.equals("infantry") || type.equals("heavy_infantry") || type.equals("pikeman"));
    }

    /** How many of the men have what the tactic is made of. */
    public static int suited(Tactic t, Collection<Mob> men) {
        int n = 0;
        for (Mob m : men) {
            var k = kind(m);
            boolean shield = k == FormationLayout.Kind.SHIELD || k == FormationLayout.Kind.SHIELD_SPEAR || k == FormationLayout.Kind.OFFICER;
            switch (t) {
                case SHIELDWALL -> { if (shield) n++; }
                // a tortoise needs the big scutum, not a round shield
                case TESTUDO -> { if (shield && BuiltInRegistries.ITEM.getKey(m.getOffhandItem().getItem()).getPath().contains("scutum")) n++; }
                case PHALANX -> { if (k == FormationLayout.Kind.SHIELD_SPEAR || k == FormationLayout.Kind.PIKE || k == FormationLayout.Kind.SPEAR) n++; }
                case WEDGE, LOOSE -> n++;                              // everybody who can strike
            }
        }
        return n;
    }

    public static boolean hostile(Mob m, LivingEntity e) {
        if (e.isAlliedTo(m) || UnitAlly.same(m, e)) return false;
        if (e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) return false;
        return m.getTarget() == e || (e instanceof Mob o && o.getTarget() == m) || Integrations.units().hostile(m, e);
    }

    /** Small helper: same scoreboard team or same owner. */
    private static final class UnitAlly {
        static boolean same(Mob a, LivingEntity b) {
            if (a.getTeam() != null && a.getTeam() == b.getTeam()) return true;
            UUID owner = b instanceof Mob m ? Integrations.units().owner(a) : null;
            return owner != null && owner.equals(Integrations.units().owner((Mob) b));
        }
    }

    // ------------------------------------------------------------------ forming up and dissolving

    public static Formation form(ServerLevel level, UUID owner, Tactic tactic, Collection<Mob> men, Vec3 anchor, double yaw) {
        return form(level, owner, tactic, men, anchor, yaw, false);
    }

    /** @param mounted a squadron of riders */
    public static Formation form(ServerLevel level, UUID owner, Tactic tactic, Collection<Mob> men, Vec3 anchor, double yaw, boolean mounted) {
        FormationState st = FormationState.get(level);
        for (Mob m : men) {
            Formation old = st.of(m.getUUID());
            if (old != null) st.removeMan(old, m.getUUID());
        }
        double y = ground(level, anchor.x, anchor.z, anchor.y);
        Formation f = new Formation(UUID.randomUUID(), owner, tactic, anchor.x, Double.isNaN(y) ? anchor.y : y, anchor.z, yaw);
        f.mounted = mounted;
        for (Mob m : men) f.men.add(m.getUUID());
        f.started = f.men.size();
        f.created = f.lastEnemy = f.lastContact = level.getGameTime();
        st.add(f);
        men.forEach(FormationService::enlist);
        relayout(level, f);
        level.playSound(null, BlockPos.containing(anchor), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.5f, 0.7f);
        return f;
    }

    /** Ends a formation; the men get their own behaviour back. */
    public static void dissolve(ServerLevel level, Formation f) {
        FormationState.get(level).remove(f);
        for (UUID u : f.men) if (level.getEntity(u) instanceof Mob m) release(m);
    }

    /** Takes over the soldier's behaviour: all goals but swimming make room for {@link FormationGoal}. */
    static void enlist(Mob m) {
        if (!GoalSwap.take(m, new FormationGoal(m))) return;
        modifier(m, Attributes.STEP_HEIGHT, STEP, 0.5);              // the ranks climb a block without hopping
        modifier(m, Attributes.KNOCKBACK_RESISTANCE, STAND, 0.4);    // the men behind push against the shield
    }

    static void release(Mob m) {
        if (!GoalSwap.giveBack(m, FormationGoal.class)) return;
        for (var a : List.of(Attributes.STEP_HEIGHT, Attributes.KNOCKBACK_RESISTANCE)) {
            var inst = m.getAttribute(a);
            if (inst != null) { inst.removeModifier(STEP); inst.removeModifier(STAND); }
        }
        stance(m, Stance.NONE);
    }

    private static void modifier(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, ResourceLocation id, double v) {
        var inst = m.getAttribute(a);
        if (inst != null) inst.addOrUpdateTransientModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_VALUE));
    }

    /** Gives every loaded man his place again (casualties, narrow gates, new tactic). */
    static void relayout(ServerLevel level, Formation f) {
        List<UUID> ids = new ArrayList<>();
        List<FormationLayout.Man> men = new ArrayList<>();
        for (UUID u : f.men) {
            if (!(level.getEntity(u) instanceof Mob m) || !m.isAlive()) continue;
            ids.add(u);
            var k = kind(m);
            // front and sides of a tortoise belong to the big scuta; oval shields close the roof
            if (f.tactic == Tactic.TESTUDO && (k == FormationLayout.Kind.SHIELD || k == FormationLayout.Kind.SHIELD_SPEAR) && suited(Tactic.TESTUDO, List.of(m)) == 0) k = FormationLayout.Kind.SPEAR;
            men.add(new FormationLayout.Man(m.getX(), m.getZ(), k));
        }
        var slots = FormationLayout.layout(f.tactic, ids.size(), f.maxFiles);
        if (f.mounted) slots = FormationLayout.mounted(slots);
        int[] a = FormationLayout.assign(f.tactic, slots, men, f.x, f.z, f.yaw);
        f.places.clear();
        for (int i = 0; i < ids.size(); i++) if (a[i] >= 0) f.places.put(ids.get(i), slots.get(a[i]));
        f.dirtyLayout = false;
    }

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            FormationState st = FormationState.get(level);
            for (Formation f : st.all()) tick(level, st, f);
            TacticsAI.tick(level);
        }
    }

    private static void tick(ServerLevel level, FormationState st, Formation f) {
        long now = level.getGameTime();
        List<Mob> men = new ArrayList<>();
        for (UUID u : f.men) if (level.getEntity(u) instanceof Mob m && m.isAlive()) men.add(m);
        if (men.isEmpty()) {
            if (f.owner == null) st.remove(f);
            return;                                                    // the player's legion is just not loaded
        }
        if (f.loosed && f.mode != Formation.Mode.ATTACK) { f.loosed = false; f.dirtyLayout = true; men.forEach(io.github.iixtapout.rebuildrome.military.cavalry.RiderService::off); }
        if (f.loosed) { free(level, st, f, men, now); return; }
        men.forEach(FormationService::enlist);                         // no-op unless he was just loaded
        if (f.places.size() != men.size() || f.dirtyLayout) relayout(level, f);
        if (f.mounted) for (Mob m : List.copyOf(men)) if (!m.isPassenger()) {       // his horse is gone: he fights on foot
            st.removeMan(f, m.getUUID());
            release(m);
            men.remove(m);
        }
        if (suited(f.tactic, men) < Math.max(2, (f.tactic.minMen + 1) / 2) || !level.isLoaded(BlockPos.containing(f.x, f.y, f.z))) {
            if (f.owner != null && level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) TacticsOrders.broken(p, f);
            dissolve(level, f);
            return;
        }
        if (now % 5 == 0) {
            int in = 0;
            for (Mob m : men) if (stanceOf(m) != Stance.NONE) in++;
            f.cohesion = in / (double) men.size();
            look(level, f, men, now);
        }
        if (now % 20 == 0) letIn(f, men, now);
        FormationMind.tick(level, f, men, now);
        double wasX = f.x, wasZ = f.z;
        move(level, f, men, now);
        f.pace = Math.hypot(f.x - wasX, f.z - wasZ);
        if (f.pace > 0.01) f.movedAt = now;
        double rate = f.tactic.turn * (f.cohesion < 0.5 && !f.mounted ? 0.4 : f.contact ? 1 : 2);   // shields engaged: hard to wheel
        double turned = TacticRules.turnTowards(f.yaw, f.wantYaw, rate);
        if (Math.abs(TacticRules.wrap(turned - f.yaw)) > 1e-6) pivot(level, f, turned);
        if (f.owner != null) {
            if (now % 200 == 0) st.setDirty();
            if (now % 40 == 0 && f.mode != Formation.Mode.ATTACK) TacticsOrders.placeSupport(level, f);     // the archers do not run into the fray
            if (now % 10 == 0 && level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) TacticsOrders.status(p, f, men.size());
        }
    }

    /**
     * A block that has closed before everybody was in: the man outside takes the place of the comrade next to him, who moves up
     * towards the gap. Nobody has to squeeze through the ranks.
     */
    private static void letIn(Formation f, List<Mob> men, long now) {
        if (f.mounted || f.contact || f.mode != Formation.Mode.HOLD || f.cohesion < 0.7 || f.cohesion >= 0.999 || now - Math.max(f.movedAt, f.created) < 100 || Math.abs(TacticRules.wrap(f.wantYaw - f.yaw)) > 2) return;
        for (Mob out : men) {
            var gap = f.places.get(out.getUUID());
            if (gap == null || stanceOf(out) != Stance.NONE) continue;
            double[] g = FormationLayout.world(gap, f.x, f.z, f.yaw);
            double far = Math.hypot(out.getX() - g[0], out.getZ() - g[1]), best = far;
            Mob next = null;
            for (Mob in : men) {
                if (in == out || stanceOf(in) == Stance.NONE) continue;
                double between = Math.hypot(in.getX() - g[0], in.getZ() - g[1]);
                double d = Math.hypot(in.getX() - out.getX(), in.getZ() - out.getZ());
                if (between < far - 0.3 && d < best) { best = d; next = in; }
            }
            if (next == null) continue;
            f.places.put(out.getUUID(), f.places.put(next.getUUID(), gap));
            return;
        }
    }

    /** The men fight one by one: the leader is in their midst and decides when to gather them again. */
    private static void free(ServerLevel level, FormationState st, Formation f, List<Mob> men, long now) {
        double x = 0, z = 0;
        for (Mob m : men) { x += m.getX(); z += m.getZ(); }
        f.x = x / men.size();
        f.z = z / men.size();
        double g = ground(level, f.x, f.z, f.y);
        f.y = Double.isNaN(g) ? men.get(0).getY() : g;
        f.cohesion = 1;
        if (now % 5 == 0) look(level, f, men, now);
        FormationMind.tick(level, f, men, now);
        if (men.size() < 3) {
            if (f.owner != null && level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) TacticsOrders.broken(p, f);
            st.remove(f);
        } else if (f.owner != null && now % 10 == 0 && level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) TacticsOrders.status(p, f, men.size());
    }

    /** Wheels the block around its middle, not around the front rank, so nobody has to sprint a great arc. */
    private static void pivot(ServerLevel level, Formation f, double yaw) {
        double depth = 0;
        for (var s : f.places.values()) depth = Math.min(depth, s.forward());
        depth /= 2;
        double a = Math.toRadians(f.yaw), b = Math.toRadians(yaw);
        double cx = f.x - Math.sin(a) * depth, cz = f.z + Math.cos(a) * depth;
        f.x = cx + Math.sin(b) * depth;
        f.z = cz - Math.cos(b) * depth;
        f.yaw = yaw;
        double g = ground(level, f.x, f.z, f.y);
        if (!Double.isNaN(g)) f.y = g;
        // a half turn swaps front and rear rank: let the men change places instead of running round
        if (level.getGameTime() % 40 == 0 && f.cohesion < 0.5) f.dirtyLayout = true;
    }

    /** Watches the enemy: contact in front stops the march, and the block faces the nearest threat. */
    private static void look(ServerLevel level, Formation f, List<Mob> men, long now) {
        double range = f.owner == null ? 30 : 16;
        Mob eye = men.get(0);
        LivingEntity near = null;
        double best = range * range;
        double ex = 0, ez = 0;
        int n = 0, close = 0, inFront = 0;
        double depth = 0;
        for (var s : f.places.values()) depth = Math.min(depth, s.forward());
        double half = f.mounted ? f.half() + 1.5 : FormationLayout.width(f.tactic, FormationLayout.preferredFiles(f.tactic, men.size())) / 2 + 1;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(f.x, f.y, f.z, f.x, f.y, f.z).inflate(range, 10, range), LivingEntity::isAlive)) {
            if (e == eye || !hostile(eye, e)) continue;
            double d = e.distanceToSqr(f.x, f.y, f.z);
            if (d < best) { best = d; near = e; }
            if (d < range * range) { ex += e.getX(); ez += e.getZ(); n++; }
            double[] l = local(f, e.getX(), e.getZ());
            if (Math.abs(l[0]) < half + 2.5 && l[1] > depth - 3.5 && l[1] < 4.5) {
                close++;
                if (l[1] > -0.5 && Math.abs(l[0]) < half + 0.5) inFront++;
            }
        }
        f.contact = false;
        f.flanked = close > 0 && inFront * 5 < close * 2 ? f.flanked + 5 : Math.max(0, f.flanked - 5);
        if (near == null) return;
        f.lastEnemy = now;
        double[] local = local(f, near.getX(), near.getZ());
        f.contact = local[1] > -1 && local[1] < (f.tactic == Tactic.PHALANX ? 4.0 : f.mounted ? 3.4 : 2.6) && Math.abs(local[0]) < half;
        if (f.contact) f.lastContact = now;
        if (f.mode == Formation.Mode.MARCH && !f.contact && Math.sqrt(best) > 8) return;   // keep marching where we were sent
        if (moving(f)) return;                                         // eyes on the way
        // face the mass of the enemy, or the one at our throat if he is close
        double tx = Math.sqrt(best) < 5 ? near.getX() : ex / n, tz = Math.sqrt(best) < 5 ? near.getZ() : ez / n;
        double cx = f.x, cz = f.z;
        double want = Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
        if (Math.abs(TacticRules.wrap(want - f.yaw)) > 12) f.wantYaw = want;
    }

    /** {right, forward} of a world point as seen from the formation. */
    static double[] local(Formation f, double px, double pz) {
        double r = Math.toRadians(f.yaw), sin = Math.sin(r), cos = Math.cos(r), dx = px - f.x, dz = pz - f.z;
        return new double[]{-cos * dx - sin * dz, -sin * dx + cos * dz};
    }

    private static void move(ServerLevel level, Formation f, List<Mob> men, long now) {
        double tx, tz, stop = 0.4;
        if (f.mode == Formation.Mode.FOLLOW) {
            var p = f.owner == null ? null : level.getPlayerByUUID(f.owner);
            if (p == null) return;
            double d = Math.hypot(p.getX() - f.x, p.getZ() - f.z);
            if (d < 4.0) {                                             // arrived: look where the commander looks
                if (!f.contact && p.getDeltaMovement().horizontalDistanceSqr() < 0.002
                        && Math.abs(TacticRules.wrap(p.getYRot() - f.wantYaw)) > 30 && now - f.lastEnemy > 40) f.wantYaw = TacticRules.wrap(p.getYRot());
                return;
            }
            stop = 3.2;
            f.targetX = p.getX();
            f.targetY = p.getY();
            f.targetZ = p.getZ();
        } else if (f.mode == Formation.Mode.ATTACK) {
            if (!moving(f)) return;
        } else if (f.mode != Formation.Mode.MARCH) return;
        boolean push = f.mode == Formation.Mode.ATTACK && (f.act == BattleMind.Act.THROUGH || f.act == BattleMind.Act.RETREAT);
        if (f.contact && !push) return;                                // shields against shields: no step further
        if (f.act == BattleMind.Act.THROUGH && pointsAhead(level, f)) return;       // nobody walks into a wall of levelled spears
        double left = Math.hypot(f.targetX - f.x, f.targetZ - f.z);
        if (left < stop) {
            if (f.mode == Formation.Mode.MARCH) FormationMind.arrived(level, f, men, now);
            return;
        }
        // way: a real path, so the block goes round houses and through gates
        if (now >= f.pathAt) {
            f.pathAt = now + (f.mode == Formation.Mode.FOLLOW ? 30 : 80);
            f.path = f.straight && left < 20 ? List.of() : path(f, men.get(0), left);
            f.pathIndex = 0;
        }
        tx = f.targetX;
        tz = f.targetZ;
        while (f.pathIndex < f.path.size()) {
            double[] p = f.path.get(f.pathIndex);
            if (Math.hypot(p[0] - f.x, p[1] - f.z) > 0.8) { tx = p[0]; tz = p[1]; break; }
            f.pathIndex++;
        }
        double dx = tx - f.x, dz = tz - f.z, d = Math.hypot(dx, dz);
        if (d < 1e-3) return;
        // face where the way leads a few steps ahead, not every bend of it
        double[] ahead = f.pathIndex + 4 < f.path.size() ? f.path.get(f.pathIndex + 4) : new double[]{f.targetX, f.targetZ};
        double adx = ahead[0] - f.x, adz = ahead[1] - f.z;
        if (now - f.lastEnemy > 20 || f.mode == Formation.Mode.MARCH || f.mode == Formation.Mode.ATTACK)
            if (Math.hypot(adx, adz) > 1.5) f.wantYaw = Math.toDegrees(Math.atan2(-adx, adz));
        double off = Math.abs(TacticRules.wrap(f.wantYaw - f.yaw));
        if (now % 10 == 0 && !f.mounted) squeeze(level, f, men.size(), now);
        // driven off and held fast: after three seconds nobody waits for the block any longer, every man follows to the commander as he gets free
        boolean run = f.mode == Formation.Mode.ATTACK && f.act == BattleMind.Act.RETREAT && now - f.actSince > 60;
        if (!run && (off > (push ? 80 : f.mounted ? 65 : 50) || f.cohesion < (push ? 0.3 : f.mounted ? 0.4 : 0.6))) return;   // wheel first, wait for stragglers
        double fast = f.mounted ? push || left < 15 && f.mode == Formation.Mode.ATTACK ? GALLOP : CANTER : f.tactic.speed * (f.act == BattleMind.Act.RETREAT && push ? 1.25 : 1);
        if (push && f.contact && !f.mounted && f.act == BattleMind.Act.THROUGH) fast *= 0.4;     // shoulder to shoulder into them, blow by blow
        double v = Math.min(fast * (off > 20 ? 0.5 : 1) * (f.mode == Formation.Mode.FOLLOW && left > 10 ? 1.35 : 1), d);
        double nx = f.x + dx / d * v, nz = f.z + dz / d * v;
        double g = ground(level, nx, nz, f.y);
        if (Double.isNaN(g)) { f.pathAt = Math.min(f.pathAt, now + 10); return; }
        f.x = nx;
        f.z = nz;
        f.y = g;
    }

    /** An enemy phalanx in good order shows this formation its front, a few steps ahead: what else breaks lines ends at its points. */
    private static boolean pointsAhead(ServerLevel level, Formation f) {
        for (Formation o : FormationState.get(level).all()) {
            if (o == f || o.tactic != Tactic.PHALANX || o.loosed || o.cohesion() < TacticRules.SOLID || Math.abs(o.y - f.y) > 3) continue;
            double[] l = local(o, f.x, f.z);
            if (l[1] < 0 || l[1] > 4.5 || Math.abs(l[0]) > o.half() + 1) continue;
            Mob mine = first(level, f), theirs = first(level, o);
            if (mine != null && theirs != null && hostile(mine, theirs)) return true;
        }
        return false;
    }

    private static Mob first(ServerLevel level, Formation f) {
        for (UUID u : f.men) if (level.getEntity(u) instanceof Mob m && m.isAlive()) return m;
        return null;
    }

    /** Pace of a squadron in blocks per tick: on the way, and in the charge. */
    private static final double CANTER = 0.3, GALLOP = 0.44;

    /** In an attack: on the way to somewhere, not standing and fighting. */
    private static boolean moving(Formation f) {
        return f.mode == Formation.Mode.ATTACK && (f.act == BattleMind.Act.CLOSE || f.act == BattleMind.Act.THROUGH || f.act == BattleMind.Act.RETREAT);
    }

    private static List<double[]> path(Formation f, Mob guide, double left) {
        if (left < 3) return List.of();
        Path p = null;
        try {
            p = guide.getNavigation().createPath(BlockPos.containing(f.targetX, f.targetY, f.targetZ), 1);
        } catch (RuntimeException ex) {
            RebuildRome.LOGGER.debug("formation path failed: {}", ex.toString());
        }
        List<double[]> out = new ArrayList<>();
        if (p == null || p.getNodeCount() < 2) return out;
        for (int i = 0; i < p.getNodeCount(); i++) {
            Node n = p.getNode(i);
            out.add(new double[]{n.x + 0.5, n.z + 0.5});
        }
        // the path starts at the guide: skip what lies behind the front rank
        int start = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < out.size(); i++) {
            double d = Math.hypot(out.get(i)[0] - f.x, out.get(i)[1] - f.z);
            if (d < best) { best = d; start = i; }
        }
        return best > 6 ? List.of() : new ArrayList<>(out.subList(start, out.size()));
    }

    /** Fewer files where the way is narrow (gates, bridges, alleys); back to full width a few seconds later. */
    private static void squeeze(ServerLevel level, Formation f, int n, long now) {
        int want = FormationLayout.preferredFiles(f.tactic, n);
        double half = FormationLayout.width(f.tactic, want) / 2;
        double r = Math.toRadians(f.yaw), sin = Math.sin(r), cos = Math.cos(r);
        double room = Double.MAX_VALUE;
        for (double ahead : new double[]{0, 1.5, 3}) {
            double cx = f.x - sin * ahead, cz = f.z + cos * ahead;
            for (int side = -1; side <= 1; side += 2) {
                double free = 0;
                double ref = f.y;
                while (free < half) {
                    double g = ground(level, cx - cos * side * (free + 0.5), cz - sin * side * (free + 0.5), ref);
                    if (Double.isNaN(g)) break;
                    ref = g;
                    free += 0.5;
                }
                room = Math.min(room, free);
            }
        }
        int fit = room >= half ? Integer.MAX_VALUE : Math.max(f.tactic == Tactic.SHIELDWALL ? 2 : 2, (int) (room * 2 / FormationLayout.fileSpacing(f.tactic)));
        if (fit < Math.min(f.maxFiles, want)) {
            f.maxFiles = fit;
            f.narrowUntil = now + 60;
            f.dirtyLayout = true;
        } else if (fit <= f.maxFiles && fit < want) {
            f.narrowUntil = now + 60;
        } else if (f.maxFiles != Integer.MAX_VALUE && now > f.narrowUntil) {
            f.maxFiles = Integer.MAX_VALUE;
            f.dirtyLayout = true;
        }
    }

    /** Height to stand on near {@code ref} at (x, z), NaN if there is a wall or a chasm. */
    public static double ground(ServerLevel level, double x, double z, double ref) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(ref + 0.01);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (!level.isLoaded(p.set(bx, by, bz))) return Double.NaN;
        for (int dy : new int[]{0, 1, -1, -2, 2, -3}) {
            int y = by + dy;
            double feet = 0;
            VoxelShape at = level.getBlockState(p.set(bx, y, bz)).getCollisionShape(level, p, CollisionContext.empty());
            if (!at.isEmpty()) {
                feet = at.max(net.minecraft.core.Direction.Axis.Y);
                if (feet > 0.6) continue;                              // carpets, slabs and snow are fine
            }
            if (!level.getBlockState(p.set(bx, y + 1, bz)).getCollisionShape(level, p, CollisionContext.empty()).isEmpty()) continue;
            if (feet > 0) return y + feet;
            VoxelShape below = level.getBlockState(p.set(bx, y - 1, bz)).getCollisionShape(level, p, CollisionContext.empty());
            if (below.isEmpty()) continue;
            double top = below.max(net.minecraft.core.Direction.Axis.Y);
            if (top > 1.01) continue;                                  // fences and walls
            return y - 1 + top;
        }
        return Double.NaN;
    }

    public static void onDeath(LivingDeathEvent event) {
        Formation f = of(event.getEntity());
        if (f == null) return;
        ServerLevel level = (ServerLevel) event.getEntity().level();
        FormationState.get(level).removeMan(f, event.getEntity().getUUID());
    }
}
