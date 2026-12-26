package io.github.iixtapout.rebuildrome.arena;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * The games in the amphitheatre (docs/systeme/arena.md): a lanista at the entrance, a career of bouts for the player,
 * fights to watch and to bet on, and great games for the whole city.
 */
public final class ArenaService {
    private ArenaService() {}

    /** In place of a colony: the Colosseum of Rome. */
    public static final int ROME = -7;
    /** The purses there. */
    private static final double ROMAN = 1.5;
    private static final String LANISTA = "rebuildrome_lanista";
    private static final String[] NAMES = {"Ferox", "Hilarus", "Celadus", "Pugnax", "Felix", "Cupido", "Iucundus", "Asteropaeus", "Severus", "Memnon", "Rapax", "Leo", "Astyanax", "Triumphus", "Bato", "Exochus", "Nitor", "Sagitta"};
    private static final List<ArenaMatch> MATCHES = new ArrayList<>();

    static double today(ServerLevel level) { return level.getServer().overworld().getDayTime() / 24000.0; }

    /** The arena of a colony, if its amphitheatre is finished and its land is loaded. */
    public static Optional<Arena> arena(ServerLevel level, int colony) {
        if (colony == ROME) return Optional.ofNullable(io.github.iixtapout.rebuildrome.rome.life.RomeDays.colosseum(level)).filter(a -> level.isLoaded(a.centre()));
        for (MonumentState.Site s : MonumentState.get(level).built(colony))
            if (s.path().equals(Arena.PATH) && level.isLoaded(s.pos())) return Optional.ofNullable(Arena.of(level, s));
        return Optional.empty();
    }

    public static ArenaMatch running(int colony) { return MATCHES.stream().filter(m -> m.colony == colony).findFirst().orElse(null); }

