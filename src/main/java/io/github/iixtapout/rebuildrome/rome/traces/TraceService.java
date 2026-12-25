package io.github.iixtapout.rebuildrome.rome.traces;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.arena.ArenaMatch;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.city.Avenue;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.field.TriumphState;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.life.Venue;
import io.github.iixtapout.rebuildrome.rome.traces.TraceRules.Work;
import io.github.iixtapout.rebuildrome.rome.traces.TraceState.Honour;
import io.github.iixtapout.rebuildrome.rome.traces.TraceState.Trace;
import io.github.iixtapout.rebuildrome.rome.traces.TraceState.Trophy;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player leaves behind in Rome (docs/systeme/spuren.md): statues, fountains and columns of his own along the broad streets, his name on the arches he
 * has passed under in triumph, and the arms of the peoples he has beaten on the Capitol.
 */
public final class TraceService {
    private TraceService() {}

    public static boolean on(ServerLevel level) { return RRConfig.ROME_TRACES.get() && city(level) != null; }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.trace." + key, args); }

    private static boolean no(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(t(key, args).withStyle(ChatFormatting.RED), true);
        return false;
    }

    private static CityState.City city(ServerLevel level) {
        CapitalState.Capital rome = CapitalService.rome(level);
        CityState.City c = rome == null || rome.settlement == null ? null : CityState.get(level).of(rome.settlement);
        return c == null || c.plan == null ? null : c;
    }

    // ------------------------------------------------------------------ places beside the streets

    private static Map<Integer, Avenue.Place> known = Map.of();
    private static CityPlan of;

    /** Where something can stand, by the column of the plan. */
    static Map<Integer, Avenue.Place> places(CityState.City c) {
        if (of != c.plan) {
            Map<Integer, Avenue.Place> m = new java.util.LinkedHashMap<>();
            for (Avenue.Place q : Avenue.places(c.plan)) m.put(q.item().z() * c.plan.w + q.item().x(), q);
            known = m;
            of = c.plan;
        }
        return known;
    }

    private static BlockPos ground(CityState.City c, Avenue.Item i) { return new BlockPos(c.x0 + i.x(), i.level(), c.z0 + i.z()); }

    private static int office(ServerPlayer p) { return SenateService.on(p.server.overworld()) ? SenateService.member(p).office + (SenateService.member(p).emperor && SenateService.member(p).office < 5 ? 1 : 0) : Math.max(1, SenateService.tier(p)); }

    private static int have(ServerPlayer p, boolean vain) { return (int) TraceState.get(p.serverLevel()).traces.stream().filter(x -> x.owner.equals(p.getUUID()) && (!vain || x.work.vain)).count(); }

    private static int triumphs(ServerPlayer p) { return TriumphState.get(p.serverLevel()).held(p.getUUID()); }

    private static int victories(ServerPlayer p) {
        String own = DiplomacyService.playerFaction(p).orElse("");
        return (int) io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(p.server.overworld()).all().stream().filter(s -> own.equals(s.factionId()) && !SenateService.isRome(s)).count() + triumphs(p);
    }

    /** Why this cannot be put up now, "" = it can. */
    private static String missing(ServerPlayer p, Work w) {
        if (p.getAbilities().instabuild) return "";
        if (office(p) < w.office) return "needs.office." + w.office;
        if (w == Work.COLUMN && victories(p) < TraceRules.VICTORIES) return "needs.victories";
        if (w == Work.RIDER && triumphs(p) < TraceRules.TRIUMPHS) return "needs.triumph";
        if (have(p, false) >= TraceRules.most(office(p))) return "needs.room";
        return "";
    }

    // ------------------------------------------------------------------ what he does

