package io.github.iixtapout.rebuildrome.life;

import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.List;

/** The player's planned city as a {@link Place}: its opened streets, squares and finished houses. */
public final class CityPlace implements Place {
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};

    private final ServerLevel level;
    private final CityState.City city;
    private int version;
    private byte[] walk = new byte[0];

    /** Colony given by a test whose houses have no huts, otherwise that of the city. */
    private final int guests;

    public CityPlace(ServerLevel level, CityState.City city) { this(level, city, -1); }

    public CityPlace(ServerLevel level, CityState.City city, int guests) {
        this.level = level;
        this.city = city;
        this.guests = guests;
    }

    CityState.City city() { return city; }

    @Override public int x0() { return city.x0; }
    @Override public int z0() { return city.z0; }
    @Override public int w() { return city.plan.w; }
    @Override public int d() { return city.plan.d; }

    @Override public boolean busy() { return city.working; }

    @Override
    public int version() {
        int built = 0;
        for (int i = 0; i < city.plan.lots.size(); i++) if (city.lot(i) == CityState.Lot.BUILT || city.lot(i) == CityState.Lot.ORDERED) built += 31 * i + city.lot(i).ordinal();
        int v = city.opened * 1_000_003 + (city.walled ? 7 : 0) + built + System.identityHashCode(city.plan);
        if (v != version) { version = v; mark(); }
        return version;
    }

    /** 1 = part of the town one may walk on. */
    private void mark() {
        CityPlan p = city.plan;
        walk = new byte[p.w * p.d];
        for (int i = 0; i < walk.length; i++)
            if (p.use[i] == CityPlan.STREET && (p.stage[i] <= city.opened || city.walled && p.stage[i] == CityPlan.WITH_WALL)) walk[i] = 1;
        for (int i = 0; i < p.lots.size(); i++) {
            Lot l = p.lots.get(i);
            if (l.opens() > city.opened) continue;
            boolean square = square(i);
            var r = l.rect();
            if (square || l == p.forum())
                for (int z = Math.max(0, r.minZ() - 1); z <= Math.min(p.d - 1, r.maxZ() + 1); z++) for (int x = Math.max(0, r.minX() - 1); x <= Math.min(p.w - 1, r.maxX() + 1); x++) if (p.level[z * p.w + x] != CityPlan.FREE) walk[z * p.w + x] = 1;
            if (city.lot(i) != CityState.Lot.BUILT) continue;
            for (int k = 1; k <= 3; k++) for (int s = -1; s <= 1; s++) {     // the threshold
                int x = l.doorX() + DX[l.side()] * k + DZ[l.side()] * s, z = l.doorZ() + DZ[l.side()] * k + DX[l.side()] * s;
                if (x >= 0 && z >= 0 && x < p.w && z < p.d && p.level[z * p.w + x] != CityPlan.FREE) walk[z * p.w + x] = 1;
            }
        }
    }

    private boolean square(int i) {
        CityCatalog.Building b = building(i);
        return b != null && b.entry().laid() && city.lot(i) == CityState.Lot.BUILT;
    }

    private CityCatalog.Building building(int i) {
        var all = CityCatalog.INSTANCE.buildings();
        return all.isDone() ? all.join().get(city.plan.lots.get(i).wish().id()) : null;
    }

    @Override public int walk(int column) { return column < walk.length && walk[column] == 1 ? city.plan.level[column] : NO; }

    @Override
    public List<Building> buildings() {
        List<Building> out = new ArrayList<>();
        for (int i = 0; i < city.plan.lots.size(); i++) {
            if (city.lot(i) != CityState.Lot.BUILT || square(i)) continue;
            Lot l = city.plan.lots.get(i);
            if (l == city.plan.forum() || l.wish().site().outside()) continue;
            var r = l.rect();
            out.add(new Building(use(l.wish().id()), city.x0 + l.doorX(), city.z0 + l.doorZ(), l.side(), l.level(), city.x0 + r.minX(), city.z0 + r.minZ(), city.x0 + r.maxX(), city.z0 + r.maxZ(), l.wish().id()));
        }
        return out;
    }

    private static Use use(String id) {
        if (id.contains("/house/") || id.contains("domus") || id.contains("insula") || id.contains("officina/casa")) return Use.HOME;
        if (id.contains("curia") && !id.contains("town/") || id.contains("colosseum") || id.contains("circus") || id.contains("ludus")) return Use.HALL;
        if (id.contains("tavern") || id.contains("caupona") || id.contains("thermopolium")) return Use.INN;
        if (id.contains("thermae")) return Use.BATHS;
        if (id.contains("temple") || id.contains("pantheon") || id.contains("library") || id.contains("bibliotheca") || id.contains("theatrum") || id.contains("basilica") || id.contains("/aedes_") || id.contains("capitolium") || id.contains("pantheum") || id.contains("atrium_vestae")) return Use.SIGHT;
        if (id.contains("warehouse") || id.contains("horreum")) return Use.STORE;
        return Use.WORK;
    }

    @Override
    public List<int[]> spots() {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < city.plan.lots.size(); i++) {
            Lot l = city.plan.lots.get(i);
            CityCatalog.Building b = building(i);
            if (b == null) continue;
            if (l == city.plan.forum() && l.opens() <= city.opened) {    // the market square has no marks of its own: people stand about in the open
                int cx = city.x0 + l.rect().centerX(), cz = city.z0 + l.rect().centerZ(), y = l.level() + 1, r = Math.min(l.rect().sizeX(), l.rect().sizeZ()) / 2 - 7;
                int[][] at = {{-5, -4}, {5, -3}, {-4, 6}, {6, 5}, {0, -8}, {-9, 1}, {9, 0}, {1, 9}};
                for (int k = 0; k < at.length; k++) if (Math.max(Math.abs(at[k][0]), Math.abs(at[k][1])) <= r)
                    out.add(new int[]{(k % 4 == 3 ? Spot.Kind.PLAY : k % 2 == 0 ? Spot.Kind.TALK : Spot.Kind.VIEW).ordinal(), cx + at[k][0], y, cz + at[k][1], (int) Math.toDegrees(Math.atan2(at[k][0], -at[k][1]))});
            }
            if (city.lot(i) != CityState.Lot.BUILT) continue;
            var bp = b.entry().laid() ? BlueprintLocator.load(b.pack().path() + "/" + b.entry().path() + ".blueprint") : java.util.Optional.<io.github.iixtapout.rebuildrome.settlement.build.Blueprint>empty();
            if (bp.isPresent()) {
                BlockPos anchor = CityService.anchor(city, i, b);
                Rotation rot = Rotation.values()[l.turns()];
                int[] a = BlueprintPlacer.rotate(bp.get().anchor()[0], bp.get().anchor()[2], bp.get(), rot);
                for (int[] s : bp.get().spots()) {
                    int[] r = BlueprintPlacer.rotate(s[1], s[3], bp.get(), rot);
                    out.add(new int[]{s[0], anchor.getX() - a[0] + r[0], anchor.getY() - bp.get().anchor()[1] + s[2], anchor.getZ() - a[1] + r[1], (s[4] + 90 * l.turns()) % 360});
                }
                continue;
            }
            String id = l.wish().id();
            int dx = DX[l.side()], dz = DZ[l.side()], yaw = new int[]{0, 90, 180, 270}[l.side()];           // looking at the building
            if (id.contains("mercatus") || id.contains("macellum")) for (int s = -2; s <= 2; s += 2)
                out.add(new int[]{Spot.Kind.BUY.ordinal(), city.x0 + l.doorX() + dx * 2 + dz * s, l.level() + 1, city.z0 + l.doorZ() + dz * 2 + dx * s, yaw});
            if (id.contains("temple") || id.contains("pantheon")) for (int s = -1; s <= 1; s += 2)
                out.add(new int[]{Spot.Kind.PRAY.ordinal(), city.x0 + l.doorX() + dx * 2 + dz * s, l.level() + 1, city.z0 + l.doorZ() + dz * 2 + dx * s, yaw});
        }
        for (var i : io.github.iixtapout.rebuildrome.city.Avenue.items(city.plan, city.people)) {        // benches, fountains and statues along the broad streets
            Spot.Kind k = switch (i.piece()) { case "sedes" -> Spot.Kind.SIT; case "fons" -> Spot.Kind.WATER; case "statua2", "statua4" -> Spot.Kind.VIEW; default -> null; };
            if (k == null) continue;
            int[] f = new int[][]{{0, 1}, {-1, 0}, {0, -1}, {1, 0}}[i.turns() & 3];         // where its front looks
            beside(out, k, i, f, i.turns() * 90 % 360);
        }
        return out;
    }

    private void beside(List<int[]> l, Spot.Kind k, io.github.iixtapout.rebuildrome.city.Avenue.Item i, int[] f, int yaw) {
        int away = k == Spot.Kind.SIT ? 0 : k == Spot.Kind.WATER ? 3 : 2;
        for (int s = k == Spot.Kind.SIT ? -1 : 0; s <= (k == Spot.Kind.SIT ? 1 : 0); s++)
            l.add(new int[]{k.ordinal(), city.x0 + i.x() + f[0] * away + f[1] * s, i.level() + 1, city.z0 + i.z() + f[1] * away + f[0] * s, k == Spot.Kind.SIT ? yaw : (yaw + 180) % 360});
    }

    @Override
    public List<int[]> gates() {
        List<int[]> out = new ArrayList<>();
        CityPlan p = city.plan;
        for (int s = 0; s < 4; s++) {                                    // the farthest column of each main street that is laid
            int far = 0;
            for (int k = 1; ; k++) {
                int x = p.cx + DX[s] * k, z = p.cz + DZ[s] * k;
                if (x < 1 || z < 1 || x >= p.w - 1 || z >= p.d - 1 || walk[z * p.w + x] == 0) break;
                far = k;
            }
            if (far > 30) out.add(new int[]{p.cx + DX[s] * far, p.cz + DZ[s] * far});
        }
        return out;
    }

    @Override
    public List<int[]> works() {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < city.plan.lots.size(); i++) {
            Lot l = city.plan.lots.get(i);
            if (city.lot(i) == CityState.Lot.ORDERED && !l.wish().site().outside()) out.add(new int[]{l.doorX() + DX[l.side()] * 3, l.doorZ() + DZ[l.side()] * 3, new int[]{0, 90, 180, 270}[l.side()]});
        }
        return out;
    }

    @Override public int tier() { return Math.max(0, city.opened); }
    @Override public int colony() { return guests >= 0 ? guests : LifeService.guests >= 0 ? LifeService.guests : city.colony; }
    @Override public java.util.UUID settlement() { return city.settlement; }
    @Override public String folk() {
        var d = io.github.iixtapout.rebuildrome.capital.CapitalDefinition.Registry.INSTANCE.of(city.people);
        return VillagePlace.folk(d == null ? city.people : d.culture());
    }
    /** The great Rome of the world, not a city of the player's. */
    private boolean rome() { return "rome".equals(city.people); }
    @Override public double bustle() { return rome() ? io.github.iixtapout.rebuildrome.core.RRConfig.ROME_PEOPLE.get() : 1; }
    @Override public double passing() { return rome() ? 0.65 : 0; }
    @Override public List<Regular> regulars(ServerLevel l) { 
        if (!rome()) return hall() == null ? List.of() : io.github.iixtapout.rebuildrome.rome.experts.ExpertService.regulars(l, owner(l), hall());
        List<Regular> out = new ArrayList<>(io.github.iixtapout.rebuildrome.rome.figures.FigureService.regulars(l));
        out.addAll(io.github.iixtapout.rebuildrome.rome.places.PlaceService.regulars(l));
        return out;
    }

    /** Town hall of a city of the player's, null as long as there is none. */
    private String hall() {
        if (colony() < 0) return null;
        for (int i = 0; i < city.plan.lots.size(); i++) if (city.lot(i) == CityState.Lot.BUILT && city.plan.lots.get(i).wish().id().contains("town/curia")) return city.plan.lots.get(i).wish().id();
        return null;
    }

    /** Tests: whose city it is. */
    public static net.minecraft.server.level.ServerPlayer master;

    private net.minecraft.server.level.ServerPlayer owner(ServerLevel l) {
        return master != null ? master : l.getServer().getPlayerList().getPlayers().stream().filter(p -> Integrations.colonies().isMember(l, colony(), p)).findFirst().orElse(null);
    }
    @Override public void addressed(net.minecraft.server.level.ServerPlayer p, String regular) {
        var f = io.github.iixtapout.rebuildrome.rome.figures.Figure.of(regular);
        if (f != null) io.github.iixtapout.rebuildrome.rome.figures.FigureService.open(p, f);
        else if (!io.github.iixtapout.rebuildrome.rome.places.PlaceService.addressed(p, regular)) io.github.iixtapout.rebuildrome.rome.experts.ExpertService.addressed(p, regular);
    }
    @Override public net.minecraft.network.chat.Component greets(net.minecraft.server.level.ServerPlayer p, String regular) { 
        if (regular.startsWith("keeper:")) return io.github.iixtapout.rebuildrome.rome.places.PlaceService.greets(regular);
        if (regular.startsWith("expert:")) return io.github.iixtapout.rebuildrome.rome.experts.ExpertService.greets(p, regular);
        return io.github.iixtapout.rebuildrome.rome.figures.FigureService.greeting(p, regular);
    }
    @Override public int[] square(String id) {
        for (Lot l : city.plan.lots) if (l.wish().id().equals(id)) return new int[]{l.doorX() + DX[l.side()] * 2, l.doorZ() + DZ[l.side()] * 2};
        return null;
    }
    @Override public Rush rush(ServerLevel l) { return rome() ? io.github.iixtapout.rebuildrome.rome.life.RomeDays.rush(l) : null; }
    @Override public int citizens() { return rome() ? 80 : city.colony < 0 ? 0 : Integrations.colonies().citizenCount(city.colony); }

    @Override
    public boolean alarm(ServerLevel level) {
        if (rome()) return io.github.iixtapout.rebuildrome.rome.civil.CivilService.fighting(level);
        return city.colony >= 0 && (RaidState.get(level).raids().stream().anyMatch(r -> r.colony == city.colony && r.started && !r.retreating));
    }
}
