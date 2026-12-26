package io.github.iixtapout.rebuildrome.client.dev;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Console: people faces|units|traders &lt;look&gt; [distance] – a line of them on a stage in the air, seen from the front;
 * people wear &lt;look&gt; &lt;distance&gt; piece,piece|piece,piece… – trying on gear, side by side;
 * people one &lt;culture&gt; &lt;unit&gt; [distance] and people guard &lt;id&gt; &lt;rank&gt; [distance] – one alone, riders on their horses.
 */
final class PeopleScenes {
    private PeopleScenes() {}

    private static final List<Entity> SHOWN = new ArrayList<>();
    private static final BlockPos STAGE = new BlockPos(0, 230, 0);

    static void run(ServerLevel level, ServerPlayer p, String[] a) {
        if (a[1].equals("patrols")) {
            var c = io.github.iixtapout.rebuildrome.life.LifeService.crowd(CityScenes.city);
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("[People] {}", c == null ? "nobody" : c.patrols.report() + " " + c.patrols.men().stream().map(m -> m.getName().getString() + " " + (m.blockPosition().getX() - CityScenes.city.x0 - CityScenes.city.plan.cx) + "," + (m.blockPosition().getZ() - CityScenes.city.z0 - CityScenes.city.plan.cz)).toList());
            return;
        }
        if (a[1].equals("doors")) {                                       // which houses of the city have a way in
            for (var c : io.github.iixtapout.rebuildrome.city.CityState.get(level).cities()) {
                var crowd = io.github.iixtapout.rebuildrome.life.LifeService.crowd(c);
                if (crowd == null) continue;
                var with = crowd.doors().stream().collect(java.util.stream.Collectors.groupingBy(d -> d.id().isEmpty() ? "gate" : d.id(), java.util.TreeMap::new, java.util.stream.Collectors.counting()));
                var all = new io.github.iixtapout.rebuildrome.life.CityPlace(level, c).buildings().stream().collect(java.util.stream.Collectors.groupingBy(b -> b.id(), java.util.TreeMap::new, java.util.stream.Collectors.counting()));
                RebuildRome.LOGGER.info("[Life] {} people, {} µs per tick, {}; doors {}", crowd.people().size(), (int) crowd.cost(), crowd.ways(), with);
                all.forEach((id, n) -> { if (with.getOrDefault(id, 0L) < n) RebuildRome.LOGGER.info("[Life] no way into {} of {} {}", n - with.getOrDefault(id, 0L), n, id); });
                crowd.resetCost();
            }
            return;
        }
        var there = level.getEntities(p, new net.minecraft.world.phys.AABB(STAGE).inflate(30));
        there.forEach(Entity::discard);
        RebuildRome.LOGGER.info("[People] {} gone, {} of them known", there.size(), SHOWN.stream().filter(Entity::isRemoved).count());
        SHOWN.clear();
        for (BlockPos q : BlockPos.betweenClosed(STAGE.offset(-12, -1, -6), STAGE.offset(12, -1, 10))) level.setBlock(q, Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 2);
        for (BlockPos q : BlockPos.betweenClosed(STAGE.offset(-12, 0, -6), STAGE.offset(12, 6, -6))) level.setBlock(q, Blocks.WHITE_TERRACOTTA.defaultBlockState(), 2);
        String look = a[2];
        int n = 0;
        if (a[1].equals("one") || a[1].equals("guard")) {
            alone(level, a);
            double far = a.length > 4 ? Double.parseDouble(a[4]) : 3.4, up = a.length > 5 ? Double.parseDouble(a[5]) : 1.0;
            p.teleportTo(level, STAGE.getX() + 0.5, STAGE.getY() + up - p.getEyeHeight() + 0.1, STAGE.getZ() + 0.5 + far, 180, 1);
            return;
        }
        if (a[1].equals("guards")) {                                       // people guards <rank> <distance> <legend> <legend> …
            for (int k = 4; k < a.length; k++) {
                var who = io.github.iixtapout.rebuildrome.retinue.Legend.of(a[k]);
                var d = io.github.iixtapout.rebuildrome.retinue.RetinueRegistry.INSTANCE.byId(who.place);
                Mob m = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(d.entity())).create(level);
                m.moveTo(STAGE.getX(), STAGE.getY(), STAGE.getZ());
                m.getPersistentData().putString(People.KEY, d.freed() ? "gladiator#" + k % 4 : "guard#" + 4 * (d.order() % 2));
                level.addFreshEntity(m);
                io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(m, d.gearAt(Integer.parseInt(look), who.id()).stream().map(g -> g.replace("{dye}", "purple").replace("{hex}", "5B1F6B")).toList());
                show(m, n++, a.length - 4);
            }
        } else if (a[1].equals("wear")) {
            String[] men = a[4].split("\\|");
            for (String gear : men) {
                Mob m = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("recruits:recruit_shieldman")).create(level);
                m.moveTo(STAGE.getX(), STAGE.getY(), STAGE.getZ());
                level.addFreshEntity(m);
                m.getPersistentData().putString(People.KEY, look);
                io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(m, java.util.Arrays.stream(gear.split(",")).map(g -> g.indexOf(':') < 0 ? "antiquelegacy:" + g : g).toList());
                show(m, n++, men.length);
            }
        } else if (a[1].equals("units")) {
            var c = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, look));
            if (c.isEmpty()) return;
            var roles = c.get().unitRoles();
            for (var r : roles) { show(Garrison.spawnUnit(level, r, STAGE.offset(0, 0, 0), null), n++, roles.size()); if (n > 0 && SHOWN.getLast() instanceof Mob m && m.getVehicle() != null) m.getVehicle().discard(); }
        } else for (int k = 0; k < People.VARIANTS; k++) {
            var type = a[1].equals("traders") ? EntityType.WANDERING_TRADER : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("recruits:recruit"));
            Entity e = type.create(level);
            do e.setUUID(UUID.randomUUID()); while (People.face(e).variant() != k);
            e.moveTo(STAGE.getX(), STAGE.getY(), STAGE.getZ());
            level.addFreshEntity(e);
            show(e, n++, People.VARIANTS);
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("culture", look);
            People.set(e, look);
            e.getPersistentData().put(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.UNIT_KEY, t);
        }
        double far = a.length > 3 ? Double.parseDouble(a[3]) : 8;
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 2, () -> level.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class, new net.minecraft.world.phys.AABB(STAGE).inflate(30)).forEach(Entity::discard)));
        p.teleportTo(level, STAGE.getX() + 0.5, STAGE.getY() + 1.1 - p.getEyeHeight() + 0.2, STAGE.getZ() + 0.5 + far, 180, 2);
    }

    private static void alone(ServerLevel level, String[] a) {
        for (BlockPos q : BlockPos.betweenClosed(STAGE.offset(-12, 0, -6), STAGE.offset(12, 6, -6))) level.setBlock(q, Blocks.RED_TERRACOTTA.defaultBlockState(), 2);
        Mob m;
        if (a[1].equals("one")) {
            var role = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, a[2])).orElseThrow().unitRoles().stream().filter(r -> r.id().equals(a[3])).findFirst().orElseThrow();
            m = Garrison.spawnUnit(level, role, STAGE, null);
            if (m.getVehicle() == null) Garrison.provide(level, m, role, new java.util.Random(4));
        } else {
            var d = io.github.iixtapout.rebuildrome.retinue.RetinueRegistry.INSTANCE.byId(a[2]);
            m = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(d.entity())).create(level);
            m.moveTo(STAGE.getX() + 0.5, STAGE.getY(), STAGE.getZ() + 0.5);
            level.addFreshEntity(m);
            m.getPersistentData().putString(People.KEY, d.freed() ? "gladiator#1" : "guard#" + 4 * (d.order() % 2));
            io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(m, d.gearAt(Integer.parseInt(a[3]), a.length > 6 ? a[6] : "").stream().map(g -> g.replace("{dye}", "purple").replace("{hex}", "5B1F6B")).toList());
        }
        if (m == null) return;
        Entity whole = m.getVehicle() == null ? m : m.getVehicle();
        pose(whole, m);
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 3, () -> pose(whole, m)));
    }

    private static void pose(Entity whole, Mob m) {
        for (Entity e : whole == m ? List.of(m) : List.of(whole, m)) {
            float yaw = whole == m ? 58 : 62;
            e.moveTo(STAGE.getX() + 0.5, e.getY(), STAGE.getZ() + 0.5, yaw, 0);
            e.setYHeadRot(yaw - 34);
            e.setYBodyRot(yaw);
            if (e instanceof Mob x) { x.setNoAi(true); x.setCustomNameVisible(false); x.setCustomName(null); }
            if (!SHOWN.contains(e)) SHOWN.add(e);
        }
    }

    private static void show(Entity e, int n, int of) {
        if (e == null) return;
        double x = STAGE.getX() + 0.5 + (n - (of - 1) / 2.0) * 1.55;
        float yaw = n % 4 == 3 ? 35 : n % 4 == 1 ? -30 : 0;
        e.moveTo(x, STAGE.getY(), STAGE.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        if (e instanceof Mob m) { m.setNoAi(true); m.setPersistenceRequired(); m.setCustomNameVisible(false); }
        SHOWN.add(e);
    }
}
