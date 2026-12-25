package io.github.iixtapout.rebuildrome.client.music;

import io.github.iixtapout.rebuildrome.core.RRClientConfig;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.music.Tunes;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** A piece that is being played: it swells and fades instead of beginning and breaking off. */
final class Piece extends AbstractTickableSoundInstance {
    final Tunes.Tune tune;
    /** 0 … 1, and where it is going at how much a tick. */
    private float level, goal = 1, speed;
    private boolean last;

    Piece(Tunes.Tune tune, int ticks) {
        super(RRSounds.music(tune.id()), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.tune = tune;
        relative = true;
        attenuation = Attenuation.NONE;
        fade(1, ticks);
        volume = 0.001f;
    }

    /** Towards this loudness, all the way in so many ticks. */
    void fade(float goal, int ticks) { this.goal = goal; speed = 1f / Math.max(1, ticks); }

    /** Fades out and is over. */
    void end(int ticks) { fade(0, ticks); last = true; }

    /** It was about to end, and now it goes on. */
    void resume(int ticks) { last = false; fade(1, ticks); }

    boolean ending() { return last; }
    float level() { return level; }

    @Override
    public void tick() {
        level = level < goal ? Math.min(goal, level + speed) : Math.max(goal, level - speed);
        volume = Math.max(0.0001f, level * level * (float) (double) RRClientConfig.MUSIC_VOLUME.get());         // the ear counts in ratios
        if (last && level <= 0) stop();
    }

    @Override public boolean canStartSilent() { return true; }
}
