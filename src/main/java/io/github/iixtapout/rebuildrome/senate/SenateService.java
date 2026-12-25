package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Phase;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Motion;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Task;
import io.github.iixtapout.rebuildrome.senate.SenateState.Ballot;
import io.github.iixtapout.rebuildrome.senate.SenateState.Job;
import io.github.iixtapout.rebuildrome.senate.SenateState.Loan;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * The senate of Rome (docs/systeme/senat.md): it gives tasks, remembers what a man has done for the city, elects him to its offices and
 * votes on what he proposes. Every part can be switched off in the settings; then what it decides comes by itself.
 */
public final class SenateService {
    private SenateService() {}

    /** On a lent soldier: the player he was lent to. */
    public static final String LOAN = "rebuildrome_loan";

    /** Is there a senate in this world? Only where Rome lies in it. */
    public static boolean on(ServerLevel level) { return RRConfig.SENATE.get() && CapitalService.rome(level) != null; }

    public static Member member(ServerPlayer p) { return SenateState.get(p.serverLevel()).of(p.getUUID()); }

    /** Within the walls: only there one can stand for office and have votes taken. */
    public static boolean inRome(ServerPlayer p) {
        Capital rome = CapitalService.rome(p.serverLevel());
        return rome != null && rome.definition() != null && p.level() == p.server.overworld() && Math.hypot(p.getX() - rome.site.getX(), p.getZ() - rome.site.getZ()) < rome.definition().radius() + 12;
    }

    /** Votes can be taken by letter, if that is allowed. */
    private static boolean present(ServerPlayer p) { return RRConfig.SENATE_LETTERS.get() || inRome(p); }

    /** Highest stage of a city the player belongs to, −1 without one. */
    public static int tier(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        int best = -1;
        for (ColonyAccess.ColonyInfo c : Integrations.colonies().colonies(level)) if (Integrations.colonies().isMember(level, c.id(), p)) best = Math.max(best, EmpireState.get(level).tierOrder(c.id()));
        return best;
    }