    /** {@code trace}, {@code trace set <column> <work>}, {@code trace remove <column>}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!RRConfig.ROME_TRACES.get()) return no(p, "off");
        if (!on(level)) return no(p, "no_rome");
        if (a.length < 3) return open(p);
        if (!SenateService.inRome(p)) return no(p, "far");
        CityState.City c = city(level);
        TraceState st = TraceState.get(level);
        int at = Integer.parseInt(a[2]);
        Avenue.Place q = places(c).get(at);
        Trace old = st.at(at);
        if (q == null) return false;
        if (a[1].equals("remove")) {
            if (old == null || !old.owner.equals(p.getUUID())) return false;
            st.traces.remove(old);
            st.setDirty();
            if (old.built) down(level, c, q, old);
            return open(p);
        }
        Work w = a.length > 3 ? Work.of(a[3]) : null;
        if (w == null || !a[1].equals("set")) return false;
        if (old != null) return no(p, "taken");
        if (w.room > q.room()) return no(p, "narrow." + w.room);
        String missing = missing(p, w);
        if (!missing.isEmpty()) return no(p, missing);
        int price = Pace.price(w.denarii);
        var coin = RRRegistries.DENARIUS.get();
        if (!p.getAbilities().instabuild) {
            if (p.getInventory().countItem(coin) < price) return no(p, "no_money");
            p.getInventory().clearOrCountMatchingItems(s -> s.is(coin), price, p.inventoryMenu.getCraftSlots());
        }
        Trace n = new Trace();
        n.owner = p.getUUID();
        n.name = p.getGameProfile().getName();
        n.work = w;
        n.at = at;
        n.turns = q.item().turns();
        n.instead = q.item().piece();
        n.lines = TraceRules.inscription(w, n.name, office(p), w == Work.RIDER ? triumphs(p) : victories(p));
        n.ready = DiplomacyService.day(level) + TraceRules.DAYS;
        st.traces.add(n);
        st.setDirty();
        p.sendSystemMessage(t("ordered", t("work." + w.id())).withStyle(ChatFormatting.GOLD));
        p.playNotifySound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.PLAYERS, 0.8f, 0.9f);
        return open(p);
    }

    // ------------------------------------------------------------------ stone and letters

    private static String key(Trace t) { return "rebuildrome_trace_" + t.at; }

    private static float yaw(int turns) { Direction d = Direction.SOUTH; for (int k = 0; k < (turns & 3); k++) d = d.getClockWise(); return d.toYRot(); }

    private static void up(ServerLevel level, CityState.City c, Avenue.Place q, Trace t) {
        BlockPos g = ground(c, q.item());
        var piece = Avenue.piece(level, t.work.piece, g, t.turns);
        if (piece == null) return;
        PlacementQueue.submit(level, PlacementQueue.sequence(List.of(Avenue.clear(level, t.instead, g, t.turns), piece, PlacementQueue.light(g, 14), PlacementQueue.once("letters", l -> inscribe(l, g, t)))));
    }

    private static void down(ServerLevel level, CityState.City c, Avenue.Place q, Trace t) {
        BlockPos g = ground(c, q.item());
        Letters.erase(level, key(t), g.getCenter(), 8);
        figures(level, g, t).forEach(ArmorStand::discard);
        var piece = Avenue.piece(level, t.instead, g, t.turns);
        PlacementQueue.submit(level, PlacementQueue.sequence(List.of(Avenue.clear(level, t.work.piece, g, t.turns), piece == null ? PlacementQueue.noop() : piece, PlacementQueue.light(g, 14))));
    }

    private static List<ArmorStand> figures(ServerLevel level, BlockPos g, Trace t) { return level.getEntitiesOfClass(ArmorStand.class, new AABB(g).inflate(3, 8, 3), e -> e.getTags().contains(key(t))); }

    private static void inscribe(ServerLevel level, BlockPos g, Trace t) {
        Letters.erase(level, key(t), g.getCenter(), 8);
        float yaw = yaw(t.turns);
        if (t.work == Work.STATUE) {
            figures(level, g, t).forEach(ArmorStand::discard);
            figure(level, new Vec3(g.getX() + 0.5, g.getY() + 4, g.getZ() + 0.5), yaw, t.owner, t.name, key(t));
        }
        double a = Math.toRadians(yaw), out = t.work == Work.FOUNTAIN ? 2.5 : 1.5;
        Vec3 face = new Vec3(g.getX() + 0.5 - Math.sin(a) * out, g.getY() + (t.work == Work.FOUNTAIN ? 1.5 : 2), g.getZ() + 0.5 + Math.cos(a) * out);
        if (t.work == Work.FOUNTAIN) Letters.write(level, key(t), face, yaw, List.of(String.join(" · ", t.lines)), 4.4, 0.5, 1);
        else Letters.write(level, key(t), face, yaw, t.lines, t.work == Work.RIDER ? 8.4 : 2.8, 1.8, 1);
    }

    // ------------------------------------------------------------------ the man himself

    private static final double SIZE = 2.4;
    /** Gilded from the shoulders to the feet; only the face has its colours, as the Romans liked it. */
    private static final String[] ROBE = {"antiquelegacy:celtic_tunic#E3B23C+antiquelegacy:antique_cloak_decoration#C48F24", "antiquelegacy:bronze_roman_greaves", "antiquelegacy:sandals"};

