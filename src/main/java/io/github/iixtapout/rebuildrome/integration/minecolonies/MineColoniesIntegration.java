package io.github.iixtapout.rebuildrome.integration.minecolonies;

import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.eventbus.events.colony.buildings.BuildingConstructionModEvent;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Tuple;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Adapter MineColonies → {@link ColonyAccess}. Only class-loaded when MineColonies is present. */
public final class MineColoniesIntegration implements ColonyAccess {
    private final List<Consumer<BuildingFinished>> listeners = new CopyOnWriteArrayList<>();

    private MineColoniesIntegration() {}

    public static ColonyAccess create() {
        MineColoniesIntegration integration = new MineColoniesIntegration();
        IMinecoloniesAPI.getInstance().getEventBus()
                .subscribe(BuildingConstructionModEvent.class, integration::handleConstruction);
        return integration;
    }

    private void handleConstruction(BuildingConstructionModEvent event) {
        if (!(event.getColony().getWorld() instanceof ServerLevel level)) return;
        Tuple<BlockPos, BlockPos> corners = event.getBuilding().getCorners();
        BuildingFinished finished = new BuildingFinished(
                level,
                event.getColony().getID(),
                event.getBuilding().getID(),
                corners.getA(),
                corners.getB(),
                event.getBuilding().getBuildingLevel());
        listeners.forEach(l -> l.accept(finished));
    }

    @Override
    public void onBuildingFinished(Consumer<BuildingFinished> listener) {
        listeners.add(listener);
    }