    /** Title in front of the name: {@code rebuildrome.office.<key>}; empty where there is no senate (then the city's stage gives it). */
    public static Optional<String> title(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level) || !SenateState.get(level).knows(p.getUUID())) return Optional.empty();
        Member m = SenateState.get(level).of(p.getUUID());
        return Optional.of("rebuildrome.office." + (m.father && !m.emperor ? "pater_patriae" : Office.of(m.office).key));
    }

    // ------------------------------------------------------------------ Rome is a friend

    private static Optional<String> faction(ServerLevel level) {
        Capital rome = CapitalService.rome(level);
        return rome == null || rome.settlement == null ? Optional.empty() : SettlementManager.get(level).get(rome.settlement).map(SettlementState::factionId);
    }

    /** Whoever has not crossed the Rubicon stands under the protection of Rome. */
    public static void befriend(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Member m = member(p);
        var own = DiplomacyService.playerFaction(p);
        var rome = faction(level);
        if (m.crossed || own.isEmpty() || rome.isEmpty() || own.get().equals(rome.get())) return;
        Relation r = DiplomacyState.get(level).relation(own.get(), rome.get());
        if (!r.alliance() || r.war()) DiplomacyService.set(level, own.get(), rome.get(), r.withFlags(false, true, true).withReputation(Math.max(60, r.reputation())));
    }

    /** The house on the Palatine helps: guests are fed cheaper in one's own dining room, books and a shrine do the rest. */
    private static int room(ServerPlayer p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece room) { return io.github.iixtapout.rebuildrome.domus.DomusService.room(p, room); }

    private static double speed(ServerPlayer p) { return RRConfig.SENATE_SPEED.get() * (1 + 0.1 * room(p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.BIBLIOTHECA)); }

    private static int price(ServerPlayer p, Member m, Party q) {
        var room = switch (q) {
            case OPTIMATES -> io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.TRICLINIUM;
            case POPULARES -> io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.VIRIDARIUM;
            case MILITARES -> io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.ARMAMENTARIUM;
        };
        return (int) Math.round((m.ballot != null && m.ballot.motion == null ? SenateRules.campaignPrice(m.office) : SenateRules.giftPrice(m.office)) * io.github.iixtapout.rebuildrome.domus.DomusRules.gift(room(p, room)));
    }

    // ------------------------------------------------------------------ deeds

    /** Seen by the people, at the games say: a little favour with one party. */
    public static void seen(ServerPlayer p, Party q, int favour) {
        if (!on(p.server.overworld())) return;
        Member m = member(p);
        if (m.crossed) return;
        m.favour(q, favour);
        SenateState.get(p.server.overworld()).setDirty();
    }

    /** He has gone up to the Capitol in triumph: coin, standing, the favour of people and generals, and glory. */
    public static void triumph(ServerPlayer p, int victories) {
        ServerLevel level = p.server.overworld();
        int n = Math.clamp(victories, 1, 6), pay = Pace.reward(40 + 25 * n);
        p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.max(1, pay)));
        io.github.iixtapout.rebuildrome.skill.SkillService.gain(p, 30 + 10 * n);
        double by = 0;
        if (heard(p)) {
            Member m = member(p);
            by = (5 + 2 * n) * speed(p);
            m.standing(by);
            m.favour(Party.POPULARES, 8);
            m.favour(Party.MILITARES, 8);
            SenateState.get(level).setDirty();
        }
        title(p, Component.translatable("rebuildrome.triumph.rome.crowned"), Component.translatable("rebuildrome.triumph.rome.crowned.sub"));
        tell(p, Component.translatable("rebuildrome.triumph.rome.reward", pay, (int) Math.round(by)).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.triumph_rome", p.getGameProfile().getName());
    }

    /** Does his word count in the Curia? */
    public static boolean heard(ServerPlayer p) { return on(p.server.overworld()) && !member(p).crossed; }

    /** What his advice weighs against that of a whole party (which is worth about 1). */
    public static double weight(ServerPlayer p) {
        Member m = member(p);
        return m.emperor ? 100 : 0.8 + m.standing / 50 + 0.2 * m.office;
    }

    /** He has given the senate advice that pleases a party; if it was followed, something comes of it. */
    public static void counsel(ServerPlayer p, Party q, boolean followed) {
        ServerLevel level = p.server.overworld();
        if (!heard(p)) return;
        Member m = member(p);
        for (Party o : Party.values()) m.favour(o, o == q ? 4 : -1);
        m.standing((followed ? 1.5 : 0.75) * speed(p));
        SenateState.get(level).setDirty();
        if (!followed) { tell(p, Component.translatable("rebuildrome.senate.counsel.unheard", party(q)).withStyle(ChatFormatting.YELLOW)); return; }
        Component gift = Component.empty();
        switch (q) {
            case OPTIMATES -> {
                int n = Pace.reward(10 + 5 * m.office);
                p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.max(1, n)));
                gift = Component.translatable("rebuildrome.senate.counsel.optimates", n);
            }
            case POPULARES -> {
                for (ColonyAccess.ColonyInfo c : Integrations.colonies().colonies(level)) if (Integrations.colonies().isMember(level, c.id(), p)) Integrations.colonies().cheer(level, c.id(), 2);
                gift = Component.translatable("rebuildrome.senate.counsel.populares");
            }
            case MILITARES -> {
                p.getInventory().placeItemBackInInventory(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 8 + 4 * m.office));
                gift = Component.translatable("rebuildrome.senate.counsel.militares", 8 + 4 * m.office);
            }
        }
        tell(p, Component.translatable("rebuildrome.senate.counsel.followed", gift).withStyle(ChatFormatting.GREEN));
    }

    /** Called for everything the player does that counts as a deed: see {@link SenateRules#worth}. */
    public static void deed(ServerPlayer p, String deed, double times) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return;
        Member m = member(p);
        SenateRules.Worth w = SenateRules.worth(deed);
        if (w != null && !m.crossed) credit(p, m, w, times);
        io.github.iixtapout.rebuildrome.rome.figures.FigureService.deed(p, deed, times);
        io.github.iixtapout.rebuildrome.rome.affairs.AffairService.deed(p, deed);
        for (Job j : List.copyOf(m.jobs)) if (j.taken && !j.done() && j.kind.deed.equals(deed)) { j.have += times; check(p, m, j); }
        m.promises.removeIf(q -> {
            if (!q.party().wish.equals(deed) && !(q.party() == Party.POPULARES && deed.equals("hunts")) && !(q.party() == Party.MILITARES && (deed.equals("conquests") || deed.equals("triumphs")))) return false;
            m.favour(q.party(), 8);
            tell(p, Component.translatable("rebuildrome.senate.promise_kept", party(q.party())).withStyle(ChatFormatting.GREEN));
            return true;
        });
        SenateState.get(level).setDirty();
    }

    private static void credit(ServerPlayer p, Member m, SenateRules.Worth w, double times) {
        double before = m.standing, by = w.standing() * times * (w.standing() > 0 ? speed(p) : 1);
        m.standing(by);
        for (Party q : Party.values()) if (w.of(q) != 0) m.favour(q, (int) Math.round(w.of(q) * Math.min(1, times)));
        if (Math.floor(before / 5) != Math.floor(m.standing / 5)) p.displayClientMessage(Component.translatable(m.standing > before ? "rebuildrome.senate.standing_up" : "rebuildrome.senate.standing_down",
                (int) Math.round(m.standing)).withStyle(m.standing > before ? ChatFormatting.GOLD : ChatFormatting.RED), true);
    }

    /** War without a word to the senate. */
    public static void onWarDeclared(ServerPlayer p) {
        if (!on(p.server.overworld()) || RRConfig.SENATE_LENIENT.get()) return;
        Member m = member(p);
        if (m.emperor || m.crossed || m.office == 0 && !m.met) return;
        credit(p, m, SenateRules.UNASKED_WAR, 1);
        SenateState.get(p.serverLevel()).setDirty();
        tell(p, Component.translatable("rebuildrome.senate.unasked_war").withStyle(ChatFormatting.RED));
    }

    /** A new city or a new stage of one. */
    public static void onStage(ServerLevel level, int colony, int tier) { onStage(level, colony, tier, level.players()); }

    public static void onStage(ServerLevel level, int colony, int tier, List<? extends ServerPlayer> players) {
        if (!on(level)) return;
        for (ServerPlayer p : players) {
            if (!Integrations.colonies().isMember(level, colony, p)) continue;
            Member m = member(p);
            for (Job j : List.copyOf(m.jobs)) if (j.taken && !j.done() && j.kind == Task.GROW && tier >= j.goal) { j.have = j.goal; check(p, m, j); }
            elect(p, m);
        }
    }

    // ------------------------------------------------------------------ tasks

    private static void check(ServerPlayer p, Member m, Job j) {
        if (!j.done()) {
            p.displayClientMessage(Component.translatable("rebuildrome.senate.task_step", describe(j), (int) j.have, j.goal).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        m.jobs.remove(j);
        m.tasks++;
        double by = j.standing * speed(p);
        m.standing(by);
        m.favour(j.party, 4);
        int pay = Pace.reward(j.pay);
        p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.max(1, pay)));
        tell(p, Component.translatable("rebuildrome.senate.task_done", describe(j), pay, (int) Math.round(by)).withStyle(ChatFormatting.GOLD));
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.5f, 1.1f);
        DiplomacyState.get(p.serverLevel()).addChronicle(DiplomacyService.day(p.serverLevel()), "rebuildrome.chronicle.senate_task", p.getGameProfile().getName());
        SenateState.get(p.serverLevel()).setDirty();
        elect(p, m);
    }

    /** {@code rebuildrome.senate.task.camps} with its numbers. */
    public static MutableComponent describe(Job j) {
        String key = "rebuildrome.senate.task." + j.kind.name().toLowerCase(java.util.Locale.ROOT);
        return j.kind == Task.GOODS ? Component.translatable(key, j.goal, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(j.item))).getHoverName())
                : j.kind == Task.GROW ? Component.translatable(key, Component.translatable(io.github.iixtapout.rebuildrome.empire.CityTierRegistry.INSTANCE.byOrder(j.goal).map(t -> t.translationKey()).orElse("?")))
                : j.goal > 1 ? Component.translatable(key + ".many", j.goal) : Component.translatable(key);
    }

    public static void offers(ServerLevel level, ServerPlayer p, Member m, long day) { offers(level, p, m, day, new Random(level.getSeed() ^ day * 131 ^ m.id.getLeastSignificantBits())); }

    /** Offers fitting the player's city; the first one is always to have a city at all. */
    static void offers(ServerLevel level, ServerPlayer p, Member m, long day, Random rnd) {
        int tier = tier(p);
        m.jobs.removeIf(j -> !j.taken);
        m.offers = day;
        if (tier < 0) {
            if (m.jobs.stream().noneMatch(j -> j.kind == Task.FOUND)) {
                Job j = new Job(++m.lastJob, Task.FOUND, "", 1, Task.FOUND.standing, Task.FOUND.pay, Party.POPULARES, -1);
                j.taken = m.met;
                m.jobs.add(j);
            }
            return;
        }
        List<Task> can = new ArrayList<>();
        for (Task t : Task.values()) if (t != Task.FOUND && tier >= t.from && m.jobs.stream().noneMatch(j -> j.kind == t) && (t != Task.GROW || tier < 5)) can.add(t);
        while (m.jobs.stream().filter(j -> !j.taken).count() < SenateRules.OFFERS && !can.isEmpty()) {
            Task t = can.remove(rnd.nextInt(can.size()));
            String item = "";
            int goal = SenateRules.goal(t, tier);
            if (t == Task.GOODS) {
                var g = SenateRules.GOODS.get(rnd.nextInt(SenateRules.GOODS.size()));
                item = g.item();
                goal = SenateRules.amount(g, tier);
            } else if (t == Task.GROW) goal = tier + 1;
            Party by = switch (t) { case CAMPS, CONQUESTS, TRIUMPHS -> Party.MILITARES; case MONUMENTS, ALLIANCES, TOMBS, TRADES -> Party.OPTIMATES; default -> Party.POPULARES; };
            m.jobs.add(new Job(++m.lastJob, t, item, goal, t.standing, SenateRules.pay(t, tier), by, t == Task.GROW ? -1 : day + SenateRules.TASK_DAYS));
        }
        SenateState.get(level).setDirty();
    }

    /** Hands over goods: from the pack, and from the storehouses of the player's cities. */
    private static void give(ServerPlayer p, Member m, Job j) {
        ServerLevel level = p.server.overworld();
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(j.item));
        int need = j.goal - (int) j.have, got = take(p, item, need);
        for (ColonyAccess.ColonyInfo c : Integrations.colonies().colonies(level))
            if (got < need && Integrations.colonies().isMember(level, c.id(), p)) got += Integrations.colonies().takeFromStorage(level, c.id(), item, need - got);
        if (got == 0) { say(p, "nothing_to_give"); return; }
        j.have += got;
        check(p, m, j);
    }

    private static int stock(ServerPlayer p, Item item) {
        ServerLevel level = p.server.overworld();
        int n = p.getInventory().countItem(item);
        for (ColonyAccess.ColonyInfo c : Integrations.colonies().colonies(level)) if (Integrations.colonies().isMember(level, c.id(), p)) n += Integrations.colonies().countInStorage(level, c.id(), item);
        return n;
    }

    private static int take(ServerPlayer p, Item item, int count) {
        int left = count;
        for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.is(item)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        return count - left;
    }

    private static boolean pay(ServerPlayer p, int denarii) {
        if (p.getAbilities().instabuild) return true;
        if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < denarii) { p.displayClientMessage(Component.translatable("rebuildrome.diplomacy.no_money", denarii).withStyle(ChatFormatting.RED), true); return false; }
        take(p, RRRegistries.DENARIUS.get(), denarii);
        return true;
    }

    // ------------------------------------------------------------------ offices

    /** What is missing before one can stand for the next office: "" or tier, standing, wait, open, war, top. */
    static String missing(ServerPlayer p, Member m) {
        Office next = SenateRules.next(m.office);
        if (next == null) return "top";
        if (m.crossed) return "war";
        if (tier(p) < next.tier) return "tier";
        if (m.standing < next.standing) return "standing";
        if (m.ballot != null) return "open";
        return DiplomacyService.day(p.serverLevel()) < m.nextVote ? "wait" : "";
    }

    /** Without elections an office comes as soon as its conditions are met. */
    private static void elect(ServerPlayer p, Member m) {
        if (RRConfig.SENATE_ELECTIONS.get()) return;
        while (SenateRules.next(m.office) != null && tier(p) >= SenateRules.next(m.office).tier && m.standing >= SenateRules.next(m.office).standing && !m.crossed) raise(p, m, m.office + 1);
    }

    private static void raise(ServerPlayer p, Member m, int office) {
        m.office = office;
        SenateState.get(p.serverLevel()).setDirty();
        p.refreshDisplayName();
        p.refreshTabListName();
        String key = "rebuildrome.office." + Office.of(office).key;
        tell(p, Component.translatable("rebuildrome.senate.elected", Component.translatable(key), Component.translatable("rebuildrome.senate.power." + Office.of(office).name().toLowerCase(java.util.Locale.ROOT))).withStyle(ChatFormatting.GOLD));
        title(p, Component.translatable(key), Component.translatable("rebuildrome.senate.elected.sub"));
        DiplomacyState.get(p.serverLevel()).addChronicle(DiplomacyService.day(p.serverLevel()), "rebuildrome.chronicle.office", p.getGameProfile().getName(), "#" + key);
    }

    static void title(ServerPlayer p, Component big, Component small) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(small));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(big.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.7f, 1.3f);
    }

    // ------------------------------------------------------------------ votes

    static double[] shares(Member m, Ballot b) {
        double[] out = new double[3];
        Office next = SenateRules.next(m.office);
        for (Party q : Party.values())
            out[q.ordinal()] = m.emperor ? 0.97 : SenateRules.share(m.favour(q), m.standing, b.motion == null ? SenateRules.attitude(next == null ? Office.CONSUL : next, q) : b.motion.attitude(q), b.won(q));
        return out;
    }

    private static int count(ServerPlayer p, Member m) {
        return Math.clamp(SenateRules.votes(shares(m, m.ballot), m.emperor ? 0 : m.ballot.luck) + io.github.iixtapout.rebuildrome.rome.life.RomeDays.bonus(p) + (m.emperor ? 0 : people(p, m)), 0, SenateRules.SEATS);
    }

    /** Friends and enemies of the player, and a rival who stands against him. */
    private static int people(ServerPlayer p, Member m) {
        return io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.votes(p) + (int) Math.round(io.github.iixtapout.rebuildrome.rome.places.Boons.value(p, "votes")) + io.github.iixtapout.rebuildrome.rome.figures.FigureService.votes(p) - (m.ballot.motion == null ? io.github.iixtapout.rebuildrome.rome.figures.FigureService.against(p, m) : 0);
    }

    /** Votes that can be expected at the moment, without the luck of the day. */
    public static int expected(ServerPlayer p) {
        Member m = member(p);
        return m.ballot == null ? 0 : Math.clamp(SenateRules.votes(shares(m, m.ballot), 0) + people(p, m), 0, SenateRules.SEATS);
    }

    private static Component matter(Member m) {
        return m.ballot.motion == null ? Component.translatable("rebuildrome.senate.election", Component.translatable("rebuildrome.office." + Office.of(m.office + 1).key)) : motion(m.ballot);
    }

    /** The vote is taken. */
    private static void vote(ServerPlayer p, Member m, int votes) {
        Ballot b = m.ballot;
        long day = DiplomacyService.day(p.serverLevel());
        boolean yes = SenateRules.carried(votes);
        Component what = matter(m);
        m.ballot = null;
        m.nextVote = day + Math.max(1, (b.motion == null ? 2 : b.motion.pause) - room(p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.TURRIS));
        for (Party q : Party.values()) if (b.promised[q.ordinal()]) m.promises.add(new SenateState.Promise(q, day + SenateRules.PROMISE_DAYS));
        tell(p, Component.translatable(yes ? "rebuildrome.senate.carried" : "rebuildrome.senate.rejected", what, votes, SenateRules.SEATS - votes).withStyle(yes ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (yes) {
            m.won++;
            if (b.motion == null) raise(p, m, m.office + 1);
            else carry(p, m, b);
        } else {
            m.lost++;
            if (!RRConfig.SENATE_LENIENT.get()) m.standing(-2);
            p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
        io.github.iixtapout.rebuildrome.rome.figures.FigureService.decided(p, b.motion == null, yes);
        SenateState.get(p.serverLevel()).setDirty();
    }

    static MutableComponent motion(Ballot b) {
        String key = "rebuildrome.senate.motion." + b.motion.name().toLowerCase(java.util.Locale.ROOT);
        return b.motion.aimed() ? Component.translatable(key, b.targetName) : Component.translatable(key);
    }

    /** What the senate has decided is done. */
    private static void carry(ServerPlayer p, Member m, Ballot b) {
        ServerLevel level = p.serverLevel();
        switch (b.motion) {
            case SUBSIDY -> {
                int n = (int) Math.round(Pace.reward(SenateRules.subsidy(m.office)) * (1 + 0.15 * room(p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.OFFICINA)));
                p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.max(1, n)));
                tell(p, Component.translatable("rebuildrome.senate.subsidy", n).withStyle(ChatFormatting.GOLD));
            }
            case GAMES -> {
                m.favour(Party.POPULARES, 12);
                m.standing(3 * speed(p));
                for (ColonyAccess.ColonyInfo c : Integrations.colonies().colonies(level)) if (Integrations.colonies().isMember(level, c.id(), p)) Integrations.colonies().cheer(level, c.id(), 3);
                tell(p, Component.translatable("rebuildrome.senate.games").withStyle(ChatFormatting.GOLD));
                io.github.iixtapout.rebuildrome.rome.life.RomeDays.sponsor(p);
            }
            case LEGION -> lend(p, m, SenateRules.legion(m.office));
            case WAR, PEACE, ALLIANCE -> SettlementManager.get(level).get(b.target).ifPresent(s -> settle(p, m, s, b.motion));
            case FATHER -> {
                m.father = true;
                m.office = Office.EMPEROR.ordinal();
                p.refreshDisplayName();
                p.refreshTabListName();
                title(p, Component.translatable("rebuildrome.office.pater_patriae"), Component.translatable("rebuildrome.senate.father.sub"));
                tell(p, Component.translatable("rebuildrome.senate.father").withStyle(ChatFormatting.GOLD));
                DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.father", p.getGameProfile().getName());
            }
        }
    }

    /** War, peace or alliance of the whole of Rome with a realm, its towns included. */
    private static void settle(ServerPlayer p, Member m, SettlementState s, Motion what) {
        ServerLevel level = p.serverLevel();
        var own = DiplomacyService.playerFaction(p);
        if (own.isEmpty() || s.factionId() == null) return;
        var ds = DiplomacyState.get(level);
        List<String> ours = new ArrayList<>(List.of(own.get()));
        faction(level).filter(f -> !f.equals(own.get())).ifPresent(ours::add);
        for (String f : ours) {
            Relation r = ds.relation(f, s.factionId());
            DiplomacyService.set(level, f, s.factionId(), switch (what) {
                case WAR -> r.withFlags(true, false, false).withReputation(Math.min(r.reputation(), -40));
                case PEACE -> r.withFlags(false, false, false).withReputation(Math.max(r.reputation(), 0));
                default -> r.withFlags(false, true, true).withReputation(Math.max(r.reputation(), 60));
            });
        }
        if (s.capital()) CapitalService.follow(level, own.get(), s, what == Motion.WAR ? DiplomacyRules.Action.DECLARE_WAR : what == Motion.PEACE ? DiplomacyRules.Action.OFFER_PEACE : DiplomacyRules.Action.ALLIANCE);
        long day = DiplomacyService.day(level);
        String me = p.getGameProfile().getName();
        ds.addChronicle(day, what == Motion.WAR ? "rebuildrome.chronicle.player_war" : what == Motion.PEACE ? "rebuildrome.chronicle.player_peace" : "rebuildrome.chronicle.player_alliance", me, s.name());
        tell(p, Component.translatable("rebuildrome.senate.settled." + what.name().toLowerCase(java.util.Locale.ROOT), s.name()).withStyle(ChatFormatting.GOLD));
        if (what == Motion.WAR && m.loan == null) lend(p, m, SenateRules.legion(m.office));
        if (what == Motion.ALLIANCE) io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "alliances");
    }

    // ------------------------------------------------------------------ men of Rome

    /** Legionaries of Rome follow the player for some days; what he loses of them he answers for. */
    public static int lend(ServerPlayer p, Member m, int men) {
        ServerLevel level = p.serverLevel();
        var culture = RecruitmentService.playerCulture();
        if (culture.isEmpty()) return 0;
        List<CultureDefinition.UnitRole> roles = culture.get().unitRoles().stream().filter(r -> List.of("hastati", "principes", "triarii", "legionarius").contains(r.id())).toList();
        if (roles.isEmpty()) roles = culture.get().unitRoles().stream().filter(r -> !r.mounted() && !r.elite()).toList();
        Loan loan = new Loan();
        loan.until = DiplomacyService.day(level) + SenateRules.LOAN_DAYS;
        for (int i = 0; i < men; i++) {
            BlockPos at = io.github.iixtapout.rebuildrome.military.Duty.surface(level, p.getBlockX() + i % 5 * 2 - 4, p.getBlockZ() + 3 + i / 5 * 2);
            Mob mob = RecruitmentService.lend(p, roles.get(i * roles.size() / men), at).orElse(null);
            if (mob == null) break;
            mob.getPersistentData().putUUID(LOAN, p.getUUID());
            loan.men.add(mob.getUUID());
        }
        loan.of = loan.men.size();
        if (loan.of == 0) return 0;
        m.loan = loan;
        SenateState.get(level).setDirty();
        tell(p, Component.translatable("rebuildrome.senate.legion", loan.of, SenateRules.LOAN_DAYS).withStyle(ChatFormatting.GOLD));
        return loan.of;
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !mob.getPersistentData().hasUUID(LOAN)) return;
        Member m = SenateState.get(level).of(mob.getPersistentData().getUUID(LOAN));
        if (m.loan == null || !m.loan.men.remove(mob.getUUID())) return;
        m.loan.dead++;
        SenateState.get(level).setDirty();
    }

    /** A soldier whose time is over goes home as soon as he is seen. */
    static void homewards(ServerLevel level) {
        for (Member m : SenateState.get(level).all()) {
            if (m.loan == null) continue;
            boolean over = DiplomacyService.day(level) >= m.loan.until || m.loan.men.isEmpty();
            if (!over) continue;
            for (UUID id : List.copyOf(m.loan.men)) if (level.getEntity(id) instanceof Mob mob) {
                mob.stopRiding();
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, mob.getX(), mob.getY() + 1, mob.getZ(), 6, 0.3, 0.6, 0.3, 0.02);
                mob.discard();
                m.loan.men.remove(id);
            }
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(m.id);
            if (p == null || !m.loan.men.isEmpty() && DiplomacyService.day(level) < m.loan.until + 3) continue;      // the rest is somewhere nobody is
            double by = RRConfig.SENATE_LENIENT.get() ? 0 : SenateRules.losses(m.loan.dead, m.loan.of);
            m.standing(-by);
            tell(p, Component.translatable("rebuildrome.senate.legion_home", m.loan.of - m.loan.dead, m.loan.of, (int) Math.round(by)).withStyle(by > 3 ? ChatFormatting.RED : ChatFormatting.GOLD));
            m.loan = null;
            SenateState.get(level).setDirty();
        }
    }

    // ------------------------------------------------------------------ the days

    public static void onNewDay(ServerLevel level, long day) {
        io.github.iixtapout.rebuildrome.rome.figures.FigureService.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.rome.affairs.AffairService.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.rome.civil.CivilService.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.rome.trade.TradeService.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.rome.experts.ExpertService.onNewDay(level, day);
        io.github.iixtapout.rebuildrome.rome.ludus.LudusService.onNewDay(level, day);
        if (!on(level)) return;
        SenateState st = SenateState.get(level);
        for (Member m : st.all()) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(m.id);
            if (p == null) continue;                                             // time stands still for who is not there
            for (Job j : List.copyOf(m.jobs)) if (j.taken && j.until >= 0 && day > j.until) {
                m.jobs.remove(j);
                if (!RRConfig.SENATE_LENIENT.get()) m.standing(-SenateRules.FAILED);
                tell(p, Component.translatable("rebuildrome.senate.task_late", describe(j)).withStyle(ChatFormatting.RED));
            }
            for (var q : List.copyOf(m.promises)) if (day > q.until()) {
                m.promises.remove(q);
                if (RRConfig.SENATE_LENIENT.get()) continue;
                m.standing(-SenateRules.BROKEN_STANDING);
                m.favour(q.party(), -SenateRules.BROKEN_FAVOUR);
                tell(p, Component.translatable("rebuildrome.senate.promise_broken", party(q.party())).withStyle(ChatFormatting.RED));
            }
            if (m.met && !m.crossed && day - m.offers >= SenateRules.NEW_OFFERS - room(p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.TURRIS) && m.jobs.stream().filter(j -> j.taken).count() < SenateRules.OPEN) {
                offers(level, p, m, day);
                p.sendSystemMessage(Component.translatable("rebuildrome.senate.letter").withStyle(ChatFormatting.GOLD).append(" ").append(button()));
            }
        }
        st.setDirty();
    }

    static MutableComponent button() {
        return Component.translatable("rebuildrome.senate.open").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/senat"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("rebuildrome.senate.open.hint"))));
    }

    /** Every five seconds: lent men go home, a city that has been founded is seen, friends of Rome are friends. */
    public static void watch(ServerLevel level) { watch(level, level.players()); }

    public static void watch(ServerLevel level, List<? extends ServerPlayer> players) {
        if (!on(level)) return;
        homewards(level);
        for (ServerPlayer p : players) {
            if (!SenateState.get(level).knows(p.getUUID())) continue;
            Member m = member(p);
            befriend(p);
            if (tier(p) >= 0) for (Job j : List.copyOf(m.jobs)) if (j.kind == Task.FOUND) { j.taken = true; j.have = 1; check(p, m, j); }
        }
    }

    // ------------------------------------------------------------------ the menu

    /** Opens (or refreshes) it. */
    public static boolean open(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) { p.displayClientMessage(Component.translatable("rebuildrome.senate.none").withStyle(ChatFormatting.RED), true); return false; }
        Member m = member(p);
        if (inRome(p) && !m.met) RomeWelcome.first(p, m);
        if (m.met && m.jobs.isEmpty() && m.offers < 0) offers(level, p, m, DiplomacyService.day(level), new Random(level.getSeed() ^ m.id.getLeastSignificantBits()));
        befriend(p);
        PacketDistributor.sendToPlayer(p, new SenateNetwork.Senate(tag(p, m)));
        return true;
    }

    public static CompoundTag tag(ServerPlayer p, Member m) {
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        Capital rome = CapitalService.rome(level);
        CompoundTag t = new CompoundTag();
        t.putBoolean("here", inRome(p));
        t.putBoolean("present", present(p));
        t.putBoolean("met", m.met);
        t.putString("consul", rome.ruler);
        t.putBoolean("standsYet", rome.phase == Phase.STANDING);
        t.putInt("far", (int) Math.hypot(p.getX() - rome.site.getX(), p.getZ() - rome.site.getZ()));
        t.putString("dir", DiplomacyService.compass(rome.site.getX() - p.getBlockX(), rome.site.getZ() - p.getBlockZ()));
        t.putDouble("standing", m.standing);
        t.putInt("office", m.office);
        t.putInt("tier", tier(p));
        t.putIntArray("favour", m.favour);
        t.putInt("tasks", m.tasks);
        t.putBoolean("crossed", m.crossed);
        t.putBoolean("emperor", m.emperor);
        t.putBoolean("father", m.father);
        t.putLong("day", day);
        t.putLong("nextVote", m.nextVote);
        t.putString("missing", missing(p, m));
        t.putBoolean("elections", RRConfig.SENATE_ELECTIONS.get());
        t.putBoolean("motions", RRConfig.SENATE_MOTIONS.get());
        t.putBoolean("rubicon", RRConfig.SENATE_RUBICON.get());
        t.putBoolean("civil", io.github.iixtapout.rebuildrome.rome.civil.CivilService.on(p.server.overworld()));
        t.putInt("mercy", Pace.price(io.github.iixtapout.rebuildrome.rome.civil.CivilService.mercy(p, Rubicon.MERCY)));
        t.putBoolean("domus", RRConfig.DOMUS.get());
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        ListTag jobs = new ListTag();
        for (Job j : m.jobs) {
            CompoundTag c = j.save();
            if (j.kind == Task.GOODS) c.putInt("stock", stock(p, BuiltInRegistries.ITEM.get(ResourceLocation.parse(j.item))));
            c.putInt("pay", Pace.reward(j.pay));
            c.putString("text", Component.Serializer.toJson(describe(j), level.registryAccess()));
            jobs.add(c);
        }
        t.put("jobs", jobs);
        ListTag pr = new ListTag();
        for (var q : m.promises) {
            CompoundTag c = new CompoundTag();
            c.putString("party", q.party().name());
            c.putInt("days", (int) (q.until() - day));
            pr.add(c);
        }
        t.put("promises", pr);
        if (m.loan != null) {
            t.putInt("loan", m.loan.men.size());
            t.putInt("loanDays", (int) (m.loan.until - day));
        }
        if (m.ballot != null) {
            CompoundTag b = m.ballot.save();
            double[] s = shares(m, m.ballot);
            ListTag l = new ListTag();
            for (Party q : Party.values()) {
                CompoundTag c = new CompoundTag();
                c.putInt("yes", (int) Math.round(q.seats * s[q.ordinal()]));
                l.add(c);
            }
            b.put("parties", l);
            b.putIntArray("prices", new int[]{price(p, m, Party.OPTIMATES), price(p, m, Party.POPULARES), price(p, m, Party.MILITARES)});
            b.putInt("sum", expected(p));
            b.putInt("friends", io.github.iixtapout.rebuildrome.rome.figures.FigureService.votes(p));
            b.putInt("against", m.ballot.motion == null ? io.github.iixtapout.rebuildrome.rome.figures.FigureService.against(p, m) : 0);
            var foe = io.github.iixtapout.rebuildrome.rome.figures.FigureService.guest(p).rival;
            b.putString("rival", foe == null ? "" : foe.key(""));
            b.remove("luck");
            t.put("ballot", b);
        }
        ListTag realms = new ListTag();                                             // whom one can bring a motion about
        if (m.office >= Office.CONSUL.ordinal()) for (SettlementState s : SettlementManager.get(level).all()) {
            if (s.factionId() == null || !s.capital() && s.tier() < 2 || isRome(s)) continue;
            var own = DiplomacyService.playerFaction(p);
            if (own.isEmpty() || own.get().equals(s.factionId())) continue;
            Relation r = DiplomacyState.get(level).relation(own.get(), s.factionId());
            CompoundTag c = new CompoundTag();
            c.putUUID("id", s.id());
            c.putString("name", s.name());
            c.putString("culture", s.culture());
            c.putBoolean("capital", s.capital());
            c.putString("status", r.status().name());
            c.putInt("dist", (int) Math.hypot(s.center().getX() - p.getX(), s.center().getZ() - p.getZ()));
            realms.add(c);
        }
        t.put("realms", realms);
        return t;
    }

    /** The town of a capital that is Rome itself. */
    public static boolean isRome(SettlementState s) { return s.capital() && s.culture().equals("roman"); }

    /**
     * {@code take|drop|give <id>}, {@code stand}, {@code motion <name> [target]}, {@code gift <party>}, {@code promise <party>}, {@code vote}, {@code withdraw}, {@code rubicon}
     */
    public static void act(ServerPlayer p, String command) {
        ServerLevel level = p.serverLevel();
        if (!on(level) || level != p.server.overworld()) return;
        Member m = member(p);
        String[] a = command.split(" ");
        long day = DiplomacyService.day(level);
        try {
            switch (a[0]) {
                case "take" -> job(m, a[1]).filter(j -> !j.taken).ifPresent(j -> {
                    if (m.jobs.stream().filter(x -> x.taken).count() >= SenateRules.OPEN) { say(p, "enough_tasks"); return; }
                    j.taken = true;
                    if (j.until >= 0) j.until = day + SenateRules.TASK_DAYS;
                    if (j.kind == Task.GROW && tier(p) >= j.goal) { j.have = j.goal; check(p, m, j); }
                });
                case "drop" -> job(m, a[1]).filter(j -> j.taken && j.kind != Task.FOUND).ifPresent(j -> {
                    m.jobs.remove(j);
                    if (!RRConfig.SENATE_LENIENT.get()) m.standing(-1);
                });
                case "give" -> job(m, a[1]).filter(j -> j.taken && j.kind == Task.GOODS).ifPresent(j -> give(p, m, j));
                case "stand" -> {
                    if (!present(p)) { say(p, "come_to_rome"); break; }
                    if (!missing(p, m).isEmpty() || !RRConfig.SENATE_ELECTIONS.get()) break;
                    bring(p, m, new Ballot(null), day);
                }
                case "motion" -> {
                    if (!present(p)) { say(p, "come_to_rome"); break; }
                    Motion mo = Motion.valueOf(a[1]);
                    if (m.ballot != null || m.crossed || day < m.nextVote || m.office < mo.from.ordinal() || mo == Motion.LEGION && m.loan != null || mo == Motion.FATHER && (m.father || m.standing < 90)) break;
                    Ballot b = new Ballot(mo);
                    if (mo.aimed()) {
                        SettlementState s = SettlementManager.get(level).get(UUID.fromString(a[2])).orElse(null);
                        if (s == null || isRome(s)) break;
                        b.target = s.id();
                        b.targetName = s.name();
                    }
                    if (!RRConfig.SENATE_MOTIONS.get()) {                             // without votes the word of the office is enough
                        m.nextVote = day + mo.pause;
                        carry(p, m, b);
                    } else bring(p, m, b, day);
                }
                case "gift" -> {
                    Party q = Party.valueOf(a[1]);
                    if (m.ballot == null || m.ballot.gifts[q.ordinal()] >= SenateRules.GIFTS || !present(p)) break;
                    if (pay(p, price(p, m, q))) m.ballot.gifts[q.ordinal()]++;
                }
                case "promise" -> {
                    Party q = Party.valueOf(a[1]);
                    if (m.ballot != null && present(p) && !m.ballot.promised[q.ordinal()] && m.promises.stream().noneMatch(x -> x.party() == q)) m.ballot.promised[q.ordinal()] = true;
                }
                case "vote" -> {
                    if (m.ballot == null) break;
                    if (!present(p)) { say(p, "come_to_rome"); break; }
                    if (day < m.ballot.day) break;
                    Ballot b = m.ballot;
                    int votes = count(p, m);
                    if (io.github.iixtapout.rebuildrome.rome.life.RomeDays.divide(p, votes / (double) SenateRules.SEATS, matter(m), n -> { if (m.ballot == b && !p.hasDisconnected()) vote(p, m, n); })) {
                        p.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(0));      // he shall see it
                        return;
                    }
                    vote(p, m, votes);
                }
                case "withdraw" -> { m.ballot = null; m.nextVote = day + 1; }
                case "rubicon" -> Rubicon.cross(p, m);
                default -> { return; }
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            RebuildRome.LOGGER.warn("[Senate] {}: {}", command, e.toString());
            return;
        }
        SenateState.get(level).setDirty();
        PacketDistributor.sendToPlayer(p, new SenateNetwork.Senate(tag(p, m)));
    }

    private static void bring(ServerPlayer p, Member m, Ballot b, long day) {
        b.luck = Math.min(1, p.getRandom().nextDouble() * 2 - 1 + 0.3 * room(p, io.github.iixtapout.rebuildrome.domus.DomusRules.Piece.SACRARIUM));
        b.day = day + (b.motion == null && !m.emperor ? RRConfig.SENATE_WAIT.get() : 0);
        m.ballot = b;
    }

    private static Optional<Job> job(Member m, String id) { return m.jobs.stream().filter(j -> j.id == Integer.parseInt(id)).findFirst(); }

    static Component party(Party q) { return Component.translatable("rebuildrome.senate.party." + q.name().toLowerCase(java.util.Locale.ROOT)); }

    private static void say(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable("rebuildrome.senate." + key).withStyle(ChatFormatting.RED), true); }

    static void tell(ServerPlayer p, Component c) { p.sendSystemMessage(c); }
}
