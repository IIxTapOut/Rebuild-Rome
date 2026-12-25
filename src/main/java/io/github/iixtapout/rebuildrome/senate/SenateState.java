package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.senate.SenateRules.Motion;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Task;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the senate knows of every player: his standing, his office, the tasks he has taken, what he has promised. */
public final class SenateState extends SavedData {
    private static final String NAME = "rebuildrome_senate";

    /** A task, on offer or taken. */
    public static final class Job {
        public final int id;
        public final Task kind;
        /** Goods to be brought; empty for deeds. */
        public final String item;
        public final int goal, standing, pay;
        public final Party party;
        public double have;
        public boolean taken;
        /** Last day; −1 = there is time. */
        public long until;

        public Job(int id, Task kind, String item, int goal, int standing, int pay, Party party, long until) {
            this.id = id;
            this.kind = kind;
            this.item = item;
            this.goal = goal;
            this.standing = standing;
            this.pay = pay;
            this.party = party;
            this.until = until;
        }

        public boolean done() { return have >= goal - 1e-6; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("kind", kind.name());
            t.putString("item", item);
            t.putInt("goal", goal);
            t.putInt("standing", standing);
            t.putInt("pay", pay);
            t.putString("party", party.name());
            t.putDouble("have", have);
            t.putBoolean("taken", taken);
            t.putLong("until", until);
            return t;
        }

        static Job load(CompoundTag t) {
            Job j = new Job(t.getInt("id"), Task.valueOf(t.getString("kind")), t.getString("item"), t.getInt("goal"), t.getInt("standing"), t.getInt("pay"), Party.valueOf(t.getString("party")), t.getLong("until"));
            j.have = t.getDouble("have");
            j.taken = t.getBoolean("taken");
            return j;
        }
    }

    /** What the senate is about to vote on: an election ({@link #motion} null) or a motion. */
    public static final class Ballot {
        public final Motion motion;
        public UUID target;
        public String targetName = "";
        public final int[] gifts = new int[3];
        public final boolean[] promised = new boolean[3];
        /** −1 to 1, drawn when the matter is brought up: nobody can try again until it fits. */
        public double luck;
        /** Day from which on the vote can be taken. */
        public long day;

        public Ballot(Motion motion) { this.motion = motion; }

        public double won(Party p) { return gifts[p.ordinal()] * SenateRules.GIFT + (promised[p.ordinal()] ? SenateRules.PROMISE : 0); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("motion", motion == null ? "" : motion.name());
            if (target != null) t.putUUID("target", target);
            t.putString("name", targetName);
            t.putIntArray("gifts", gifts);
            for (int i = 0; i < 3; i++) t.putBoolean("promised" + i, promised[i]);
            t.putDouble("luck", luck);
            t.putLong("day", day);
            return t;
        }

        static Ballot load(CompoundTag t) {
            String m = t.getString("motion");
            Ballot b = new Ballot(m.isEmpty() ? null : Motion.valueOf(m));
            if (t.hasUUID("target")) b.target = t.getUUID("target");
            b.targetName = t.getString("name");
            int[] g = t.getIntArray("gifts");
            for (int i = 0; i < 3; i++) { b.gifts[i] = i < g.length ? g[i] : 0; b.promised[i] = t.getBoolean("promised" + i); }
            b.luck = t.getDouble("luck");
            b.day = t.getLong("day");
            return b;
        }
    }

    /** Given before a vote: the party waits for the deed it cares for until that day. */
    public record Promise(Party party, long until) {}

    /** Men the senate has lent. */
    public static final class Loan {
        public final List<UUID> men = new ArrayList<>();
        public int of, dead;
        public long until;
    }

    public static final class Member {
        public final UUID id;
        public double standing = 12;
        /** {@link SenateRules.Office}. */
        public int office;
        public final int[] favour = new int[3];
        public final List<Job> jobs = new ArrayList<>();
        public final List<Promise> promises = new ArrayList<>();
        public Ballot ballot;
        public Loan loan;
        /** Day the last offers came, day from which on the next election or motion is possible. */
        public long offers = -99, nextVote = -99;
        public int lastJob, tasks, won, lost;
        /** Has been before the consuls; has got what a founder gets; is at war with Rome; rules Rome; is called father of the fatherland. */
        public boolean met, equipped, crossed, emperor, father;

        Member(UUID id) { this.id = id; }

