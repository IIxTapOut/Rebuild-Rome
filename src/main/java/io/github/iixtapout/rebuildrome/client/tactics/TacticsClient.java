package io.github.iixtapout.rebuildrome.client.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Keys and display of the tactics. */
public final class TacticsClient {
    private TacticsClient() {}

    private static final String CATEGORY = "key.categories.rebuildrome";
    public static final KeyMapping MENU = new KeyMapping("key.rebuildrome.legion_menu", GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping SKILLS = new KeyMapping("key.rebuildrome.skills", GLFW.GLFW_KEY_K, CATEGORY);
    /** Direct orders without the menu; unbound until the player wants them. */
    private static final KeyMapping ADVANCE = new KeyMapping("key.rebuildrome.legion_advance", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    private static final KeyMapping FOLLOW = new KeyMapping("key.rebuildrome.legion_follow", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    private static final KeyMapping HOLD = new KeyMapping("key.rebuildrome.legion_hold", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(MENU);
            e.register(SKILLS);
            e.register(ADVANCE);
            e.register(FOLLOW);
            e.register(HOLD);
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "formation"), FormationHud::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (Minecraft.getInstance().player == null) return;
            while (MENU.consumeClick()) send("menu");
            while (SKILLS.consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.skill.SkillNetwork.Request("menu"));
            while (ADVANCE.consumeClick()) send("advance");
            while (FOLLOW.consumeClick()) send("follow");
            while (HOLD.consumeClick()) send("hold");
        });
    }

    private static void send(String order) {
        PacketDistributor.sendToServer(new TacticsNetwork.Order(order));
    }
}
