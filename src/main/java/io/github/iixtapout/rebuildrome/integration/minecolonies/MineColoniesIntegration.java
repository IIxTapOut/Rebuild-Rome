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
    public int createColonyForTest(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                                   net.minecraft.world.entity.player.Player owner, String name) {
        IColony c = IColonyManager.getInstance().createColony(level, pos, owner, name, "ancientathens");
        return c == null ? -1 : c.getID();
    }

    @Override
    public void deleteColonyForTest(net.minecraft.server.level.ServerLevel level, int colonyId) {
        IColonyManager.getInstance().deleteColonyByWorld(colonyId, false, level);
    }
}
