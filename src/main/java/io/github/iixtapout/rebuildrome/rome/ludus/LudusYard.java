package io.github.iixtapout.rebuildrome.rome.ludus;

import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.Venue;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.Man;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.School;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The sand in the court of the Ludus Magnus: by day pairs of gladiators practise there, the player's own men among them, and a teacher looks on. They have no wits of their own. */
public final class LudusYard {
    private LudusYard() {}

    static final String TAG = "rebuildrome_ludus", LUDUS = "rome:ludi/ludus_magnus";
    /** In the blueprint (tools/roma/aeterna_ludi.py): middles of the pairs, and where one stands before a post and what he looks at. */
    private static final double[][] PAIRS = {{22.5, 17.6}, {22.5, 25.4}}, POSTS = {{15.9, 23.5, 17.5, 23.5}, {29.1, 19.5, 27.5, 19.5}, {15.9, 19.5, 17.5, 19.5}};
    /** Places in the order in which they fill: a pair, one at a post, … */
    private static final int MOST = 7;
    private static final int NEAR = 44, FAR = 60;

    private static final class Pair {
        final Mob[] men = new Mob[2];
        final Vec3 at;
        double turn, by = 0.02, far = 2.2;
        int strikes, next = 20;

        Pair(Vec3 at) { this.at = at; }
    }

    /** One who strikes at a post again and again. */
    private static final class Drill {
        final Mob man;
        final Vec3 at, post;
        int next = 20, strikes;

        Drill(Mob man, Vec3 at, Vec3 post) { this.man = man; this.at = at; this.post = post; }
    }

