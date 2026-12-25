package io.github.iixtapout.rebuildrome.arena;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * One bout, from the fanfare to the last cheer. Side 0 enters through the left gate (the player if he fights himself),
 * side 1 through the right one. Nobody dies: who is beaten goes down and waits for the end.
 */
public final class ArenaMatch {
    /** Marks fighters and crowd; whoever still carries it without a bout is removed. */
    public static final String TAG = "rebuildrome_gladiator";
    static final String CROWD = "rebuildrome_crowd";
    private static final int ENTRY = 90, AFTER = 110, LONGEST = 20 * 180;

    enum Kind { CAREER, CHALLENGE, BET, GAMES, SHOW }

    final ServerLevel level;
    final Arena arena;
    final int colony;
    final UUID player;
    private final ServerPlayer first;
    final Kind kind;
    /** Bout of the career, wins in a row, or number of the show fight. */
    final int step;
    final List<List<Mob>> sides = List.of(new ArrayList<>(), new ArrayList<>());
    private final Map<UUID, Gladiator> kinds = new HashMap<>();
    private final Map<UUID, Integer> nets = new HashMap<>();
    /** When a gladiator lowers his shield next. */
    private final Map<UUID, Integer> openings = new HashMap<>();
    /** Gladiators caught in a net, and until when. */
    private final Map<UUID, Integer> netted = new HashMap<>();
    private final Set<UUID> beaten = new HashSet<>();
    private final List<Mob> crowd = new ArrayList<>();
    private final Random rnd = new Random();
    private net.minecraft.world.level.block.state.BlockState target;
    int age, ended = -1;
    /** Side that has won, −1 = still open. */
    int winner = -1;
    boolean playerDown;
    /** A bet on this fight: stake, side and odds in tenths. */
    int stake, side = -1, odds;

    ArenaMatch(ServerLevel level, Arena arena, int colony, ServerPlayer player, Kind kind, int step) {
        this.level = level;
        this.arena = arena;
        this.colony = colony;
        this.player = player.getUUID();
        this.first = player;
        this.kind = kind;
        this.step = step;
    }

    /** Those on the seats of the Colosseum; null in an arena with a few people of its own. */
    public io.github.iixtapout.rebuildrome.rome.stage.Audience audience;

    private void mood(io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood m, int ticks) { if (audience != null) audience.mood(m, ticks); }

    /** Side that has won, or -1. */
    public int winner() { return winner; }
    public Component names(boolean first) { return names(first ? 0 : 1); }

    /** Told whether side 0 has won. */
    java.util.function.Consumer<Boolean> after;

    boolean playerFights() { return kind == Kind.CAREER || kind == Kind.CHALLENGE; }

    /** (A test player is on no list.) */
    ServerPlayer player() { return first instanceof net.neoforged.neoforge.common.util.FakePlayer ? first : level.getServer().getPlayerList().getPlayer(player); }

    /** Brings a gladiator to his gate. */
    void enter(int side, Gladiator g, String name) {
        Vec3 at = arena.gate(side, sides.get(side).size());
        Mob m = Garrison.spawnUnit(level, g.unit(), BlockPos.containing(at), null);
        if (m == null) return;
        if (m instanceof net.minecraft.world.entity.AgeableMob a) a.setAge(0);
        io.github.iixtapout.rebuildrome.hunt.BeastKind.dress(m, g.nbt());
        m.moveTo(at.x, at.y, at.z, arena.yaw(side), 0);
        m.setYBodyRot(arena.yaw(side));
        m.setYHeadRot(arena.yaw(side));
        m.setNoAi(true);
        m.addTag(TAG);
        var sight = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if (arena.great() && sight != null) sight.setBaseValue(64);                       // from one gate to the other
        for (var s : net.minecraft.world.entity.EquipmentSlot.values()) m.setDropChance(s, 0);
        m.setCustomName(name.isEmpty() ? Component.translatable("rebuildrome.unit." + g.id()) : Component.translatable("rebuildrome.arena.fighter", name, Component.translatable("rebuildrome.unit." + g.id())));
        m.setCustomNameVisible(true);
        if (playerFights()) Integrations.units().setAggressive(m);                    // otherwise he would not lift his sword against a player
        else form(m);
        sides.get(side).add(m);
        kinds.put(m.getUUID(), g);
    }

