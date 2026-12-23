package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.AuxiliaService;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Test client: {@code auxilia menu} opens the real page in a colony with two provinces and an ally, {@code auxilia men} lines up their warriors, {@code auxilia captives} fills the prison and lets scouts report. */
final class AuxiliaScenes {
    private AuxiliaScenes() {}

    private static BlockPos board;
    private static int colony = -1;

    static void run(ServerLevel level, ServerPlayer p, String what) {
        if (board == null) prepare(level, p);
        if (what.equals("menu")) { RecruitmentService.open(p, board); return; }
        if (what.equals("captives")) {                                            // the page with captives, and a scout's report on the page of the realms
            String[][] held = {{"Brennus", "gallic", "soldurii", "44"}, {"", "gallic", "warrior", "13"}, {"", "scythian", "horse_archer", "19"}, {"Decebalus", "thracian", "falxman", "23"}, {"", "greek", "hoplite", "18"}};
            for (int i = 0; i < held.length; i++) io.github.iixtapout.rebuildrome.captive.CaptiveProbe.hold(level, colony, held[i][0], held[i][1], held[i][2], "", Integer.parseInt(held[i][3]), i == 2);
            for (var s : SettlementManager.get(level).all()) io.github.iixtapout.rebuildrome.scout.ScoutProbe.home(level, s, p, false);
            RecruitmentService.open(p, board);
            return;
        }
        String[] who = {"thracian/falxman", "thracian/falxman", "thracian/rhomphaiai", "greek/spartiates", "greek/spartiates", "greek/phalangite", "gallic/warrior", "gallic/soldurii",
                "scythian/horse_archer", "scythian/horse_archer", "scythian/cataphract"};
        for (int i = 0; i < who.length; i++) {
            EmpireState.get(level).setTierOrder(colony, 5);                            // the colony is empty, so its tier falls back again and again
            Mob m = AuxiliaService.recruit(p, board, who[i]).orElse(null);
            if (m == null) continue;
            boolean rides = m.getVehicle() != null;
            var at = new BlockPos(board.getX() + (rides ? (i - 8) * 4 - 4 : i * 2 - 7), 0, board.getZ() + (rides ? 13 : 9));
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
            var who2 = rides ? (Mob) m.getVehicle() : m;
            who2.moveTo(at.getX() + 0.5, y, at.getZ() + 0.5, 180, 0);
            for (Mob b : new Mob[]{m, who2}) { b.setNoAi(true); b.setYBodyRot(180); b.setYHeadRot(180); }
        }
        p.closeContainer();
    }

    private static void prepare(ServerLevel level, ServerPlayer p) {
        BlockPos c = p.blockPosition();
        colony = Integrations.colonies().createColonyForTest(level, c, p, "Roma");
        Integrations.colonies().addBuildingForTest(level, c.offset(-8, 0, 0), "townhall", 3, p);
        EmpireState.get(level).setTierOrder(colony, 5);
        board = c.offset(0, 0, -4);
        level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH));
        p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
        for (int i = 0; i < 6; i++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
        String own = DiplomacyService.playerFaction(p).orElseThrow();
        Object[][] towns = {{"thracian", "Seuthopolis", 5, true}, {"greek", "Sparta", 4, true}, {"scythian", "Neapolis", 5, false}, {"gallic", "Gergovia", 4, false}};
        for (int i = 0; i < towns.length; i++) {
            var t = towns[i];
            String faction = Integrations.factions().createAiFaction((String) t[1], (String) t[0]).orElseThrow();
            BlockPos at = c.offset(2000 + 400 * i, 0, 0);
            var s = new SettlementState(UUID.randomUUID(), (String) t[0], (String) t[1], at, at.offset(-74, 0, -74), (int) t[2], (boolean) t[3] ? own : faction, 0);
            SettlementManager.get(level).add(s);
            if (!(boolean) t[3]) DiplomacyService.set(level, own, faction, Relation.NEUTRAL.withReputation(85).withFlags(false, true, true));
        }
    }
}
