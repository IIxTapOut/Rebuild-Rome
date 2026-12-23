package io.github.iixtapout.rebuildrome.bandits;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells;
import io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Bandit camps: generated while exploring (own world cells, away from settlements, colonies and the spawn), manned by
 * Recruits units of the faction "Latrones" which is the enemy of every realm and player. Aggressive bandits attack
 * players and foreign soldiers but leave animals and villagers alone. When the last bandit has fallen the camp is
 * cleared: chronicle, reputation with the settlements nearby, the loot chests are the reward; the leader drops denarii.
 */
public final class BanditService {
    /** Persistent tag on every bandit. */
    public static final String TAG = "rebuildrome_bandit";
    public static final String FACTION_NAME = "Latrones";
    private static final int CHECK = 100, RADIUS = 13, SALT = 7;

    private record Role(String entity, List<String> loadout, boolean leader) {}

    /**
     * Bandits wear what they stole: every piece is drawn from these pools, so no two look alike (Finn 21.12.:
     * looted gear). Empty string = nothing in that slot.
     */
    private static final String AL = "antiquelegacy:";
    private static final List<String> HELMETS = List.of(AL + "weathered_corinthian_helmet", AL + "bronze_montefortino_helmet",
            AL + "phrygian_cap", AL + "short_phrygian_cap", AL + "celtic_montefortino_helmet", AL + "bronze_pilos", "", "", "minecraft:leather_helmet");
    private static final List<String> CHESTS = List.of(AL + "celtic_tunic#6B5A45", AL + "celtic_tunic#4A4038", AL + "linothorax",
            AL + "scale_thorax", AL + "celtic_tunic+" + AL + "fur_cloak_decoration#5A4A3A", "minecraft:leather_chestplate", AL + "hamata");
    private static final List<String> LEGS = List.of(AL + "brown_celtic_pants", AL + "black_celtic_pants", AL + "celtic_pants",
            AL + "bronze_roman_greaves", "");
    private static final List<String> FEET = List.of(AL + "celtic_tunic_boots", AL + "sandals", "");
    private static final List<String> WEAPONS = List.of(AL + "iron_antique_dagger", AL + "iron_sica", AL + "iron_antique_spear",
            AL + "iron_celtic_sword", "minecraft:iron_axe", AL + "iron_single_edged_sword");
    private static final List<String> SHIELDS = List.of(AL + "pelta", AL + "bronze_tureos", "", "");
    private static final Role LEADER = new Role("recruits:recruit_shieldman", List.of(
            AL + "weathered_corinthian_helmet+" + AL + "greek_crest_decoration#1E1A18",
            AL + "scale_thorax+" + AL + "fur_cloak_decoration#3A3028", AL + "greek_greaves", AL + "sandals",
            AL + "iron_rhomphaia"), true);

    private static Role randomBandit(Random rnd) {
        boolean archer = rnd.nextInt(4) == 0;
        List<String> gear = new java.util.ArrayList<>();
        for (List<String> pool : List.of(HELMETS, CHESTS, LEGS, FEET)) gear.add(pool.get(rnd.nextInt(pool.size())));
        gear.add(archer ? "minecraft:bow" : WEAPONS.get(rnd.nextInt(WEAPONS.size())));
        if (!archer) gear.add(SHIELDS.get(rnd.nextInt(SHIELDS.size())));
        gear.removeIf(String::isEmpty);
        return new Role(archer ? "recruits:bowman" : "recruits:recruit", gear, false);
    }

    private BanditService() {}

