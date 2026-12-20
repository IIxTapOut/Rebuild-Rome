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
