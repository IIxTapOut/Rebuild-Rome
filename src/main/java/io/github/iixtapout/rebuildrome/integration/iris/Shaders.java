package io.github.iixtapout.rebuildrome.integration.iris;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/** Whether a shader pack is switched on (Iris). Asked through its public interface by name, so that nothing of it is needed to build or to run. */
public final class Shaders {
    private Shaders() {}

    private static Object api;
    private static Method inUse;
    private static boolean looked;

    public static boolean on() {
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("iris")) try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = c.getMethod("getInstance").invoke(null);
                inUse = c.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException e) {
                RebuildRome.LOGGER.warn("Iris does not tell about its shaders: {}", e.toString());
            }
        }
        try {
            return inUse != null && (boolean) inUse.invoke(api);
        } catch (ReflectiveOperationException e) {
            inUse = null;
            return false;
        }
    }
}
