package io.github.iixtapout.rebuildrome.core;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What belongs to one's own computer and not to the world (rebuildrome-client.toml). */
public final class RRClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Music of the peoples (docs/systeme/musik.md) ---
    public static final ModConfigSpec.BooleanValue MUSIC = BUILDER
            .comment("Every people has its own music, played in its villages and cities only. Off: Minecraft's music everywhere.")
            .define("music.enabled", true);
    public static final ModConfigSpec.DoubleValue MUSIC_VOLUME = BUILDER
            .comment("How loud it is, on top of Minecraft's slider for music.")
            .defineInRange("music.volume", 1.0, 0, 1);
    public static final ModConfigSpec.IntValue MUSIC_PAUSE = BUILDER
            .comment("Average silence between two pieces, in seconds.")
            .defineInRange("music.pause", 90, 0, 1800);
    public static final ModConfigSpec.BooleanValue MUSIC_TITLES = BUILDER
            .comment("Show the title when a piece begins.")
            .define("music.titles", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private RRClientConfig() {}
}
