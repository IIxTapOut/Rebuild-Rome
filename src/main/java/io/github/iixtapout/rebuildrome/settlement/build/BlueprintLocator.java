package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Finds blueprints inside installed style-pack mods. Style packs ship their files under
 * {@code blueprints/<namespace>/<pack>/...} in their jar, e.g.
 * {@code byzantine/Byzantine_for_1.20/fundamentals/house/classic1.blueprint}.
 */
public final class BlueprintLocator {
    private BlueprintLocator() {}

    public static boolean exists(String relativePath) {
        String[] parts = ("blueprints/" + relativePath).split("/");
        for (IModFileInfo info : ModList.get().getModFiles()) if (Files.exists(info.getFile().findResource(parts))) return true;
        return false;
    }

    public static Optional<Blueprint> load(String relativePath) {
        String[] parts = ("blueprints/" + relativePath).split("/");
        for (IModFileInfo info : ModList.get().getModFiles()) {
            Path p = info.getFile().findResource(parts);
            if (Files.exists(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    return Optional.of(Blueprint.read(relativePath, in));
                } catch (IOException e) {
                    RebuildRome.LOGGER.error("Failed to read blueprint {}", relativePath, e);
                    return Optional.empty();
                }
            }
        }
        RebuildRome.LOGGER.warn("Blueprint not found: {}", relativePath);
        return Optional.empty();
    }
}
