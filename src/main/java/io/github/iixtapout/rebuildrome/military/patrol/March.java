package io.github.iixtapout.rebuildrome.military.patrol;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * Soldiers who keep step: they are led along a way instead of finding one themselves, which costs next to nothing and looks
 * like a column on the march. The mark on them outlives the game, so that everybody gets his own will back after loading.
 */
public final class March {
    private March() {}

    private static final String KEY = "rebuildrome_march";

    public static boolean is(Mob m) { return m.getPersistentData().contains(KEY); }

    /** He goes where he is put from now on; his mount as well. */
    public static void take(Mob m) {
        m.setTarget(null);
        m.getNavigation().stop();
        m.setNoAi(true);
        m.getPersistentData().putBoolean(KEY, true);
        if (m.getVehicle() instanceof Mob horse) {
            horse.getNavigation().stop();
            horse.setNoAi(true);
            horse.getPersistentData().putBoolean(KEY, true);
        }
    }

    public static void free(Mob m) {
        m.getPersistentData().remove(KEY);
        m.setNoAi(false);
        if (m.getVehicle() instanceof Mob horse) { horse.getPersistentData().remove(KEY); horse.setNoAi(false); }
    }

    /** What has to be moved to move him. */
    static Entity body(Mob m) { return m.getVehicle() instanceof Mob horse ? horse : m; }
}