        public int favour(Party p) { return favour[p.ordinal()]; }

        public void favour(Party p, int by) { favour[p.ordinal()] = SenateRules.favour(favour[p.ordinal()] + by); }

        public void standing(double by) { standing = SenateRules.standing(standing + by); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putDouble("standing", standing);
            t.putInt("office", office);
            t.putIntArray("favour", favour);
            ListTag l = new ListTag();
            jobs.forEach(j -> l.add(j.save()));
            t.put("jobs", l);
            ListTag p = new ListTag();
            for (Promise q : promises) {
                CompoundTag c = new CompoundTag();
                c.putString("party", q.party.name());
                c.putLong("until", q.until);
                p.add(c);
            }
            t.put("promises", p);
            if (ballot != null) t.put("ballot", ballot.save());
            if (loan != null) {
                CompoundTag c = new CompoundTag();
                c.putInt("of", loan.of);
                c.putInt("dead", loan.dead);
                c.putLong("until", loan.until);
                ListTag men = new ListTag();
                loan.men.forEach(m -> men.add(net.minecraft.nbt.NbtUtils.createUUID(m)));
                c.put("men", men);
                t.put("loan", c);
            }
            t.putLong("offers", offers);
            t.putLong("nextVote", nextVote);
            t.putInt("lastJob", lastJob);
            t.putInt("tasks", tasks);
            t.putInt("won", won);
            t.putInt("lost", lost);
            t.putBoolean("met", met);
            t.putBoolean("equipped", equipped);
            t.putBoolean("crossed", crossed);
            t.putBoolean("emperor", emperor);
            t.putBoolean("father", father);
            return t;
        }

        static Member load(CompoundTag t) {
            Member m = new Member(t.getUUID("id"));
            m.standing = t.getDouble("standing");
            m.office = t.getInt("office");
            int[] f = t.getIntArray("favour");
            for (int i = 0; i < 3 && i < f.length; i++) m.favour[i] = f[i];
            for (Tag e : t.getList("jobs", Tag.TAG_COMPOUND)) m.jobs.add(Job.load((CompoundTag) e));
            for (Tag e : t.getList("promises", Tag.TAG_COMPOUND)) m.promises.add(new Promise(Party.valueOf(((CompoundTag) e).getString("party")), ((CompoundTag) e).getLong("until")));
            if (t.contains("ballot")) m.ballot = Ballot.load(t.getCompound("ballot"));
            if (t.contains("loan")) {
                CompoundTag c = t.getCompound("loan");
                m.loan = new Loan();
                m.loan.of = c.getInt("of");
                m.loan.dead = c.getInt("dead");
                m.loan.until = c.getLong("until");
                for (Tag e : c.getList("men", Tag.TAG_INT_ARRAY)) m.loan.men.add(net.minecraft.nbt.NbtUtils.loadUUID(e));
            }
            m.offers = t.getLong("offers");
            m.nextVote = t.getLong("nextVote");
            m.lastJob = t.getInt("lastJob");
            m.tasks = t.getInt("tasks");
            m.won = t.getInt("won");
            m.lost = t.getInt("lost");
            m.met = t.getBoolean("met");
            m.equipped = t.getBoolean("equipped");
            m.crossed = t.getBoolean("crossed");
            m.emperor = t.getBoolean("emperor");
            m.father = t.getBoolean("father");
            return m;
        }
    }

    private final Map<UUID, Member> members = new LinkedHashMap<>();

    public static SenateState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(SenateState::new, SenateState::load, null), NAME);
    }

    public Member of(UUID player) {
        Member m = members.get(player);
        if (m == null) {
            m = new Member(player);
            members.put(player, m);
            setDirty();
        }
        return m;
    }

    public boolean knows(UUID player) { return members.containsKey(player); }

    public void forget(UUID player) { if (members.remove(player) != null) setDirty(); }

    public Collection<Member> all() { return List.copyOf(members.values()); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        members.values().forEach(m -> l.add(m.save()));
        tag.put("members", l);
        return tag;
    }

    public static SenateState load(CompoundTag tag, HolderLookup.Provider registries) {
        SenateState s = new SenateState();
        for (Tag e : tag.getList("members", Tag.TAG_COMPOUND)) {
            Member m = Member.load((CompoundTag) e);
            s.members.put(m.id, m);
        }
        return s;
    }
}