    @Override
    public int citizenCount(int colonyId) {
        // TODO(M4): resolve dimension properly; colonies are per level.
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (colony.getID() == colonyId) {
                return colony.getCitizenManager().getCurrentCitizenCount();
            }
        }
        return 0;
    }

    @Override
    public java.util.List<net.minecraft.core.BlockPos> colonyCenters(net.minecraft.server.level.ServerLevel level) {
        return IColonyManager.getInstance().getColonies(level).stream().map(IColony::getCenter).toList();
    }

    @Override
    public java.util.List<BlockPos[]> buildingAreas(ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return java.util.List.of();
        java.util.List<BlockPos[]> out = new java.util.ArrayList<>();
        for (var b : c.getServerBuildingManager().getBuildings().values()) {
            if (b.getBuildingLevel() <= 0) continue;
            Tuple<BlockPos, BlockPos> t = b.getCorners();
            out.add(new BlockPos[]{t.getA(), t.getB()});
        }
        return out;
    }

    @Override
    public java.util.List<Building> buildings(ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return java.util.List.of();
        java.util.List<Building> out = new java.util.ArrayList<>();
        for (var b : c.getServerBuildingManager().getBuildings().values()) {
            Tuple<BlockPos, BlockPos> t = b.getCorners();
            out.add(new Building(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBuildingType().getBuildingBlock()).toString(),
                    b.getBuildingLevel(), b.getID(), t.getA(), t.getB()));
        }
        return out;
    }

    @Override
    public java.util.Set<String> stylePacks(ServerLevel level) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (IColony c : IColonyManager.getInstance().getColonies(level)) {
            out.add(c.getStructurePack());
            for (var b : c.getServerBuildingManager().getBuildings().values()) out.add(b.getStructurePack());
            for (var o : c.getWorkManager().getWorkOrders().values()) out.add(o.getStructurePack());
        }
        return out;
    }

    @Override
    public boolean claims(ServerLevel level, int colonyId, BlockPos pos) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        return c != null && c.isCoordInColony(level, pos);
    }

    @Override
    public void claim(ServerLevel level, int colonyId, BlockPos around, int chunks) {
        if (IColonyManager.getInstance().getColonyByWorld(colonyId, level) instanceof com.minecolonies.core.colony.Colony c)
            com.minecolonies.core.util.ChunkDataHelper.staticClaimInRange(c, true, around, chunks, level, false);
    }

    @Override
    public Order orderNew(ServerLevel level, int colonyId, String hut, String pack, String path, BlockPos anchor, int turns, String name,
                          net.minecraft.world.entity.player.Player player) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return Order.NO_COLONY;
        if (!c.isCoordInColony(level, anchor)) return Order.OUTSIDE;
        var turn = com.ldtteam.structurize.api.RotationMirror.values()[turns & 3];
        if (c.getWorkManager().getWorkOrders().values().stream().anyMatch(o -> o.getLocation().equals(anchor))) return Order.ORDERED;
        var builders = builders(c);
        if (hut == null) {
            if (builders.isEmpty()) return Order.NO_BUILDER;
            c.getWorkManager().addWorkOrder(com.minecolonies.core.colony.workorders.WorkOrderDecoration.create(
                    com.minecolonies.api.colony.workorders.WorkOrderType.BUILD, pack, path, name, anchor, turn, 0), false);
            return Order.ORDERED;
        }
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(hut));
        boolean first = hut.endsWith("blockhutbuilder");                 // a builder raises his own hut
        if (locked(c, block)) return Order.NOT_YET;
        if (!first && builders.isEmpty()) return Order.NO_BUILDER;
        var building = place(level, c, hut, pack, path, anchor, turn, player);
        if (building == null) return Order.BLOCKED;
        if (first && building.getAllAssignedCitizen().isEmpty()) return Order.WAITING;
        // builders look for work within 100 blocks only; what lies further off is given to the nearest one by name
        BlockPos by = BlockPos.ZERO;
        if (!first) {
            var near = builders.stream().min(java.util.Comparator.comparingDouble(b -> b.getPosition().distSqr(anchor))).orElseThrow();
            if (near.getPosition().distSqr(anchor) > 95 * 95) by = near.getPosition();
        }
        building.requestUpgrade(player, by);
        return c.getWorkManager().getWorkOrders().values().stream().anyMatch(o -> o.getLocation().equals(anchor)) ? Order.ORDERED : Order.WAITING;
    }

    @Override
    public Order upgradeHut(ServerLevel level, int colonyId, BlockPos hut, net.minecraft.world.entity.player.Player player) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return Order.NO_COLONY;
        var b = c.getServerBuildingManager().getBuilding(hut);
        if (b == null || b.getBuildingLevel() < 1 || b.getBuildingLevel() >= b.getMaxBuildingLevel() || b.isDeconstructed()) return Order.BLOCKED;
        if (c.getWorkManager().getWorkOrders().values().stream().anyMatch(o -> o.getLocation().equals(hut))) return Order.ORDERED;
        int to = b.getBuildingLevel() + 1;
        var pack = com.ldtteam.structurize.storage.StructurePacks.getStructurePack(b.getStructurePack());
        String path = b.getBlueprintPath().replace(".blueprint", "").replaceAll("[0-9]$", "") + to + ".blueprint";
        if (pack == null || !java.nio.file.Files.exists(pack.getPath().resolve(path))) return Order.BLOCKED;
        // everything MineColonies would refuse with a message to all players is looked at first
        var builders = builders(c);
        if (builders.isEmpty()) return Order.NO_BUILDER;
        if (locked(c, b.getBuildingType().getBuildingBlock())) return Order.NOT_YET;
        BlockPos by = BlockPos.ZERO;
        if (b.getBuildingType() == com.minecolonies.api.colony.buildings.ModBuildings.builder.get()) {
            if (!builders.contains(b)) return Order.NOT_YET;             // a builder raises his own hut
            by = hut;
        } else {
            var near = builders.stream().filter(x -> x.getBuildingLevel() >= to).min(java.util.Comparator.comparingDouble(x -> x.getPosition().distSqr(hut))).orElse(null);
            if (near == null) return Order.NOT_YET;
            if (near.getPosition().distSqr(hut) > 95 * 95) by = near.getPosition();
        }
        b.requestUpgrade(player, by);
        return c.getWorkManager().getWorkOrders().values().stream().anyMatch(o -> o.getLocation().equals(hut)) ? Order.ORDERED : Order.BLOCKED;
    }

    /** Builders' huts that stand and have somebody working there. */
    private static java.util.List<com.minecolonies.api.colony.buildings.IBuilding> builders(IColony c) {
        return c.getServerBuildingManager().getBuildings().values().stream()
                .filter(b -> b.getBuildingType() == com.minecolonies.api.colony.buildings.ModBuildings.builder.get() && b.getBuildingLevel() > 0 && !b.getAllAssignedCitizen().isEmpty())
                .toList();
    }

    /** Must the university discover this building first? */
    private static boolean locked(IColony c, net.minecraft.world.level.block.Block hut) {
        var effect = c.getResearchManager().getResearchEffectIdFrom(hut);
        return com.minecolonies.api.IMinecoloniesAPI.getInstance().getGlobalResearchTree().hasResearchEffect(effect)
                && c.getResearchManager().getResearchEffects().getEffectStrength(effect) < 1;
    }

    /** Puts a hut block into the world with its blueprint, as the build tool does; registering is done by the block itself. */
    private static com.minecolonies.api.colony.buildings.IBuilding place(ServerLevel level, IColony c, String hut, String pack, String path, BlockPos pos,
                                                                          com.ldtteam.structurize.api.RotationMirror turn, net.minecraft.world.entity.player.Player player) {
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(hut));
        if (level.getBlockState(pos).is(block)) return IColonyManager.getInstance().getBuilding(level, pos);
        level.setBlockAndUpdate(pos, block.defaultBlockState().rotate(turn.rotation()));
        if (level.getBlockEntity(pos) instanceof com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding te) {
            te.setPackName(pack);
            te.setBlueprintPath(path);
            te.setRotationMirror(turn);
        }
        block.setPlacedBy(level, pos, level.getBlockState(pos), player, new net.minecraft.world.item.ItemStack(block));
        return IColonyManager.getInstance().getBuilding(level, pos);
    }

    @Override
    public int found(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name, String pack, String path, int turns) {
        if (!IColonyManager.getInstance().isFarEnoughFromColonies(level, pos) || IColonyManager.getInstance().getIColonyByOwner(level, owner) != null) return -1;
        IColony c = IColonyManager.getInstance().createColony(level, pos, owner, name, pack);
        if (c == null) return -1;
        place(level, c, "minecolonies:blockhuttownhall", pack, path, pos, com.ldtteam.structurize.api.RotationMirror.values()[turns & 3], owner);
        return c.getID();
    }

    @Override
    public int createColonyForTest(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                                   net.minecraft.world.entity.player.Player owner, String name) {
        // Structurize pack *name* (pack.json "name"), here the Roman pack of the player
        IColony c = IColonyManager.getInstance().createColony(level, pos, owner, name, "Byzantine_for_1.20");
        return c == null ? -1 : c.getID();
    }

    @Override
    public void deleteColonyForTest(net.minecraft.server.level.ServerLevel level, int colonyId) {
        IColonyManager.getInstance().deleteColonyByWorld(colonyId, false, level);
    }

    private static ColonyInfo info(IColony c) {
        java.util.Map<String, Integer> levels = new java.util.HashMap<>();
        int count = 0;
        for (var b : c.getServerBuildingManager().getBuildings().values()) {
            if (b.getBuildingLevel() <= 0) continue; // placed hut, not built yet
            count++;
            String type = b.getBuildingType().getRegistryName().getPath();
            levels.merge(type, b.getBuildingLevel(), Math::max);
        }
        var th = c.getServerBuildingManager().getTownHall();
        int townHall = th == null ? 0 : th.getBuildingLevel();
        return new ColonyInfo(c.getID(), c.getName(), c.getCenter(),
                new io.github.iixtapout.rebuildrome.empire.ColonyStats(c.getCitizenManager().getCurrentCitizenCount(), townHall, count, levels));
    }

    @Override
    public java.util.Optional<ColonyInfo> colonyAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        IColony c = IColonyManager.getInstance().getColonyByPosFromWorld(level, pos);
        return c == null ? java.util.Optional.empty() : java.util.Optional.of(info(c));
    }

    @Override
    public java.util.List<ColonyInfo> colonies(net.minecraft.server.level.ServerLevel level) {
        return IColonyManager.getInstance().getColonies(level).stream().map(MineColoniesIntegration::info).toList();
    }

    @Override
    public boolean isMember(net.minecraft.server.level.ServerLevel level, int colonyId, net.minecraft.world.entity.player.Player player) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        return c != null && c.getPermissions().isColonyMember(player);
    }

    @Override
    public boolean isOwner(net.minecraft.server.level.ServerLevel level, int colonyId, net.minecraft.world.entity.player.Player player) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        return c != null && player.getUUID().equals(c.getPermissions().getOwner());
    }

    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> STORE = net.minecraft.server.level.TicketType.create("rebuildrome_store", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 200);

    @Override
    public void wake(ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return;
        for (var wh : c.getServerBuildingManager().getWareHouses()) {
            var k = wh.getCorners();
            for (int x = Math.min(k.getA().getX(), k.getB().getX()) >> 4; x <= Math.max(k.getA().getX(), k.getB().getX()) >> 4; x++)
                for (int z = Math.min(k.getA().getZ(), k.getB().getZ()) >> 4; z <= Math.max(k.getA().getZ(), k.getB().getZ()) >> 4; z++) {
                    var at = new net.minecraft.world.level.ChunkPos(x, z);
                    if (level.hasChunk(x, z)) continue;
                    level.getChunkSource().addRegionTicket(STORE, at, 1, at);
                    level.getChunk(x, z);
                }
        }
    }

    private static java.util.List<net.neoforged.neoforge.items.IItemHandler> storages(net.minecraft.server.level.ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return java.util.List.of();
        java.util.List<net.neoforged.neoforge.items.IItemHandler> out = new java.util.ArrayList<>();
        for (var wh : c.getServerBuildingManager().getWareHouses()) {
            var h = wh.getItemHandlerCap();
            if (h != null) out.add(h);
        }
        return out;
    }

    @Override
    public int countInStorage(net.minecraft.server.level.ServerLevel level, int colonyId, net.minecraft.world.item.Item item) {
        int n = 0;
        for (var h : storages(level, colonyId))
            for (int s = 0; s < h.getSlots(); s++) if (h.getStackInSlot(s).is(item)) n += h.getStackInSlot(s).getCount();
        return n;
    }

    @Override
    public int takeFromStorage(net.minecraft.server.level.ServerLevel level, int colonyId, net.minecraft.world.item.Item item, int count) {
        int taken = 0;
        for (var h : storages(level, colonyId))
            for (int s = 0; s < h.getSlots() && taken < count; s++)
                if (h.getStackInSlot(s).is(item)) taken += h.extractItem(s, count - taken, false).getCount();
        return taken;
    }

    @Override
    public boolean addBuildingForTest(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, String hut,
                                      int buildingLevel, net.minecraft.world.entity.player.Player placer) {
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecolonies", "blockhut" + hut));
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(level, pos);
        // same path as MineColonies' build tool: pack + blueprint on the hut, then setPlacedBy registers the building
        if (level.getBlockEntity(pos) instanceof com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding te) {
            te.setPackName(colony != null ? colony.getStructurePack() : "Byzantine_for_1.20");
            te.setBlueprintPath(hut + "1.blueprint");
            te.setRotationMirror(com.ldtteam.structurize.api.RotationMirror.NONE);
        }
        block.setPlacedBy(level, pos, level.getBlockState(pos), placer, new net.minecraft.world.item.ItemStack(block));
        var building = IColonyManager.getInstance().getBuilding(level, pos);
        if (building == null) return false;
        building.setBuildingLevel(buildingLevel);
        return true;
    }

    @Override
    public boolean raided(ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        return c != null && c.getRaiderManager().isRaided();
    }

    @Override
    public void leisure(ServerLevel level, int colonyId, io.github.iixtapout.rebuildrome.api.Leisure town) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c != null && !c.getRaiderManager().isRaided()) CitizenLeisure.tick(level, c, town);
    }

    @Override
    public List<net.minecraft.world.entity.Entity> settleForTest(ServerLevel level, int colonyId, int count) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        List<net.minecraft.world.entity.Entity> out = new java.util.ArrayList<>();
        if (c != null) for (int k = 0; k < count; k++) {
            var d = c.getCitizenManager().spawnOrCreateCitizen(null, level, c.getCenter());
            if (d != null) d.getEntity().ifPresent(out::add);
        }
        return out;
    }

    @Override
    public void cheer(ServerLevel level, int colonyId, int days) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return;
        for (var citizen : c.getCitizenManager().getCitizens())
            citizen.getCitizenHappinessHandler().addModifier(new com.minecolonies.api.entity.citizen.happiness.ExpirationBasedHappinessModifier("rebuildrome_games", 2.0,
                    new com.minecolonies.api.entity.citizen.happiness.StaticHappinessSupplier(2.0), days));
    }

    /** Kinds of things handed over per builder and round. */
    private static final int KINDS = 12;

    @Override
    public int serveBuilders(ServerLevel level, int colonyId, boolean warehouse, Maker maker) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return 0;
        int made = 0;
        for (var b : c.getServerBuildingManager().getBuildings().values()) {
            if (b.getBuildingType() != com.minecolonies.api.colony.buildings.ModBuildings.builder.get()) continue;
            for (var citizen : b.getAllAssignedCitizen()) {
                int kinds = 0;
                for (var r : java.util.List.copyOf(b.getOpenRequests(citizen.getId()))) {
                    if (kinds >= KINDS) break;
                    if (!nobodyBrings(c, r.getId())) continue;
                    net.minecraft.world.item.ItemStack thing;
                    int count, least;
                    if (r.getRequest() instanceof com.minecolonies.api.colony.requestsystem.requestable.Stack want) {
                        thing = want.getStack().copyWithCount(1);
                        count = Math.max(1, want.getCount());
                        least = Math.max(1, want.getMinimumCount());
                    } else if (r.getRequest() instanceof com.minecolonies.api.colony.requestsystem.requestable.Tool) {
                        // any that will do: MineColonies names all of them, from wood upwards; the best the workshop can make
                        thing = r.getDisplayStacks().reversed().stream().filter(t -> !t.isEmpty() && maker.can(t)).findFirst().map(t -> t.copyWithCount(1)).orElse(null);
                        if (thing == null) continue;
                        count = least = 1;
                    } else continue;
                    if (!warehouse) {
                        // as a player does it in the hut: the goods go to the man, then the request counts as met
                        var probe = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(citizen.getInventory(), thing.copyWithCount(count), true);
                        int fits = count - probe.getCount(), n = fits <= 0 || fits < least ? 0 : maker.make(thing, fits);
                        if (n <= 0) continue;
                        net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(citizen.getInventory(), thing.copyWithCount(n), false);
                        if (n >= count) b.overruleNextOpenRequestOfCitizenWithStack(citizen, thing.copyWithCount(n));
                        made += n;
                    } else {
                        int have = countMatching(level, colonyId, s -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(s, thing));
                        for (int left = maker.make(thing, count - have); left > 0; ) {
                            int in = putInStorage(level, colonyId, thing.copyWithCount(Math.min(left, thing.getMaxStackSize())));
                            made += in;
                            left -= in;
                            if (in == 0) break;                                        // full
                        }
                    }
                    kinds++;
                }
            }
        }
        return made;
    }

    /** True if the request waits for the player: no stock, no courier and no craftsman has taken it. */
    private static boolean nobodyBrings(IColony c, com.minecolonies.api.colony.requestsystem.token.IToken<?> request) {
        try {
            var by = c.getRequestManager().getResolverForRequest(request);
            return by instanceof com.minecolonies.api.colony.requestsystem.resolver.player.IPlayerRequestResolver
                    || by instanceof com.minecolonies.api.colony.requestsystem.resolver.retrying.IRetryingRequestResolver;
        } catch (IllegalArgumentException e) {
            return false;                                                              // not assigned to anybody yet
        }
    }

    @Override
    public java.util.List<String> wantsForTest(ServerLevel level, int colonyId) {
        java.util.List<String> out = new java.util.ArrayList<>();
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c != null) for (var b : c.getServerBuildingManager().getBuildings().values()) for (var citizen : b.getAllAssignedCitizen()) for (var r : b.getOpenRequests(citizen.getId())) {
            String by;
            try { by = c.getRequestManager().getResolverForRequest(r.getId()).getClass().getSimpleName(); } catch (IllegalArgumentException e) { by = "nobody"; }
            out.add(r.getRequest().getClass().getSimpleName() + " " + r.getShortDisplayString().getString() + " by " + by);
        }
        return out;
    }

    @Override
    public java.util.List<String> supplyForTest(ServerLevel level, int colonyId) {
        java.util.List<String> out = new java.util.ArrayList<>();
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return out;
        for (var b : c.getServerBuildingManager().getBuildings().values())
            for (var citizen : b.getAllAssignedCitizen())
                for (var r : java.util.List.copyOf(b.getOpenRequests(citizen.getId()))) {
                    if (r.getDisplayStacks().isEmpty()) { out.add("? " + r.getShortDisplayString().getString()); continue; }
                    var stack = r.getDisplayStacks().get(0).copy();
                    if (r.getRequest() instanceof com.minecolonies.api.colony.requestsystem.requestable.IDeliverable d) stack.setCount(Math.max(1, d.getCount()));
                    // as a player does it in the hut: the goods go to the man, then the request counts as met
                    var left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(citizen.getInventory(), stack.copy(), false);
                    boolean ok = left.isEmpty() && b.overruleNextOpenRequestOfCitizenWithStack(citizen, stack);
                    out.add((ok ? "" : "refused: ") + stack);
                }
        return out;
    }

    @Override
    public void staffBuildersForTest(ServerLevel level, int colonyId, boolean finished) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        for (var b : c.getServerBuildingManager().getBuildings().values()) {
            if (b.getBuildingType() != com.minecolonies.api.colony.buildings.ModBuildings.builder.get()) continue;
            var module = b.getModule(com.minecolonies.core.colony.buildings.modules.BuildingModules.BUILDER_WORK);
            if (module.getAssignedCitizen().isEmpty()) module.assignCitizen(c.getCitizenManager().createAndRegisterCivilianData());
            if (finished) {
                b.setBuildingLevel(1);
                c.getWorkManager().getWorkOrders().values().stream().filter(o -> o.getLocation().equals(b.getPosition())).map(o -> o.getID()).toList().forEach(c.getWorkManager()::removeWorkOrder);
            }
        }
    }

    @Override
    public int putInStorage(net.minecraft.server.level.ServerLevel level, int colonyId, net.minecraft.world.item.ItemStack stack) {
        var hs = storages(level, colonyId);
        if (hs.isEmpty()) return 0;
        int before = stack.getCount();
        var rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(hs.get(0), stack.copy(), false);
        return before - rest.getCount();
    }

    @Override
    public net.minecraft.world.item.ItemStack takeMatching(net.minecraft.server.level.ServerLevel level, int colonyId,
                                                           java.util.function.Predicate<net.minecraft.world.item.ItemStack> filter, int count) {
        for (var h : storages(level, colonyId))
            for (int s = 0; s < h.getSlots(); s++) {
                var st = h.getStackInSlot(s);
                if (!st.isEmpty() && filter.test(st)) return h.extractItem(s, Math.min(count, st.getMaxStackSize()), false);
            }
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    @Override
    public int countMatching(net.minecraft.server.level.ServerLevel level, int colonyId,
                             java.util.function.Predicate<net.minecraft.world.item.ItemStack> filter) {
        int n = 0;
        for (var h : storages(level, colonyId))
            for (int s = 0; s < h.getSlots(); s++) if (filter.test(h.getStackInSlot(s))) n += h.getStackInSlot(s).getCount();
        return n;
    }

    @Override
    public int trainBuilders(ServerLevel level, int colonyId, double experience) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return 0;
        int n = 0;
        for (var citizen : c.getCitizenManager().getCitizens()) {
            if (citizen.getJob() == null || citizen.getJob().getJobRegistryEntry() != com.minecolonies.api.colony.jobs.ModJobs.builder.get()) continue;
            citizen.getCitizenSkillHandler().addXpToSkill(com.minecolonies.api.entity.citizen.Skill.Adaptability, experience, citizen);
            citizen.getCitizenSkillHandler().addXpToSkill(com.minecolonies.api.entity.citizen.Skill.Athletics, experience / 2, citizen);
            n++;
        }
        return n;
    }

    @Override
    public java.util.List<StructureOrder> structureOrders(ServerLevel level, int colonyId) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null) return java.util.List.of();
        java.util.List<StructureOrder> out = new java.util.ArrayList<>();
        for (var wo : c.getWorkManager().getWorkOrders().values())
            out.add(new StructureOrder(wo.getStructurePack(), wo.getStructurePath(), wo.getLocation(), wo.getRotationMirror().ordinal()));
        return out;
    }

    @Override
    public BlockPos turn(BlockPos relative, int orientation) {
        return com.ldtteam.structurize.api.RotationMirror.values()[orientation].applyToPos(relative);
    }

    @Override
    public boolean orderUpgrade(ServerLevel level, int colonyId, StructureOrder to, String name, int fromLevel) {
        IColony c = IColonyManager.getInstance().getColonyByWorld(colonyId, level);
        if (c == null || c.getWorkManager().getWorkOrders().values().stream().anyMatch(wo -> wo.getLocation().equals(to.pos()))) return false;
        c.getWorkManager().addWorkOrder(com.minecolonies.core.colony.workorders.WorkOrderDecoration.create(
                com.minecolonies.api.colony.workorders.WorkOrderType.UPGRADE, to.pack(), to.path(), name, to.pos(),
                com.ldtteam.structurize.api.RotationMirror.values()[to.orientation()], fromLevel), false);
        return true;
    }
}