    private static final List<Pair> SAND = new ArrayList<>();
    private static final List<Drill> DRILLS = new ArrayList<>();
    private static Mob teacher;
    /** Who the men belong to, and what the school looked like when they came out. */
    private static String known = "";
    private static final Random RND = new Random();

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (Pair q : SAND) spar(level, q);
        for (Drill q : DRILLS) drill(level, q);
        if (server.getTickCount() % 40 != 11) return;
        Venue v = LudusService.on(level) ? Venue.of(level, LUDUS) : null;
        Vec3 middle = v == null ? null : v.at(22.5, 1, 21.5);
        long t = Math.floorMod(level.getDayTime(), 24000L);
        ServerPlayer p = middle == null ? null : RomeDays.players(level).stream().min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(middle))).orElse(null);
        double far = p == null ? 1e9 : Math.sqrt(p.distanceToSqr(middle));
        boolean open = t > 300 && t < 11800 && !level.isThundering();
        if (!open || far > FAR || !level.isPositionEntityTicking(BlockPos.containing(middle))) { clear(); return; }
        String now = p.getUUID() + state(p);
        if (!SAND.isEmpty() && (now.equals(known) || far < 9)) return;                 // nobody vanishes before his eyes
        if (SAND.isEmpty() && far > NEAR) return;
        clear();
        known = now;
        fill(level, v, p);
    }

    private static String state(ServerPlayer p) {
        School s = LudusService.school(p);
        long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(p.server.overworld());
        StringBuilder b = new StringBuilder(s.teacher);
        for (Man m : s.men) b.append(m.id).append(LudusService.fit(m, day) ? '+' : '-');
        return b.toString();
    }

    private static void fill(ServerLevel level, Venue v, ServerPlayer p) {
        School s = LudusService.school(p);
        long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level);
        List<Man> own = s.men.stream().filter(m -> LudusService.fit(m, day)).limit(MOST).toList();
        int n = Math.max(s.stage > 0 ? 3 : 5, own.size()), posts = 0;
        if (n == 4 || n == 6) n++;                                                     // nobody is left without a partner
        for (int k = 0; k < n; k++) {
            boolean single = k == 2 || k > 4;                                          // two spar, one strikes the post, two spar, the rest strike posts
            if (k == 0 || k == 3) SAND.add(new Pair(v.at(PAIRS[SAND.size()][0], 1, PAIRS[SAND.size()][1])));
            Pair q = SAND.getLast();
            Man m = k < own.size() ? own.get(k) : stranger(k + day);
            double[] post = POSTS[Math.min(posts, POSTS.length - 1)];
            BlockPos at = BlockPos.containing(single ? v.at(post[0], 1, post[1]) : q.at);
            Mob mob = LudusService.appear(level, m, at, null);
            if (mob == null) { clear(); return; }
            if (k >= own.size()) mob.setCustomName(Component.translatable("rebuildrome.arena.fighter", m.name, Component.translatable("rebuildrome.unit." + m.kind)));
            mob.getPersistentData().putInt(TAG, k < own.size() ? m.id : 0);
            still(mob);
            if (single) {
                Drill d = new Drill(mob, v.at(post[0], 1, post[1]), v.at(post[2], 2.3, post[3]));
                posts++;
                DRILLS.add(d);
                stand(d);
                continue;
            }
            q.men[q.men[0] == null ? 0 : 1] = mob;
            q.turn = RND.nextDouble() * 6;
        }
        for (Pair q : SAND) { place(q, 0); place(q, 1); }
        Vec3 at = v.at(22.5, 1, 21.6);
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("recruits:recruit")).orElse(null);
        if (type != null && type.spawn(level, BlockPos.containing(at), net.minecraft.world.entity.MobSpawnType.STRUCTURE) instanceof Mob m) {
            for (EquipmentSlot e : EquipmentSlot.values()) m.setItemSlot(e, ItemStack.EMPTY);
            UnitOutfitter.equip(m, List.of("antiquelegacy:celtic_tunic+antique_cloak_decoration#2E4A6B", "antiquelegacy:brown_celtic_pants", "antiquelegacy:sandals", "minecraft:stick"));
            People.set(m, "roman#" + Math.floorMod(s.teacher.hashCode(), People.VARIANTS));
            m.setCustomName(s.teacher.isEmpty() ? LudusService.t("teacher") : LudusService.t("teacher.named", s.teacher));
            m.setCustomNameVisible(true);
            float yaw = v.yaw(180);
            m.moveTo(at.x, at.y, at.z, yaw, 8);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            still(m);
            teacher = m;
        }
    }

    /** Men of Brocchus who live there as well. */
    private static Man stranger(long n) {
        Man m = new Man();
        m.id = 1;
        m.name = ArenaService.name((int) (n * 7 + 3));
        m.kind = new String[]{"thraex", "murmillo", "retiarius", "secutor"}[(int) Math.floorMod(n, 4L)];
        m.skill[0] = m.skill[1] = 30;
        return m;
    }

    private static void still(Mob m) {
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.setSilent(true);
        m.addTag(TAG);
        for (EquipmentSlot e : EquipmentSlot.values()) m.setDropChance(e, 0);
    }

    private static void place(Pair q, int k) {
        double a = q.turn + k * Math.PI, r = q.far / 2;
        float yaw = (float) Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a)));                // towards the other one
        Mob m = q.men[k];
        m.moveTo(q.at.x + Math.cos(a) * r, q.at.y, q.at.z + Math.sin(a) * r, yaw, 5);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
    }

    private static void stand(Drill q) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(q.post.x - q.at.x), q.post.z - q.at.z));
        q.man.moveTo(q.at.x, q.at.y, q.at.z, yaw, 6);
        q.man.setYBodyRot(yaw);
        q.man.setYHeadRot(yaw);
    }

    /** Three or four blows, a step back, once more. */
    private static void drill(ServerLevel level, Drill q) {
        if (q.man.isRemoved()) return;
        double dx = q.post.x - q.at.x, dz = q.post.z - q.at.z, back = q.strikes > 0 ? 0 : 0.35 * Math.sin(Math.min(1, q.next / 20.0) * Math.PI);
        q.man.setPos(q.at.x - dx * back, q.at.y, q.at.z - dz * back);
        if (--q.next > 0) return;
        if (q.strikes <= 0) q.strikes = 4 + RND.nextInt(3);
        q.man.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, q.post.x, q.post.y, q.post.z, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.5f, 0.8f + RND.nextFloat() * 0.3f);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.SPRUCE_LOG.defaultBlockState()),
                q.post.x - dx * 0.35, q.post.y, q.post.z - dz * 0.35, 5, 0.1, 0.15, 0.1, 0);
        q.next = --q.strikes > 0 ? 9 + RND.nextInt(5) : 40 + RND.nextInt(50);
    }

    /** They go round each other, one strikes, the other lifts his shield. */
    private static void spar(ServerLevel level, Pair q) {
        if (q.men[0] == null || q.men[1] == null || q.men[0].isRemoved() || q.men[1].isRemoved()) return;
        q.turn += q.by;
        q.far += Math.clamp((q.strikes > 0 ? 1.7 : 2.5) - q.far, -0.06, 0.04);
        place(q, 0);
        place(q, 1);
        if (--q.next > 0) return;
        if (q.strikes <= 0) {                                                    // on their guard for a while, then a few blows
            q.strikes = 2 + RND.nextInt(3);
            q.by = 0;
            q.next = 9;
            return;
        }
        Mob a = q.men[RND.nextInt(3) == 0 ? 1 : 0], b = a == q.men[0] ? q.men[1] : q.men[0];
        a.stopUsingItem();
        a.swing(InteractionHand.MAIN_HAND, true);
        if (b.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem) b.startUsingItem(InteractionHand.OFF_HAND);
        level.playSound(null, a.getX(), a.getY() + 1, a.getZ(), RND.nextInt(3) == 0 ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.35f, 0.9f + RND.nextFloat() * 0.3f);
        q.next = 12 + RND.nextInt(10);
        if (--q.strikes > 0) return;
        q.men[0].stopUsingItem();
        q.men[1].stopUsingItem();
        q.next = 45 + RND.nextInt(60);
        q.by = (RND.nextBoolean() ? 1 : -1) * (0.02 + RND.nextDouble() * 0.02);
    }

    static void clear() {
        for (Pair q : SAND) for (Mob m : q.men) if (m != null) m.discard();
        SAND.clear();
        for (Drill q : DRILLS) q.man.discard();
        DRILLS.clear();
        if (teacher != null) teacher.discard();
        teacher = null;
        known = "";
    }

    /** Tests and pictures. */
    static int people() { return SAND.size() * 2 + DRILLS.size() + (teacher == null ? 0 : 1); }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer p && event.getHand() == InteractionHand.MAIN_HAND) LudusService.open(p, event.getTarget().getPersistentData().getInt(TAG));
    }

    public static void onJoin(EntityJoinLevelEvent event) { if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true); }
}
