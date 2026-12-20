package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dumps a block region of a GameTest scene to {@code <gameDir>/rr_exports/<name>.scene} so that
 * {@code tools/render_scene.py} can turn it into a picture (terrain/building review without launching the game).
 *
 * Format (text): line 1 "sx sy sz", line 2 palette ids separated by spaces, then one line per y-layer
 * with sx*sz palette indices (z-major) separated by spaces. Domum Ornamentum blocks are exported as the
 * block of their main texture so the picture shows the real material.
 */
public final class SceneExporter {
    private SceneExporter() {}

    public static void export(ServerLevel level, BlockPos min, BlockPos max, String name) {
        int sx = max.getX() - min.getX() + 1, sy = max.getY() - min.getY() + 1, sz = max.getZ() - min.getZ() + 1;
        Map<String, Integer> palette = new LinkedHashMap<>();
        palette.put("minecraft:air", 0);
        int[] data = new int[sx * sy * sz];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sy; y++)
            for (int z = 0; z < sz; z++)
                for (int x = 0; x < sx; x++) {
                    p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                    String id = exportId(level, p, level.getBlockState(p));
                    data[(y * sz + z) * sx + x] = palette.computeIfAbsent(id, k -> palette.size());
                }
        try {
            Path dir = FMLPaths.GAMEDIR.get().resolve("rr_exports");
            Files.createDirectories(dir);
            Path file = dir.resolve(name + ".scene");
            try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                w.write(sx + " " + sy + " " + sz + "\n");
                w.write(String.join(" ", palette.keySet()) + "\n");
                StringBuilder sb = new StringBuilder();
                for (int y = 0; y < sy; y++) {
                    sb.setLength(0);
                    for (int i = 0; i < sx * sz; i++) {
                        if (i > 0) sb.append(' ');
                        sb.append(data[y * sx * sz + i]);
                    }
                    w.write(sb.append('\n').toString());
                }
            }
            RebuildRome.LOGGER.info("[GameTest] exported scene {}", file);
        } catch (IOException e) {
            RebuildRome.LOGGER.error("Scene export failed", e);
        }
    }

    private static String exportId(ServerLevel level, BlockPos pos, BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (id.startsWith("domum_ornamentum:") && state.hasBlockEntity()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
                CompoundTag tex = tag.getCompound("textureData");
                for (String key : tex.getAllKeys()) {
                    return tex.getString(key) + "|" + id.substring("domum_ornamentum:".length());
                }
            }
        }
        return id;
    }
}