    // ------------------------------------------------------------------ the lanista

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<ArenaMatch> it = List.copyOf(MATCHES).iterator(); it.hasNext(); ) {
            ArenaMatch m = it.next();
            if (m.tick()) {
                MATCHES.remove(m);
                if (m.kind == ArenaMatch.Kind.GAMES && m.winner >= 0) nextShow(m);
            }
        }
        if (event.getServer().getTickCount() % 60 != 23) return;
        ServerLevel rome = event.getServer().overworld();
        arena(rome, ROME).ifPresent(a -> { if (rome.getNearestPlayer(a.lanista().getX(), a.lanista().getY(), a.lanista().getZ(), 70, false) != null) lanista(rome, a, ROME); });
        for (ServerLevel level : event.getServer().getAllLevels())
            for (var c : Integrations.colonies().colonies(level)) arena(level, c.id()).ifPresent(a -> {
                if (level.getNearestPlayer(a.centre().getX(), a.centre().getY(), a.centre().getZ(), 90, false) != null) lanista(level, a, c.id());
            });
    }

    private static void lanista(ServerLevel level, Arena a, int colony) {
        BlockPos at = a.lanista();
        if (!level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(6), m -> m.getTags().contains(LANISTA)).isEmpty()) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("recruits:recruit")).orElse(null);
        BlockPos ground = io.github.iixtapout.rebuildrome.military.Duty.surface(level, at.getX(), at.getZ());
        if (type == null || !(type.spawn(level, ground, net.minecraft.world.entity.MobSpawnType.STRUCTURE) instanceof Mob m)) return;
        for (EquipmentSlot s : EquipmentSlot.values()) m.setItemSlot(s, ItemStack.EMPTY);
        io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(m, List.of("antiquelegacy:celtic_tunic+antique_cloak_decoration#7A1712", "antiquelegacy:brown_celtic_pants", "antiquelegacy:sandals", "minecraft:stick"));
        float yaw = a.entry().toYRot();
        m.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.setPersistenceRequired();
        m.addTag(LANISTA);
        m.getPersistentData().putInt(LANISTA, colony);
        m.setCustomName(Component.translatable("rebuildrome.arena.lanista"));
        m.setCustomNameVisible(true);
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getTarget().getTags().contains(LANISTA) && !event.getTarget().getTags().contains(ArenaMatch.CROWD) && !event.getTarget().getTags().contains(ArenaMatch.TAG)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getTarget().getTags().contains(LANISTA) && event.getEntity() instanceof ServerPlayer p && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND)
            open(p, event.getTarget().getPersistentData().getInt(LANISTA));
    }

    /** Fighters and crowd never outlive their bout, not even over a restart. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && (event.getEntity().getTags().contains(ArenaMatch.TAG) || event.getEntity().getTags().contains(ArenaMatch.CROWD))) event.setCanceled(true);
    }

    public static void onStopping(ServerStoppingEvent event) {
        for (ArenaMatch m : MATCHES) {
            if (m.stake > 0 && m.winner < 0 && m.player() != null) give(m.player(), m.stake);     // the bet is off
            m.clear();
        }
        MATCHES.clear();
    }

    // ------------------------------------------------------------------ blows

    private static ArenaMatch of(net.minecraft.world.entity.LivingEntity e) {
        for (ArenaMatch m : MATCHES) if (m.has(e) || m.playerFights() && m.player.equals(e.getUUID())) return m;
        return null;
    }

    /** Nobody from outside interferes: neither legionaries who want to help nor arrows from the seats. */
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (MATCHES.isEmpty()) return;
        ArenaMatch m = of(event.getEntity());
        var by = event.getSource().getEntity();
        if (m == null) {
            if (by != null && by.getTags().contains(ArenaMatch.TAG)) event.setCanceled(true);       // and they hurt nobody outside
            return;
        }
        if (m.age < 90 || m.winner >= 0 || m.playerDown && (event.getEntity().getUUID().equals(m.player) || by != null && by.getUUID().equals(m.player))) { event.setCanceled(true); return; }
        if (!(by instanceof net.minecraft.world.entity.LivingEntity l)) { if (m.has(event.getEntity())) event.setCanceled(true); return; }
        int own = m.sideOf(event.getEntity()), other = m.sideOf(l);
        if (other < 0 || other == own) event.setCanceled(true);
        else {
            boolean men = !m.playerFights() || m.kind == ArenaMatch.Kind.SIDE && !(l instanceof ServerPlayer) && !(event.getEntity() instanceof ServerPlayer);
            double times = !men ? 1 : m.net(event.getEntity()) || m.net(l) ? ArenaRules.NET_BLOWS : m.kind != ArenaMatch.Kind.BET ? ArenaRules.SHOW_BLOWS * 1.3 : ArenaRules.SHOW_BLOWS;
            event.setAmount((float) (event.getAmount() * times * m.force(l)));
            // the shields of Epic Knights strike a second, small blow of their own when more comes than they hold, and that one swallows the great one
            if (men && event.getEntity().isUsingItem()) event.getEntity().stopUsingItem();
        }
    }

    /**
     * Among gladiators luck decides whether a shield is in the way: they strike and cover themselves in step with each other, so whoever moved first
     * in every tick would hit the raised shield again and again and lose nearly always.
     */
    public static void onBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if (MATCHES.isEmpty() || event.getEntity() instanceof ServerPlayer || event.getDamageSource().getEntity() instanceof ServerPlayer) return;
        ArenaMatch m = of(event.getEntity());
        if (m == null) return;
        boolean shield = event.getEntity().getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem && event.getEntity().getRandom().nextDouble() < ArenaRules.blocks(event.getDamageSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity l && m.hook(l));
        event.setBlocked(shield);
        if (shield) event.getEntity().startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
    }

    /** The last blow does not kill. */
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (MATCHES.isEmpty()) return;
        ArenaMatch m = of(event.getEntity());
        if (m == null || event.getNewDamage() < event.getEntity().getHealth() + event.getEntity().getAbsorptionAmount()) return;
        event.setNewDamage(0);
        if (event.getEntity() instanceof ServerPlayer p) {
            m.playerDown = true;
            p.setHealth(Math.max(1, p.getMaxHealth() * 0.3f));
        } else if (event.getEntity() instanceof Mob mob && m.standing(mob)) m.down(mob);
    }

    // ------------------------------------------------------------------ starting a bout

    /** Two gladiators for a show fight, about equally strong. */
    record Pair(Gladiator a, String nameA, Gladiator b, String nameB) {}

    static Pair pair(int colony, int number) {
        var known = Gladiator.Registry.INSTANCE.all().values();
        // only kinds with a match among the others: neither beginners nor the master
        var all = known.stream().filter(g -> !g.beast() && known.stream().anyMatch(o -> o != g && !o.beast() && even(o, g))).sorted(java.util.Comparator.comparing(Gladiator::id)).toList();
        if (all.size() < 2) return null;
        Random r = new Random(colony * 7919L + number * 104729L);
        for (int i = 0; i < 20; i++) r.nextInt();
        Gladiator a = all.get(r.nextInt(all.size())), b = a;
        for (int n = 0; n < 40 && (b == a || !even(a, b)); n++) b = all.get(r.nextInt(all.size()));
        if (b == a) b = all.get((all.indexOf(a) + 1) % all.size());
        int n = r.nextInt(NAMES.length), k = (n + 1 + r.nextInt(NAMES.length - 1)) % NAMES.length;
        return new Pair(a, NAMES[n], b, NAMES[k]);
    }

    private static boolean even(Gladiator a, Gladiator b) { return Math.max(a.rating(), b.rating()) <= 1.8 * Math.min(a.rating(), b.rating()); }

    /** Opponents for the endless challenge: together about as strong as asked for. */
    static List<Gladiator> foes(double strength, long seed) {
        var all = Gladiator.Registry.INSTANCE.all().values().stream().sorted(java.util.Comparator.comparingDouble(Gladiator::rating)).toList();
        List<Gladiator> out = new ArrayList<>();
        Random r = new Random(seed);
        double left = strength;
        while (left > 0.4 && out.size() < 5) {
            double most = left;
            var fit = all.stream().filter(g -> g.rating() <= most + 0.2).toList();
            if (fit.isEmpty()) break;
            // rather two good men than five beginners
            Gladiator g = fit.get(fit.size() - 1 - r.nextInt(Math.min(3, fit.size())));
            out.add(g);
            left -= g.rating();
        }
        return out.isEmpty() ? List.of(all.getFirst()) : out;
    }

    /** {@code fight <bout>}, {@code challenge}, {@code watch}, {@code bet <side> <stake>}, {@code games}, {@code refresh}; returns whether a bout began. */
    public static boolean run(ServerPlayer p, int colony, String command) {
        ServerLevel level = p.serverLevel();
        String[] a = command.split(" ");
        if (a[0].equals("refresh")) { open(p, colony); return false; }
        Arena arena = arena(level, colony).orElse(null);
        if (arena == null || p.distanceToSqr(arena.centre().getCenter()) > 90 * 90) return false;
        if (running(colony) != null) { tell(p, "rebuildrome.arena.busy"); return false; }
        ArenaState st = ArenaState.get(level);
        ArenaState.Record r = st.of(colony);
        ArenaMatch m;
        try {
            switch (a[0]) {
                case "fight" -> {
                    int n = Integer.parseInt(a[1]);
                    var bouts = Gladiator.Career.INSTANCE.bouts();
                    if (n < 0 || n > r.stage || n >= bouts.size()) return false;
                    m = new ArenaMatch(level, arena, colony, p, ArenaMatch.Kind.CAREER, n);
                    int k = 0;
                    for (String id : bouts.get(n).foes()) { Gladiator g = Gladiator.Registry.INSTANCE.get(id); if (g != null) m.enter(1, g, NAMES[(n * 5 + k++ * 3) % NAMES.length]); }
                }
                case "challenge" -> {
                    if (r.stage < Gladiator.Career.INSTANCE.bouts().size()) return false;
                    m = new ArenaMatch(level, arena, colony, p, ArenaMatch.Kind.CHALLENGE, r.row);
                    int k = 0;
                    for (Gladiator g : foes(ArenaRules.challenge(r.row), r.wins * 31L + colony)) m.enter(1, g, NAMES[(r.wins + k++ * 5) % NAMES.length]);
                }
                case "watch", "bet" -> {
                    m = new ArenaMatch(level, arena, colony, p, ArenaMatch.Kind.BET, r.pair);
                    Pair pair = pair(colony, r.pair);
                    if (pair == null) return false;
                    if (a[0].equals("bet")) {
                        int side = Integer.parseInt(a[1]) == 0 ? 0 : 1, stake = Integer.parseInt(a[2]);
                        if (java.util.Arrays.stream(ArenaRules.STAKES).noneMatch(s -> s == stake)) return false;
                        if (!take(p, stake)) { tell(p, "rebuildrome.arena.no_money"); return false; }
                        m.stake = stake;
                        m.side = side;
                        m.odds = side == 0 ? ArenaRules.odds(Gladiator.chance(pair.a(), pair.b())) : ArenaRules.odds(Gladiator.chance(pair.b(), pair.a()));
                    }
                    m.enter(0, pair.a(), pair.nameA());
                    m.enter(1, pair.b(), pair.nameB());
                    r.pair++;
                }
                case "games" -> {
                    long day = (long) today(level);
                    if (r.games != Long.MIN_VALUE && day - r.games < ArenaRules.GAMES_REST) { tell(p, "rebuildrome.arena.games.rest"); return false; }
                    if (!take(p, Pace.price(ArenaRules.GAMES_PRICE))) { tell(p, "rebuildrome.arena.no_money"); return false; }
                    r.games = day;
                    m = show(level, arena, colony, p, 0);
                    p.sendSystemMessage(Component.translatable("rebuildrome.arena.games.begin").withStyle(ChatFormatting.GOLD));
                }
                default -> { return false; }
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return false;
        }
        st.setDirty();
        if (colony == ROME) m.audience = io.github.iixtapout.rebuildrome.rome.life.RomeDays.gather(level, 0.45);
        else m.seat(a[0].equals("games") ? 96 : 60);
        MATCHES.add(m);
        return true;
    }

    /** One man of a show; how hard he hits and how much he can take, compared to others of his kind. */
    public record Fighter(Gladiator kind, String name, double blows, double body) {
        public Fighter(Gladiator kind, String name) { this(kind, name, 1, 1); }
    }

    /** A fight on the days of the games in Rome, nobody's own; {@code after} is told whether the first side has won. */
    public static ArenaMatch exhibit(ServerLevel level, Arena arena, ServerPlayer p, List<Fighter> a, List<Fighter> b, java.util.function.Consumer<Boolean> after) {
        ArenaMatch m = new ArenaMatch(level, arena, ROME, p, ArenaMatch.Kind.SHOW, 0);
        return begin(m, a, b, after);
    }

    /** The player himself with a man of his school at his side. */
    public static ArenaMatch together(ServerLevel level, Arena arena, ServerPlayer p, List<Fighter> a, List<Fighter> b, java.util.function.Consumer<Boolean> after) {
        return begin(new ArenaMatch(level, arena, ROME, p, ArenaMatch.Kind.SIDE, 0), a, b, after);
    }

    private static ArenaMatch begin(ArenaMatch m, List<Fighter> a, List<Fighter> b, java.util.function.Consumer<Boolean> after) {
        a.forEach(f -> m.enter(0, f.kind(), f.name(), f.blows(), f.body()));
        b.forEach(f -> m.enter(1, f.kind(), f.name(), f.blows(), f.body()));
        m.after = after;
        MATCHES.add(m);
        return m;
    }

    public static boolean runs(ArenaMatch m) { return MATCHES.contains(m); }

    public static void end(ArenaMatch m) { m.clear(); MATCHES.remove(m); }

    public static String name(int n) { return NAMES[Math.floorMod(n, NAMES.length)]; }

    /** Two about as good as each other. */
    public static List<Fighter> equals(int number) {
        Pair q = pair(ROME, number);
        return q == null ? List.of() : List.of(new Fighter(q.a(), q.nameA()), new Fighter(q.b(), q.nameB()));
    }

    /**
     * A captive fights for his freedom, against a gladiator about as strong or, one time in three, a lion or bear. The crowd
     * loves it. Returns false (and tells the player why) if there is no arena or it is taken.
     */
    public static boolean captive(ServerPlayer p, int colony, io.github.iixtapout.rebuildrome.culture.CultureDefinition.UnitRole unit, String name, double rating, java.util.function.Consumer<Boolean> after) {
        ServerLevel level = p.serverLevel();
        Arena arena = arena(level, colony).orElse(null);
        if (arena == null) { tell(p, "rebuildrome.arena.none"); return false; }
        if (running(colony) != null) { tell(p, "rebuildrome.arena.busy"); return false; }
        var known = Gladiator.Registry.INSTANCE.all().values();
        boolean beast = level.random.nextInt(3) == 0 && known.stream().anyMatch(Gladiator::beast);
        var foe = known.stream().filter(g -> g.beast() == beast).min(java.util.Comparator.comparingDouble(g -> Math.abs(g.rating() - rating) + level.random.nextDouble() * 0.5)).orElse(null);
        if (foe == null) return false;
        ArenaMatch m = new ArenaMatch(level, arena, colony, p, ArenaMatch.Kind.BET, 0);
        m.enter(0, new Gladiator(unit, rating, false, java.util.Map.of(), false, "", false, false), name);
        m.enter(1, foe, foe.beast() ? "" : NAMES[level.random.nextInt(NAMES.length)]);
        m.after = after;
        m.seat(60);
        MATCHES.add(m);
        ArenaState st = ArenaState.get(level);
        st.of(colony).cheer(5, today(level));
        st.setDirty();
        p.sendSystemMessage(Component.translatable("rebuildrome.captive.fights").withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static ArenaMatch show(ServerLevel level, Arena arena, int colony, ServerPlayer p, int number) {
        ArenaMatch m = new ArenaMatch(level, arena, colony, p, ArenaMatch.Kind.GAMES, number);
        var r = ArenaState.get(level).of(colony);
        // two pairs at once, then three, then the best of all
        for (int k = 0; k < (number == 2 ? 1 : 2 + number); k++) {
            Pair pair = pair(colony, 100000 + r.wins * 17 + (int) (r.games % 1000) * 10 + number * 3 + k);
            if (pair == null) break;
            Gladiator best = Gladiator.Registry.INSTANCE.get("primus_palus");
            m.enter(0, number == 2 && best != null ? best : pair.a(), pair.nameA());
            m.enter(1, number == 2 && best != null ? best : pair.b(), pair.nameB());
        }
        return m;
    }

    private static void nextShow(ArenaMatch last) {
        ServerPlayer p = last.player();
        if (p == null || last.step >= 2) return;
        ArenaMatch m = show(last.level, last.arena, last.colony, p, last.step + 1);
        m.seat(96);
        MATCHES.add(m);
    }

    // ------------------------------------------------------------------ the end of a bout

    static void add(ArenaMatch m) { MATCHES.add(m); }

    static void remove(ArenaMatch m) { MATCHES.remove(m); }

    static void over(ArenaMatch m) {
        ArenaProbe.last = m.kind + " " + m.step + ": side " + m.winner + " won after " + (m.ended - 90) / 20 + " s, " + Math.round(m.health(m.winner) * 100) + " % left";
        if (m.after != null) m.after.accept(m.winner == 0);
        ServerPlayer p = m.player();
        if (p == null) return;
        ArenaState st = ArenaState.get(m.level);
        ArenaState.Record r = st.of(m.colony);
        double day = today(m.level);
        double strength = m.sides.get(1).stream().map(x -> x.getPersistentData()).mapToDouble(x -> rating(x)).sum();
        boolean won = m.winner == 0;
        switch (m.kind) {
            case CAREER -> {
                if (!won) { lost(p, r, false); break; }
                Gladiator.Bout b = Gladiator.Career.INSTANCE.bouts().get(m.step);
                boolean again = m.step < r.stage;
                double before = r.favour(day);
                r.cheer(ArenaRules.cheer(strength, m.left()) * (again ? 0.5 : 1), day);
                r.wins++;
                int purse = purse(m.colony, b.denarii(), before, again);
                give(p, purse);
                SkillService.gain(p, again ? b.glory() * 0.25 : b.glory());
                ArenaMatch.show(p, Component.translatable("rebuildrome.arena.won").withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.arena.purse", purse), 60);
                if (!again) {
                    r.stage++;
                    BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(b.gift().isEmpty() ? "minecraft:air" : b.gift())).map(ItemStack::new).filter(s -> !s.isEmpty()).ifPresent(gift -> {
                        p.sendSystemMessage(Component.translatable("rebuildrome.arena.gift", gift.getHoverName()).withStyle(ChatFormatting.GOLD));
                        if (!p.getInventory().add(gift)) p.drop(gift, false);
                    });
                    if (r.stage == Gladiator.Career.INSTANCE.bouts().size())
                        io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(m.level).addChronicle((long) day, "rebuildrome.chronicle.rudis", p.getGameProfile().getName());
                }
            }
            case CHALLENGE -> {
                if (!won) { lost(p, r, true); break; }
                int purse = purse(m.colony, ArenaRules.challengePurse(r.row), r.favour(day), false);
                r.cheer(ArenaRules.cheer(strength, m.left()), day);
                r.wins++;
                r.row++;
                r.best = Math.max(r.best, r.row);
                give(p, purse);
                SkillService.gain(p, 6 + 1.5 * r.row);
                ArenaMatch.show(p, Component.translatable("rebuildrome.arena.won").withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.arena.row", r.row, purse), 60);
            }
            case BET -> {
                Component winner = m.sides.get(m.winner).getFirst().getCustomName();
                if (m.stake == 0) ArenaMatch.show(p, Component.translatable("rebuildrome.arena.wins", winner), Component.empty(), 50);
                else if (m.side == m.winner) {
                    int gain = ArenaRules.payout(m.stake, m.odds);
                    give(p, gain);
                    ArenaMatch.show(p, Component.translatable("rebuildrome.arena.wins", winner), Component.translatable("rebuildrome.arena.bet.won", gain).withStyle(ChatFormatting.GOLD), 60);
                } else ArenaMatch.show(p, Component.translatable("rebuildrome.arena.wins", winner), Component.translatable("rebuildrome.arena.bet.lost", m.stake).withStyle(ChatFormatting.RED), 60);
            }
            case SHOW, SIDE -> { }
            case GAMES -> {
                if (m.step < 2) { ArenaMatch.show(p, Component.translatable("rebuildrome.arena.games.next"), Component.empty(), 40); break; }
                r.cheer(25, day);
                SkillService.gain(p, 25);
                Integrations.colonies().cheer(m.level, m.colony, 4);
                ArenaMatch.show(p, Component.translatable("rebuildrome.arena.games.done").withStyle(ChatFormatting.GOLD), Component.translatable("rebuildrome.arena.games.done.sub"), 70);
                io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(m.level).addChronicle((long) day, "rebuildrome.chronicle.games", p.getGameProfile().getName());
            }
        }
        st.setDirty();
    }

    private static int purse(int colony, int denarii, double favour, boolean again) { return (int) Math.round(ArenaRules.purse(denarii, favour, again) * (colony == ROME ? ROMAN : 1)); }

    private static double rating(CompoundTag data) {
        Gladiator g = Gladiator.Registry.INSTANCE.get(data.getCompound(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.UNIT_KEY).getString("id"));
        return g == null ? 1 : g.rating();
    }

    private static void lost(ServerPlayer p, ArenaState.Record r, boolean challenge) {
        if (challenge) r.row = 0;
        p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.5f));
        p.removeAllEffects();
        ArenaMatch.show(p, Component.translatable("rebuildrome.arena.lost").withStyle(ChatFormatting.RED), Component.translatable("rebuildrome.arena.missio"), 60);
    }

    // ------------------------------------------------------------------ denarii and menu

    private static void tell(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true); }

    private static void give(ServerPlayer p, int denarii) {
        for (int left = denarii; left > 0; left -= 64) {
            ItemStack s = new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left));
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
    }

    private static boolean take(ServerPlayer p, int denarii) {
        if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < denarii) return false;
        p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), denarii, p.inventoryMenu.getCraftSlots());
        return true;
    }

    public static void open(ServerPlayer p, int colony) { PacketDistributor.sendToPlayer(p, new ArenaNetwork.Menu(menu(p, colony))); }

    public static CompoundTag menu(ServerPlayer p, int colony) {
        ServerLevel level = p.serverLevel();
        ArenaState.Record r = ArenaState.get(level).of(colony);
        double day = today(level), favour = r.favour(day);
        CompoundTag t = new CompoundTag();
        t.putInt("colony", colony);
        t.putInt("stage", r.stage);
        t.putInt("wins", r.wins);
        t.putInt("row", r.row);
        t.putInt("best", r.best);
        t.putDouble("favour", favour);
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        t.putBoolean("busy", running(colony) != null);
        t.putInt("games", Pace.price(ArenaRules.GAMES_PRICE));
        t.putInt("rest", r.games == Long.MIN_VALUE ? 0 : (int) Math.max(0, ArenaRules.GAMES_REST - ((long) day - r.games)));
        ListTag bouts = new ListTag();
        int n = 0;
        for (Gladiator.Bout b : Gladiator.Career.INSTANCE.bouts()) {
            CompoundTag c = new CompoundTag();
            ListTag foes = new ListTag();
            for (String id : b.foes()) foes.add(card(Gladiator.Registry.INSTANCE.get(id), ""));
            c.put("foes", foes);
            c.putInt("denarii", purse(colony, b.denarii(), favour, n++ < r.stage));
            c.putInt("glory", b.glory());
            c.putString("gift", b.gift());
            bouts.add(c);
        }
        t.put("bouts", bouts);
        t.putInt("challenge", purse(colony, ArenaRules.challengePurse(r.row), favour, false));
        ListTag foes = new ListTag();
        for (Gladiator g : foes(ArenaRules.challenge(r.row), r.wins * 31L + colony)) foes.add(card(g, ""));
        t.put("challengers", foes);
        Pair pair = pair(colony, r.pair);
        if (pair != null) {
            CompoundTag a = card(pair.a(), pair.nameA()), b = card(pair.b(), pair.nameB());
            a.putInt("odds", ArenaRules.odds(Gladiator.chance(pair.a(), pair.b())));
            b.putInt("odds", ArenaRules.odds(Gladiator.chance(pair.b(), pair.a())));
            ListTag l = new ListTag();
            l.add(a);
            l.add(b);
            t.put("pair", l);
        }
        return t;
    }

    private static CompoundTag card(Gladiator g, String name) {
        CompoundTag c = new CompoundTag();
        if (g == null) return c;
        c.putString("id", g.id());
        c.putString("name", name);
        c.putDouble("rating", g.rating());
        var items = g.unit().items();
        if (g.beast()) {
            c.putString("icon", "rebuildrome:trophy_" + g.id());
            c.putString("weapon", "rebuildrome:trophy_" + g.id());
            return c;
        }
        c.putString("icon", items.isEmpty() ? "minecraft:iron_sword" : items.get(0).toString());
        c.putString("weapon", items.stream().filter(i -> Garrison.slotOf(BuiltInRegistries.ITEM.get(i).getDefaultInstance()) == EquipmentSlot.MAINHAND).findFirst().map(ResourceLocation::toString).orElse("minecraft:iron_sword"));
        return c;
    }
}
