package io.github.iixtapout.rebuildrome.rome.traces;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Gilded letters on stone: text displays that lie flat on a wall. */
final class Letters {
    private Letters() {}

    static final String TAG = "rebuildrome_letters";
    private static final double PIXEL = 0.025;
    private static final int GILT = 0xF4C95A;

    /** About how wide it is in pixels: the game's letters are six wide, a few are not. */
    static int width(String s) {
        int w = 0;
        for (char c : s.toCharArray()) w += c == 'I' ? 4 : c == ' ' ? 4 : c == '·' ? 3 : 6;
        return Math.max(1, w);
    }

    /** Letters with this key around a place. */
    static boolean written(ServerLevel level, String key, Vec3 at, double reach) {
        return !level.getEntitiesOfClass(Display.TextDisplay.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), d -> d.getTags().contains(key)).isEmpty();
    }

    static void erase(ServerLevel level, String key, Vec3 at, double reach) {
        level.getEntitiesOfClass(Display.TextDisplay.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), d -> d.getTags().contains(key)).forEach(Display::discard);
    }

    /**
     * Lines below each other in a field, the second one (the name) as large as it fits.
     * @param middle of the field, on the face of the stone; {@code yaw}: whither the face looks
     */
    static void write(ServerLevel level, String key, Vec3 middle, float yaw, List<String> lines, double width, double height, float range) {
        double[] s = new double[lines.size()];
        double sum = 0;
        for (int i = 0; i < s.length; i++) {
            boolean name = i == 1 || s.length == 1;
            s[i] = Math.min(width / (width(lines.get(i)) * PIXEL), height * (s.length == 1 ? 0.9 : name ? 0.48 : 0.24) / (10 * PIXEL));
            sum += s[i] * 10 * PIXEL;
        }
        double y = middle.y + sum / 2, a = Math.toRadians(yaw), out = 0.015;
        for (int i = 0; i < s.length; i++) {
            y -= s[i] * 10 * PIXEL;
            line(level, key, new Vec3(middle.x - Math.sin(a) * out, y, middle.z + Math.cos(a) * out), yaw, lines.get(i), (float) s[i], range);
        }
    }

    private static void line(ServerLevel level, String key, Vec3 at, float yaw, String text, float scale, float range) {
        Display.TextDisplay d = EntityType.TEXT_DISPLAY.create(level);
        if (d == null) return;
        CompoundTag t = new CompoundTag(), turn = new CompoundTag();
        d.saveWithoutId(t);
        t.putString("text", Component.Serializer.toJson(Component.literal(text).withColor(GILT), level.registryAccess()));
        t.putInt("background", 0);
        t.putInt("line_width", 2000);
        t.putString("billboard", "fixed");
        t.putString("alignment", "center");
        t.putFloat("view_range", range);
        turn.put("translation", floats(0, 0, 0));
        turn.put("left_rotation", floats(0, 0, 0, 1));
        turn.put("scale", floats(scale, scale, scale));
        turn.put("right_rotation", floats(0, 0, 0, 1));
        t.put("transformation", turn);
        d.load(t);
        d.moveTo(at.x, at.y, at.z, yaw, 0);
        d.addTag(TAG);
        d.addTag(key);
        level.addFreshEntity(d);
    }

    private static ListTag floats(float... f) {
        ListTag l = new ListTag();
        for (float x : f) l.add(FloatTag.valueOf(x));
        return l;
    }
}
