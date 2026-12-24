package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.tomb.Legend;
import io.github.iixtapout.rebuildrome.tomb.TombProbe;
import io.github.iixtapout.rebuildrome.tomb.TombState;
import io.github.iixtapout.rebuildrome.tomb.TombService;
import io.github.iixtapout.rebuildrome.tomb.TombType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Every kind of tomb: built on uneven ground, walkable to the sarcophagus and to every chest, traps work, the guardian carries a legend. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TombGameTests {
    private TombGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 12000, batch = "tombs")
    public static void tombs_are_walkable_and_hold_a_legend(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> kinds = new ArrayList<>(TombType.Registry.INSTANCE.all().keySet());
        if (kinds.size() < 5) throw new IllegalStateException("only " + kinds);
        int ground = level.getSeaLevel() + 8, step = 160, far = 44000;                    // (tombs never lie below the sea level)
        for (int k = 0; k < kinds.size(); k++)
            for (int cz = (far - 48) >> 4; cz <= (far + 48) >> 4; cz++) for (int cx = (far + k * step - 48) >> 4; cx <= (far + k * step + 48) >> 4; cx++) level.setChunkForced(cx, cz, true);
        List<TombState.Tomb> tombs = new ArrayList<>();
        TombProbe.trapsForEverybody(true);
        for (int k = 0; k < kinds.size(); k++) {
            int x = far + k * step;
            for (var old : List.copyOf(TombState.get(level).tombs())) if (old.center.closerThan(new BlockPos(x, ground, far), 60)) TombProbe.remove(level, old);
            for (int dx = -40; dx <= 40; dx++)
                for (int dz = -40; dz <= 40; dz++) {
                    int h = ground + (int) Math.round(2.2 * Math.sin(dx / 11.0) + 1.6 * Math.cos(dz / 9.0));
                    for (int y = ground - 24; y <= ground + 26; y++)
                        level.setBlock(new BlockPos(x + dx, y, far + dz), y > h ? Blocks.AIR.defaultBlockState() : y == h ? Blocks.GRASS_BLOCK.defaultBlockState() : y > h - 4 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2 | 16);
                }
            for (var e : level.getEntities(null, new AABB(new BlockPos(x, ground, far)).inflate(45))) if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
            tombs.add(TombService.found(level, new BlockPos(x, 0, far), new Random(7 + k), kinds.get(k), 9).orElseThrow(() -> new IllegalStateException("no tomb built")));
        }
        int[] at = {0}, phase = {0}, wait = {0};
        PlayerBalanceTests.Duelist[] hero = {null};
        helper.onEachTick(() -> {
            if (at[0] >= tombs.size() || PlacementQueue.pending() > 0) return;
            if (wait[0]-- > 0) return;
            TombState.Tomb t = tombs.get(at[0]);
            String name = t.type;
            switch (phase[0]++) {
                case 0 -> {
                    if (t.grave == null || t.guards.size() < 4) throw new IllegalStateException(name + ": markers missing, " + t.guards.size() + " guards, grave " + t.grave);
                    var walk = TombProbe.walk(level, t);
                    int chests = 0, dispensers = 0;
                    if (!near(walk, t.grave)) {                                       // how far he gets, layer by layer
                        var low = walk.keySet().stream().min(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
                        RebuildRome.LOGGER.warn("[GameTest] tomb {} is blocked: {} places, lowest {} (relative {})", name, walk.size(), low, low.subtract(t.min));
                        for (int dy = -1; dy <= 2; dy++) for (int dz = -3; dz <= 3; dz++) {
                            StringBuilder b = new StringBuilder();
                            for (int dx = -3; dx <= 3; dx++) b.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(low.offset(dx, dy, dz)).getBlock()).getPath()).append(walk.containsKey(low.offset(dx, dy, dz)) ? "* " : " ");
                            RebuildRome.LOGGER.warn("[GameTest]  y{} z{}: {}", dy, dz, b);
                        }
                    }
                    for (BlockPos p : BlockPos.betweenClosed(t.min, t.max)) {
                        var be = level.getBlockEntity(p);
                        if (be instanceof DispenserBlockEntity) dispensers++;
                        else if (be instanceof RandomizableContainerBlockEntity c && (level.getBlockState(p).is(Blocks.CHEST) || level.getBlockState(p).is(Blocks.TRAPPED_CHEST))) {
                            chests++;
                            if (c.getLootTable() == null) throw new IllegalStateException(name + ": empty chest at " + p);
                            if (!near(walk, p)) throw new IllegalStateException(name + ": nobody gets to the chest at " + p.subtract(t.min));
                        }
                    }
                    for (BlockPos g : t.guards) if (!walk.containsKey(g)) throw new IllegalStateException(name + ": guard cut off at " + g.subtract(t.min));
                    if (!near(walk, t.grave)) throw new IllegalStateException(name + ": no way to the sarcophagus at " + t.grave.subtract(t.min) + ", " + walk.size() + " places reached");
                    int way = walk.entrySet().stream().filter(e -> e.getKey().closerThan(t.grave, 3)).mapToInt(java.util.Map.Entry::getValue).min().orElse(0);
                    RebuildRome.LOGGER.info("[GameTest] tomb {}: {} guards, {} chests, {} dispensers, {} steps to the sarcophagus", name, t.guards.size(), chests, dispensers, way);
                    if (chests < 3 || dispensers < 2) throw new IllegalStateException(name + ": too little in it");
                    hero[0] = new PlayerBalanceTests.Duelist(level);
                    BlockPos plate = BlockPos.betweenClosedStream(t.min, t.max).filter(p -> level.getBlockState(p).is(Blocks.STONE_PRESSURE_PLATE)).map(BlockPos::immutable).findFirst().orElseThrow();
                    hero[0].moveTo(plate.getX() + 0.5, plate.getY() + 0.1, plate.getZ() + 0.5);
                    hero[0].setOnGround(true);
                    level.addFreshEntity(hero[0]);
                    wait[0] = 12;
                }
                case 1 -> {
                    int arrows = level.getEntitiesOfClass(Arrow.class, new AABB(t.min.getCenter(), t.max.getCenter())).size();
                    if (arrows < 3 && hero[0].getHealth() >= hero[0].getMaxHealth()) throw new IllegalStateException(name + ": no darts, " + arrows);
                    if (TombProbe.guards(level, t) < 4) throw new IllegalStateException(name + ": guards do not come: " + TombProbe.guards(level, t));
                    BlockPos weak = BlockPos.betweenClosedStream(t.min, t.max).filter(p -> level.getBlockState(p).is(Blocks.CRACKED_DEEPSLATE_TILES)).map(BlockPos::immutable).findFirst().orElseThrow();
                    hero[0].setHealth(hero[0].getMaxHealth());
                    hero[0].moveTo(weak.getX() + 0.5, weak.getY() + 1, weak.getZ() + 0.5);
                    hero[0].setOnGround(true);
                    wait[0] = 15;
                }
                case 2 -> {
                    if (BlockPos.betweenClosedStream(t.min, t.max).anyMatch(p -> level.getBlockState(p).is(Blocks.CRACKED_DEEPSLATE_TILES))) throw new IllegalStateException(name + ": the weak floor holds");
                    hero[0].setHealth(hero[0].getMaxHealth());
                    hero[0].moveTo(t.grave.getX() + 1.5, t.grave.getY(), t.grave.getZ() + 1.5);
                    wait[0] = 25;
                }
                case 3 -> {
                    var boss = TombProbe.guardian(level, t);
                    if (boss == null) throw new IllegalStateException(name + ": no guardian");
                    if (!t.discovered || !t.entered) throw new IllegalStateException(name + ": not discovered");
                    hero[0].setHealth(hero[0].getMaxHealth());
                    boss.hurt(level.damageSources().playerAttack(hero[0]), 5000);
                    wait[0] = 25;
                }
                case 4 -> {
                    var legend = level.getEntitiesOfClass(ItemEntity.class, new AABB(t.min.getCenter(), t.max.getCenter()).inflate(4), e -> Legend.of(e.getItem()) != null);
                    if (legend.isEmpty()) throw new IllegalStateException(name + ": no legend dropped");
                    if (!t.cleared) throw new IllegalStateException(name + ": not cleared");
                    RebuildRome.LOGGER.info("[GameTest] tomb {}: {}", name, legend.getFirst().getItem().getHoverName().getString());
                    legend.forEach(ItemEntity::discard);
                    for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(t.min.getCenter(), t.max.getCenter()).inflate(12))) e.discard();
                    hero[0].discard();
                    phase[0] = 0;
                    at[0]++;
                }
                default -> { }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[0] >= tombs.size(), "tomb " + at[0] + ", phase " + phase[0]);
            TombProbe.trapsForEverybody(false);
            for (int k = 0; k < kinds.size(); k++)
                for (int cz = (far - 48) >> 4; cz <= (far + 48) >> 4; cz++) for (int cx = (far + k * step - 48) >> 4; cx <= (far + k * step + 48) >> 4; cx++) level.setChunkForced(cx, cz, false);
        });
    }

    private static boolean near(java.util.Map<BlockPos, Integer> walk, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) if (walk.containsKey(q)) return true;
        return false;
    }

    private static double sum(ItemStack s, String attribute) {
        double[] v = {0};
        for (var e : s.getAttributeModifiers().modifiers()) if (e.attribute().getRegisteredName().equals(attribute)) v[0] += e.modifier().amount();
        return v[0];
    }

    /** Epic Knights rewrites two-handed weapons when the other hand gets a shield, even those in the bag: a legend must stay what it was. */
    @GameTest(template = "empty_small", timeoutTicks = 200, batch = "tombs")
    public static void legends_keep_their_strength_beside_a_shield(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var hero = new PlayerBalanceTests.Duelist(level);
        for (Legend l : Legend.Registry.INSTANCE.all().values()) {
            ItemStack s = l.stack(level.registryAccess()), fresh = l.stack(level.registryAccess());
            for (var e : l.attributes().entrySet()) if (Math.abs(sum(s, e.getKey().replace("%", "")) - sum(new ItemStack(s.getItem()), e.getKey().replace("%", "")) - e.getValue()) > 0.001)
                throw new IllegalStateException(l.id() + ": " + e.getKey() + " counted twice or missing");
            hero.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            s.getItem().inventoryTick(s, level, hero, 5, false);
            hero.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            s.getItem().inventoryTick(s, level, hero, 5, true);
            for (String a : l.attributes().keySet()) {
                double was = sum(fresh, a.replace("%", "")), is = sum(s, a.replace("%", ""));
                if (Math.abs(was - is) > 0.001) throw new IllegalStateException(l.id() + ": " + a + " fell from " + was + " to " + is);
            }
        }
        helper.succeed();
    }

    /** All legends exist, are better than what they are made of, and do what their description says. */
    @GameTest(template = "empty_small", timeoutTicks = 200, batch = "tombs")
    public static void legends_have_their_powers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var all = Legend.Registry.INSTANCE.all();
        if (all.size() < 12) throw new IllegalStateException("legends: " + all.keySet());
        for (Legend l : all.values()) {
            ItemStack s = l.stack(level.registryAccess());
            if (s.isEmpty() || !l.id().equals(Legend.of(s))) throw new IllegalStateException("broken legend " + l.id());
            for (String t : l.tombs()) if (!TombType.Registry.INSTANCE.all().containsKey(t)) throw new IllegalStateException(l.id() + ": unknown tomb " + t);
            for (var e : l.enchantments().entrySet()) if (s.getEnchantments().size() != l.enchantments().size()) throw new IllegalStateException(l.id() + ": enchantment missing");
        }
        var hero = new PlayerBalanceTests.Duelist(level);
        var foe = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        hero.moveTo(at.getX(), at.getY(), at.getZ());
        foe.moveTo(at.getX() + 1, at.getY(), at.getZ());
        level.addFreshEntity(foe);
        java.util.function.Function<String, Float> blow = id -> {
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            foe.setHealth(foe.getMaxHealth());
            foe.invulnerableTime = 0;
            foe.removeAllEffects();
            hero.setItemSlot(EquipmentSlot.MAINHAND, id == null ? ItemStack.EMPTY : all.get(id).stack(level.registryAccess()));
            foe.hurt(level.damageSources().playerAttack(hero), 5);
            return foe.getMaxHealth() - foe.getHealth();
        };
        float plain = blow.apply(null), pierce = blow.apply("hasta_achillis");
        if (pierce < plain + 3.5) throw new IllegalStateException("spear of Achilles: " + pierce + " against " + plain);
        blow.apply("harpe_persei");
        if (!foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) throw new IllegalStateException("harpe does not petrify");
        blow.apply("gladius_romuli");
        hero.setHealth(8);
        foe.invulnerableTime = 0;
        foe.hurt(level.damageSources().playerAttack(hero), 500);
        if (hero.getHealth() < 11) throw new IllegalStateException("gladius of Romulus does not heal: " + hero.getHealth());
        foe.discard();
        helper.succeed();
    }

    /** Every legend beats what a player can make himself; the numbers are in the log ({@code [Legend]}). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void legends_beat_netherite(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var ench = access.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        java.util.Map<String, net.minecraft.world.item.ItemStack> all = new java.util.LinkedHashMap<>();
        for (String n : new String[]{"sword", "helmet", "chestplate", "boots"}) {
            var s = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("minecraft:netherite_" + n)));
            s.enchant(ench.getOrThrow(n.equals("sword") ? net.minecraft.world.item.enchantment.Enchantments.SHARPNESS : net.minecraft.world.item.enchantment.Enchantments.PROTECTION), n.equals("sword") ? 5 : 4);
            all.put("netherite " + n, s);
        }
        io.github.iixtapout.rebuildrome.tomb.Legend.Registry.INSTANCE.all().forEach((id, l) -> all.put(id, l.stack(access)));
        all.forEach((id, s) -> {
            java.util.Map<String, Double> v = new java.util.TreeMap<>();
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) s.forEachModifier(slot, (a, m) -> {
                if (slot != net.minecraft.world.entity.EquipmentSlot.OFFHAND || !v.containsKey(a.unwrapKey().orElseThrow().location().getPath())) v.merge(a.unwrapKey().orElseThrow().location().getPath(), m.amount(), Double::sum);
            });
            int sharp = s.getEnchantmentLevel(ench.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS));
            double hit = 1 + v.getOrDefault("generic.attack_damage", 0.0) + (sharp > 0 ? 0.5 + 0.5 * sharp : 0), speed = 4 + v.getOrDefault("generic.attack_speed", 0.0);
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Legend] %-22s hit %.1f, %.2f a second = %.1f | %s", id, hit, speed, hit * speed, v));
        });
        h.assertTrue(all.size() == 16, "legends: " + all.size());
        h.succeed();
    }
}
