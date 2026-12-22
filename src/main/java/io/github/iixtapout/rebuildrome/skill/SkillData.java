package io.github.iixtapout.rebuildrome.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Glory, learnt ranks and deeds of a player (saved with him, kept through death).
 *
 * @param deeds how often he did what {@link Deeds} counts (also the practice with each kind of weapon)
 * @param slots active skills on the keys 1–4 ("" = empty)
 */
public record SkillData(double glory, Map<String, Integer> ranks, Map<String, Double> deeds, List<String> slots) {
    public static final int SLOTS = 4;
    public static final SkillData NONE = new SkillData(0, Map.of(), Map.of(), List.of());
    public static final Codec<SkillData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("glory", 0.0).forGetter(SkillData::glory),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("ranks", Map.of()).forGetter(SkillData::ranks),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("deeds", Map.of()).forGetter(SkillData::deeds),
            Codec.STRING.listOf().optionalFieldOf("slots", List.of()).forGetter(SkillData::slots)
    ).apply(i, SkillData::new));

    public int points() { return SkillRules.points(glory); }

    public int free() { return points() - SkillRules.spent(ranks); }

    public int rank(String id) { return ranks.getOrDefault(id, 0); }

    /** Ranks of a skill, bought or earned by deeds. */
    public int rank(Skill s) {
        return SkillRules.rank(s, ranks, deeds);
    }

    public boolean empty() { return ranks.isEmpty() && deeds.isEmpty(); }

    public String slot(int i) { return i >= 0 && i < slots.size() ? slots.get(i) : ""; }

    SkillData gain(double more) { return new SkillData(glory + more, ranks, deeds, slots); }

    SkillData withGlory(double g) { return new SkillData(g, ranks, deeds, slots); }

    SkillData learn(String id) {
        Map<String, Integer> r = new HashMap<>(ranks);
        r.merge(id, 1, Integer::sum);
        return new SkillData(glory, Map.copyOf(r), deeds, slots);
    }

    SkillData did(String deed, double times) {
        Map<String, Double> d = new HashMap<>(deeds);
        d.merge(deed, times, Double::sum);
        return new SkillData(glory, ranks, Map.copyOf(d), slots);
    }

    /** Puts an active skill on a key ({@code slot} below 0: takes it off); whatever was there moves to its old key. */
    SkillData bind(String id, int slot) {
        return new SkillData(glory, ranks, deeds, SkillRules.bind(slots, SLOTS, id, slot));
    }

    /** All bought ranks back; deeds are done and stay. */
    SkillData reset() { return new SkillData(glory, Map.of(), deeds, List.of()); }
}
