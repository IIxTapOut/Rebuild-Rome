package io.github.iixtapout.rebuildrome.rome.stage;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.life.Director;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * People who play a scene: senators in the Curia, priests at the altar, the train of a triumph. Every one works off a list of cues; nobody
 * looks for ways, the scene knows its stage. Costs as little as the people in the streets.
 */
public final class Troupe implements Director {
    private enum What { GO, SIT, STAY, SAY, DO }

    private record Cue(What what, Vec3 at, float yaw, int ticks, Pose pose, Component words, Runnable deed) {}

    /** One of them. */
    public final class Actor {
        public final Townsman body;
        private final ArrayDeque<Cue> cues = new ArrayDeque<>();
        /** Blocks per tick. */
        public double pace = 0.085;
        /** Where he looks when he has nothing to do; null: about. */
        public Vec3 eyes;
        private float yaw;
        private int ticks, glance;
        /** Where he sits; null if he does not. */
        private Vec3 seat;

        private Actor(Townsman body) { this.body = body; yaw = body.getYRot(); }

        /** Walks along these points. */
        public Actor go(Vec3... way) { for (Vec3 p : way) cues.add(new Cue(What.GO, p, 0, 0, Pose.STAND, null, null)); return this; }
        public Actor sit(Vec3 on, float yaw) { cues.add(new Cue(What.SIT, on, yaw, 0, Pose.SIT, null, null)); return this; }
        public Actor face(float yaw) { return then(() -> this.yaw = yaw); }
        public Actor stay(int ticks, Pose p) { cues.add(new Cue(What.STAY, null, 0, ticks, p, null, null)); return this; }
        /** Speaks; the words hang over his head so long. */
        public Actor say(Component words, int ticks) { cues.add(new Cue(What.SAY, null, 0, ticks, Pose.TALK, words, null)); return this; }
        public Actor then(Runnable deed) { cues.add(new Cue(What.DO, null, 0, 0, null, null, deed)); return this; }
        /** Leaves the stage. */
        public Actor off() { return then(() -> { cast.remove(body); body.discard(); }); }
        public Actor drop() { cues.clear(); ticks = 0; return this; }

        public boolean busy() { return !cues.isEmpty(); }
        public boolean sits() { return seat != null && cues.isEmpty(); }

        /** Puts him there at once. */
        public void place(Vec3 on, float yaw, boolean sits) {
            drop();
            seat = sits ? on : null;
            this.yaw = yaw;
            body.moveTo(on.x, on.y, on.z, yaw, 0);
            body.setYHeadRot(yaw);
            body.pose(sits ? Pose.SIT : Pose.STAND);
        }

        /** Somebody else moves him, in a train say; he only does what his cues say besides walking. */
        public boolean led;

        private void tick() {
            if (led) return;
            Cue c = cues.peek();
            if (c == null) { rest(); return; }
            if (act(c)) { if (cues.peek() == c) cues.poll(); ticks = 0; }
        }

        private boolean act(Cue c) {
            switch (c.what) {
                case GO -> {
                    if (body.pose() != Pose.STAND) body.pose(Pose.STAND);
                    seat = null;
                    double far = Math.hypot(c.at.x - body.getX(), c.at.z - body.getZ());
                    boolean on = cues.size() > 1 && following();
                    if (on && far < 0.45) return true;                   // round the corner without stopping
                    boolean there = body.approach(c.at.x, c.at.z, floor(body.getX(), body.getZ(), body.getY()), pace, true);
                    body.lookTo(body.getYRot());
                    if (ticks++ > 60 + far * 40 && ticks > 400) { body.setPos(c.at); return true; }       // whatever holds him
                    yaw = body.getYRot();
                    return there;
                }
                case SIT -> {
                    double far = Math.hypot(c.at.x - body.getX(), c.at.z - body.getZ());
                    float off = Math.abs(Mth.wrapDegrees(c.yaw - body.getYRot()));
                    if (far > 0.05) body.approach(c.at.x, c.at.z, c.at.y, pace * 0.8, false);
                    body.turn(c.yaw);
                    if (far > 0.05 || off > 12) return ticks++ > 60;
                    seat = c.at;
                    yaw = c.yaw;
                    body.settle(c.at.x, c.at.z, c.at.y);
                    body.pose(Pose.SIT);
                    return true;
                }
                case STAY, SAY -> {
                    if (seat == null || c.pose != Pose.TALK) { if (body.pose() != c.pose) body.pose(c.pose); }
                    if (c.words != null && ticks == 0) body.say(c.words, c.ticks);
                    body.turn(yaw);
                    if (ticks % 40 == 0) glance(c.pose == Pose.TALK ? 50 : 20);
                    return ++ticks >= c.ticks;
                }
                default -> { c.deed.run(); return true; }
            }
        }