    /** Every man has good and bad days, otherwise the stronger one would win every single time and nobody would bet. */
    private void form(Mob m) {
        double f = Math.exp(Math.clamp(rnd.nextGaussian(), -2, 2) * ArenaRules.FORM);
        for (var a : List.of(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE))
            if (m.getAttribute(a) != null) m.getAttribute(a).setBaseValue(m.getAttribute(a).getBaseValue() * f);
        m.setHealth(m.getMaxHealth());
    }

    /** Fills the seats with people in tunics; they only live as long as the bout. */
    void seat(int people) {
        String[] tunics = {"antiquelegacy:celtic_tunic#E8DCC0", "antiquelegacy:celtic_tunic#A8322A", "antiquelegacy:celtic_tunic#C9A43A", "antiquelegacy:celtic_tunic#5A7A3A", "antiquelegacy:celtic_tunic#3F6A8A", "antiquelegacy:celtic_tunic#8A5A3A"};
        String[] snacks = {"minecraft:bread", "minecraft:apple", "minecraft:poppy", "minecraft:dandelion", "minecraft:sweet_berries", "minecraft:cooked_chicken"};
        for (int n = 0; n < people; n++) {
            BlockPos at = arena.seat(level, 2 + rnd.nextInt(9), rnd.nextDouble() * 2 * Math.PI);
            if (at == null || crowd.stream().anyMatch(c -> c.blockPosition().distManhattan(at) < 2) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) continue;
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.ResourceLocation.parse("recruits:recruit")).orElse(null);
            if (type == null || !(type.spawn(level, at, net.minecraft.world.entity.MobSpawnType.EVENT) instanceof Mob m)) return;
            for (var s : net.minecraft.world.entity.EquipmentSlot.values()) m.setItemSlot(s, net.minecraft.world.item.ItemStack.EMPTY);
            io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(m, List.of(tunics[rnd.nextInt(tunics.length)], "antiquelegacy:brown_celtic_pants", "antiquelegacy:sandals", snacks[rnd.nextInt(snacks.length)]));
            for (var s : net.minecraft.world.entity.EquipmentSlot.values()) m.setDropChance(s, 0);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.addTag(CROWD);
            float yaw = (float) Math.toDegrees(Math.atan2(-(arena.centre().getX() - at.getX()), arena.centre().getZ() - at.getZ()));
            m.moveTo(at.getX() + 0.5, at.getY() - (level.getBlockState(at.below()).getBlock() instanceof net.minecraft.world.level.block.StairBlock ? 0.4 : 0), at.getZ() + 0.5, yaw, 10);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            crowd.add(m);
        }
    }

    /** One tick; true when everything is over and cleared away. */
    boolean tick() {
        age++;
        if (audience != null) audience.keep();
        ServerPlayer p = player();
        if (p == null || p.level() != level) { clear(); return true; }
        if (age == 1) begin(p);
        if (age < ENTRY && age % 20 == 10) level.playSound(null, arena.centre(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 3, 0.8f);
        if (age < ENTRY && playerFights() && arena.reach(p.getX(), p.getZ()) < 0.55) toGate(p);
        if (age == ENTRY) {
            sides.forEach(l -> l.forEach(m -> m.setNoAi(false)));
            show(p, Component.translatable("rebuildrome.arena.fight"), Component.empty(), 20);
            level.playSound(null, arena.centre(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 6, 1.3f);
        }
        if (age >= ENTRY && winner < 0) fight(p);
        if (age % 9 == 0 && !crowd.isEmpty()) {
            for (int n = 0; n < (winner >= 0 ? 14 : 4); n++) crowd.get(rnd.nextInt(crowd.size())).swing(rnd.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
            if (rnd.nextInt(winner >= 0 ? 1 : 4) == 0) murmur(winner >= 0 ? 1.4f : 0.6f);
        }
        if (audience != null && age > ENTRY && winner < 0 && age % 60 == 0 && rnd.nextInt(3) == 0) mood(rnd.nextInt(3) == 0 ? io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.WAVE : rnd.nextInt(3) == 0 ? io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.GASP : io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.CHEER, 100);
        if (winner >= 0 && age - ended > AFTER) { clear(); return true; }
        return false;
    }

    private void begin(ServerPlayer p) {
        if (level.getBlockState(arena.centre()).is(net.minecraft.world.level.block.Blocks.HAY_BLOCK)) {       // straw target of the training days
            target = level.getBlockState(arena.centre());
            level.removeBlock(arena.centre(), false);
        }
        level.playSound(null, arena.centre(), arena.great() ? io.github.iixtapout.rebuildrome.core.RRSounds.FANFARE.get() : SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, arena.great() ? 1 : 6, 1);
        mood(io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.CHEER, 70);
        if (playerFights()) toGate(p);
        Component versus = Component.translatable("rebuildrome.arena.versus", playerFights() ? p.getDisplayName() : names(0), names(1));
        show(p, versus, Component.translatable(playerFights() ? "rebuildrome.arena.ready" : "rebuildrome.arena.watch"), 60);
    }

    private void toGate(ServerPlayer p) {
        p.stopRiding();
        Vec3 g = arena.gate(0, 0);
        p.teleportTo(level, g.x, g.y, g.z, arena.yaw(0), 0);
    }

    private Component names(int side) {
        var c = Component.empty();
        for (int i = 0; i < sides.get(side).size(); i++) c.append(i > 0 ? Component.literal(" & ") : Component.empty()).append(sides.get(side).get(i).getCustomName());
        return c;
    }

    public static void show(ServerPlayer p, Component title, Component sub, int stay) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(6, stay, 14));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    private void murmur(float volume) {
        if (audience != null) return;                                    // it has a voice of its own
        level.playSound(null, arena.centre().above(8), SoundEvents.VILLAGER_CELEBRATE, SoundSource.AMBIENT, 3 * volume, 0.7f + rnd.nextFloat() * 0.5f);
    }

    // ------------------------------------------------------------------ the fight itself

    private void fight(ServerPlayer p) {
        if (playerFights() && !playerDown && !p.isCreative() && !p.isSpectator() && arena.reach(p.getX(), p.getZ()) > 1.35) {      // out of the arena: given up
            playerDown = true;
            p.sendSystemMessage(Component.translatable("rebuildrome.arena.fled").withStyle(net.minecraft.ChatFormatting.RED));
        }
        for (int s = 0; s < 2; s++) {
            for (Mob m : sides.get(s)) {
                if (!standing(m)) continue;
                if (!arena.inside(m.position())) back(m);
                Integer free = netted.get(m.getUUID());
                if (free != null) {
                    if (age < free) continue;
                    netted.remove(m.getUUID());
                    m.setNoAi(false);
                }
                if (age % 10 == 0) {
                    LivingEntity foe = nearest(m, 1 - s, p);
                    if (foe != null && m.getTarget() != foe) m.setTarget(foe);
                    if (foe != null && arena.great() && m.distanceToSqr(foe) > 100) m.getNavigation().moveTo(foe, 1.1);      // too far apart to go for each other by themselves
                }
                if (kinds.get(m.getUUID()).net()) cast(m);
                // behind a large shield he would stand for minutes: every few seconds he opens up, that is the moment to strike
                if (playerFights() && age >= openings.getOrDefault(m.getUUID(), ENTRY + 60) && m.distanceToSqr(p) < 16) {
                    Integrations.units().disableShield(m);
                    openings.put(m.getUUID(), age + 130 + rnd.nextInt(60));
                }
            }
        }
        boolean a = playerFights() ? !playerDown : sides.get(0).stream().anyMatch(this::standing), b = sides.get(1).stream().anyMatch(this::standing);
        if (a && b && age > LONGEST) { if (health(0) >= health(1) && !playerFights()) b = false; else a = false; }      // the sun goes down: the healthier side wins
        if (a && b) return;
        winner = a ? 0 : 1;
        ended = age;
        sides.forEach(l -> l.forEach(m -> { if (standing(m)) { m.setTarget(null); m.setNoAi(true); } }));
        level.playSound(null, arena.centre(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 4, 1);
        for (int n = 0; n < 5; n++) murmur(1.5f);
        mood(io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.ROAR, 130);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, arena.centre().getX() + 0.5, arena.centre().getY() + 9, arena.centre().getZ() + 0.5, 260, 8, 2, 8, 0.01);
        ArenaService.over(this);
    }

    double health(int side) { return sides.get(side).stream().filter(this::standing).mapToDouble(m -> m.getHealth() / m.getMaxHealth()).sum(); }

    boolean standing(LivingEntity m) { return m.isAlive() && !beaten.contains(m.getUUID()); }

    /** Fights with the retiarius or an animal are short enough as they are. */
    boolean net(LivingEntity e) { Gladiator g = kinds.get(e.getUUID()); return g != null && (g.net() || g.beast()); }

    boolean has(LivingEntity e) { return kinds.containsKey(e.getUUID()); }

    int sideOf(LivingEntity e) { return playerFights() && e.getUUID().equals(player) ? 0 : sides.get(0).contains(e) ? 0 : sides.get(1).contains(e) ? 1 : -1; }

    private LivingEntity nearest(Mob m, int side, ServerPlayer p) {
        if (side == 0 && playerFights()) return playerDown ? null : p;
        return sides.get(side).stream().filter(this::standing).min(java.util.Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
    }

    private void back(Mob m) {
        double r = arena.reach(m.getX(), m.getZ()), k = r > 0.9 ? 0.9 / r : 1, cx = arena.centre().getX() + 0.5, cz = arena.centre().getZ() + 0.5;
        m.teleportTo(cx + (m.getX() - cx) * k, arena.centre().getY(), cz + (m.getZ() - cz) * k);
        m.getNavigation().stop();
    }

    /** The retiarius throws his net now and then: whoever it catches can hardly move for a moment. */
    private void cast(Mob m) {
        if (!(m.getTarget() instanceof LivingEntity foe) || nets.getOrDefault(m.getUUID(), ENTRY + 60) > age) return;
        double far = m.distanceTo(foe);
        if (far < 2.5 || far > 7) return;
        nets.put(m.getUUID(), age + 160);
        m.swing(InteractionHand.OFF_HAND, true);
        level.playSound(null, m.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.HOSTILE, 1.5f, 0.6f);
        for (int n = 0; n <= 8; n++) level.sendParticles(ParticleTypes.CLOUD, m.getX() + (foe.getX() - m.getX()) * n / 8, m.getY() + 1.3, m.getZ() + (foe.getZ() - m.getZ()) * n / 8, 1, 0, 0, 0, 0);
        // a player catches it with his shield; gladiators hide behind theirs all the time, so there it is mostly luck
        if (foe instanceof ServerPlayer ? foe.isBlocking() || rnd.nextInt(4) == 0 : rnd.nextInt(5) > 1) return;
        if (foe instanceof Mob caught) {
            netted.put(caught.getUUID(), age + 40);
            caught.stopUsingItem();
            caught.setNoAi(true);
        } else foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), m);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()), foe.getX(), foe.getY() + 1, foe.getZ(), 30, 0.4, 0.6, 0.4, 0);
    }

    /** He goes down and stays there; the crowd grants him his life. */
    void down(Mob m) {
        beaten.add(m.getUUID());
        m.setHealth(1);
        m.setTarget(null);
        m.stopUsingItem();
        m.setNoAi(true);
        m.setPose(Pose.SLEEPING);
        murmur(1.6f);
        mood(io.github.iixtapout.rebuildrome.rome.stage.Audience.Mood.ROAR, 60);
    }

    /** Whoever wants a gift for the crowd's favour: how much health the winner has left. */
    double left() {
        if (!playerFights()) return sides.get(winner).stream().filter(this::standing).mapToDouble(m -> m.getHealth() / m.getMaxHealth()).max().orElse(0.5);
        ServerPlayer p = player();
        return p == null ? 1 : p.getHealth() / p.getMaxHealth();
    }

    void clear() {
        if (target != null && level.getBlockState(arena.centre()).isAir()) level.setBlockAndUpdate(arena.centre(), target);
        target = null;
        sides.forEach(l -> l.forEach(Mob::discard));
        crowd.forEach(Mob::discard);
    }
}
