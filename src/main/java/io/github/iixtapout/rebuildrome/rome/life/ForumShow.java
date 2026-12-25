package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.chronicle.ChronicleText;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.life.LifeService;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood;
import io.github.iixtapout.rebuildrome.rome.stage.Audience.Row;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe.Actor;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A morning on the Forum: pig, sheep and bull are led to the altar, the priest asks a god for his blessing, then a speaker on the Rostra tells the news of the empire. */
final class ForumShow extends Show {
    /** Points of the blueprint (tools/roma/aeterna_forum.py): the altar with its fire, the speaker's place, the way of the train. */
    private static final double AX = 16.5, AZ = 10.5, WAY = 13.9;
    /** Who is asked today, and what he gives. */
    private enum God { JUPITER, MARS, CERES, MERCURIUS, MINERVA }

    private final Troupe troupe = new Troupe(level, (a, p) -> a.body.say(Component.translatable("rebuildrome.rome.forum.hush." + p.getRandom().nextInt(3)), 60));
    private final List<Actor> train = new ArrayList<>();
    private final List<Mob> beasts = new ArrayList<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Random rnd = new Random();
    private final God god;
    private Actor priest, speaker;
    private boolean opened, over;
    /** Players whose names were heard in the speech. */
    private final java.util.Set<java.util.UUID> praised = new java.util.HashSet<>();

    ForumShow(ServerLevel level, Venue v) {
        super(level, v, Event.FORUM, v.at(24, 1, 20), 75);
        god = God.values()[(int) Math.floorMod(RomeDays.day(level) / Calendar.DAYS, (long) God.values().length)];
    }

    @Override String report() { return (opened ? "opened" : "waiting") + (over ? " over" : "") + " beasts " + beasts.size() + " speaker " + (speaker != null) + " praised " + praised.size(); }

    /** Listeners before the Rostra, those who came for the altar first. */
    private List<Row> rows() {
        List<Row> l = new ArrayList<>();
        double[][] r = {{16.6, 15.5, 16.6, 33.5}, {17.8, 15.5, 17.8, 20.5}, {17.8, 28.5, 17.8, 33.5}, {19.2, 16, 19.2, 19.5}, {19.2, 29, 19.2, 34}, {20.8, 15.6, 20.8, 19}, {20.8, 30, 20.8, 34.4}, {22.6, 15.6, 22.6, 19}, {22.6, 29.6, 22.6, 34.6},
                {24.6, 15.6, 24.6, 19.4}, {24.6, 29, 24.6, 34.6}, {26.4, 16, 26.4, 34}, {28, 15.6, 28, 34.4}, {29.6, 16, 29.6, 34}, {31, 31, 31, 35}};
        for (double[] q : r) {
            Vec3 a = venue.at(q[0], 1, q[1]), b = venue.at(q[2], 1, q[3]);
            l.add(new Row(a, b, 1.05, venue.yaw(90)));
        }
        return l;
    }

    private Vec3 at(double x, double z) { return venue.at(x, 1, z); }

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.rome.forum." + key, args); }

    private void hear(Component who, Component what) { tell(Component.empty().append(who.copy().withStyle(ChatFormatting.GOLD)).append(": ").append(what.copy().withStyle(ChatFormatting.WHITE))); }

