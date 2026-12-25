package io.github.iixtapout.rebuildrome.client.music;

import io.github.iixtapout.rebuildrome.core.RRClientConfig;
import io.github.iixtapout.rebuildrome.mixin.client.SoundEngineAccessor;
import io.github.iixtapout.rebuildrome.mixin.client.SoundManagerAccessor;
import io.github.iixtapout.rebuildrome.music.MusicNetwork.Around;
import io.github.iixtapout.rebuildrome.music.Tunes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The music of the town the player is in (docs/systeme/musik.md). The server says whose town it is ({@link Around}); here a piece is chosen, faded in and out,
 * and Minecraft's own music kept out of it.
 */
public final class TownMusic {
    private TownMusic() {}

    private static final int IN = 50, OUT = 90, HUSH = 40, ARRIVE = 30;
    private static final Random DICE = new Random();

    private static Around around = Around.NOTHING;
    private static Piece piece;
    /** Chosen by hand in the list of pieces: plays to its end wherever one is. */
    private static boolean wished;
    /** Ticks until the next piece may begin; ticks it has been too loud for music; ticks Minecraft's music stays away after a visit; ticks since the visit. */
    private static int wait, loud, after, away;
    private static String lastTune = "", lastPeople = "";
    /** What Minecraft plays while it is fading out. */
    private static SoundInstance game;
    private static float gameLevel = 1;
    /** Jukeboxes, the theme of a tavern, the drums of a raid. */
    private static final List<SoundInstance> OTHERS = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, TownMusic::select);
        NeoForge.EVENT_BUS.addListener(TownMusic::others);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> silence());
    }

    /** News from the server. */
    public static void around(Around a) { around = a; }

    private static boolean on() { return RRClientConfig.MUSIC.get(); }

    private static boolean playing() { return piece != null; }

    private static void tick(Minecraft mc) {
        if (mc.level == null) { if (piece != null && !wished) silence(); if (piece != null && !mc.getSoundManager().isActive(piece)) piece = null; return; }
        if (mc.isPaused()) return;
        if (piece != null && piece.isStopped()) piece = null;
        else if (piece != null && !mc.getSoundManager().isActive(piece)) {                                  // played to its end
            piece = null;
            int pause = RRClientConfig.MUSIC_PAUSE.get() * 20;
            wait = pause == 0 ? 20 : (int) (pause * (0.5 + DICE.nextDouble()));
        }
        if (piece == null) wished = false;
        if (wished) return;
        OTHERS.removeIf(s -> !mc.getSoundManager().isActive(s));
        boolean town = on() && !around.people().isEmpty() && RRClientConfig.MUSIC_VOLUME.get() > 0;
        if (!town) {
            if (piece != null && !piece.ending()) piece.end(OUT);
            if (after > 0) after--;
            if (away++ > 1200) lastPeople = "";                                                            // a new visit, a new beginning
            if (!on()) after = 0;
            return;
        }
        away = 0;
        boolean hush = around.hush() || !OTHERS.isEmpty();
        loud = hush ? loud + 1 : 0;
        after = 20 * 60 + (int) (Math.floorMod(mc.level.getGameTime() / 6000, 5L) * 400);
        if (piece != null) {
            boolean stranger = !piece.tune.people().equals(around.people()) || !around.tune().isEmpty() && !piece.tune.id().equals(around.tune());
            if (piece.ending()) {                                                                           // back before it had died away
                if (stranger || loud > 0) return;
                piece.resume(IN);
            } else if (stranger) { piece.end(OUT / 2); wait = 10; }
            else if (loud > 500) { piece.end(1); wait = 200; }
            else piece.fade(hush ? 0 : 1, hush ? HUSH : IN);
            return;
        }
        if (!lastPeople.equals(around.people())) { lastPeople = around.people(); wait = ARRIVE; }
        if (!around.tune().isEmpty()) wait = 0;
        if (hush) return;
        if (wait-- > 0) return;
        long time = Math.floorMod(mc.level.getDayTime(), 24000L);
        Tunes.Tune next = around.tune().isEmpty() ? Tunes.next(around.people(), around.size(), time > 12800 && time < 23200, lastTune, DICE.nextDouble()) : Tunes.of(around.tune());
        if (next == null) { wait = 1200; return; }
        if (game != null) return;                                                                           // Minecraft's own piece is still fading
        start(mc, next, IN);
    }

    private static void start(Minecraft mc, Tunes.Tune t, int ticks) {
        piece = new Piece(t, ticks);
        lastTune = t.id();
        mc.getSoundManager().play(piece);
        if (RRClientConfig.MUSIC_TITLES.get() && mc.player != null && mc.screen == null) mc.gui.setOverlayMessage(Component.translatable("rebuildrome.music.now", title(t)).withColor(0xE8C766), false);
    }

    public static Component title(Tunes.Tune t) { return Component.translatable("rebuildrome.music." + t.id()); }

    /** Plays exactly this one, from the list of pieces; the same again stops it. */
    public static void wish(Tunes.Tune t) {
        Minecraft mc = Minecraft.getInstance();
        boolean same = wished && piece != null && piece.tune == t;
        if (piece != null) mc.getSoundManager().stop(piece);
        piece = null;
        wished = false;
        if (same) return;
        mc.getMusicManager().stopPlaying();
        start(mc, t, 4);
        wished = true;
    }

    public static Tunes.Tune now() { return piece == null ? null : piece.tune; }

    private static void silence() {
        if (piece != null) Minecraft.getInstance().getSoundManager().stop(piece);
        piece = null;
        wished = false;
        around = Around.NOTHING;
        lastPeople = "";
        wait = after = loud = 0;
        game = null;
        OTHERS.clear();
    }

    // ------------------------------------------------------------------ the music of the game itself

    private static void select(SelectMusicEvent e) {
        Music wants = e.getOriginalMusic();
        Minecraft mc = Minecraft.getInstance();
        boolean ours = playing() || mc.level != null && on() && (!around.people().isEmpty() || after > 0);
        if (!ours || !wished && wants != null && wants.replaceCurrentMusic()) { game = null; gameLevel = 1; return; }         // the end, a dragon, the title screen: these come first
        SoundInstance s = e.getPlayingMusic();
        if (s != null && mc.getSoundManager().isActive(s) && !wished) {
            if (s != game) { game = s; gameLevel = 1; }
            gameLevel -= 1f / OUT;
            if (gameLevel > 0) {
                var channel = ((SoundEngineAccessor) ((SoundManagerAccessor) mc.getSoundManager()).rebuildrome$engine()).rebuildrome$channels().get(s);
                float v = Math.min(1, s.getVolume() * mc.options.getSoundSourceVolume(SoundSource.MUSIC)) * gameLevel * gameLevel;
                if (channel != null) channel.execute(c -> c.setVolume(v));
                return;
            }
        }
        game = null;
        gameLevel = 1;
        e.overrideMusic(null);
    }

    private static void others(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || s instanceof Piece) return;
        String path = s.getLocation().getPath();
        if (s.getSource() == SoundSource.RECORDS || s.getLocation().getNamespace().equals("minecolonies") && (path.startsWith("tile.tavern") || path.startsWith("raid."))) OTHERS.add(s);
    }

    /** For the console of the test client. */
    public static String report() { return "around " + around + " playing " + (piece == null ? "nothing" : piece.tune.id() + " at " + piece.level() + (piece.ending() ? " ending" : "")) + " wait " + wait + " others " + OTHERS.size() + " after " + after + (game == null ? "" : " minecraft fading at " + gameLevel) + " minecraft playing " + (Minecraft.getInstance().getMusicManager().isPlayingMusic(net.minecraft.sounds.Musics.CREATIVE) || Minecraft.getInstance().getMusicManager().isPlayingMusic(net.minecraft.sounds.Musics.GAME)); }
}
