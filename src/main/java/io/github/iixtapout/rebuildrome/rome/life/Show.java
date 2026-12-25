package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Something that goes on in one of the great buildings while a player is near enough to see it. */
abstract class Show {
    /** On beasts that belong to a show: they are never kept. */
    static final String TAG = "rebuildrome_show";

    final ServerLevel level;
    final Venue venue;
    final Event event;
    /** Where one looks. */
    final Vec3 middle;
    /** Whoever is farther away sees nothing of it. */
    final double reach;
    Audience audience;
    int age, alone;

    Show(ServerLevel level, Venue venue, Event event, Vec3 middle, double reach) {
        this.level = level;
        this.venue = venue;
        this.event = event;
        this.middle = middle;
        this.reach = reach;
    }

    List<ServerPlayer> guests() { return RomeDays.players(level).stream().filter(p -> Math.hypot(p.getX() - middle.x, p.getZ() - middle.z) < reach).toList(); }

    /** One tick; false when it is over. */
    final boolean tick() {
        age++;
        if (guests().isEmpty()) { if (alone++ > 200) return false; } else alone = 0;
        if (audience != null) {
            if (audience.isRemoved()) audience = null; else audience.keep();
        }
        return step();
    }

    abstract boolean step();

    /** How far it has got, for tests and the console. */
    String report() { return "at " + age; }

    /** A piece of the scene: what is done, and how long until the next one, at most {@code ticks}. */
    private record Beat(Runnable deed, java.util.function.BooleanSupplier over, int ticks) {}

    private final java.util.ArrayDeque<Beat> beats = new java.util.ArrayDeque<>();
    private Beat now;
    private int left;

    final void beat(int ticks, Runnable deed) { beats.add(new Beat(deed, null, ticks)); }

    /** The next piece begins as soon as {@code over}, at the latest after {@code ticks}. */
    final void beat(int ticks, Runnable deed, java.util.function.BooleanSupplier over) { beats.add(new Beat(deed, over, ticks)); }

    /** Lets these come before everything else that is still to come. */
    final void between(Runnable script) {
        List<Beat> rest = List.copyOf(beats);
        beats.clear();
        script.run();
        beats.addAll(rest);
    }

    /** Plays on; false when nothing is left. */
    final boolean play() {
        if (now != null && --left > 0 && (now.over == null || !now.over.getAsBoolean())) return true;
        now = beats.poll();
        if (now == null) return false;
        left = now.ticks;
        now.deed.run();
        return true;
    }

    /** Takes everything away. */
    void end() { if (audience != null) audience.discard(); }

    /** Fills or empties the seats a little. */
    void fill(double to, double by) {
        double f = audience.fill();
        audience.fill(f < to ? Math.min(to, f + by) : Math.max(to, f - by));
    }

    void title(Component title, Component sub, int stay) { for (ServerPlayer p : guests()) io.github.iixtapout.rebuildrome.arena.ArenaMatch.show(p, title, sub, stay); }

    void tell(Component c) { for (ServerPlayer p : guests()) p.sendSystemMessage(c); }

    /** Pigs and chickens that have strayed in have no business there. */
    void clear(double around) {
        for (var a : level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, net.minecraft.world.phys.AABB.ofSize(middle, around * 2, 8, around > 40 ? 30 : 32)))
            if (!a.hasCustomName() && !a.isLeashed() && !a.isVehicle() && !(a instanceof net.minecraft.world.entity.animal.horse.AbstractHorse) && !(a instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame()) && a.getTags().isEmpty()) a.discard();
    }

    void sound(SoundEvent s, float volume, float pitch) { level.playSound(null, middle.x, middle.y + 4, middle.z, s, SoundSource.PLAYERS, volume, pitch); }
}