    @Override
    boolean step() {
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        if (audience == null) {
            audience = Audience.of(level, rows(), middle);
            if (audience == null) return false;
            if (t >= event.from) audience.fill(0.7);
        }
        lead();
        if (level.getGameTime() % 4 == 0) {                               // the fire on the altar smokes a little more today
            Vec3 f = venue.at(AX, 3.6, AZ);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, f.x, f.y, f.z, 1, 0.2, 0.1, 0.2, 0.01);
        }
        if (over) {
            if (age % 20 == 0) fill(0, 0.05);
            return audience.fill() > 0;
        }
        if (age % 20 == 0) fill(t < event.from ? 0.5 : 0.85, 0.012);
        if (!opened) {
            if (t >= event.to || t < event.from - RomeDays.EARLY - 200) { over = true; return true; }
            if (t < event.from || guests().isEmpty()) return true;
            opened = true;
            RomeDaysState.get(level).hold(event, RomeDays.day(level));
            script();
        }
        if (!play()) finish();
        return true;
    }

    // ------------------------------------------------------------------ the sacrifice

    private void script() {
        beat(60, () -> {
            sound(RRSounds.FANFARE.get(), 0.9f, 0.9f);
            title(t("title").copy().withStyle(ChatFormatting.GOLD), t("title.sub", god()), 70);
            enter();
        });
        beat(620, () -> { }, () -> !priest.busy());
        beat(120, () -> speak(priest, t("priest"), t("prayer.1", god()), 110, Pose.PRAY));
        beat(130, () -> speak(priest, t("priest"), t("prayer.2." + key()), 120, Pose.PRAY));
        beat(80, () -> {
            Vec3 f = venue.at(AX, 3.4, AZ);
            level.sendParticles(ParticleTypes.FLAME, f.x, f.y, f.z, 120, 0.4, 0.9, 0.4, 0.05);
            level.sendParticles(ParticleTypes.LAVA, f.x, f.y, f.z, 14, 0.2, 0.2, 0.2, 0);
            level.playSound(null, f.x, f.y, f.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.7f);
            audience.mood(Mood.GASP, 60);
        });
        beat(150, () -> {
            speak(priest, t("priest"), t("omen"), 120, Pose.WAVE);
            audience.mood(Mood.CHEER, 100);
            for (ServerPlayer p : guests()) bless(p);
            away();
        });
        beat(560, () -> {
            speaker = troupe.enter(Wardrobe.TOGA, 1, at(1.5, 24.5), venue.yaw(-90), true);
            speaker.go(venue.at(9.5, 4, 24.5), venue.at(11.6, 4, 23.4)).face(venue.yaw(-90));
        }, () -> speaker != null && !speaker.busy());
        beat(120, () -> speak(speaker, t("speaker"), t("hail"), 110, Pose.TALK));
        for (Component c : news()) beat(150, () -> {
            speak(speaker, t("speaker"), c, 140, Pose.TALK);
            boolean mine = guests().stream().anyMatch(p -> c.getString().contains(p.getGameProfile().getName()));
            audience.mood(mine ? Mood.ROAR : rnd.nextInt(3) == 0 ? Mood.CHEER : Mood.CALM, 90);
            for (ServerPlayer p : guests()) if (c.getString().contains(p.getGameProfile().getName())) praised.add(p.getUUID());
        });
        beat(140, () -> speak(speaker, t("speaker"), tomorrow(), 130, Pose.TALK));
        beat(120, () -> { speak(speaker, t("speaker"), t("end"), 100, Pose.WAVE); audience.mood(Mood.CHEER, 100); });
    }

    private String key() { return god.name().toLowerCase(java.util.Locale.ROOT); }

    private Component god() { return t("god." + key()); }

    private void speak(Actor a, Component who, Component what, int ticks, Pose p) {
        if (a == null) return;
        a.body.say(what, ticks);
        a.stay(ticks, p);
        hear(who, what);
    }

    private void enter() {
        double x = 57;
        priest = troupe.enter(Wardrobe.ELDER, 0, at(x, WAY), venue.yaw(90), true);
        priest.pace = 0.095;
        priest.go(at(22, WAY), at(19.4, 11.2)).face(venue.yaw(90));
        for (int k = 0; k < 2; k++) {
            Actor boy = troupe.enter(Wardrobe.BOY, k, at(x - 1.6, WAY + (k == 0 ? 0.8 : -0.8)), venue.yaw(90), false);
            boy.body.carry(new ItemStack(k == 0 ? Items.BOWL : Items.TORCH), null);
            boy.pace = 0.095;
            boy.go(at(21, WAY + (k == 0 ? 0.8 : -0.8)), at(18.4, k == 0 ? 13.2 : 7.6)).face(venue.yaw(k == 0 ? 180 : 0));
            train.add(boy);
        }
        var kinds = List.of(EntityType.PIG, EntityType.SHEEP, EntityType.COW);
        for (int k = 0; k < 3; k++) {
            Actor man = troupe.enter(Wardrobe.MAN, 2 + k, at(x + 3.2 + k * 3.4, WAY + 0.9), venue.yaw(90), false);
            man.pace = 0.095;
            man.body.carry(new ItemStack(k == 2 ? Items.GOLDEN_AXE : Items.LEAD), null);
            man.go(at(26 + k * 2.6, WAY + 0.9), at(22.6 + k * 2.4, 11.6)).face(venue.yaw(90));
            train.add(man);
            Mob b = kinds.get(k).create(level);
            if (b == null) continue;
            Vec3 q = at(x + 3.2 + k * 3.4, WAY - 0.6);
            b.moveTo(q.x, q.y, q.z, venue.yaw(90), 0);
            b.setNoAi(true);
            b.setInvulnerable(true);
            b.addTag(TAG);
            level.addFreshEntity(b);
            beasts.add(b);
        }
    }

    /** The beasts walk beside their men. */
    private void lead() {
        for (int k = 0; k < beasts.size(); k++) {
            Mob b = beasts.get(k);
            Townsman m = train.get(2 + k).body;
            if (b.isRemoved() || m.isRemoved()) continue;
            double a = Math.toRadians(m.getYRot());
            double x = m.getX() + Math.cos(a) * 1.25, z = m.getZ() + Math.sin(a) * 1.25, dx = x - b.getX(), dz = z - b.getZ(), far = Math.hypot(dx, dz);
            if (far < 0.05) continue;
            double v = Math.min(far, 0.13);
            float yaw = far > 0.3 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : m.getYRot(), turn = net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(yaw - b.getYRot()), -9, 9);
            b.setPos(b.getX() + dx / far * v, Troupe.floor(level, pos, b.getX(), b.getZ(), b.getY()), b.getZ() + dz / far * v);
            b.setYRot(b.getYRot() + turn);
            b.setYBodyRot(b.getYRot());
            b.setYHeadRot(b.getYRot());
        }
    }

    /** What the god gives lasts ten minutes; without a player's own piety it is only a little. */
    private void bless(ServerPlayer p) {
        int long_ = 20 * 600;
        switch (god) {
            case JUPITER -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, long_, 0));
            case MARS -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, long_, 0));
            case CERES -> p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 60, 1));
            case MERCURIUS -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, long_, 0));
            case MINERVA -> p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, long_, 0));
        }
        p.sendSystemMessage(t("blessing." + key()).copy().withStyle(ChatFormatting.GREEN));
    }

    /** Beasts and men leave between the Rostra and the Curia; what becomes of the bull nobody has to see. */
    private void away() {
        for (int k = 0; k < train.size(); k++) {
            Actor a = train.get(k);
            Mob b = k >= 2 && k - 2 < beasts.size() ? beasts.get(k - 2) : null;
            a.drop().stay(20 + k * 24, Pose.STAND).go(at(24 + k * 0.5, 7.4), at(8, 6), at(2.5, 5)).then(() -> { if (b != null) b.discard(); }).off();
        }
        priest.stay(200, Pose.STAND).go(at(24, 7.4), at(30, 7.4)).then(() -> home(priest));
    }

    private void home(Actor a) {
        a.body.carry(ItemStack.EMPTY, ItemStack.EMPTY);
        Townsman t = troupe.release(a);
        if (!LifeService.adopt(level, t)) t.discard();
    }

    // ------------------------------------------------------------------ the news

    /** What has happened lately: whatever concerns the player first, then the wars of the others. */
    private List<Component> news() {
        long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level);
        List<String> names = guests().stream().map(p -> p.getGameProfile().getName()).toList();
        var all = DiplomacyState.get(level).chronicle().stream().filter(e -> day - e.day() <= Calendar.DAYS + 2).toList().reversed();
        List<Component> out = new ArrayList<>();
        all.stream().filter(e -> e.args().stream().anyMatch(names::contains)).limit(2).forEach(e -> out.add(t("news.own." + rnd.nextInt(3), ChronicleText.line(e.key(), e.args()))));
        all.stream().filter(e -> e.args().stream().noneMatch(names::contains)).limit(4 - out.size()).forEach(e -> out.add(t("news." + rnd.nextInt(3), ChronicleText.line(e.key(), e.args()))));
        while (out.size() < 2) out.add(t("quiet." + (rnd.nextInt(3) + out.size() * 3)));
        return out;
    }

    private Component tomorrow() {
        RomeDaysState st = RomeDaysState.get(level);
        long today = RomeDays.day(level);
        Event e = st.on(today + 1);
        return t("tomorrow", Component.translatable(e.key()));
    }

    private void finish() {
        over = true;
        for (ServerPlayer p : guests()) {
            RomeDays.attended(p, event, false);
            if (praised.contains(p.getUUID())) {
                SenateService.seen(p, SenateRules.Party.POPULARES, 4);
                p.sendSystemMessage(t("praised").copy().withStyle(ChatFormatting.GREEN));
            }
        }
        if (speaker != null) speaker.drop().go(venue.at(9.5, 4, 24.5), at(1.5, 24.5)).then(() -> home(speaker));
    }

    @Override
    void end() {
        beasts.forEach(net.minecraft.world.entity.Entity::discard);
        troupe.clear();
        super.end();
    }
}