    /** An armour stand, larger than life, in gilded clothes and with the face of the player. */
    private static void figure(ServerLevel level, Vec3 at, float yaw, java.util.UUID owner, String name, String key) {
        ArmorStand s = EntityType.ARMOR_STAND.create(level);
        if (s == null) return;
        CompoundTag tag = new CompoundTag(), pose = new CompoundTag();
        s.addAdditionalSaveData(tag);
        tag.putBoolean("ShowArms", true);
        tag.putBoolean("NoBasePlate", true);
        tag.putInt("DisabledSlots", 4144959);
        pose.put("RightArm", angles(-20, 0, 6));                                          // a law in his hand, below the face
        pose.put("LeftArm", angles(-4, 0, -6));
        pose.put("LeftLeg", angles(-6, 0, -2));
        pose.put("RightLeg", angles(5, 0, 2));
        pose.put("Head", angles(-4, 8, 0));
        tag.put("Pose", pose);
        s.readAdditionalSaveData(tag);
        s.setInvulnerable(true);
        var size = s.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (size != null) size.setBaseValue(SIZE);
        s.moveTo(at.x, at.y, at.z, yaw, 0);
        s.setYBodyRot(yaw);
        s.setYHeadRot(yaw);
        for (String spec : ROBE) {
            var stack = UnitOutfitter.stack(spec);
            if (stack.getItem() instanceof net.minecraft.world.item.Equipable e) s.setItemSlot(e.getEquipmentSlot(), stack);
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        var head = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
        head.set(net.minecraft.core.component.DataComponents.PROFILE, p != null ? new net.minecraft.world.item.component.ResolvableProfile(p.getGameProfile())
                : new net.minecraft.world.item.component.ResolvableProfile(java.util.Optional.of(name), java.util.Optional.of(owner), new com.mojang.authlib.properties.PropertyMap()));
        s.setItemSlot(EquipmentSlot.HEAD, head);
        s.setItemSlot(EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER));
        s.addTag(key);
        level.addFreshEntity(s);
    }

    // ------------------------------------------------------------------ arches and trophies

    private static String key(Honour h) { return "rebuildrome_arch_" + h.arch(); }

