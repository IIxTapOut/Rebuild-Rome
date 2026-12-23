package io.github.iixtapout.rebuildrome.tomb;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.map.MapService;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells;
import io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainApplier;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Old tombs and ruins (docs/systeme/graeber.md): built while exploring, full of traps and treasure. Whoever sneaks sets off
 * no trap. At the sarcophagus the guardian rises, and he carries one of the legends of the world.
 */
public final class TombService {
    private TombService() {}

    /** On guards and guardians: id of the tomb, and whether he is the guardian. */
    public static final String TAG = "rebuildrome_tomb";
    private static final int CHECK = 100, SALT = 31;
    private static final long SEED = 0x7A3C5E19B24DL;

    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<BlockPos, Long> FIRED = new HashMap<>();
    /** Weak floors that have begun to crack, and when they fall. */
    private static final Map<BlockPos, Long> CRACKING = new HashMap<>();

    // ------------------------------------------------------------------ where they are

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % CHECK == 37 && RRConfig.TOMBS_ENABLED.get()) {
            int spacing = RRConfig.TOMB_SPACING.get();
            for (ServerPlayer p : level.players()) {
                int cx = SettlementCells.cellOf(p.getBlockX(), spacing), cz = SettlementCells.cellOf(p.getBlockZ(), spacing);
                for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) tryCell(level, p, cx + dx, cz + dz, spacing);
            }
        }
        TombState st = TombState.get(level);
        for (ServerPlayer p : level.players())
            if (!p.isSpectator()) for (TombState.Tomb t : st.tombs()) if (t.contains(p.blockPosition(), 1)) traps(level, p);
        if (!CRACKING.isEmpty()) collapse(level, now);
        if (now % 10 == 3) for (TombState.Tomb t : List.copyOf(st.tombs())) if (!t.cleared && level.isLoaded(t.center)) update(level, st, t);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        BARS.clear();
        FIRED.clear();
        CRACKING.clear();
    }

    private static long worldSeed(ServerLevel level) { return level.getSeed() ^ SEED; }

    private static void tryCell(ServerLevel level, ServerPlayer player, int cx, int cz, int spacing) {
        TombState st = TombState.get(level);
        long key = SettlementCells.key(cx, cz);
        if (st.processed(key)) return;
        int[] c = SettlementCells.candidate(cx, cz, spacing, worldSeed(level));
        if (Math.hypot(player.getX() - c[0], player.getZ() - c[1]) > 150) return;
        if (!Chunks.ready(level, c[0] - 40, c[1] - 40, c[0] + 40, c[1] + 40)) return;
        st.mark(key);
        UUID mapped = st.promised().remove(key);
        if (mapped == null && !wanted(level, cx, cz, c)) return;
        Random rnd = new Random(worldSeed(level) ^ key);
        if (mapped != null) st.marks().remove(mapped);
        // what a map has promised must be there: the neighbourhood is searched and the ground taken as it is
        for (int n = 0; n < (mapped != null ? 25 : 4); n++) {
            int x = c[0] + (n == 0 ? 0 : rnd.nextInt(60) - 30), z = c[1] + (n == 0 ? 0 : rnd.nextInt(60) - 30);
            var t = found(level, new BlockPos(x, 0, z), rnd, null, mapped != null ? 6 + n : 7);
            if (t.isEmpty()) continue;
            if (mapped != null) { t.get().discovered = true; MapService.send(player); }
            return;
        }
        if (mapped != null) player.sendSystemMessage(Component.translatable("rebuildrome.tomb.nothing").withStyle(ChatFormatting.GRAY));
    }

    private static boolean wanted(ServerLevel level, int cx, int cz, int[] c) {
        if (SettlementCells.roll(cx, cz, worldSeed(level), SALT) > RRConfig.TOMB_CHANCE.get()) return false;
        BlockPos spawn = level.getSharedSpawnPos();
        return Math.hypot(c[0] - spawn.getX(), c[1] - spawn.getZ()) > 250;
    }

    /** Builds a tomb around (x, z) if the ground is fit for it; it is ready some ticks later. With a given kind (tests, command) neighbours do not matter. */
    public static Optional<TombState.Tomb> found(ServerLevel level, BlockPos xz, Random rnd, String kind, int maxSpan) {
        int x = xz.getX(), z = xz.getZ();
        if (kind == null && neighbours(level, x, z)) return Optional.empty();
        var biome = level.getBiome(new BlockPos(x, level.getSeaLevel() + 4, z));
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return Optional.empty();
        TombType type = kind != null ? TombType.Registry.INSTANCE.all().get(kind) : TombType.Registry.INSTANCE.choose(biome, rnd.nextDouble());
        Blueprint bp = type == null ? null : BlueprintLocator.load(type.blueprint()).orElse(null);
        if (bp == null) return Optional.empty();
        Rotation rot = Rotation.values()[rnd.nextInt(4)];
        int w = BlueprintPlacer.rotatedSizeX(bp, rot), d = BlueprintPlacer.rotatedSizeZ(bp, rot), margin = 11;
        BlockPos origin = new BlockPos(x - w / 2 - margin, Math.min(level.getMaxBuildHeight() - 1, highest(level, x, z, Math.max(w, d) / 2 + margin) + 1), z - d / 2 - margin);
        HeightGrid grid = TerrainSampler.sample(level, origin, w + 2 * margin, d + 2 * margin, level.getMinBuildHeight() + 1);
        Footprint fp = new Footprint(margin, margin, margin + w - 1, margin + d - 1);
        if (TerrainFitter.heightSpan(grid, fp) > maxSpan) return Optional.empty();
        List<Integer> heights = new ArrayList<>();
        int foreign = 0, wet = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < grid.depth(); dz++)
            for (int dx = 0; dx < grid.width(); dx++) {
                int h = grid.get(dx, dz);
                BlockState top = level.getBlockState(p.set(origin.getX() + dx, h, origin.getZ() + dz));
                if (!TerrainApplier.isNaturalSurface(top)) foreign++;
                if (!level.getFluidState(p.move(0, 1, 0)).isEmpty()) wet++;
                if (fp.contains(dx, dz)) heights.add(h);
            }
        if (foreign > 6 || wet > grid.width() * grid.depth() / (maxSpan > 7 ? 8 : 40)) return Optional.empty();
        heights.sort(Integer::compare);
        int y = Math.max(level.getSeaLevel(), heights.get(heights.size() / 2));
        var plan = TerrainFitter.fitWithFloor(grid, fp, y, new TerrainFitter.Params(8, 3, 10, 1, 1.5));
        BlockPos corner = new BlockPos(x - w / 2, y, z - d / 2);
        TombState.Tomb t = new TombState.Tomb(UUID.randomUUID(), type.id(), new BlockPos(x, y + 1, z), corner.offset(0, -bp.groundLevel(), 0), corner.offset(w - 1, bp.sizeY() - bp.groundLevel(), d - 1));
        long seed = rnd.nextLong();
        PlacementQueue.submit(level, PlacementQueue.sequence(List.of(
                trees(origin, grid),
                PlacementQueue.terrain(origin, plan, Blocks.STONE.defaultBlockState()),
                PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp, corner, rot)),
                PlacementQueue.once("furnish tomb", l -> furnish(l, t, seed)),
                SettlementBuilder.floatingLeavesCleanup(origin.atY(y), Math.max(grid.width(), grid.depth()), y - 2, y + 24),
                PlacementQueue.light(t.center.below(4), Math.max(w, d) / 2 + 2))));
        TombState.get(level).add(t);
        RebuildRome.LOGGER.info("Tomb ({}) at {}", type.id(), t.center);
        return Optional.of(t);
    }

    private static boolean neighbours(ServerLevel level, int x, int z) {
        if (SettlementSpawner.tooCloseToColony(level, x, z)) return true;
        if (io.github.iixtapout.rebuildrome.capital.CapitalService.reserved(level, x, z, 20)) return true;
        for (SettlementState s : SettlementManager.get(level).all()) if (Math.hypot(s.center().getX() - x, s.center().getZ() - z) < 150) return true;
        for (var camp : BanditState.get(level).camps()) if (Math.hypot(camp.center.getX() - x, camp.center.getZ() - z) < 60) return true;
        for (var t : TombState.get(level).tombs()) if (Math.hypot(t.center.getX() - x, t.center.getZ() - z) < 200) return true;
        return false;
    }

    /** Takes away whole trees, row by row, so that no trunk is cut in half. */
    private static PlacementQueue.Job trees(BlockPos origin, HeightGrid grid) {
        return new PlacementQueue.Job() {
            private int row;

            @Override
            public boolean step(ServerLevel level, int budget) {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int x = 0; x < grid.width(); x++)
                    for (int k = 1; k <= 3; k++)
                        if (level.getBlockState(p.set(origin.getX() + x, grid.get(x, row) + k, origin.getZ() + row)).is(net.minecraft.tags.BlockTags.LOGS)) {
                            io.github.iixtapout.rebuildrome.city.TreeFeller.fell(level, p.immutable(), l -> false);
                            break;
                        }
                return ++row >= grid.depth();
            }

            @Override public String describe() { return "trees " + origin.toShortString(); }
        };
    }

    private static int highest(ServerLevel level, int x, int z, int r) {
        int top = level.getMinBuildHeight();
        for (int dz = -r; dz <= r; dz += 3) for (int dx = -r; dx <= r; dx += 3)
            top = Math.max(top, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz));
        return top + 6;
    }

    /** Reads the markers of the blueprint and fills chests and dispensers. */
    private static void furnish(ServerLevel level, TombState.Tomb t, long seed) {
        Random rnd = new Random(seed);
        List<BlockPos> chests = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(t.min, t.max)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.STRUCTURE_VOID)) {
                t.guards.add(p.immutable());
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            } else if (s.is(Blocks.BARRIER)) {
                t.grave = p.immutable();
            } else if (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST)) chests.add(p.immutable());
            else if (level.getBlockEntity(p) instanceof DispenserBlockEntity dispenser) dispenser.setItem(0, new ItemStack(Items.ARROW, 10 + rnd.nextInt(8)));
        }
        if (t.grave != null) {
            level.setBlock(t.grave, lid(level, t.grave), 2);
            for (BlockPos p : chests)
                if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c)
                    c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, p.closerThan(t.grave, 9) ? "chests/tomb_grave" : "chests/tomb")), rnd.nextLong());
        }
        TombState.get(level).setDirty();
    }

    /** The slab that closes the gap where the marker was. */
    private static BlockState lid(ServerLevel level, BlockPos at) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(at.relative(d)).getBlock() instanceof SlabBlock) return level.getBlockState(at.relative(d));
        return Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
    }

    // ------------------------------------------------------------------ traps

    private static void traps(ServerLevel level, ServerPlayer p) {
        if (p.isCreative() && !ALWAYS || p.isShiftKeyDown() || !p.onGround() && !level.getBlockState(p.blockPosition()).is(Blocks.STONE_PRESSURE_PLATE)) return;
        BlockPos feet = p.blockPosition();
        long now = level.getGameTime();
        if (level.getBlockState(feet).is(Blocks.STONE_PRESSURE_PLATE) && now - FIRED.getOrDefault(feet, -100L) > 30) {
            FIRED.put(feet, now);
            darts(level, feet);
        }
        BlockPos below = p.getOnPos();
        if (level.getBlockState(below).is(Blocks.CRACKED_DEEPSLATE_TILES) && !CRACKING.containsKey(below)) {
            level.playSound(null, below, SoundEvents.DEEPSLATE_TILES_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
            for (BlockPos q : BlockPos.betweenClosed(below.offset(-3, 0, -3), below.offset(3, 0, 3)))
                if (level.getBlockState(q).is(Blocks.CRACKED_DEEPSLATE_TILES)) {
                    CRACKING.put(q.immutable(), now + 9);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState()), q.getX() + 0.5, q.getY() + 1.05, q.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0);
                }
        }
    }

    /** Tests walk into the traps as well. */
    static boolean ALWAYS;

    private static void collapse(ServerLevel level, long now) {
        CRACKING.entrySet().removeIf(e -> {
            if (e.getValue() > now) return false;
            if (level.getBlockState(e.getKey()).is(Blocks.CRACKED_DEEPSLATE_TILES)) level.destroyBlock(e.getKey(), false);
            return true;
        });
    }

    /** Every dispenser near the plate shoots once; an empty one stays empty. */
    private static void darts(ServerLevel level, BlockPos plate) {
        level.playSound(null, plate, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 0.6f);
        for (BlockPos q : BlockPos.betweenClosed(plate.offset(-5, 0, -5), plate.offset(5, 3, 5))) {
            if (!(level.getBlockEntity(q) instanceof DispenserBlockEntity box)) continue;
            int slot = -1;
            for (int i = 0; i < box.getContainerSize() && slot < 0; i++) if (box.getItem(i).is(Items.ARROW)) slot = i;
            if (slot < 0) continue;
            box.removeItem(slot, 1);
            Direction d = level.getBlockState(q).getValue(DispenserBlock.FACING);
            for (int k = -1; k <= 1; k++) {
                Arrow a = new Arrow(level, q.getX() + 0.5 + d.getStepX() * 0.7, q.getY() + 0.5, q.getZ() + 0.5 + d.getStepZ() * 0.7, new ItemStack(Items.ARROW), null);
                Direction side = d.getClockWise();
                a.shoot(d.getStepX() + side.getStepX() * k * 0.35, -0.05, d.getStepZ() + side.getStepZ() * k * 0.35, 1.5f, 2);
                a.setBaseDamage(2.5);
                a.pickup = k == 0 ? AbstractArrow.Pickup.ALLOWED : AbstractArrow.Pickup.DISALLOWED;
                level.addFreshEntity(a);
            }
            level.playSound(null, q, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 1, 1.2f);
        }
    }

    /** Trapped chests hiss: a cloud of poison, once. */
    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getBlockState(event.getPos()).is(Blocks.TRAPPED_CHEST) || event.getEntity().isShiftKeyDown()) return;
        if (event.getEntity().isCreative() && !ALWAYS) return;
        gas(level, event.getPos());
    }

    static boolean gas(ServerLevel level, BlockPos chest) {
        if (TombState.get(level).tombs().stream().noneMatch(t -> t.contains(chest, 0)) || FIRED.containsKey(chest)) return false;
        if (!(level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity c) || c.getLootTable() == null) return false;      // has been open before
        FIRED.put(chest.immutable(), Long.MAX_VALUE);
        AreaEffectCloud cloud = new AreaEffectCloud(level, chest.getX() + 0.5, chest.getY() + 0.3, chest.getZ() + 0.5);
        cloud.setRadius(1.5f);
        cloud.setRadiusPerTick(0.02f);
        cloud.setDuration(130);
        cloud.setWaitTime(4);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 110, 0));
        level.addFreshEntity(cloud);
        level.playSound(null, chest, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.2f, 0.5f);
        return true;
    }

    // ------------------------------------------------------------------ the dead

    private static void update(ServerLevel level, TombState st, TombState.Tomb t) {
        ServerPlayer near = null, inside = null, at = null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (Math.hypot(p.getX() - t.center.getX(), p.getZ() - t.center.getZ()) < 34) near = p;
            if (t.contains(p.blockPosition(), 0)) inside = p;
            if (t.grave != null && p.distanceToSqr(t.grave.getCenter()) < 6.5 * 6.5 && Math.abs(p.getY() - t.grave.getY()) < 3.5) at = p;
        }
        if (near != null && !t.discovered) {
            t.discovered = true;
            st.setDirty();
            near.sendSystemMessage(Component.translatable("rebuildrome.tomb.discovered", Component.translatable("rebuildrome.tomb." + t.type)).withStyle(ChatFormatting.GOLD));
            near.sendSystemMessage(Component.translatable("rebuildrome.tomb.hint").withStyle(ChatFormatting.GRAY));
            MapService.send(near);
        }
        if (inside != null && !t.entered) {
            t.entered = true;
            st.setDirty();
            level.playSound(null, inside.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 2, 0.8f);
            for (BlockPos g : t.guards) guard(level, t, g);
        }
        if (at != null && !t.awake) awaken(level, st, t, at);
        if (!t.awake) return;
        Mob boss = guardian(level, t);
        ServerBossEvent bar = BARS.get(t.id);
        if (boss == null) {
            if (at != null || inside != null) {                                    // fallen, or lost in some other way: the legend must not be lost with him
                if (bar != null) bar.removeAllPlayers();
                BARS.remove(t.id);
                cleared(level, st, t, inside != null ? inside : at);
            }
            return;
        }
        if (bar == null) {
            bar = new ServerBossEvent(boss.getDisplayName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(true);
            BARS.put(t.id, bar);
        }
        bar.setProgress(boss.getHealth() / boss.getMaxHealth());
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(boss) < 26 * 26) bar.addPlayer(p); else bar.removePlayer(p);
        CompoundTag tag = boss.getPersistentData().getCompound(TAG);
        if (boss.getHealth() < boss.getMaxHealth() * 0.5 && !tag.getBoolean("called")) {          // half beaten he calls the dead once more
            tag.putBoolean("called", true);
            boss.getPersistentData().put(TAG, tag);
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 0));
            level.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 2, 0.5f);
            t.guards.stream().sorted(java.util.Comparator.comparingDouble(g -> g.distSqr(t.grave))).limit(2).forEach(g -> {
                guard(level, t, g);
                level.sendParticles(ParticleTypes.SOUL, g.getX() + 0.5, g.getY() + 0.5, g.getZ() + 0.5, 20, 0.3, 0.6, 0.3, 0.02);
            });
        }
    }

    static Mob guardian(ServerLevel level, TombState.Tomb t) {
        return level.getEntitiesOfClass(Mob.class, new AABB(t.min.getCenter(), t.max.getCenter()).inflate(12), m -> m.isAlive()
                && m.getPersistentData().getCompound(TAG).getString("tomb").equals(t.id.toString()) && m.getPersistentData().getCompound(TAG).getBoolean("guardian")).stream().findFirst().orElse(null);
    }

    static int guards(ServerLevel level, TombState.Tomb t) {
        return level.getEntitiesOfClass(Mob.class, new AABB(t.min.getCenter(), t.max.getCenter()).inflate(12), m -> m.isAlive()
                && m.getPersistentData().getCompound(TAG).getString("tomb").equals(t.id.toString())).size();
    }

    private static Mob spawn(ServerLevel level, TombState.Tomb t, TombType.Guard who, BlockPos at, boolean guardian) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return null;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(who.entity())).orElse(null);
        if (type == null || !(type.spawn(level, at, MobSpawnType.STRUCTURE) instanceof Mob m)) return null;
        for (EquipmentSlot s : EquipmentSlot.values()) { m.setItemSlot(s, ItemStack.EMPTY); }
        UnitOutfitter.equip(m, who.gear());
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0);
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(who.health()); m.setHealth((float) who.health()); }
        var far = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (far != null) far.setBaseValue(guardian ? 24 : 12);
        if (guardian) {
            if (m.getAttribute(Attributes.SCALE) != null) m.getAttribute(Attributes.SCALE).setBaseValue(1.25);
            if (m.getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null) m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.7);
        }
        m.setCanPickUpLoot(false);
        m.setPersistenceRequired();
        CompoundTag tag = new CompoundTag();
        tag.putString("tomb", t.id.toString());
        tag.putBoolean("guardian", guardian);
        m.getPersistentData().put(TAG, tag);
        return m;
    }

    private static void guard(ServerLevel level, TombState.Tomb t, BlockPos at) {
        TombType type = TombType.Registry.INSTANCE.all().get(t.type);
        if (type == null || type.guards().isEmpty()) return;
        Mob m = spawn(level, t, type.guards().get(level.random.nextInt(type.guards().size())), at, false);
        if (m != null) m.setCustomName(Component.translatable("rebuildrome.unit.tomb_guard"));
    }

    private static void awaken(ServerLevel level, TombState st, TombState.Tomb t, ServerPlayer p) {
        t.awake = true;
        for (BlockPos q : BlockPos.betweenClosed(t.grave.offset(-1, 0, -1), t.grave.offset(1, 0, 1)))
            if (level.getBlockState(q).getBlock() instanceof SlabBlock) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(q)), q.getX() + 0.5, q.getY() + 0.4, q.getZ() + 0.5, 30, 0.4, 0.3, 0.4, 0.1);
                level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            }
        level.playSound(null, t.grave, SoundEvents.DECORATED_POT_SHATTER, SoundSource.HOSTILE, 2, 0.4f);
        level.playSound(null, t.grave, SoundEvents.WITHER_SKELETON_DEATH, SoundSource.HOSTILE, 2, 0.5f);
        level.sendParticles(ParticleTypes.SOUL, t.grave.getX() + 0.5, t.grave.getY() + 0.6, t.grave.getZ() + 0.5, 50, 0.5, 0.6, 0.5, 0.03);
        Legend legend = draw(level, st, t);
        TombType type = TombType.Registry.INSTANCE.all().get(t.type);
        Mob m = type == null ? null : spawn(level, t, type.guardian(), t.grave, true);
        ItemStack piece = legend == null ? ItemStack.EMPTY : legend.stack(level.registryAccess());
        if (legend != null) st.legends().add(legend.id());
        st.setDirty();
        if (m == null) {                                                        // peaceful: it lies in the open sarcophagus
            if (!piece.isEmpty()) level.addFreshEntity(new ItemEntity(level, t.grave.getX() + 0.5, t.grave.getY() + 0.3, t.grave.getZ() + 0.5, piece, 0, 0.1, 0));
            return;
        }
        m.setCustomName(Component.translatable("rebuildrome.tomb." + t.type + ".guardian").withStyle(ChatFormatting.GOLD));
        m.setCustomNameVisible(true);
        if (!piece.isEmpty()) {
            EquipmentSlot slot = m.getEquipmentSlotForItem(piece);
            if (slot == EquipmentSlot.MAINHAND || slot.isArmor() || slot == EquipmentSlot.OFFHAND) m.setItemSlot(slot, piece.copy());
            m.setDropChance(slot, 0);
            CompoundTag tag = m.getPersistentData().getCompound(TAG);
            tag.putString("legend", legend.id());
            m.getPersistentData().put(TAG, tag);
        }
        m.setTarget(p);
    }

    /** One legend that nobody has found yet, if possible one that belongs to this kind of tomb. */
    private static Legend draw(ServerLevel level, TombState st, TombState.Tomb t) {
        var open = Legend.Registry.INSTANCE.all().values().stream().filter(l -> !st.legends().contains(l.id())).toList();
        var fit = open.stream().filter(l -> l.tombs().contains(t.type)).toList();
        if (fit.isEmpty()) fit = open;
        return fit.isEmpty() ? null : fit.get(level.random.nextInt(fit.size()));
    }

    public static void onDrops(LivingDropsEvent event) {
        CompoundTag tag = event.getEntity().getPersistentData().getCompound(TAG);
        if (tag.isEmpty() || !(event.getEntity().level() instanceof ServerLevel level)) return;
        var e = event.getEntity();
        event.getDrops().clear();
        int coins = tag.getBoolean("guardian") ? 40 + e.getRandom().nextInt(30) : 1 + e.getRandom().nextInt(4);
        event.getDrops().add(new ItemEntity(level, e.getX(), e.getY(), e.getZ(), new ItemStack(RRRegistries.DENARIUS.get(), coins)));
        Legend l = Legend.Registry.INSTANCE.all().get(tag.getString("legend"));
        if (l != null) {
            ItemEntity drop = new ItemEntity(level, e.getX(), e.getY() + 0.5, e.getZ(), l.stack(level.registryAccess()), 0, 0.25, 0);
            drop.setGlowingTag(true);
            drop.setUnlimitedLifetime();
            event.getDrops().add(drop);
        } else if (tag.getBoolean("guardian")) event.getDrops().add(new ItemEntity(level, e.getX(), e.getY() + 0.5, e.getZ(), new ItemStack(Items.NETHERITE_INGOT, 2)));
        if (tag.getBoolean("guardian")) level.playSound(null, e.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.5f, 0.9f);
    }

    private static void cleared(ServerLevel level, TombState st, TombState.Tomb t, ServerPlayer hero) {
        t.cleared = true;
        st.setDirty();
        io.github.iixtapout.rebuildrome.skill.Deeds.count(hero, "tombs");
        hero.sendSystemMessage(Component.translatable("rebuildrome.tomb.cleared").withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.tomb", hero.getGameProfile().getName());
        MapService.send(hero);
    }

    // ------------------------------------------------------------------ old maps

    /** An old map shows the way to the nearest tomb nobody has seen; one that does not exist yet will be there. */
    public static Optional<BlockPos> reveal(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (p.level() != level) return Optional.empty();
        TombState st = TombState.get(level);
        var known = st.tombs().stream().filter(t -> !t.discovered && !t.cleared).min(java.util.Comparator.comparingDouble(t -> t.center.distSqr(p.blockPosition())));
        if (known.isPresent() && known.get().center.closerThan(p.blockPosition(), 1500)) {
            known.get().discovered = true;
            st.setDirty();
            MapService.send(p);
            return Optional.of(known.get().center);
        }
        int spacing = RRConfig.TOMB_SPACING.get(), cx = SettlementCells.cellOf(p.getBlockX(), spacing), cz = SettlementCells.cellOf(p.getBlockZ(), spacing);
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        int[] best = null;
        long cell = 0;
        for (int dz = -5; dz <= 5; dz++)
            for (int dx = -5; dx <= 5; dx++) {
                long key = SettlementCells.key(cx + dx, cz + dz);
                if (st.processed(key) || st.promised().containsKey(key)) continue;
                int[] c = SettlementCells.candidate(cx + dx, cz + dz, spacing, worldSeed(level));
                if (!wanted(level, cx + dx, cz + dz, c)) continue;
                var biome = source.getNoiseBiome(c[0] >> 2, level.getSeaLevel() >> 2, c[1] >> 2, sampler);
                if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || SettlementSpawner.tooCloseToColony(level, c[0], c[1])) continue;
                if (best == null || Math.hypot(c[0] - p.getX(), c[1] - p.getZ()) < Math.hypot(best[0] - p.getX(), best[1] - p.getZ())) { best = c; cell = key; }
            }
        if (best == null) return Optional.empty();
        UUID id = UUID.randomUUID();
        st.promised().put(cell, id);
        st.marks().put(id, best);
        st.setDirty();
        MapService.send(p);
        return Optional.of(new BlockPos(best[0], level.getSeaLevel() + 10, best[1]));
    }
}
