package io.github.iixtapout.rebuildrome.military.campaign;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.WarRules;
import io.github.iixtapout.rebuildrome.diplomacy.WarSimulation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignState.Campaign;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignState.Phase;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Armies of realms at war. An army is data on the road; near a player it is there in person: a marching column with
 * riders in front and pack mules behind, a camp beside the road at night, a real battle at the gates of its target.
 * Without witnesses the numbers decide (ADR-0005, ADR-0007).
 */
public final class CampaignService {
    public static final String TAG = "rebuildrome_campaign";
    private static final int STEP = 20;
    private static final double APPEAR = 112, VANISH = 176;

    private CampaignService() {}

    // ------------------------------------------------------------------ setting out

    public static boolean inTheField(ServerLevel level, UUID attacker) {
        return CampaignState.get(level).campaigns().stream().anyMatch(c -> c.attacker.equals(attacker));
    }

    /** True while an army storms this settlement. */
    public static boolean storming(ServerLevel level, UUID settlement) {
        return CampaignState.get(level).campaigns().stream().anyMatch(c -> c.phase == Phase.ASSAULT && settlement.equals(c.target));
    }

    /** True while an army is on its way between these two. */
    public static boolean between(ServerLevel level, UUID a, UUID b) {
        return CampaignState.get(level).campaigns().stream().anyMatch(c -> c.target != null
                && (c.attacker.equals(a) && c.target.equals(b) || c.attacker.equals(b) && c.target.equals(a)));
    }

    public static boolean against(ServerLevel level, int colony) {
        return CampaignState.get(level).campaigns().stream().anyMatch(c -> c.target == null && c.colony == colony && c.phase != Phase.RETURN);
    }

    /** Sends an army against another settlement; empty if the realm already has one in the field. */
    public static Optional<Campaign> launch(ServerLevel level, SettlementState from, SettlementState to) {
        return launch(level, from, to.id(), 0, to.name(), to.center(), RoadState.settlementNode(to.id()), CampaignRules.men(from.rank()));
    }

    /** Sends an army against a colony of the player. */
    public static Optional<Campaign> launch(ServerLevel level, SettlementState from, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony) {
        return launch(level, from, colony, CampaignRules.men(from.rank()));
    }

    /** The same with a given number of men. */
    public static Optional<Campaign> launch(ServerLevel level, SettlementState from, io.github.iixtapout.rebuildrome.api.ColonyAccess.ColonyInfo colony, int men) {
        return launch(level, from, null, colony.id(), colony.name(), colony.center(), RoadState.colonyNode(colony.id()), men);
    }

    private static Optional<Campaign> launch(ServerLevel level, SettlementState from, UUID to, int colony, String name, BlockPos goal, String node, int men) {
        CampaignState st = CampaignState.get(level);
        if (st.campaigns().size() >= CampaignRules.MAX_CAMPAIGNS || inTheField(level, from.id()) || culture(from).isEmpty()) return Optional.empty();
        List<double[]> route = new ArrayList<>();
        route.add(new double[]{from.center().getX() + 0.5, from.center().getZ() + 0.5});
        var road = RoadService.route(level, RoadState.settlementNode(from.id()), node);
        road.ifPresent(route::addAll);
        route.add(new double[]{goal.getX() + 0.5, goal.getZ() + 0.5});
        Campaign c = new Campaign(UUID.randomUUID(), from.id(), to, colony, name, from.rank(), men, route, road.isPresent());
        c.done = Math.min(c.length * 0.4, 70);                         // it assembles before the walls
        c.enter(Phase.MARCH, level.getGameTime());
        st.add(c);
        long day = DiplomacyService.day(level);
        DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.campaign", from.name(), name);
        RebuildRome.LOGGER.info("[Campaign] {} sends {} men against {} ({} blocks, {})", from.name(), c.men, name, (int) c.length, c.road ? "road" : "no road");
        for (ServerPlayer p : concerned(level, c)) {
            double days = CampaignRules.days(c.length - c.done, c.road);
            p.sendSystemMessage(Component.translatable("rebuildrome.campaign.warning", from.name(), c.men, name,
                    String.format(java.util.Locale.ROOT, "%.1f", Math.max(0.1, days)),
                    Component.translatable("rebuildrome.compass." + RaidService.compass(from.center().getX() - goal.getX(), from.center().getZ() - goal.getZ())))
                    .withStyle(ChatFormatting.RED));
        }
        return Optional.of(c);
    }