    // ------------------------------------------------------------------ generation

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK != 0) return;
        if (RRConfig.BANDITS_ENABLED.get()) {
            int spacing = RRConfig.BANDIT_SPACING.get();
            for (ServerPlayer p : level.players()) {
                int pcx = SettlementCells.cellOf(p.getBlockX(), spacing), pcz = SettlementCells.cellOf(p.getBlockZ(), spacing);
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) tryCell(level, p, pcx + dx, pcz + dz, spacing);
            }
        }
        update(level);
    }

    private static void tryCell(ServerLevel level, ServerPlayer player, int cx, int cz, int spacing) {
        BanditState st = BanditState.get(level);
        long key = SettlementCells.key(cx, cz);
        if (st.isCellProcessed(key)) return;
        long seed = level.getSeed() ^ 0x6A09E667L;
        int[] c = SettlementCells.candidate(cx, cz, spacing, seed);
        if (Math.hypot(player.getX() - c[0], player.getZ() - c[1]) > 140) return;
        if (!Chunks.ready(level, c[0] - 20, c[1] - 20, c[0] + 20, c[1] + 20)) return;
        st.markCellProcessed(key);
        if (SettlementCells.roll(cx, cz, seed, SALT) > RRConfig.BANDIT_CHANCE.get()) return;
        BlockPos spawn = level.getSharedSpawnPos();
        if (Math.hypot(c[0] - spawn.getX(), c[1] - spawn.getZ()) < 300) return;
        if (SettlementSpawner.tooCloseToColony(level, c[0], c[1])) return;
        if (io.github.iixtapout.rebuildrome.capital.CapitalService.reserved(level, c[0], c[1], 20)) return;
        for (SettlementState s : SettlementManager.get(level).all())
            if (Math.hypot(s.center().getX() - c[0], s.center().getZ() - c[1]) < 160) return;
        found(level, new BlockPos(c[0], 0, c[1]), new Random(seed ^ key));
    }

    /** Builds a camp at (x, z) if the ground is fit and populates it; returns the camp. */
    public static Optional<BanditState.Camp> found(ServerLevel level, BlockPos xz, Random rnd) {
        int[] heights = new int[25];
        int i = 0, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int dx = -12; dx <= 12; dx += 6)
            for (int dz = -12; dz <= 12; dz += 6) {
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xz.offset(dx, 0, dz));
                heights[i++] = top.getY();
                min = Math.min(min, top.getY());
                max = Math.max(max, top.getY());
                if (!level.getFluidState(top.below()).isEmpty()) return Optional.empty();
            }
        if (max - min > 5) return Optional.empty();
        BlockPos probe = new BlockPos(xz.getX(), min, xz.getZ());
        var biome = level.getBiome(probe);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) return Optional.empty();
        java.util.Arrays.sort(heights);
        int y = heights[heights.length / 2] - 1;                    // ground layer = the median surface block
        var bp = BlueprintLocator.load("rebuildrome/bandits/castra_latronum.blueprint");
        if (bp.isEmpty()) return Optional.empty();
        BlockPos anchor = new BlockPos(xz.getX() - bp.get().sizeX() / 2, y, xz.getZ() - bp.get().sizeZ() / 2);
        Rotation rot = Rotation.values()[rnd.nextInt(4)];
        BlueprintPlacer.place(level, bp.get(), anchor, rot);
        BlockPos center = new BlockPos(xz.getX(), y + 1, xz.getZ());
        BanditState.Camp camp = new BanditState.Camp(UUID.randomUUID(), center, DiplomacyService.day(level));
        // loot in the chests (the rotation moved them, so search the area)
        ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "chests/bandit_camp"));
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-RADIUS, -2, -RADIUS), center.offset(RADIUS, 4, RADIUS)))
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity chest && level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.CHEST))
                chest.setLootTable(loot, rnd.nextLong());
        populate(level, camp, rnd);
        BanditState.get(level).add(camp);
        RebuildRome.LOGGER.info("Bandit camp at {}", center);
        return Optional.of(camp);
    }

    private static void populate(ServerLevel level, BanditState.Camp camp, Random rnd) {
        Optional<String> faction = banditFaction(level);
        int n = 4 + rnd.nextInt(3);
        for (int k = 0; k <= n; k++) {
            Role role = k == 0 ? LEADER : randomBandit(rnd);
            double a = rnd.nextDouble() * Math.PI * 2;
            int r = k == 0 ? 2 : 4 + rnd.nextInt(6);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    camp.center.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(role.entity())).orElse(null);
            if (type == null) continue;
            var e = type.spawn(level, at, MobSpawnType.STRUCTURE);
            if (!(e instanceof Mob mob)) continue;
            io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(mob, role.loadout());
            if (role.leader()) {
                var hp = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) { hp.setBaseValue(36); mob.setHealth(36); }
            }
            mob.setPersistenceRequired();
            mob.setCustomName(Component.translatable(role.leader() ? "rebuildrome.unit.bandit_leader" : "rebuildrome.unit.bandit"));
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("camp", camp.id.toString());
            t.putBoolean("leader", role.leader());
            mob.getPersistentData().put(TAG, t);
            faction.ifPresent(f -> Integrations.factions().assignToFaction(mob, f));
            Integrations.units().holdPosition(mob, at);
            Integrations.units().setAggressive(mob);
        }
    }

    /** The bandits' faction, at war with every realm and every player faction. */
    public static Optional<String> banditFaction(ServerLevel level) {
        Optional<String> f = Integrations.factions().createAiFaction(FACTION_NAME, "bandit");
        f.ifPresent(id -> {
            for (SettlementState s : SettlementManager.get(level).all())
                if (s.factionId() != null) Integrations.factions().setRelation(id, s.factionId(), io.github.iixtapout.rebuildrome.api.FactionAccess.Relation.ENEMY);
            for (String pf : DiplomacyState.get(level).playerFactionIds())
                Integrations.factions().setRelation(id, pf, io.github.iixtapout.rebuildrome.api.FactionAccess.Relation.ENEMY);
        });
        return f;
    }

    // ------------------------------------------------------------------ camps over time

    public static void update(ServerLevel level) {
        BanditState st = BanditState.get(level);
        for (BanditState.Camp c : List.copyOf(st.camps())) {
            if (c.cleared || !level.isLoaded(c.center)) continue;
            ServerPlayer near = level.getServer().getPlayerList().getPlayers().stream()
                    .filter(p -> p.level() == level && p.distanceToSqr(c.center.getX(), c.center.getY(), c.center.getZ()) < 48 * 48)
                    .findFirst().orElse(null);
            if (!c.discovered && near != null) {
                c.discovered = true;
                st.setDirty();
                near.sendSystemMessage(Component.translatable("rebuildrome.bandits.discovered").withStyle(ChatFormatting.RED));
                io.github.iixtapout.rebuildrome.map.MapService.send(near);
            }
            if (alive(level, c) > 0) continue;
            c.cleared = true;
            st.setDirty();
            onCleared(level, c, near);
        }
    }

    public static int alive(ServerLevel level, BanditState.Camp c) {
        return level.getEntitiesOfClass(Mob.class, new AABB(c.center).inflate(64), m -> m.isAlive()
                && m.getPersistentData().getCompound(TAG).getString("camp").equals(c.id.toString())).size();
    }

    private static void onCleared(ServerLevel level, BanditState.Camp c, ServerPlayer hero) {
        long day = DiplomacyService.day(level);
        String who = hero != null ? hero.getGameProfile().getName() : "?";
        String near = SettlementManager.get(level).all().stream()
                .min(java.util.Comparator.comparingDouble(s -> s.center().distSqr(c.center))).map(SettlementState::name).orElse("?");
        DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.bandits_cleared", who, near);
        if (hero != null) {
            io.github.iixtapout.rebuildrome.skill.Deeds.count(hero, "camps");
            hero.sendSystemMessage(Component.translatable("rebuildrome.bandits.cleared").withStyle(ChatFormatting.GOLD));
            var pf = DiplomacyService.playerFaction(hero);
            pf.ifPresent(f -> {
                for (SettlementState s : SettlementManager.get(level).all()) {
                    if (s.factionId() == null || s.center().distSqr(c.center) > 400 * 400) continue;
                    var r = DiplomacyState.get(level).relation(f, s.factionId());
                    DiplomacyService.set(level, f, s.factionId(), r.withReputation(r.reputation() + 8));
                }
            });
            io.github.iixtapout.rebuildrome.map.MapService.send(hero);
        }
        io.github.iixtapout.rebuildrome.quest.QuestService.onCampCleared(level, c.id, hero);
        RebuildRome.LOGGER.info("Bandit camp at {} cleared by {}", c.center, who);
    }

    /** Bandits drop denarii (the leader more). */
    public static void onDrops(LivingDropsEvent event) {
        var tag = event.getEntity().getPersistentData().getCompound(TAG);
        if (tag.isEmpty()) return;
        var rnd = event.getEntity().getRandom();
        if (tag.getBoolean("leader") && rnd.nextInt(5) < 2)                       // robbers know where the rich dead lie
            event.getDrops().add(new ItemEntity(event.getEntity().level(), event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), new ItemStack(RRRegistries.OLD_MAP.get())));
        int n = tag.getBoolean("leader") ? 8 + rnd.nextInt(8) : rnd.nextInt(4);
        if (n <= 0) return;
        var e = event.getEntity();
        event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), new ItemStack(RRRegistries.DENARIUS.get(), n)));
    }
}
