package io.github.iixtapout.rebuildrome.integration.iris;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Iris puts its keys on K, O and R – our skills, our retinue and the soldiers' orders. Every look at the skills would switch the
 * shader on or off, so keys nobody has touched yet move out of the way once. Only vanilla's key bindings are used for that.
 */
public final class ShaderKeys {
    private static final Map<String, Integer> PLACE = Map.of(
            "iris.keybind.toggleShaders", GLFW.GLFW_KEY_F10,
            "iris.keybind.shaderPackSelection", GLFW.GLFW_KEY_F8,
            "iris.keybind.reload", GLFW.GLFW_KEY_UNKNOWN);
    private static boolean done;

    private ShaderKeys() {}

    public static void register() { NeoForge.EVENT_BUS.addListener(ShaderKeys::onTick); }

    private static void onTick(ClientTickEvent.Post e) {
        if (done) return;
        done = true;
        var options = Minecraft.getInstance().options;
        boolean moved = false;
        for (KeyMapping k : options.keyMappings) {
            Integer place = PLACE.get(k.getName());
            if (place == null || !k.isDefault()) continue;
            k.setKey(place == GLFW.GLFW_KEY_UNKNOWN ? InputConstants.UNKNOWN : InputConstants.Type.KEYSYM.getOrCreate(place));
            moved = true;
        }
        if (!moved) return;
        KeyMapping.resetMapping();
        options.save();
    }
}