    /** The name of the man who has just gone up to the Capitol in triumph is cut into the next arch on his way. */
    public static void triumph(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return;
        CityState.City c = city(level);
        TraceState st = TraceState.get(level);
        int free = -1;
        for (int k = 0; k < c.plan.arches.size() && free < 0; k++) { int n = k; if (st.honours.stream().noneMatch(h -> h.arch() == n)) free = k; }
        if (free < 0) return;                                                                  // all of them speak of somebody
        Honour h = new Honour(p.getUUID(), p.getGameProfile().getName(), free, TraceRules.arch(p.getGameProfile().getName(), triumphs(p)));
        st.honours.add(h);
        st.setDirty();
        var a = c.plan.arches.get(free);
        p.sendSystemMessage(t("arch", c.x0 + a.x(), c.z0 + a.z()).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.arch", p.getGameProfile().getName());
    }

    /** Both fronts of the attic: the gilded panels make way for letters on the red stone. */
    private static void inscribe(ServerLevel level, CityState.City c, Honour h) {
        var a = c.plan.arches.get(h.arch());
        int dx = Lot.DX[a.side()], dz = Lot.DZ[a.side()];
        for (int s = -1; s <= 1; s += 2) {
            for (int k = -3; k <= 3; k++) for (int y = 15; y <= 16; y++)
                level.setBlock(new BlockPos(c.x0 + a.x() + dx * 3 * s + dz * k, a.level() + y, c.z0 + a.z() + dz * 3 * s + dx * k), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            float yaw = Direction.getNearest(dx * s, 0, dz * s).toYRot();
            Letters.write(level, key(h), new Vec3(c.x0 + a.x() + 0.5 + dx * s * 2.5, a.level() + 16, c.z0 + a.z() + 0.5 + dz * s * 2.5), yaw, h.lines(), 6.7, 1.9, 2);
        }
    }

    /** Somebody has taken a town: the arms of its people go to the Capitol, once for every people. */
    public static void conquered(ServerPlayer p, String culture) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return;
        String people = culture.substring(culture.indexOf(':') + 1);
        TraceState st = TraceState.get(level);
        if (people.equals("roman") || st.trophies.size() >= TraceRules.TROPHIES || st.trophies.stream().anyMatch(x -> x.people().equals(people) && x.owner().equals(p.getUUID()))) return;
        st.trophies.add(new Trophy(p.getUUID(), p.getGameProfile().getName(), people, DiplomacyService.day(level)));
        st.setDirty();
        p.sendSystemMessage(t("trophy", t("people." + people)).withStyle(ChatFormatting.GOLD));
    }

    private static final String TROPHY = "rebuildrome_trophy_";

    private static Vec3 spot(Venue v, int n) { return v.at(n % 2 == 0 ? 6.5 : 42.5, 14, 42.5 - (n / 2) * 3); }

    private static void hang(ServerLevel level, Venue v, Trophy x, int n) {
        Vec3 at = spot(v, n);
        BlockPos foot = BlockPos.containing(at).below();
        String key = TROPHY + n;
        level.getEntitiesOfClass(ArmorStand.class, new AABB(foot).inflate(2), e -> e.getTags().contains(key)).forEach(ArmorStand::discard);
        Letters.erase(level, key, at, 2);
        level.setBlock(foot, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        ArmorStand s = EntityType.ARMOR_STAND.create(level);
        if (s == null) return;
        CompoundTag tag = new CompoundTag(), pose = new CompoundTag();
        s.addAdditionalSaveData(tag);
        tag.putBoolean("ShowArms", true);
        tag.putBoolean("NoBasePlate", true);
        tag.putInt("DisabledSlots", 4144959);
        pose.put("LeftArm", angles(-35, 0, -14));
        pose.put("RightArm", angles(-18, 0, 12));
        tag.put("Pose", pose);
        s.readAdditionalSaveData(tag);
        s.setInvulnerable(true);
        float yaw = v.yaw(n % 2 == 0 ? -90 : 90);
        s.moveTo(at.x, at.y, at.z, yaw, 0);
        s.setYBodyRot(yaw);
        s.setYHeadRot(yaw);
        arms(level, x.people()).forEach(s::setItemSlot);
        s.addTag(key);
        level.addFreshEntity(s);
        double a = Math.toRadians(yaw);
        Letters.write(level, key, new Vec3(at.x - Math.sin(a) * 0.5, at.y - 0.5, at.z + Math.cos(a) * 0.5), yaw, List.of(TraceRules.over(x.people())), 0.94, 0.5, 0.6f);
    }

    private static ListTag angles(float... f) {
        ListTag l = new ListTag();
        for (float x : f) l.add(net.minecraft.nbt.FloatTag.valueOf(x));
        return l;
    }

    /** What the best of them wear. */
    private static Map<EquipmentSlot, net.minecraft.world.item.ItemStack> arms(ServerLevel level, String people) {
        Map<EquipmentSlot, net.minecraft.world.item.ItemStack> out = new java.util.EnumMap<>(EquipmentSlot.class);
        var roles = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, people)).map(CultureDefinition::unitRoles).orElse(List.of());
        var best = roles.stream().filter(r -> !r.mounted()).max(java.util.Comparator.comparingInt(r -> (r.elite() ? 10 : 0) + r.minTier())).orElse(null);
        if (best == null || !(BuiltInRegistries.ENTITY_TYPE.get(best.entity()).create(level) instanceof Mob m)) return out;
        UnitOutfitter.outfit(m, best, people.hashCode());
        for (EquipmentSlot e : EquipmentSlot.values()) if (!m.getItemBySlot(e).isEmpty()) out.put(e, m.getItemBySlot(e).copy());
        return out;
    }

    // ------------------------------------------------------------------ as long as somebody is there