    /** Players whose colony or province the army marches against. */
    private static List<ServerPlayer> concerned(ServerLevel level, Campaign c) {
        List<ServerPlayer> out = new ArrayList<>();
        DiplomacyState ds = DiplomacyState.get(level);
        String faction = c.target == null ? null : SettlementManager.get(level).get(c.target).map(SettlementState::factionId).orElse(null);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            String pf = ds.playerFaction(p.getUUID());
            if (c.target == null ? Integrations.colonies().isMember(level, c.colony, p) : pf != null && pf.equals(faction)) out.add(p);
        }
        return out;
    }

    private static Optional<CultureDefinition> culture(SettlementState s) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()));
    }

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        CampaignState st = CampaignState.get(level);
        if (st.campaigns().isEmpty() && st.abandoned().isEmpty()) return;
        long now = level.getGameTime();
        for (Campaign c : List.copyOf(st.campaigns())) {
            if (c.materialized && c.advancing() && c.halt == 0 && c.closedUp) c.done = Math.max(0, Math.min(c.length, c.done + c.direction() * c.pace()));
            if (now % STEP == 5) step(level, st, c, now);
        }
        if (now % 100 == 11) st.abandoned().removeIf(b -> {
            if (!ArmyCamp.loaded(level, b)) return false;
            ArmyCamp.strike(level, b);
            st.setDirty();
            return true;
        });
    }

    /** One second of a campaign. */
    public static void step(ServerLevel level, CampaignState st, Campaign c, long now) {
        var home = SettlementManager.get(level).get(c.attacker);
        if (home.isEmpty()) { end(level, st, c); return; }
        SettlementState from = home.get();
        c.done = Math.max(0, Math.min(c.length, c.done));
        double[] p = c.position();
        presence(level, c, from, p);
        if (c.materialized) {
            c.men = c.soldiers.size();
            if (c.men == 0) { beaten(level, st, c, from); return; }
            ranks(level, c, now);
        }
        st.setDirty();
        switch (c.phase) {
            case MARCH, RETURN -> march(level, st, c, from, p, now);
            case CAMP -> {
                if (!CampaignRules.night(level.getDayTime())) {
                    leaveCamp(level, st, c);
                    c.enter(c.afterCamp, now);
                }
            }
            case ASSAULT -> assault(level, st, c, from, now);
        }
    }

    private static void march(ServerLevel level, CampaignState st, Campaign c, SettlementState from, double[] p, long now) {
        boolean out = c.phase == Phase.MARCH;
        double left = out ? c.length - c.done : c.done;
        if (!c.materialized) c.done += c.direction() * c.pace() * STEP;
        if (out && !atWar(level, c, from)) {                           // peace was made meanwhile
            turnHome(level, c, now);
            return;
        }
        if (out && left <= (c.target == null ? CampaignRules.DEPLOY_COLONY : CampaignRules.DEPLOY_SETTLEMENT)) {
            c.enter(Phase.ASSAULT, now);
            c.lastFight = now;
            return;
        }
        if (!out && left <= 60) {
            RebuildRome.LOGGER.info("[Campaign] {} men of {} are home again", c.men, from.name());
            end(level, st, c);
            return;
        }
        if (CampaignRules.night(level.getDayTime()) && left > 130 && c.length - left > 60 && c.halt == 0) {
            c.afterCamp = c.phase;
            c.enter(Phase.CAMP, now);
            if (c.materialized) camp(level, c, from);
        }
    }

    private static boolean atWar(ServerLevel level, Campaign c, SettlementState from) {
        DiplomacyState ds = DiplomacyState.get(level);
        if (from.factionId() == null) return false;
        if (c.target != null) {
            var t = SettlementManager.get(level).get(c.target);
            return t.isPresent() && t.get().factionId() != null && !t.get().factionId().equals(from.factionId())
                    && ds.relation(from.factionId(), t.get().factionId()).war();
        }
        for (String pf : ds.playerFactionIds()) if (ds.relation(from.factionId(), pf).war()) return true;
        return false;
    }

    private static void turnHome(ServerLevel level, Campaign c, long now) {
        c.enter(Phase.RETURN, now);
        c.halt = 0;
        if (c.materialized) for (UUID u : c.soldiers) if (level.getEntity(u) instanceof Mob m) GoalSwap.giveBack(m, MarchGoal.class);
    }

    // ------------------------------------------------------------------ at the target

    private static void assault(ServerLevel level, CampaignState st, Campaign c, SettlementState from, long now) {
        if (c.target == null) { againstColony(level, st, c, from, now); return; }
        var t = SettlementManager.get(level).get(c.target);
        if (t.isEmpty() || !atWar(level, c, from)) { turnHome(level, c, now); return; }
        SettlementState to = t.get();
        long day = DiplomacyService.day(level);
        if (c.materialized && level.isLoaded(to.center())) {
            int[] g = Garrison.count(level, to.center(), to.id());
            int defenders = g[0] + g[1];
            // the column goes in through the gate; whoever holds the plaza for half a minute has the town
            boolean plaza = c.done > c.length - 6 && now - c.lastFight > 600;
            if (defenders > 0 && !plaza && now - c.since <= CampaignRules.BATTLE_LIMIT) return;
            boolean won = defenders == 0 || plaza || c.men / (double) c.full > defenders / (double) men(level, to);
            RebuildRome.LOGGER.info("[Campaign] battle of {} fought out: {} men left, {} defenders", to.name(), c.men, defenders);
            WarSimulation.outcome(level, day, won ? from : to, won ? to : from, won);
            turnHome(level, c, now);
            return;
        }
        if (now - c.since < 600) return;                               // half a minute of fighting nobody sees
        Random rnd = new Random(c.id.getLeastSignificantBits() ^ now);
        boolean won = WarRules.battle(CampaignRules.strength(c.tier, c.men),
                WarRules.strength(to.rank(), men(level, to)), rnd.nextDouble(), rnd.nextDouble()) > 0;
        if (c.materialized) dematerialize(level, c);
        c.men = CampaignRules.survivors(c.men, won);
        WarSimulation.outcome(level, day, won ? from : to, won ? to : from, won);
        if (c.men <= 0) end(level, st, c);
        else turnHome(level, c, now);
    }

    /** Before the player's colony: the army attacks as soon as somebody is at home; after two days it gives up. */
    private static void againstColony(ServerLevel level, CampaignState st, Campaign c, SettlementState from, long now) {
        var colony = Integrations.colonies().colonies(level).stream().filter(x -> x.id() == c.colony).findFirst();
        if (colony.isEmpty() || now - c.since > CampaignRules.PATIENCE || !atWar(level, c, from)) { turnHome(level, c, now); return; }
        BlockPos at = CampaignState.block(c.position());
        BlockPos center = colony.get().center();
        boolean home = level.players().stream().anyMatch(p -> Integrations.colonies().isMember(level, c.colony, p)
                && Math.hypot(p.getX() - center.getX(), p.getZ() - center.getZ()) < 130);
        if (!home || !level.isLoaded(at)) return;
        BlockPos origin = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        RaidState.Raid r = new RaidState.Raid(UUID.randomUUID(), c.colony, from.id(), DiplomacyService.day(level));
        r.men = c.men;
        RaidState.get(level).add(r);
        end(level, st, c);                                             // from here on it is a raid with the men of the army
        RaidService.start(level, r, colony.get(), from, origin);
    }

    /** The whole army has fallen on the march or before the walls. */
    private static void beaten(ServerLevel level, CampaignState st, Campaign c, SettlementState from) {
        long day = DiplomacyService.day(level);
        DiplomacyState ds = DiplomacyState.get(level);
        ds.addChronicle(day, "rebuildrome.chronicle.campaign_beaten", from.name(), c.targetName);
        from.setProsperity(0);
        if (c.target == null) io.github.iixtapout.rebuildrome.rome.civil.CivilService.march(level, from, c.colony, true);
        SettlementManager.get(level).setDirty();
        double[] p = c.position();
        for (ServerPlayer pl : level.players()) {
            if (Math.hypot(pl.getX() - p[0], pl.getZ() - p[1]) > 200) continue;
            int spoils = c.byPlayer ? io.github.iixtapout.rebuildrome.core.Pace.reward(c.full * io.github.iixtapout.rebuildrome.diplomacy.WarSpoils.PER_ATTACKER) : 0;
            pl.sendSystemMessage(Component.translatable(spoils > 0 ? "rebuildrome.campaign.beaten_reward" : "rebuildrome.campaign.beaten", from.name(), spoils)
                    .withStyle(ChatFormatting.GOLD));
            if (spoils == 0) continue;
            pl.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), spoils));
            String pf = ds.playerFaction(pl.getUUID()), saved = c.target == null ? null
                    : SettlementManager.get(level).get(c.target).map(SettlementState::factionId).orElse(null);
            if (pf != null && saved != null && !saved.equals(pf) && !ds.relation(pf, saved).war()) {   // they will not forget it
                var r = ds.relation(pf, saved);
                DiplomacyService.set(level, pf, saved, r.withReputation(r.reputation() + 15));
            }
        }
        RebuildRome.LOGGER.info("[Campaign] the army of {} against {} was wiped out", from.name(), c.targetName);
        end(level, st, c);
    }

    private static void end(ServerLevel level, CampaignState st, Campaign c) {
        leaveCamp(level, st, c);
        dematerialize(level, c);
        st.remove(c);
    }

    // ------------------------------------------------------------------ in person

    private static void presence(ServerLevel level, Campaign c, SettlementState from, double[] p) {
        double near = Double.MAX_VALUE;
        for (ServerPlayer pl : level.players()) if (!pl.isSpectator()) near = Math.min(near, Math.hypot(pl.getX() - p[0], pl.getZ() - p[1]));
        if (c.materialized) {
            if (near > VANISH && !c.pinned) dematerialize(level, c);
        } else if (near < APPEAR && level.isPositionEntityTicking(CampaignState.block(p))) {
            materialize(level, c, from);
            if (c.materialized && !c.sighted) {
                c.sighted = true;
                for (ServerPlayer pl : level.players())
                    if (Math.hypot(pl.getX() - p[0], pl.getZ() - p[1]) < APPEAR + 20)
                        pl.sendSystemMessage(Component.translatable(c.phase == Phase.RETURN ? "rebuildrome.campaign.sighted_home" : "rebuildrome.campaign.sighted",
                                from.name(), c.men, c.targetName).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** The army appears on the road (or in its camp). */
    public static void materialize(ServerLevel level, Campaign c, SettlementState from) {
        var culture = culture(from);
        if (c.materialized || culture.isEmpty() || c.men <= 0) return;
        c.materialized = true;
        c.soldiers.clear();
        c.train.clear();
        c.halt = 0;
        c.closedUp = true;
        var roles = culture.get().unitRoles().stream().filter(u -> u.minTier() <= Math.max(1, c.tier)).toList();
        var foot = roles.stream().filter(u -> !u.mounted()).toList();
        var horse = roles.stream().filter(CultureDefinition.UnitRole::mounted).toList();
        int riders = horse.isEmpty() ? 0 : CampaignRules.riders(c.men, from.culture().equals("scythian"));
        c.riders = riders;
        c.foot = c.men - riders;
        Random rnd = new Random(c.id.getMostSignificantBits());
        if (c.phase == Phase.CAMP) camp(level, c, from);
        for (int i = 0; i < c.men; i++) {
            var role = i < riders ? horse.get(i % horse.size()) : Garrison.pick(foot, i - riders);
            if (role == null) continue;
            Mob m = Garrison.spawnUnit(level, role, spot(level, c, i), from.factionId());
            if (m == null) continue;
            tag(m, c);
            c.soldiers.add(m.getUUID());
            Integrations.units().setAggressive(m);
            if (role.mounted()) {
                Mob h = Garrison.provide(level, m, role, rnd);
                if (h != null) {
                    tag(h, c);
                    c.train.add(h.getUUID());
                }
            }
        }
        int packs = Math.max(1, c.men / 8);
        for (int i = 0; i < packs; i++) {
            Mule mule = EntityType.MULE.spawn(level, spot(level, c, c.riders + c.foot + i), MobSpawnType.EVENT);
            if (mule == null) continue;
            mule.setTamed(true);
            mule.setChest(true);
            mule.equipSaddle(new ItemStack(net.minecraft.world.item.Items.SADDLE), null);
            mule.setPersistenceRequired();
            tag(mule, c);
            c.train.add(mule.getUUID());
        }
        if (c.soldiers.isEmpty()) { c.materialized = false; return; }
        if (c.phase == Phase.CAMP) quarters(level, c);
        else if (c.advancing()) ranks(level, c, level.getGameTime());
        RebuildRome.LOGGER.info("[Campaign] {} men of {} appear ({}, {} of {} blocks)", c.soldiers.size(), from.name(), c.phase, (int) c.done, (int) c.length);
    }

    /** Ground at the place of man {@code i} in the column or in the camp. */
    private static BlockPos spot(ServerLevel level, Campaign c, int i) {
        if (c.phase == Phase.CAMP && c.camp != null) return ArmyCamp.post(level, c.camp.center, i);
        double[] s = MarchGoal.place(c, i, 0);
        int x = (int) Math.floor(s[0]), z = (int) Math.floor(s[1]);
        if (!Chunks.readyAt(level, x, z)) { x = (int) Math.floor(c.position()[0]); z = (int) Math.floor(c.position()[1]); }
        return new BlockPos(x, RoadService.realColumn(level, x, z)[0] + 1, z);
    }

    private static void tag(Entity e, Campaign c) {
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("id", c.id.toString());
        e.getPersistentData().put(TAG, t);
    }

    static void dematerialize(ServerLevel level, Campaign c) {
        if (!c.materialized) return;
        c.men = c.soldiers.size();
        c.materialized = false;
        for (var set : List.of(c.soldiers, c.train)) {
            for (UUID u : List.copyOf(set)) if (level.getEntity(u) instanceof Entity e) e.discard();
            set.clear();
        }
    }

    /** Keeps the men at their places while they march; lets them fight as they like when an enemy is near. */
    private static void ranks(ServerLevel level, Campaign c, long now) {
        boolean fight = c.soldiers.stream().anyMatch(u -> level.getEntity(u) instanceof Mob m && fighting(m)), storm = c.phase == Phase.ASSAULT;
        if (fight) c.lastFight = now;
        if (fight && !storm) {                                         // attacked on the road: everybody turns against the enemy
            if (c.halt == 0) release(level, c);
            c.halt = 10;
            return;
        }
        if (c.halt > 0 && --c.halt > 0) return;
        if (c.phase == Phase.CAMP) { quarters(level, c); return; }
        if (!c.advancing()) return;
        int i = 0, marching = 0, behind = 0;
        for (UUID u : c.soldiers) {
            if (level.getEntity(u) instanceof Mob m) {
                // storming a town: whoever has an enemy before him fights, the others press on behind him
                if (storm && fighting(m)) release(m);
                else {
                    behind += enlist(m, c, i) ? 1 : 0;
                    marching++;
                }
            }
            i++;
        }
        int mule = 0;
        for (UUID u : c.train) if (level.getEntity(u) instanceof Mule m) enlist(m, c, c.riders + c.foot + mule++);
        c.closedUp = behind <= marching / 5;                           // the head waits for the rear
    }

    /** True if the man is far behind his place. */
    private static boolean enlist(Mob m, Campaign c, int index) {
        if (FormationService.of(m) != null) return true;               // still in the shield wall of the last fight
        if (GoalSwap.active(m) instanceof MarchGoal g) return g.lag > 7;
        GoalSwap.take(m, new MarchGoal(m, c, index));
        return true;
    }

    private static void release(ServerLevel level, Campaign c) {
        for (var set : List.of(c.soldiers, c.train)) for (UUID u : set)
            if (level.getEntity(u) instanceof Mob m) release(m);
    }

    private static void release(Mob m) {
        if (!(GoalSwap.active(m) instanceof MarchGoal g)) return;
        g.stop();
        GoalSwap.giveBack(m, MarchGoal.class);
    }

    private static boolean fighting(Mob m) {
        return m.getTarget() instanceof LivingEntity t && t.isAlive() && t.distanceTo(m) < 34;
    }

    // ------------------------------------------------------------------ night

    private static void camp(ServerLevel level, Campaign c, SettlementState from) {
        if (c.camp != null) return;
        double[] p = c.position(), d = MarchGoal.place(c, 0, 0);
        double yaw = Math.toDegrees(Math.atan2(-d[2], d[3]));
        String culture = hasTents(from.culture()) ? from.culture() : "gallic";
        c.camp = ArmyCamp.pitch(level, culture, c.men, p[0], p[1], yaw, 6 + c.full).orElse(null);
        RebuildRome.LOGGER.info("[Campaign] camp of {}: {}", from.name(), c.camp == null ? "no suitable ground, they rest by the road" : c.camp.center.toShortString() + ", " + c.camp.blocks() + " blocks");
        if (c.materialized) {
            release(level, c);
            quarters(level, c);
        }
    }

    private static boolean hasTents(String culture) {
        return io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load("rebuildrome/camp/" + culture + "_tent.blueprint").isPresent();
    }

    /** Everybody to his place for the night. */
    private static void quarters(ServerLevel level, Campaign c) {
        int i = 0;
        for (UUID u : c.soldiers) {
            if (level.getEntity(u) instanceof Mob m && m.getTarget() == null) {
                BlockPos at = c.camp != null ? ArmyCamp.post(level, c.camp.center, i) : spot(level, c, i);
                if (m.distanceToSqr(at.getX() + 0.5, m.getY(), at.getZ() + 0.5) > 9) Integrations.units().holdPosition(m, at);
            }
            i++;
        }
        if (c.camp == null) return;
        for (UUID u : c.train) if (level.getEntity(u) instanceof Mule m && m.distanceToSqr(c.camp.center.getCenter()) > 60)
            m.getNavigation().moveTo(c.camp.center.getX() + 3, c.camp.center.getY(), c.camp.center.getZ() + 6, 1.0);
    }

    private static void leaveCamp(ServerLevel level, CampaignState st, Campaign c) {
        if (c.camp == null) return;
        if (ArmyCamp.loaded(level, c.camp)) ArmyCamp.strike(level, c.camp);
        else st.abandoned().add(c.camp);
        c.camp = null;
        st.setDirty();
    }

    // ------------------------------------------------------------------ events

    /** Men and beasts of an army are never loaded from disk: the army puts them on the road again itself. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) return;
        var t = event.getEntity().getPersistentData();
        if (!t.contains(TAG)) return;
        Campaign c = CampaignState.get(level).byId(t.getCompound(TAG).getString("id"));
        UUID u = event.getEntity().getUUID();
        if (c == null || !c.materialized || !c.soldiers.contains(u) && !c.train.contains(u)) event.setCanceled(true);
    }

    public static void onDeath(LivingDeathEvent event) {
        var t = event.getEntity().getPersistentData();
        if (!t.contains(TAG) || !(event.getEntity().level() instanceof ServerLevel level)) return;
        Campaign c = CampaignState.get(level).byId(t.getCompound(TAG).getString("id"));
        if (c == null) return;
        c.soldiers.remove(event.getEntity().getUUID());
        c.train.remove(event.getEntity().getUUID());
        Entity by = event.getSource().getEntity();
        if (by instanceof Player || by instanceof Mob m && Integrations.units().owned(m)) c.byPlayer = true;
    }

    private static int men(ServerLevel level, SettlementState s) {
        int[] n = Garrison.strength(level, s);
        return n[0] + n[1];
    }
}
