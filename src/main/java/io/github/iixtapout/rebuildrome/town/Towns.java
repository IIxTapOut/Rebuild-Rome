package io.github.iixtapout.rebuildrome.town;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.empire.ColonyStats;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.town.TownState.House;
import io.github.iixtapout.rebuildrome.town.TownState.Town;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The mod's own towns as the rest of it sees them. */
public final class Towns implements ColonyAccess {
    @Override public void onBuildingFinished(Consumer<BuildingFinished> listener) { TownService.FINISHED.add(listener); }

    private static Town town(ServerLevel level, int id) { return TownState.get(level).of(id); }

    @Override
    public int citizenCount(int id) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) for (ServerLevel l : server.getAllLevels()) if (town(l, id) instanceof Town t) return (int) t.people;
        return 0;
    }

    private static ColonyInfo info(Town t) {
        Map<String, Integer> levels = new HashMap<>();
        for (House h : t.houses) levels.merge(h.role(), h.level, Math::max);
        return new ColonyInfo(t.id, t.name, t.center, new ColonyStats((int) t.people, levels.getOrDefault("townhall", 0), t.houses.size(), levels));
    }

    @Override public Optional<ColonyInfo> colonyAt(ServerLevel level, BlockPos pos) { return TownState.get(level).towns().stream().filter(t -> t.contains(pos)).findFirst().map(Towns::info); }

    @Override public List<ColonyInfo> colonies(ServerLevel level) { return TownState.get(level).towns().stream().map(Towns::info).toList(); }

    @Override public boolean isMember(ServerLevel level, int id, Player p) { return town(level, id) instanceof Town t && TownService.member(t, p); }

    @Override public boolean isOwner(ServerLevel level, int id, Player p) { return town(level, id) instanceof Town t && p.getUUID().equals(t.owner); }

    @Override public List<BlockPos> colonyCenters(ServerLevel level) { return TownState.get(level).towns().stream().map(t -> t.center).toList(); }

    // ------------------------------------------------------------------ storehouse: one for everything, coins included

    private static Map<String, Double> goods(ServerLevel level, int id) { return IndustryState.get(level).of(id).goods; }

    private static Item item(String id) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR); }

    private static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }

    @Override public int countInStorage(ServerLevel level, int colony, Item item) { return (int) Math.floor(goods(level, colony).getOrDefault(id(item), 0.0)); }

    @Override
    public int takeFromStorage(ServerLevel level, int colony, Item item, int count) {
        int n = Math.min(count, countInStorage(level, colony, item));
        if (n <= 0) return 0;
        goods(level, colony).merge(id(item), (double) -n, Double::sum);
        IndustryState.get(level).setDirty();
        return n;
    }

    @Override
    public ItemStack takeMatching(ServerLevel level, int colony, Predicate<ItemStack> filter, int count) {
        for (var e : goods(level, colony).entrySet()) {
            Item i = item(e.getKey());
            if (e.getValue() < 1 || i == Items.AIR || !filter.test(new ItemStack(i))) continue;
            int n = (int) Math.min(count, Math.floor(e.getValue()));
            e.setValue(e.getValue() - n);
            IndustryState.get(level).setDirty();
            return new ItemStack(i, n);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public int countMatching(ServerLevel level, int colony, Predicate<ItemStack> filter) {
        double n = 0;
        for (var e : goods(level, colony).entrySet()) {
            Item i = item(e.getKey());
            if (i != Items.AIR && filter.test(new ItemStack(i))) n += Math.floor(e.getValue());
        }
        return (int) n;
    }

    @Override
    public int putInStorage(ServerLevel level, int colony, ItemStack stack) {
        if (town(level, colony) == null || stack.isEmpty()) return 0;
        if (!id(stack.getItem()).equals(TownService.COIN)) return IndustryService.store(level, colony, id(stack.getItem()), stack.getCount());
        goods(level, colony).merge(TownService.COIN, (double) stack.getCount(), Double::sum);
        IndustryState.get(level).setDirty();
        return stack.getCount();
    }

    // ------------------------------------------------------------------ land and buildings

    @Override
    public List<BlockPos[]> buildingAreas(ServerLevel level, int id) {
        return town(level, id) instanceof Town t ? t.houses.stream().map(h -> new BlockPos[]{h.low, h.high}).toList() : List.of();
    }

    @Override
    public List<Building> buildings(ServerLevel level, int id) {
        if (!(town(level, id) instanceof Town t)) return List.of();
        List<Building> out = new java.util.ArrayList<>();
        for (House h : t.houses) out.add(new Building(h.path, h.level, h.anchor, h.low, h.high));
        for (var s : t.sites) if (!s.upgrade()) out.add(new Building(s.house.path, 0, s.house.anchor, s.house.low, s.house.high));
        return out;
    }

    @Override public boolean claims(ServerLevel level, int id, BlockPos pos) { return town(level, id) instanceof Town t && t.contains(pos); }

    @Override
    public void claim(ServerLevel level, int id, BlockPos around, int chunks) {
        if (!(town(level, id) instanceof Town t)) return;
        int r = chunks * 16;
        t.include(around.getX() - r, around.getZ() - r, around.getX() + r, around.getZ() + r);
        TownState.get(level).setDirty();
    }

    @Override
    public List<StructureOrder> structureOrders(ServerLevel level, int id) {
        return town(level, id) instanceof Town t ? t.sites.stream().map(s -> new StructureOrder(s.house.folder, s.house.path + (s.house.leveled ? s.level : ""), s.house.anchor, s.house.turns)).toList() : List.of();
    }

    @Override
    public BlockPos turn(BlockPos p, int turns) {
        return switch (turns & 3) { case 1 -> new BlockPos(-p.getZ(), p.getY(), p.getX()); case 2 -> new BlockPos(-p.getX(), p.getY(), -p.getZ()); case 3 -> new BlockPos(p.getZ(), p.getY(), -p.getX()); default -> p; };
    }

    @Override
    public int trainBuilders(ServerLevel level, int id, double experience) {
        if (!(town(level, id) instanceof Town t) || t.lessons >= 0.5) return 0;
        t.lessons = Math.min(0.5, t.lessons + experience / 4000.0);
        TownState.get(level).setDirty();
        return 1;
    }

    @Override
    public void cheer(ServerLevel level, int id, int days) {
        if (!(town(level, id) instanceof Town t)) return;
        t.festive = Math.max(t.festive, level.getDayTime() / 24000L + days);
        TownState.get(level).setDirty();
    }

    // ------------------------------------------------------------------ tests

    /** Land of a town founded without a plan, to each side. */
    private static final int LAND = 80;

    @Override public int createColonyForTest(ServerLevel level, BlockPos pos, Player owner, String name) { return TownState.get(level).add(name, owner.getUUID(), pos, LAND).id; }

    @Override
    public boolean addBuildingForTest(ServerLevel level, BlockPos pos, String role, int buildingLevel, Player placer) {
        Town t = TownState.get(level).towns().stream().filter(x -> x.contains(pos)).findFirst().orElse(null);
        String path = TownBuilding.Registry.INSTANCE.path(role);
        if (t == null) return false;
        if (path == null) path = "test/" + role;                              // something only the test knows
        t.houses.add(new House("rebuildrome/roma", path, buildingLevel, true, pos, 0, pos.offset(-2, -1, -2), pos.offset(2, -1, 2)));
        TownState.get(level).setDirty();
        return true;
    }

    @Override
    public List<net.minecraft.world.entity.Entity> settleForTest(ServerLevel level, int id, int count) {
        if (town(level, id) instanceof Town t) t.people += count;
        return List.of();
    }

    @Override
    public void deleteColonyForTest(ServerLevel level, int id) {
        TownState.get(level).remove(id);
        IndustryState.get(level).forget(id);
    }
}
