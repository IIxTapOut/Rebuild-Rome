package io.github.iixtapout.rebuildrome.integration.structurize;

import com.ldtteam.structurize.storage.StructurePacks;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Small bridge to Structurize's pack registry: is our "Roma" pack known, and can Structurize itself read a blueprint
 * of it? Only class-loaded when Structurize is present (it always is in the modpack).
 */
public final class StructurizePacks {
    private StructurizePacks() {}

    public static boolean isPackLoaded(String packName) {
        return StructurePacks.getStructurePack(packName) != null;
    }

    public static java.util.List<String> packNames() {
        return StructurePacks.getPackMetas().stream().map(m -> m.getName()).toList();
    }

    /**
     * Takes all style packs out of the build tool that are neither in the city's building list nor used by a colony already
     * (Finn, 23.12.: only our buildings). The files stay, foreign villages read theirs directly. Returns how many went.
     */
    public static int keepOnly(java.util.Collection<String> names) {
        int n = 0;
        for (String pack : packNames()) if (!names.contains(pack) && StructurePacks.removePack(pack) != null) n++;
        if (n > 0 && StructurePacks.selectedPack != null && !names.contains(StructurePacks.selectedPack.getName())) StructurePacks.selectedPack = null;
        if (n > 0) StructurePacks.ensureSelectedPack();
        return n;
    }

    /** Bytes of a blueprint as Structurize finds it in the pack (empty if Structurize cannot locate it). */
    public static Optional<byte[]> readData(String packName, String path) {
        try {
            byte[] data = StructurePacks.getBlueprintDataFuture(packName, path).get(20, TimeUnit.SECONDS);
            return data == null || data.length == 0 ? Optional.empty() : Optional.of(data);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
