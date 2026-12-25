package io.github.iixtapout.rebuildrome.rome.civil;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.campaign.ArmyCamp;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState.Army;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState.War;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The battles of the civil war, in person: an army that waits before Rome (or a usurper's), and the fight for the city from the gate to the
 * forum. The men are there only while the player is near; everything else is a number in {@link CivilState}.
 */
public final class CivilBattle {
    private CivilBattle() {}

    static final String TAG = "rebuildrome_civil";
    private static final double APPEAR = 118, VANISH = 185, CHARGE = 72;
    private static final int LAST = 3;

    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    /** Men who run away, and until when. */
    private static final Map<UUID, Long> FLEEING = new HashMap<>();

    static void clear() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        FLEEING.clear();
    }

    // ------------------------------------------------------------------ every second

    /** @param p the player whose war it is; null if he is not here */
    static void tick(ServerLevel level, War w, ServerPlayer p) {
        boolean here = p != null && p.level() == level && !p.isSpectator();
        run(level);
        if (w.army != null) army(level, w, w.army, here ? p : null);
        else if (w.on) city(level, w, here ? p : null);
        if (w.army == null && !w.on || !here) unbar(w);
        if (here) daggers(level, w, p);
    }

    private static void run(ServerLevel level) {
        long now = level.getGameTime();
        FLEEING.entrySet().removeIf(e -> {
            if (!(level.getEntity(e.getKey()) instanceof Mob m)) return now > e.getValue();
            m.setTarget(null);
            if (now < e.getValue()) return false;
            level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 5, 0.3, 0.6, 0.3, 0.02);
            Entity horse = m.getVehicle();
            m.stopRiding();
            m.discard();
            if (horse != null) horse.discard();
            return true;
        });
    }

    private static double far(ServerPlayer p, BlockPos at) { return p == null ? Double.MAX_VALUE : Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()); }

    // ------------------------------------------------------------------ an army in the field

    private static void army(ServerLevel level, War w, Army a, ServerPlayer p) {
        double far = far(p, a.at);
        if (!a.here) {
            if (p == null || far > APPEAR || !level.isPositionEntityTicking(a.at) || !Chunks.around(level, a.at, 44)) return;
            if (!a.settled) settle(level, a, p);
            appear(level, w, a, p);
            return;
        }
        if (far > VANISH) { withdraw(level, w); return; }
        long now = level.getGameTime();
        if (alive(level, a.soldiers).anyMatch(CivilBattle::fighting)) a.fought = now;
        if (far < CHARGE && w.came == 0) w.came = allies(level, w, p, a.at, null);
        press(level, w, a.at);
        boolean leader = a.leader != null && a.soldiers.contains(a.leader);
        bar(level, w, Component.translatable(a.faction.isEmpty() ? "rebuildrome.civil.bar.field" : "rebuildrome.civil.bar.usurper", CivilService.name(a.captain), a.soldiers.size()),
                a.soldiers.size() / (float) Math.max(1, a.full), a.at, 110);
        if (!CivilRules.broken(a.soldiers.size(), a.full, leader)) return;
        flee(level, a.soldiers);
        a.men = 0;
        w.army = null;
        home(level, w);
        if (a.camp != null) CivilState.get(level).left.add(a.camp);
        CivilService.fieldWon(level, w, p, a);
    }

    private static java.util.stream.Stream<Mob> alive(ServerLevel level, Set<UUID> men) {
        return men.stream().map(level::getEntity).filter(e -> e instanceof Mob).map(e -> (Mob) e).filter(Entity::isAlive);
    }

    private static boolean fighting(Mob m) { return m.getTarget() != null && m.getTarget().isAlive() && m.getTarget().distanceTo(m) < 30; }

    /** Flat dry ground near the place, wide enough for a line of battle. */
    private static void settle(ServerLevel level, Army a, ServerPlayer p) {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (int dx = -36; dx <= 36; dx += 9) for (int dz = -36; dz <= 36; dz += 9) {
            int x = a.at.getX() + dx, z = a.at.getZ() + dz, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, trees = 0, mid = 0;
            boolean wet = false;
            for (int i = -2; i <= 2 && !wet; i++) for (int k = -2; k <= 2; k++) {
                if (!Chunks.readyAt(level, x + i * 6, z + k * 6)) { wet = true; break; }
                int[] c = RoadService.realColumn(level, x + i * 6, z + k * 6);
                if (c[1] != Integer.MIN_VALUE) { wet = true; break; }
                if (i == 0 && k == 0) mid = c[0];
                lo = Math.min(lo, c[0]);
                hi = Math.max(hi, c[0]);
                if (!level.getBlockState(new BlockPos(x + i * 6, c[0] + 3, z + k * 6)).isAir()) trees++;
            }
            if (wet) continue;
            double cost = (hi - lo) + trees * 0.7 + Math.hypot(dx, dz) * 0.05;
            if (cost < least) { least = cost; best = new BlockPos(x, mid + 1, z); }
        }
        if (best != null) a.at = best;
        a.settled = true;
        double yaw = Math.toDegrees(Math.atan2(-(p.getX() - a.at.getX()), p.getZ() - a.at.getZ()));
        a.camp = ArmyCamp.pitch(level, "roman", a.full, a.at.getX(), a.at.getZ(), yaw, 10 + a.full / 2).orElse(null);
        CivilState.get(level).setDirty();
    }

    private static List<CultureDefinition.UnitRole> roles() {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "roman")).map(CultureDefinition::unitRoles).orElse(List.of());
    }

    /** Romans fight Romans: whoever is on the other side wears other colours, blue for the senate and green for a usurper. */
    private enum Colours {
        RED(Map.of()),
        BLUE(Map.of("@red", "@blue", "|red;", "|blue;", "@purple", "@light_blue", "|purple;", "|light_blue;", "#9E1B1B", "#1F3F7A", "#6E1212", "#152C57", "#B01818", "#2B58A8", "#5B1F6B", "#3F7FB5")),
        GREEN(Map.of("@red", "@green", "|red;", "|green;", "@purple", "@lime", "|purple;", "|lime;", "#9E1B1B", "#2F5A24", "#6E1212", "#1E3D18", "#B01818", "#4C8A32", "#5B1F6B", "#7A8A2B"));

        final Map<String, String> dyes;
        Colours(Map<String, String> dyes) { this.dyes = dyes; }

        private String dye(String s) {
            for (var e : dyes.entrySet()) s = s.replace(e.getKey(), e.getValue());
            return s;
        }

        CultureDefinition.UnitRole of(CultureDefinition.UnitRole r) {
            return this == RED ? r : new CultureDefinition.UnitRole(r.id(), r.role(), r.minTier(), r.entity(), r.loadout().stream().map(this::dye).toList(), r.cost(),
                    r.variants().stream().map(v -> v.stream().map(this::dye).toList()).toList(), dye(r.horse()), r.elite(), r.attributes(), r.officer(), r.ability(), r.ammo(), r.next());
        }
    }

    private static int row(CultureDefinition.UnitRole r) { return switch (r.role()) { case "infantry" -> 0; case "heavy_infantry" -> 1; case "skirmisher" -> 2; default -> 3; }; }

    /** Draws {@code men} up in ranks at {@code at}, looking along (fx, fz); the captain stands before them. */
    private static List<Mob> draw(ServerLevel level, War w, String part, BlockPos at, double fx, double fz, int men, int riders, int files, General captain, boolean led, String faction, Colours colours, UUID[] leader) {
        List<CultureDefinition.UnitRole> all = roles().stream().map(colours::of).toList(), foot = all.stream().filter(r -> !r.mounted()).toList(), horse = all.stream().filter(r -> r.mounted() && !r.elite()).toList();
        List<Mob> out = new ArrayList<>();
        if (foot.isEmpty()) return out;
        if (horse.isEmpty()) riders = 0;
        List<CultureDefinition.UnitRole> line = new ArrayList<>();
        for (int i = 0; i < men - riders; i++) line.add(Garrison.pick(foot, i));
        line.sort(Comparator.comparingInt(CivilBattle::row));
        Random rnd = new Random(w.player.getLeastSignificantBits() ^ at.asLong());
        for (int i = 0; i < men; i++) {
            boolean rides = i >= line.size();
            double right, back;
            if (rides) {
                int k = i - line.size();
                right = (k % 2 == 0 ? 1 : -1) * (files * 0.8 + 4 + k / 2 * 2.6);
                back = 1;
            } else {
                right = (i % files - (files - 1) / 2.0) * 1.6;
                back = i / files * 1.9;
            }
            double x = at.getX() + 0.5 - fz * right - fx * back, z = at.getZ() + 0.5 + fx * right - fz * back;
            BlockPos q = ground(level, x, z, at.getY());
            var role = rides ? horse.get(i % horse.size()) : line.get(i);
            Mob m = Garrison.spawnUnit(level, role, q, faction);
            if (m == null) continue;
            tag(m, w, part);
            Integrations.units().setAggressive(m);
            Integrations.units().holdPosition(m, q);
            m.setYRot((float) Math.toDegrees(Math.atan2(-fx, fz)));
            m.setYHeadRot(m.getYRot());
            if (rides) {
                Mob h = Garrison.provide(level, m, role, rnd);
                if (h != null) tag(h, w, part + "+");
            }
            out.add(m);
        }
        if (led) {
            var role = all.stream().filter(r -> r.id().equals("centurio")).findFirst().orElse(line.getFirst());
            Mob m = Garrison.spawnUnit(level, role, ground(level, at.getX() + 0.5 + fx * 3, at.getZ() + 0.5 + fz * 3, at.getY()), faction);
            if (m != null) {
                m.setCustomName(CivilService.name(captain).withStyle(ChatFormatting.GOLD));
                m.setCustomNameVisible(true);
                var hp = m.getAttribute(Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(Math.max(90, hp.getBaseValue() * 2));
                m.setHealth(m.getMaxHealth());
                var hit = m.getAttribute(Attributes.ATTACK_DAMAGE);
                if (hit != null) hit.setBaseValue(hit.getBaseValue() + 2);
                tag(m, w, part);
                Integrations.units().setAggressive(m);
                Integrations.units().holdPosition(m, m.blockPosition());
                leader[0] = m.getUUID();
                out.add(m);
            }
        }
        return out;
    }

    /** Where one can stand at the column, near the height that is meant (not on a roof). */
    private static BlockPos ground(ServerLevel level, double x, double z, int about) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        for (int d = 0; d <= 7; d++) for (int s = -1; s <= 1; s += 2) {
            BlockPos q = new BlockPos(bx, about + d * s, bz);
            if (level.getBlockState(q.below()).blocksMotion() && !level.getBlockState(q).blocksMotion() && !level.getBlockState(q.above()).blocksMotion()) return q;
            if (d == 0) break;
        }
        return new BlockPos(bx, RoadService.realColumn(level, bx, bz)[0] + 1, bz);
    }

    private static void tag(Entity e, War w, String part) {
        CompoundTag t = new CompoundTag();
        t.putUUID("war", w.player);
        t.putString("part", part);
        e.getPersistentData().put(TAG, t);
    }

    private static void appear(ServerLevel level, War w, Army a, ServerPlayer p) {
        double dx = p.getX() - a.at.getX(), dz = p.getZ() - a.at.getZ(), l = Math.max(1, Math.hypot(dx, dz));
        UUID[] leader = new UUID[1];
        String faction = a.faction.isEmpty() ? CivilService.romans(level) : a.faction;
        if (faction == null) return;
        int riders = Math.min(6, a.men / 7), files = Math.clamp((int) Math.ceil(Math.sqrt((a.men - riders) * 2.4)), 4, 14);
        List<Mob> men = draw(level, w, "army", a.at, dx / l, dz / l, a.men, riders, files, a.captain, true, faction, a.faction.isEmpty() ? Colours.BLUE : Colours.GREEN, leader);
        if (men.isEmpty()) return;
        a.here = true;
        a.full = Math.max(a.full, men.size());
        a.soldiers.clear();
        men.forEach(m -> a.soldiers.add(m.getUUID()));
        a.leader = leader[0];
        a.fought = 0;
        w.came = 0;
        if (!a.seen) {
            a.seen = true;
            title(p, Component.translatable(a.faction.isEmpty() ? "rebuildrome.civil.field.title" : "rebuildrome.civil.usurper.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.translatable("rebuildrome.civil.field.sub", CivilService.name(a.captain), men.size()));
            level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.6f, 0.8f);
        }
        RebuildRome.LOGGER.info("[Civil] {} men of {} at {}", men.size(), a.captain, a.at.toShortString());
    }

    /** The player is gone: what is left of both sides is counted and waits. */
    static void withdraw(ServerLevel level, War w) {
        Army a = w.army;
        if (a != null && a.here) {
            a.men = Math.max(1, a.soldiers.size() - (a.leader != null && a.soldiers.contains(a.leader) ? 1 : 0));
            discard(level, a.soldiers);
            a.here = false;
            a.leader = null;
        }
        if (!w.guards.isEmpty()) {
            w.guards.forEach((k, men) -> { if (k < w.city.length) w.city[k] = Math.max(1, men.size()); discard(level, men); });
            w.guards.clear();
            w.leader = null;
            w.gate = -1;
        }
        home(level, w);
        CivilState.get(level).setDirty();
    }

    /** The men of the generals on the player's side go back to their camps; whoever fell is missed. */
    private static void home(ServerLevel level, War w) {
        if (w.came > 0) {
            double lost = 1 - w.allies.size() / (double) w.came;
            for (General g : General.values()) if (w.tie(g).known == CivilRules.Side.YOURS) w.tie(g).men = Math.max(4, (int) Math.round(w.tie(g).men * (1 - lost * 0.35)));
        }
        discard(level, w.allies);
        w.came = 0;
    }

    private static void discard(ServerLevel level, Set<UUID> men) {
        for (UUID u : List.copyOf(men)) if (level.getEntity(u) instanceof Entity e) {
            Entity horse = e.getVehicle();
            e.stopRiding();
            e.discard();
            if (horse != null) horse.discard();
        }
        men.clear();
    }

    private static void flee(ServerLevel level, Set<UUID> men) {
        long until = level.getGameTime() + 200;
        for (UUID u : men) if (level.getEntity(u) instanceof Mob m) {
            FLEEING.put(u, until + level.random.nextInt(80));
            Integrations.units().setPassive(m, true);
            m.setTarget(null);
            BlockPos to = m.blockPosition().offset(level.random.nextInt(61) - 30, 0, level.random.nextInt(61) - 30);
            Integrations.units().holdPosition(m, to);
        }
        men.clear();
    }

    /** The generals on the player's side come with their men, a little to the side of him. */
    private static int allies(ServerLevel level, War w, ServerPlayer p, BlockPos enemy, CityState.City city) {
        List<General> with = new ArrayList<>();
        int sum = 0;
        for (General g : General.values()) if (CivilService.sides(p, w).get(g) == CivilRules.Side.YOURS && (w.army == null || w.army.captain != g)) { with.add(g); sum += w.tie(g).men; }
        int n = CivilRules.allies(sum);
        String own = DiplomacyService.playerFaction(p).orElse(null);
        if (n < 3 || own == null) return -1;
        with.sort(Comparator.comparingInt(g -> -w.tie(g).men));
        double dx = enemy.getX() - p.getX(), dz = enemy.getZ() - p.getZ(), l = Math.max(1, Math.hypot(dx, dz));
        dx /= l;
        dz /= l;
        double side = city != null ? 0 : level.random.nextBoolean() ? 16 : -16;                 // in a street they come from behind
        BlockPos at = ground(level, p.getX() - dx * 8 - dz * side, p.getZ() - dz * 8 + dx * side, p.getBlockY());
        List<Mob> men = draw(level, w, "ally", at, dx, dz, n, Math.min(4, n / 7), Math.clamp((int) Math.ceil(Math.sqrt(n * 2.2)), 3, 9), with.getFirst(), true, own, Colours.RED, new UUID[1]);
        if (city != null) for (Mob m : men) paved(m, city);
        men.forEach(m -> w.allies.add(m.getUUID()));
        p.sendSystemMessage(Component.translatable("rebuildrome.civil.allies", CivilService.names(with), men.size()).withStyle(ChatFormatting.GREEN));
        level.playSound(null, at, SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 1.4f, 1.3f);
        return Math.max(1, men.size());
    }

    /** The men of his own school come out of the Ludus Magnus when it is about the city itself. */
    private static int gladiators(ServerLevel level, War w, ServerPlayer p, CityState.City city) {
        String own = DiplomacyService.playerFaction(p).orElse(null);
        var men = own == null ? List.<io.github.iixtapout.rebuildrome.rome.ludus.LudusState.Man>of() : LudusService.companions(p);
        int came = 0;
        for (var man : men) {
            Mob m = LudusService.appear(level, man, ground(level, p.getX() + level.random.nextInt(5) - 2, p.getZ() + level.random.nextInt(5) - 2, p.getBlockY()), own);
            if (m == null) continue;
            paved(m, city);
            tag(m, w, "ally");
            m.getPersistentData().putInt(LudusService.MAN, man.id);
            Integrations.units().setAggressive(m);
            w.allies.add(m.getUUID());
            came++;
        }
        if (came > 0) p.sendSystemMessage(Component.translatable("rebuildrome.ludus.stand", came).withStyle(ChatFormatting.GREEN));
        return came;
    }

    /** They do not wait for the enemy. */
    private static void press(ServerLevel level, War w, BlockPos enemy) {
        alive(level, w.allies).filter(m -> !fighting(m)).forEach(m -> {
            double dx = m.getX() - enemy.getX(), dz = m.getZ() - enemy.getZ(), l = Math.max(1, Math.hypot(dx, dz));
            if (l > 12) Integrations.units().holdPosition(m, ground(level, enemy.getX() + dx / l * Math.max(4, l - 14), enemy.getZ() + dz / l * Math.max(4, l - 14), m.getBlockY()));
        });
    }

    // ------------------------------------------------------------------ the city: gate, street, forum

    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

    private static SettlementState rome(ServerLevel level) {
        var c = CapitalService.rome(level);
        return c == null || c.settlement == null ? null : SettlementManager.get(level).get(c.settlement).orElse(null);
    }

    /** People stay in their houses. */
    static boolean fight(War w) { return !w.guards.isEmpty(); }

    private static void city(ServerLevel level, War w, ServerPlayer p) {
        SettlementState rome = rome(level);
        CityState.City city = rome == null ? null : CityState.get(level).of(rome.id());
        if (city == null || city.plan == null || city.plan.wall.gates().isEmpty()) return;
        double far = far(p, rome.center());
        if (p == null || far > city.radius + 75) { if (!w.guards.isEmpty()) withdraw(level, w); return; }
        if (w.section >= LAST) return;
        if (w.city.length != LAST) w.city = CivilRules.city(RRConfig.CIVIL_STRENGTH.get(), CivilService.friends(p));
        if (w.gate < 0) w.gate = gate(city, p);
        for (Mob m : Garrison.men(level, rome.center(), rome.id())) {                           // they gather where he comes; some only turn up when their street is loaded
            Entity horse = m.getVehicle();
            m.discard();
            if (horse != null) horse.discard();
        }
        Set<UUID> men = w.guards.get(w.section);
        BlockPos spot = spot(level, city, rome, w);
        if (w.section == 0 && men != null && far(p, spot) > 70 && gate(city, p) != w.gate && alive(level, men).noneMatch(CivilBattle::fighting)) {      // he goes to another gate
            w.city[0] = Math.max(1, men.size());
            discard(level, men);
            w.guards.remove(0);
            w.gate = gate(city, p);
            return;
        }
        if (men == null) {
            if (far(p, spot) < 105 && level.isPositionEntityTicking(spot)) post(level, w, p, city, rome, spot);
            return;
        }
        if (far(p, spot) < 60 && w.came == 0) {
            int came = Math.max(0, allies(level, w, p, spot, city)) + gladiators(level, w, p, city);
            w.came = came == 0 ? -1 : came;
        }
        press(level, w, spot);
        w.fight = DiplomacyService.day(level);
        int of = CivilRules.city(RRConfig.CIVIL_STRENGTH.get(), CivilService.friends(p))[w.section];
        bar(level, w, Component.translatable("rebuildrome.civil.bar." + w.section, men.size()), men.size() / (float) Math.max(men.size(), of), spot, 130);
        boolean leader = w.section < LAST - 1 || w.leader != null && men.contains(w.leader);
        if (!CivilRules.broken(men.size(), Math.max(of, w.city[w.section]), leader)) return;
        int left = men.size();
        flee(level, men);
        w.guards.remove(w.section);
        w.city[w.section] = 0;
        w.section++;
        CivilState.get(level).setDirty();
        if (w.section < LAST) {
            w.city[w.section] += left / 2;                                                    // some of them get away and stand there again
            title(p, Component.translatable("rebuildrome.civil.fallen." + (w.section - 1)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.translatable("rebuildrome.civil.next." + w.section));
            level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 1.6f, 1.2f);
            return;
        }
        home(level, w);
        unbar(w);
        CivilService.romeFalls(level, w, p, rome);
    }

    private static int gate(CityState.City city, ServerPlayer p) {
        int best = 0;
        double least = Double.MAX_VALUE;
        var gates = city.plan.wall.gates();
        for (int i = 0; i < gates.size(); i++) {
            double d = Math.hypot(city.x0 + gates.get(i).x() - p.getX(), city.z0 + gates.get(i).z() - p.getZ());
            if (d < least) { least = d; best = i; }
        }
        return best;
    }

    /** Where the men of the section stand: ten blocks behind the gate, half way to the forum, on the forum itself. */
    private static BlockPos spot(ServerLevel level, CityState.City city, SettlementState rome, War w) {
        BlockPos c = rome.center();
        if (w.section >= 2) {
            if (w.square == null && Chunks.around(level, c, 24)) w.square = square(level, c);
            return w.square != null ? w.square : c;
        }
        var g = city.plan.wall.gates().get(w.gate);
        double x = city.x0 + g.x() - DX[g.side()] * 10, z = city.z0 + g.z() - DZ[g.side()] * 10;
        if (w.section == 1) { x = (x + c.getX()) / 2; z = (z + c.getZ()) / 2; }
        int[] s = street(city.plan, (int) x - city.x0, (int) z - city.z0);
        return s == null ? ground(level, x, z, c.getY()) : new BlockPos(city.x0 + s[0], city.plan.level[s[1] * city.plan.w + s[0]] + 1, city.z0 + s[1]);
    }

    /** One can stand on the column, at this height or a step from it. */
    private static BlockPos floor(ServerLevel level, int x, int z, int y) {
        for (int d : new int[]{0, 1, -1}) {
            BlockPos q = new BlockPos(x, y + d, z);
            if (level.getBlockState(q.below()).blocksMotion() && !level.getBlockState(q).blocksMotion() && !level.getBlockState(q.above()).blocksMotion() && !level.getBlockState(q.above(2)).blocksMotion()) return q;
        }
        return null;
    }

    /** The middle of a forum is often a monument: the widest free place near it, seen from the height of its paving. */
    private static BlockPos square(ServerLevel level, BlockPos c) {
        BlockPos best = null;
        double most = 0;
        for (int dy = -4; dy <= 2; dy++) for (int dx = -18; dx <= 18; dx += 3) for (int dz = -18; dz <= 18; dz += 3) {
            BlockPos at = floor(level, c.getX() + dx, c.getZ() + dz, c.getY() + dy);
            if (at == null || at.getY() != c.getY() + dy) continue;
            int n = 0;
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (floor(level, at.getX() + x, at.getZ() + z, at.getY()) != null) n++;
            double v = n - Math.hypot(dx, dz) * 1.2;
            if (v > most) { most = v; best = at; }
        }
        return best;
    }

    /** The nearest column one can stand on beside a place, at its height. */
    private static BlockPos beside(ServerLevel level, BlockPos at, int y) {
        for (int r = 0; r <= 8; r++) for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            BlockPos q = floor(level, at.getX() + dx, at.getZ() + dz, y);
            if (q != null) return q;
        }
        return at;
    }

    /** The nearest paved column. */
    private static int[] street(CityPlan plan, int x, int z) {
        for (int r = 0; r <= 26; r++) for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            int gx = x + dx, gz = z + dz;
            if (gx < 0 || gz < 0 || gx >= plan.w || gz >= plan.d) continue;
            int i = gz * plan.w + gx;
            if (plan.streetKind[i] >= 0 && plan.level[i] != CityPlan.FREE) return new int[]{gx, gz};
        }
        return null;
    }

    private static void paved(Mob m, CityState.City city) {
        int[] s = street(city.plan, m.getBlockX() - city.x0, m.getBlockZ() - city.z0);
        if (s == null) return;
        BlockPos q = new BlockPos(city.x0 + s[0], city.plan.level[s[1] * city.plan.w + s[0]] + 1, city.z0 + s[1]);
        Entity on = m.getVehicle() != null ? m.getVehicle() : m;
        on.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, m.getYRot(), 0);
        Integrations.units().holdPosition(m, q);
    }

    private static void post(ServerLevel level, War w, ServerPlayer p, CityState.City city, SettlementState rome, BlockPos spot) {
        String faction = CivilService.romans(level);
        if (faction == null) return;
        double dx, dz;
        if (w.section < 2) {                                                                   // towards the gate
            var g = city.plan.wall.gates().get(w.gate);
            dx = city.x0 + g.x() - rome.center().getX();
            dz = city.z0 + g.z() - rome.center().getZ();
            if (Math.abs(dx) > Math.abs(dz)) { dx = Math.signum(dx); dz = 0; } else { dz = Math.signum(dz); dx = 0; }
        } else {
            dx = p.getX() - spot.getX();
            dz = p.getZ() - spot.getZ();
            double l = Math.max(1, Math.hypot(dx, dz));
            dx /= l;
            dz /= l;
        }
        UUID[] leader = new UUID[1];
        List<Mob> men = draw(level, w, "city" + w.section, spot, dx, dz, Math.max(1, w.city[w.section]), 0, w.section < 2 ? 5 : 7, CivilService.captain(p, w), w.section == 2, faction, Colours.BLUE, leader);
        if (men.isEmpty()) return;
        Set<UUID> ids = new LinkedHashSet<>();
        for (Mob m : men) {
            if (w.section < 2) {                                                               // nobody stands in a wall
                paved(m, city);
            }
            else {
                BlockPos q = beside(level, m.blockPosition(), spot.getY());
                m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, m.getYRot(), 0);
                Integrations.units().holdPosition(m, q);
            }
            ids.add(m.getUUID());
        }
        w.guards.put(w.section, ids);
        if (w.section == 2) w.leader = leader[0];
        title(p, Component.translatable("rebuildrome.civil.section." + w.section).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), Component.translatable("rebuildrome.civil.section." + w.section + ".sub", men.size()));
        RebuildRome.LOGGER.info("[Civil] section {} of Rome: {} men at {}", w.section, men.size(), spot.toShortString());
    }

    // ------------------------------------------------------------------ murderers

    private static void daggers(ServerLevel level, War w, ServerPlayer p) {
        if (!w.murderers.isEmpty()) {
            if (alive(level, w.murderers).findAny().isEmpty()) { w.murderers.clear(); CivilService.escaped(p, w); return; }
            alive(level, w.murderers).filter(m -> m.distanceTo(p) < 40).forEach(m -> {               // they want nobody else
                if (!p.isCreative() && m.getTarget() != p) m.setTarget(p);
                Integrations.units().holdPosition(m, p.blockPosition());
            });
            boolean day = level.getDayTime() % 24000 < 12500;
            if (p.isDeadOrDying() || day) { discard(level, w.murderers); if (p.isDeadOrDying()) CivilService.stabbed(p, w); }
            return;
        }
        long t = level.getDayTime() % 24000;
        if (w.daggers <= 0 || DiplomacyService.day(level) < w.night || t < 13500 || t > 21000 || p.isCreative() || p.isSleeping() || p.isPassenger() || level.random.nextInt(8) != 0) return;
        String none = CivilService.outlaws(level, p);
        var roles = roles().stream().filter(r -> r.id().equals("auxiliarii") || r.id().equals("velites")).toList();
        if (roles.isEmpty()) return;
        for (int i = 0; i < w.daggers; i++) for (int tries = 0; tries < 8; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 11 + level.random.nextDouble() * 5;
            BlockPos q = ground(level, p.getX() + Math.cos(a) * r, p.getZ() + Math.sin(a) * r, p.getBlockY());
            if (Math.abs(q.getY() - p.getBlockY()) > 4 || !level.isPositionEntityTicking(q)) continue;
            Mob m = Garrison.spawnUnit(level, roles.get(0), q, none);
            if (m == null) break;
            m.setCustomName(Component.translatable("rebuildrome.civil.murderer"));
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) m.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            tag(m, w, "dagger");
            Integrations.units().setAggressive(m);
            m.setTarget(p);
            w.murderers.add(m.getUUID());
            break;
        }
        if (w.murderers.isEmpty()) return;
        w.daggers = 0;
        CivilState.get(level).setDirty();
        title(p, Component.empty(), Component.translatable("rebuildrome.civil.daggers").withStyle(ChatFormatting.DARK_RED));
        level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_NEARBY_CLOSER, SoundSource.HOSTILE, 1, 1.4f);
    }

    // ------------------------------------------------------------------ signs on the screen

    static void title(ServerPlayer p, Component big, Component small) { io.github.iixtapout.rebuildrome.arena.ArenaMatch.show(p, big, small, 70); }

    private static void bar(ServerLevel level, War w, Component name, float share, BlockPos at, double seen) {
        ServerBossEvent b = BARS.computeIfAbsent(w.player, k -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
        b.setName(name);
        b.setProgress(Math.clamp(share, 0, 1));
        for (ServerPlayer q : level.players()) if (far(q, at) < seen) b.addPlayer(q); else b.removePlayer(q);
    }

    private static void unbar(War w) {
        ServerBossEvent b = BARS.remove(w.player);
        if (b != null) b.removeAllPlayers();
    }

    // ------------------------------------------------------------------ events

    /** Nobody is loaded from disk: the armies draw up again themselves. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !event.getEntity().getPersistentData().contains(TAG)) return;
        CompoundTag t = event.getEntity().getPersistentData().getCompound(TAG);
        UUID u = event.getEntity().getUUID();
        War w = t.hasUUID("war") ? CivilState.get(level).of(t.getUUID("war")) : null;
        boolean known = w != null && (w.allies.contains(u) || w.murderers.contains(u) || w.army != null && w.army.soldiers.contains(u) || w.guards.values().stream().anyMatch(s -> s.contains(u)) || t.getString("part").endsWith("+") && event.getEntity().isVehicle());
        if (!known) event.setCanceled(true);
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof ServerPlayer p) { CivilService.fell(level, p); return; }
        if (!event.getEntity().getPersistentData().contains(TAG)) return;
        CompoundTag t = event.getEntity().getPersistentData().getCompound(TAG);
        if (!t.hasUUID("war")) return;
        War w = CivilState.get(level).of(t.getUUID("war"));
        UUID u = event.getEntity().getUUID();
        ServerPlayer his = CivilService.observer != null && CivilService.observer.getUUID().equals(w.player) ? CivilService.observer : level.getServer().getPlayerList().getPlayer(w.player);
        if (w.allies.remove(u) && his != null && event.getEntity().getPersistentData().contains(LudusService.MAN))
            LudusService.fallen(his, event.getEntity().getPersistentData().getInt(LudusService.MAN));
        w.murderers.remove(u);
        if (w.army != null) w.army.soldiers.remove(u);
        w.guards.values().forEach(s -> s.remove(u));
    }
}
