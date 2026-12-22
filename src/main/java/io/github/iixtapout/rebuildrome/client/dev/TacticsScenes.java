package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Arrangements of soldiers for screenshots, on a lawn high above the ground (dev/autotest only). */
final class TacticsScenes {
    private TacticsScenes() {}

    /** Middle of the lawn, on the ground; camera positions are relative to it. */
    static Vec3 origin = Vec3.ZERO;

    static void prepare(ServerLevel level, ServerPlayer player, String name) {
        if (origin == Vec3.ZERO) {
            BlockPos c = player.blockPosition().atY(180);
            for (int dx = -45; dx <= 45; dx++) for (int dz = -45; dz <= 45; dz++)
                level.setBlock(c.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            origin = Vec3.atBottomCenterOf(c);
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(origin, origin).inflate(60), e -> !(e instanceof ServerPlayer)).forEach(net.minecraft.world.entity.Entity::discard);
        UUID nobody = UUID.nameUUIDFromBytes(name.getBytes());
        FactionAccess fa = Integrations.factions();
        String rome = fa.createAiFaction("Legio Bild", "roman").orElse(null), greece = fa.createAiFaction("Sparta Bild", "greek").orElse(null),
                gaul = fa.createAiFaction("Arverni Bild", "gallic").orElse(null), steppe = fa.createAiFaction("Skythia Bild", "scythian").orElse(null);
        fa.setRelation(rome, gaul, FactionAccess.Relation.ENEMY);
        fa.setRelation(rome, greece, FactionAccess.Relation.ENEMY);
        fa.setRelation(greece, gaul, FactionAccess.Relation.ENEMY);
        fa.setRelation(rome, steppe, FactionAccess.Relation.ENEMY);
        switch (name.split(" ")[0]) {
            case "testudo" -> FormationService.form(level, nobody, Tactic.TESTUDO,
                    troop(level, "roman", rome, 0, -4, "principes", 18, "centurio", 1, "aquilifer", 1), origin.add(0, 0, 2), 0);
            case "shieldwall" -> FormationService.form(level, nobody, Tactic.SHIELDWALL,
                    troop(level, "roman", rome, 0, -4, "hastati", 13, "centurio", 1), origin.add(0, 0, 2), 0);
            case "phalanx" -> FormationService.form(level, nobody, Tactic.PHALANX,
                    troop(level, "greek", greece, 0, -4, "hoplite", 6, "phalangite", 14), origin.add(0, 0, 2), 0);
            case "spartans" -> FormationService.form(level, nobody, Tactic.PHALANX,
                    troop(level, "greek", greece, 0, -4, "spartiates", 14), origin.add(0, 0, 2), 0);
            case "germans" -> FormationService.form(level, nobody, Tactic.SHIELDWALL,
                    troop(level, "germanic", gaul, 0, -4, "spearman", 14), origin.add(0, 0, 2), 0);
            case "arrows" -> {
                troop(level, "roman", rome, 0, -16, "principes", 15, "centurio", 1);
                troop(level, "scythian", steppe, 0, 14, "archer", 12);
            }
            case "battle" -> {
                troop(level, "greek", greece, 0, -16, "hoplite", 7, "phalangite", 13);
                troop(level, "roman", rome, 0, 14, "hastati", 9, "principes", 9, "centurio", 2);
            }
            case "charge" -> {
                troop(level, "greek", greece, 0, -16, "hoplite", 7, "phalangite", 11);
                troop(level, "gallic", gaul, 0, 14, "warrior", 14, "noble_rider", 4);
            }
            case "riders" -> {                                          // lancers against a loose troop
                troop(level, "gallic", gaul, 0, -16, "noble_rider", 6);
                troop(level, "roman", rome, 0, 12, "hastati", 6);
            }
            case "parthian" -> {                                        // horse archers circling a legion
                troop(level, "scythian", steppe, 0, -16, "horse_archer", 7);
                troop(level, "roman", rome, 0, 8, "hastati", 6, "principes", 6);
            }
            case "cataphracts" -> {
                troop(level, "scythian", steppe, 0, -18, "cataphract", 5);
                troop(level, "roman", rome, 0, 10, "velites", 6);
            }
            case "horses" -> {                                          // the caparisons of all peoples, two riders each, side on
                java.util.Random rnd = new java.util.Random(3);
                int n = 0;
                for (String c : List.of("roman", "greek", "gallic", "germanic", "thracian", "scythian", "illyrian"))
                    for (var role : CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, c)).orElseThrow().unitRoles()) {
                        if (!role.mounted() || role.horse().isBlank()) continue;
                        for (String paint : role.horse().substring(role.horse().indexOf('@') + 1).split("\\|")) {
                            BlockPos at = BlockPos.containing(origin.add((n % 6 - 2.5) * 3.4, 0, -(n / 6) * 4.0));
                            n++;
                            Mob m = Garrison.spawnUnit(level, role, at, null);
                            if (m == null) continue;
                            var horse = Garrison.spawnHorse(level, at, rnd, role.horse().substring(0, role.horse().indexOf('@') + 1) + paint);
                            Garrison.mount(m, horse);
                            for (Mob x : List.of(m, horse)) { x.setNoAi(true); x.setYRot(-65); x.setYHeadRot(-65); x.setYBodyRot(-65); }
                        }
                    }
            }
            case "legion" -> {                                          // the player's own men, for the menu and orders
                for (Mob m : troop(level, "roman", null, 0, -6, "hastati", 6, "principes", 8, "centurio", 1, "triarii", 7, "sagittarii", 6, "equites", 4))
                    if (!Integrations.units().hire(m, player)) RebuildRome.LOGGER.warn("[Console] {} not hired", m);
            }
            case "retinue", "retinue_camp" -> {                         // bodyguards and horse; argument: experience
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                player.teleportTo(level, origin.x, origin.y, origin.z, 0, 5);
                var st = io.github.iixtapout.rebuildrome.retinue.RetinueState.get(level.getServer());
                String[] arg = name.split(" ");
                for (String id : List.of("custos_scuti", "custos_gladii")) if (st.of(player.getUUID(), id) == null) io.github.iixtapout.rebuildrome.retinue.RetinueService.hire(player, id);
                if (st.of(player.getUUID(), "equus") == null) {
                    var h = Garrison.spawnHorse(level, BlockPos.containing(origin.add(4, 0, 4)), new java.util.Random(3), "magistuarmory:barding@red;border/yellow;magistuarmory:eagle/yellow");
                    io.github.iixtapout.rebuildrome.retinue.RetinueService.claimHorse(player, h);
                }
                int i = 0;
                for (var c : st.of(player.getUUID())) {
                    c.healedAt = 0;
                    c.color = arg.length > 2 ? arg[2] : c.color;
                    if (arg.length > 1) c.xp = Double.parseDouble(arg[1]) - 1;
                    io.github.iixtapout.rebuildrome.retinue.RetinueService.call(player, c);
                    if (!(io.github.iixtapout.rebuildrome.retinue.RetinueService.live(level.getServer(), c) instanceof Mob m)) continue;
                    io.github.iixtapout.rebuildrome.retinue.RetinueService.refresh(level.getServer(), c);
                    m.setNoAi(true);
                    m.moveTo(origin.x + (i - 1) * 2.1, origin.y, origin.z + 5, i == 2 ? 115 : 180 - (i * 2 - 1) * 12, 0);
                    m.setYHeadRot(m.getYRot());
                    m.setYBodyRot(m.getYRot());
                    Integrations.units().holdPosition(m, m.blockPosition());
                    i++;
                }
                if (name.startsWith("retinue_camp")) {
                    io.github.iixtapout.rebuildrome.military.field.CastraService.pitch(player, BlockPos.containing(origin));
                    for (var c : st.of(player.getUUID()))
                        if (io.github.iixtapout.rebuildrome.retinue.RetinueService.live(level.getServer(), c) instanceof Mob m) m.hurt(level.damageSources().generic(), 10000);
                }
            }
            default -> RebuildRome.LOGGER.warn("[Console] unknown scene {}", name);
        }
    }

    private static List<Mob> troop(ServerLevel level, String culture, String faction, int dx, int dz, Object... units) {
        var def = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, culture)).orElseThrow();
        List<Mob> out = new ArrayList<>();
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < units.length; i += 2) {
            String id = (String) units[i];
            var role = def.unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
            for (int k = 0; k < (Integer) units[i + 1]; k++) {
                int n = out.size();
                BlockPos at = BlockPos.containing(origin.add(dx + (n % 8 - 3.5) * 1.8, 0, dz - (n / 8) * 1.8 * Math.signum(dz) * -1));
                Mob m = Garrison.spawnUnit(level, role, at, faction);
                if (m == null) continue;
                Integrations.units().setAggressive(m);
                if (role.mounted()) Garrison.mount(m, Garrison.spawnHorse(level, at, rnd, role.horse()));
                out.add(m);
            }
        }
        return out;
    }
}