    private static final Set<Integer> WORKING = new HashSet<>();

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 17) return;
        ServerLevel level = event.getServer().overworld();
        if (!on(level)) return;
        TraceState st = TraceState.get(level);
        List<ServerPlayer> guests = st.traces.isEmpty() && st.honours.isEmpty() && st.trophies.isEmpty() ? List.of() : RomeDays.players(level).stream().filter(SenateService::inRome).toList();
        if (guests.isEmpty()) return;
        CityState.City c = city(level);
        long day = DiplomacyService.day(level);
        for (Trace t : st.traces) {
            Avenue.Place q = places(c).get(t.at);
            if (q == null) continue;
            BlockPos g = ground(c, q.item());
            if (!ready(level, g, guests, 96)) continue;
            if (!t.built && day >= t.ready && WORKING.add(t.at)) {
                up(level, c, q, t);
                t.built = true;
                st.setDirty();
                continue;
            }
            if (!t.built) continue;
            if (!WORKING.contains(t.at) && (!Letters.written(level, key(t), g.getCenter(), 8) || t.work == Work.STATUE && figures(level, g, t).isEmpty())) inscribe(level, g, t);
            if (!t.seen) for (ServerPlayer p : guests) if (p.getUUID().equals(t.owner) && p.distanceToSqr(g.getCenter()) < 26 * 26) unveil(level, p, g, t);
        }
        WORKING.removeIf(k -> { Trace t = st.at(k); Avenue.Place q = places(c).get(k); return t == null || q == null || Letters.written(level, key(t), ground(c, q.item()).getCenter(), 8); });
        for (Honour h : st.honours) if (h.arch() < c.plan.arches.size()) {
            var a = c.plan.arches.get(h.arch());
            BlockPos g = new BlockPos(c.x0 + a.x(), a.level() + 16, c.z0 + a.z());
            if (ready(level, g, guests, 110) && !Letters.written(level, key(h), g.getCenter(), 6)) inscribe(level, c, h);
        }
        Venue v = st.trophies.isEmpty() ? null : Venue.of(level, Venue.CAPITOL);
        if (v != null) for (int n = 0; n < st.trophies.size(); n++) {
            Vec3 at = spot(v, n);
            String key = TROPHY + n;
            if (ready(level, BlockPos.containing(at), guests, 80) && level.getEntitiesOfClass(ArmorStand.class, AABB.ofSize(at, 3, 4, 3), e -> e.getTags().contains(key)).isEmpty()) hang(level, v, st.trophies.get(n), n);
        }
    }

    /** Somebody is near enough, and everything there is loaded, people and letters included. */
    private static boolean ready(ServerLevel level, BlockPos at, List<ServerPlayer> guests, double near) {
        if (guests.stream().noneMatch(p -> Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < near)) return false;
        for (int x = -8; x <= 8; x += 16) for (int z = -8; z <= 8; z += 16) {
            BlockPos q = at.offset(x, 0, z);
            if (!level.isPositionEntityTicking(q) || !level.areEntitiesLoaded(ChunkPos.asLong(q))) return false;
        }
        return true;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        WORKING.clear();
        known = Map.of();
        of = null;
    }

    /** The cloth falls. */
    private static void unveil(ServerLevel level, ServerPlayer p, BlockPos g, Trace t) {
        t.seen = true;
        TraceState.get(level).setDirty();
        ArenaMatch.show(p, t("unveiled").withStyle(ChatFormatting.GOLD), t("work." + t.work.id()), 70);
        level.playSound(null, g, RRSounds.FANFARE.get(), SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, g.getX() + 0.5, g.getY() + 9, g.getZ() + 0.5, 120, 3, 1.5, 3, 0.01);
        level.sendParticles(ParticleTypes.CLOUD, g.getX() + 0.5, g.getY() + 3, g.getZ() + 0.5, 30, 1.2, 1.5, 1.2, 0.02);
        if (SenateService.on(level)) {
            var m = SenateService.member(p);
            int envy = TraceRules.envy(t.work, office(p), have(p, true) - (t.work.vain ? 1 : 0));
            MutableComponent s = t("effect." + t.work.id());
            switch (t.work) {
                case FOUNTAIN -> { m.favour(Party.POPULARES, 8); m.standing(2 * RRConfig.SENATE_SPEED.get()); }
                case STATUE -> { m.standing(3 * RRConfig.SENATE_SPEED.get()); m.favour(Party.POPULARES, 3); }
                case COLUMN -> { m.standing(3 * RRConfig.SENATE_SPEED.get()); m.favour(Party.MILITARES, 8); }
                case RIDER -> { m.standing(5 * RRConfig.SENATE_SPEED.get()); m.favour(Party.MILITARES, 6); }
            }
            if (envy > 0) { m.favour(Party.OPTIMATES, -envy); s.append(" ").append(t("envy", envy)); }
            SenateState.get(level).setDirty();
            p.sendSystemMessage(s.withStyle(ChatFormatting.GOLD));
        }
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.trace." + t.work.id(), p.getGameProfile().getName());
    }

    /** What somebody says who walks past a monument, null if there is none near. */
    public static Component gossip(ServerLevel level, ServerPlayer p) {
        CityState.City c = on(level) ? city(level) : null;
        if (c == null) return null;
        for (Trace t : TraceState.get(level).traces) {
            Avenue.Place q = t.built ? places(c).get(t.at) : null;
            if (q != null && p.distanceToSqr(ground(c, q.item()).getCenter()) < 22 * 22) return t.owner.equals(p.getUUID()) ? t("talk." + t.work.id() + "." + level.random.nextInt(2)) : t("talk.other", t.name);
        }
        return null;
    }

    // ------------------------------------------------------------------ the menu

    private static final Map<String, String> LANDMARKS = Map.of("rome:forum/forum_romanum", "forum", "rome:ludi/colosseum", "colosseum", "rome:ludi/circus_maximus", "circus", "rome:forum/capitolium", "capitol", "rome:campus/pantheum", "pantheon");

    static boolean open(ServerPlayer p) { return RomeNetwork.page(p, "traces", menu(p)); }

    static CompoundTag menu(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        CityState.City c = city(level);
        TraceState st = TraceState.get(level);
        CityPlan plan = c.plan;
        CompoundTag t = new CompoundTag();
        t.putIntArray("size", new int[]{plan.w, plan.d});
        t.putIntArray("me", new int[]{p.getBlockX() - c.x0, p.getBlockZ() - c.z0});
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        t.putInt("have", have(p, false));
        t.putInt("most", TraceRules.most(office(p)));
        t.putInt("statues", have(p, true));
        t.putInt("office", office(p));
        t.putBoolean("senate", SenateService.on(level));
        t.putBoolean("here", SenateService.inRome(p));
        int[] streets = new int[plan.promenades.size() * 4], houses = new int[plan.lots.size() * 4];
        for (int k = 0; k < plan.promenades.size(); k++) rect(streets, k, plan.promenades.get(k).rect());
        ListTag marks = new ListTag();
        for (int k = 0; k < plan.lots.size(); k++) {
            Lot l = plan.lots.get(k);
            rect(houses, k, l.rect());
            String name = LANDMARKS.get(l.wish().id());
            if (name == null) continue;
            CompoundTag m = new CompoundTag();
            m.putString("name", name);
            m.putIntArray("rect", new int[]{l.rect().minX(), l.rect().minZ(), l.rect().maxX(), l.rect().maxZ()});
            marks.add(m);
        }
        t.putIntArray("streets", streets);
        t.putIntArray("houses", houses);
        t.put("marks", marks);
        ListTag places = new ListTag();
        for (var e : places(c).entrySet()) {
            Avenue.Place q = e.getValue();
            Trace x = st.at(e.getKey());
            CompoundTag m = new CompoundTag();
            m.putInt("at", e.getKey());
            m.putIntArray("xz", new int[]{q.item().x(), q.item().z()});
            m.putInt("room", q.room());
            m.putString("piece", q.item().piece());
            if (x != null) {
                m.putBoolean("mine", x.owner.equals(p.getUUID()));
                m.putString("owner", x.name);
                m.putString("work", x.work.id());
                m.putBoolean("built", x.built);
                m.putString("lines", String.join("\n", x.lines));
            }
            places.add(m);
        }
        t.put("places", places);
        ListTag works = new ListTag();
        for (Work w : Work.values()) {
            CompoundTag m = new CompoundTag();
            m.putString("id", w.id());
            m.putInt("price", Pace.price(w.denarii));
            m.putInt("room", w.room);
            m.putString("missing", missing(p, w));
            m.putInt("envy", SenateService.on(level) ? TraceRules.envy(w, office(p), have(p, true)) : 0);
            m.putString("lines", String.join("\n", TraceRules.inscription(w, p.getGameProfile().getName(), office(p), w == Work.RIDER ? Math.max(1, triumphs(p)) : victories(p))));
            works.add(m);
        }
        t.put("works", works);
        t.putInt("arches", (int) st.honours.stream().filter(h -> h.owner().equals(p.getUUID())).count());
        t.putInt("trophies", (int) st.trophies.stream().filter(h -> h.owner().equals(p.getUUID())).count());
        return t;
    }

    private static void rect(int[] out, int k, Rect r) {
        out[k * 4] = r.minX();
        out[k * 4 + 1] = r.minZ();
        out[k * 4 + 2] = r.maxX();
        out[k * 4 + 3] = r.maxZ();
    }
}
