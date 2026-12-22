package io.github.iixtapout.rebuildrome.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashMap;
import java.util.Map;

/** Glory and learnt ranks of a player (saved with him, kept through death). */
public record SkillData(double glory, Map<String, Integer> ranks) {
    public static final SkillData NONE = new SkillData(0, Map.of());
    public static final Codec<SkillData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("glory", 0.0).forGetter(SkillData::glory),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("ranks", Map.of()).forGetter(SkillData::ranks)
    ).apply(i, SkillData::new));

    public int points() { return SkillRules.points(glory); }

    public int free() { return points() - SkillRules.spent(ranks); }

    public int rank(String id) { return ranks.getOrDefault(id, 0); }

    SkillData gain(double more) { return new SkillData(glory + more, ranks); }

    SkillData learn(String id) {
        Map<String, Integer> r = new HashMap<>(ranks);
        r.merge(id, 1, Integer::sum);
        return new SkillData(glory, Map.copyOf(r));
    }

    SkillData reset() { return new SkillData(glory, Map.of()); }
}
