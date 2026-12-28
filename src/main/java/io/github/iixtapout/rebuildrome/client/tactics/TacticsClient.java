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
    /** The four active skills: bottom row beside WASD (on a German keyboard Y, X, C) and Alt – all free in our pack. */
    public static final KeyMapping[] ACTIVE = {
            new KeyMapping("key.rebuildrome.skill1", GLFW.GLFW_KEY_Z, CATEGORY), new KeyMapping("key.rebuildrome.skill2", GLFW.GLFW_KEY_X, CATEGORY),
            new KeyMapping("key.rebuildrome.skill3", GLFW.GLFW_KEY_C, CATEGORY), new KeyMapping("key.rebuildrome.skill4", GLFW.GLFW_KEY_LEFT_ALT, CATEGORY)};
    /** Whistle for the own horse (or make the ridden one the own), and the bodyguards: to me / stay here. */
    public static final KeyMapping HORSE = new KeyMapping("key.rebuildrome.horse", GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping GUARDS = new KeyMapping("key.rebuildrome.guards", GLFW.GLFW_KEY_O, CATEGORY);
    /** Direct orders without the menu; unbound until the player wants them. */
    public static final KeyMapping TOWN = new KeyMapping("key.rebuildrome.town", GLFW.GLFW_KEY_G, CATEGORY);
    private static final KeyMapping ADVANCE = new KeyMapping("key.rebuildrome.legion_advance", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    private static final KeyMapping FOLLOW = new KeyMapping("key.rebuildrome.legion_follow", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    private static final KeyMapping HOLD = new KeyMapping("key.rebuildrome.legion_hold", GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(MENU);
            e.register(SKILLS);
            for (KeyMapping k : ACTIVE) e.register(k);
            e.register(HORSE);
            e.register(GUARDS);
            e.register(TOWN);
            e.register(ADVANCE);
            e.register(FOLLOW);
            e.register(HOLD);
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "formation"), FormationHud::render);
            e.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skills"), io.github.iixtapout.rebuildrome.client.SkillBar::render);
            e.registerAbove(VanillaGuiLayers.TITLE, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "land"), io.github.iixtapout.rebuildrome.client.LandBanner::render);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (Minecraft.getInstance().player == null) return;
            while (MENU.consumeClick()) send("menu");
            while (SKILLS.consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.skill.SkillNetwork.Request("menu"));
            for (int i = 0; i < ACTIVE.length; i++)
                while (ACTIVE[i].consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.skill.SkillNetwork.Request("use " + i));
            while (HORSE.consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order("whistle"));
            while (GUARDS.consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.retinue.RetinueNetwork.Order("guards"));
            while (TOWN.consumeClick()) PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.city.CityNetwork.Order(net.minecraft.core.BlockPos.ZERO, "town"));
            while (ADVANCE.consumeClick()) send("advance");
            while (FOLLOW.consumeClick()) send("follow");
            while (HOLD.consumeClick()) send("hold");
        });
    }

    private static void send(String order) {
        PacketDistributor.sendToServer(new TacticsNetwork.Order(order));
    }
}
