package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.arena.ArenaProbe;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The games in a real amphitheatre: the arena is found whichever way it faces, fights end, nobody dies, bets are paid, nothing is left behind. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArenaGameTests {
    private ArenaGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "arena")
    public static void gladiators_fight_in_the_amphitheatre(GameTestHelper helper) { games(helper, 24000, Rotation.NONE); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "arena_turned")
    public static void gladiators_fight_in_a_turned_amphitheatre(GameTestHelper helper) { games(helper, 25000, Rotation.CLOCKWISE_90); }

    private static final String[] GEAR = {"iron", "diamond", "netherite"};

    private static void dress(net.minecraft.server.level.ServerPlayer player, String material, int enchanted) {
        var ench = player.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        for (String s : new String[]{"helmet", "chestplate", "leggings", "boots", "sword"}) {
            var piece = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("minecraft:" + material + "_" + s)));
            if (enchanted > 0) piece.enchant(ench.getHolderOrThrow(s.equals("sword") ? net.minecraft.world.item.enchantment.Enchantments.SHARPNESS : net.minecraft.world.item.enchantment.Enchantments.PROTECTION), enchanted);
            player.setItemSlot(player.getEquipmentSlotForItem(piece), piece);
        }
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
    }

    private static void games(GameTestHelper helper, int away, Rotation turned) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = new BlockPos(away, helper.absolutePos(BlockPos.ZERO).getY() + 1, away);
        for (int cz = (away - 80) >> 4; cz <= (away + 80) >> 4; cz++) for (int cx = (away - 80) >> 4; cx <= (away + 80) >> 4; cx++) level.setChunkForced(cx, cz, true);
        var colonies = Integrations.colonies();
        var player = new PlayerBalanceTests.Duelist(level);
        for (int i = 0; i < 5; i++) player.getInventory().add(new net.minecraft.world.item.ItemStack(RRRegistries.DENARIUS.get(), 60));
        player.moveTo(anchor.getX() + 0.5, anchor.getY() + 30, anchor.getZ() + 0.5);
        player.setNoGravity(true);
        level.addFreshEntity(player);
        int id = colonies.createColonyForTest(level, anchor.offset(20, 0, 40), player, "Roma Ludens");
        ArenaProbe.forget(level, id);
        var bp = BlueprintLocator.load("rebuildrome/roma/entertainment/amphitheatrum.blueprint").orElseThrow();
        int[] a = BlueprintPlacer.rotate(bp.anchor()[0], bp.anchor()[2], bp, turned);
        BlockPos corner = new BlockPos(anchor.getX() - a[0], anchor.getY() - bp.anchor()[1] + bp.groundLevel(), anchor.getZ() - a[1]);
        var ticket = PlacementQueue.submit(level, PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp, corner, turned)));
        MonumentState.get(level).addBuilt(id, new MonumentState.Site("entertainment/amphitheatrum", anchor));
        AABB all = new AABB(anchor).inflate(70);
        int bouts = io.github.iixtapout.rebuildrome.arena.Gladiator.Career.INSTANCE.bouts().size();
        if (bouts < 12) throw new IllegalStateException("only " + bouts + " bouts");
        int[] step = {0}, money = {0}, stage = {0}, tries = {0}, gear = {0}, iron = {0};
        helper.onEachTick(() -> {
            if (!ticket.isDone() || ArenaProbe.busy(id)) return;
            switch (step[0]) {
                case 0 -> {
                    money[0] = player.getInventory().countItem(RRRegistries.DENARIUS.get());
                    if (!ArenaProbe.run(player, id, "bet 0 20")) throw new IllegalStateException("no arena found, turned " + turned);
                    if (player.getInventory().countItem(RRRegistries.DENARIUS.get()) != money[0] - 20) throw new IllegalStateException("the stake was not taken");
                    int men = level.getEntitiesOfClass(Mob.class, all).size();
                    RebuildRome.LOGGER.info("[GameTest] arena: {} people in the amphitheatre", men);
                    if (men < 30) throw new IllegalStateException("only " + men + " people came");
                }
                case 1 -> {
                    int now = player.getInventory().countItem(RRRegistries.DENARIUS.get());
                    RebuildRome.LOGGER.info("[GameTest] arena: {} after the bet, {} before; {}", now, money[0], ArenaProbe.last());
                    if (now != money[0] - 20 && now <= money[0] - 20 + 21) throw new IllegalStateException("odd winnings: " + money[0] + " -> " + now);
                    if (!level.getEntitiesOfClass(Mob.class, all, ArenaProbe::ofTheGames).isEmpty()) throw new IllegalStateException("somebody stayed behind");
                    if (!ArenaProbe.run(player, id, "fight 0")) throw new IllegalStateException("career does not begin");
                    if (ArenaProbe.run(player, id, "fight 1")) throw new IllegalStateException("two fights at once");
                }
                case 2 -> {
                    RebuildRome.LOGGER.info("[GameTest] arena: the player stood still against a tiro: {}, health {}", ArenaProbe.last(), player.getHealth());
                    if (!player.isAlive() || player.getHealth() < player.getMaxHealth() * 0.4) throw new IllegalStateException("beaten players are spared: " + player.getHealth());
                    if (ArenaProbe.run(player, id, "fight 1")) throw new IllegalStateException("the second bout opens with the first victory");
                    dress(player, "iron", 0);
                    money[0] = player.getInventory().countItem(RRRegistries.DENARIUS.get());
                }
                default -> {
                    // from here on bout after bout; who has lost the same one three times gets better gear
                    RebuildRome.LOGGER.info("[GameTest] arena: in {}: {}, health {}", GEAR[gear[0]], ArenaProbe.last(), player.getHealth());
                    if (ArenaProbe.stageOf(level, id) > stage[0]) { stage[0]++; tries[0] = 0; } else tries[0]++;
                    if (stage[0] >= bouts || tries[0] >= 3 && gear[0] == 2) { step[0] = 1000; return; }
                    if (tries[0] >= 3) { tries[0] = 0; iron[0] = gear[0] == 0 ? stage[0] : iron[0]; dress(player, GEAR[++gear[0]], gear[0] == 2 ? 4 : 0); }
                }
            }
            if (step[0] >= 2) {
                player.setHealth(player.getMaxHealth());
                player.getFoodData().setFoodLevel(20);
                ArenaProbe.run(player, id, "fight " + stage[0]);
            }
            step[0]++;
        });
        helper.onEachTick(() -> { if (step[0] >= 3 && ArenaProbe.busy(id)) PlayerBalanceTests.fight(player, ArenaProbe.foes(id)); else if (player.invulnerableTime > 0) player.invulnerableTime--; });
        helper.succeedWhen(() -> {
            helper.assertTrue(step[0] >= 1000, "games still going on, step " + step[0]);
            int now = player.getInventory().countItem(RRRegistries.DENARIUS.get());
            RebuildRome.LOGGER.info("[GameTest] arena: {} bouts won in iron, {} in the end, {} denarii", iron[0], stage[0], now - money[0]);
            if (iron[0] < 2 || stage[0] < bouts - 1 || now <= money[0]) throw new IllegalStateException("a player in iron should win two bouts, in the best gear nearly all, not " + iron[0] + " and " + stage[0]);
            player.discard();
            colonies.deleteColonyForTest(level, id);
            for (int cz = (away - 80) >> 4; cz <= (away + 80) >> 4; cz++) for (int cx = (away - 80) >> 4; cx <= (away + 80) >> 4; cx++) level.setChunkForced(cx, cz, false);
        });
    }

    /**
     * {@code -ParenaBalance=<fights>}: every pair of kinds against each other so often, eight fights at a time on open
     * sand (log {@code [Arena]}). The ratings in the JSON files are fitted to this, so that the odds are fair.
     */
    @GameTest(template = "empty_small", timeoutTicks = 4000000, batch = "arena_balance", required = false)
    public static void arena_balance(GameTestHelper helper) {
        int fights = Integer.getInteger("rebuildrome.arenaBalance", 0);
        if (fights <= 0) { helper.succeed(); return; }
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(30000, helper.absolutePos(BlockPos.ZERO).getY() + 20, 30000);
        for (int cz = (at.getZ() - 20) >> 4; cz <= (at.getZ() + 60) >> 4; cz++) for (int cx = (at.getX() - 20) >> 4; cx <= (at.getX() + 180) >> 4; cx++) level.setChunkForced(cx, cz, true);
        for (int z = -14; z < 50; z++) for (int x = -16; x < 170; x++) level.setBlock(at.offset(x, -1, z), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), 2);
        for (int z = -14; z < 50; z++) for (int x = -16; x < 170; x++) level.setBlock(at.offset(x, -2, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        var probe = new ArenaProbe.Measure(level, at, DiplomacyGameTests.player(level, 0), fights);
        helper.succeedWhen(() -> helper.assertTrue(probe.tick(), "still measuring"));
    }
}