        private boolean following() { var i = cues.iterator(); i.next(); return i.next().what == What.GO; }

        private void rest() {
            Pose p = seat != null ? Pose.SIT : Pose.STAND;
            if (body.pose() != p) body.pose(p);
            body.turn(yaw);
            if (--glance <= 0) { glance(eyes == null ? 55 : 12); glance = 30 + body.getRandom().nextInt(70); }
        }

        private void glance(int spread) {
            float want = eyes == null ? yaw : (float) Math.toDegrees(Math.atan2(-(eyes.x - body.getX()), eyes.z - body.getZ()));
            body.lookTo(want + body.getRandom().nextInt(2 * spread + 1) - spread);
        }
    }

    private final ServerLevel level;
    private final Map<Townsman, Actor> cast = new IdentityHashMap<>();
    /** What happens when a player speaks to one of them. */
    private final BiConsumer<Actor, ServerPlayer> answer;

    public Troupe(ServerLevel level, BiConsumer<Actor, ServerPlayer> answer) {
        this.level = level;
        this.answer = answer;
    }

    /** @param loud his words can be read from afar */
    public Actor enter(Townsman.Wardrobe w, int variant, Vec3 at, float yaw, boolean loud) {
        Townsman t = RRRegistries.TOWNSMAN.get().create(level);
        if (t == null) throw new IllegalStateException("no townsman");
        t.look(w, variant, loud ? 1 : 0);
        t.joins(this);
        t.moveTo(at.x, at.y, at.z, yaw, 0);
        t.setYHeadRot(yaw);
        Actor a = new Actor(t);
        cast.put(t, a);
        level.addFreshEntity(t);
        return a;
    }

    public List<Actor> all() { return new ArrayList<>(cast.values()); }

    /** Lets somebody go, to whoever wants him. */
    public Townsman release(Actor a) { cast.remove(a.body); return a.body; }

    public void clear() {
        cast.keySet().forEach(net.minecraft.world.entity.Entity::discard);
        cast.clear();
    }

    @Override public boolean has(Townsman t) { return cast.containsKey(t); }

    @Override
    public void drive(Townsman t) {
        Actor a = cast.get(t);
        if (a != null) a.tick();
    }

    @Override
    public void addressed(Townsman t, ServerPlayer p) {
        Actor a = cast.get(t);
        if (a == null) return;
        if (!a.busy()) t.lookTo((float) Math.toDegrees(Math.atan2(-(p.getX() - t.getX()), p.getZ() - t.getZ())));
        answer.accept(a, p);
    }

    // ------------------------------------------------------------------ the ground

    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    /** Height of the ground under somebody who stands about there. */
    public double floor(double x, double z, double near) { return floor(level, pos, x, z, near); }

    /** Highest ground at most a step above {@code near}, at most two blocks below; {@code near} itself if there is none. */
    public static double floor(ServerLevel level, BlockPos.MutableBlockPos pos, double x, double z, double near) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        for (int y = Mth.floor(near + 1.05); y >= Mth.floor(near) - 3; y--) {
            VoxelShape s = level.getBlockState(pos.set(bx, y, bz)).getCollisionShape(level, pos);
            if (s.isEmpty()) continue;
            double top = -1;
            if (s.bounds().getYsize() < 1 || s.bounds().getXsize() < 1 || s.bounds().getZsize() < 1 || !net.minecraft.world.level.block.Block.isShapeFullBlock(s)) {
                for (AABB b : s.toAabbs()) if (x - bx >= b.minX - 0.01 && x - bx <= b.maxX + 0.01 && z - bz >= b.minZ - 0.01 && z - bz <= b.maxZ + 0.01) top = Math.max(top, b.maxY);
            } else top = s.max(Direction.Axis.Y);
            if (top >= 0 && y + top <= near + 1.05) return y + top;
        }
        return near;
    }
}
