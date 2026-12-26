package io.github.iixtapout.rebuildrome.retinue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;

import java.util.List;
import java.util.Map;

/**
 * One place in the player's retinue ({@code data/<ns>/rebuildrome/retinue/*.json}): a bodyguard, the own horse or the own elephant ({@code horse} = to ride on).
 *
 * @param cityTier  order of the city tier one of the player's towns must have reached
 * @param health    health at rank 1, {@code growth} more per further rank
 * @param dealt     share of extra damage he deals, {@code taken} share he takes less
 * @param recovery  minutes in camp until he is well again
 * @param mount     the horse he brings when his master rides
 * @param animal    kind of the own mount
 * @param freed     nobody can hire him: he was a gladiator in the player's own school (docs/systeme/gladiatorenschule.md)
 * @param gear      equipment by rank (gear specs, see GearSpec; {dye} and {hex} = the player's colour)
 * @param styles    other equipment for some of the men who may stand in this place, by {@link Legend}
 */
public record RetinueDefinition(String id, int order, boolean horse, String icon, List<String> names, int cityTier, CultureDefinition.Cost cost,
                                String entity, String type, String ability, int ammo, double health, double growth, double dealt, double taken,
                                double recovery, Map<String, Double> attributes, List<Gear> gear, Mount mount, List<Trait> traits, String animal, boolean freed, Map<String, List<Gear>> styles) {

    public record Gear(int level, List<String> loadout) {
        static final Codec<Gear> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("level", 1).forGetter(Gear::level),
                Codec.STRING.listOf().fieldOf("loadout").forGetter(Gear::loadout)).apply(i, Gear::new));
    }

    /** Coat (number of the horse variant: 0 white, 4 black …) and horse armour. */
    public record Mount(int coat, String armor) {
        static final Codec<Mount> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("coat", 0).forGetter(Mount::coat),
                Codec.STRING.optionalFieldOf("armor", "").forGetter(Mount::armor)).apply(i, Mount::new));
    }

    /** Something he can learn: {@code amount} per rank, shown as {@code unit} (percent, number, seconds, flag). */
    public record Trait(String id, String icon, int ranks, double amount, String unit, int level) {
        static final Codec<Trait> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Trait::id),
                Codec.STRING.fieldOf("icon").forGetter(Trait::icon),
                Codec.intRange(1, 5).optionalFieldOf("ranks", 1).forGetter(Trait::ranks),
                Codec.DOUBLE.fieldOf("amount").forGetter(Trait::amount),
                Codec.STRING.optionalFieldOf("unit", "number").forGetter(Trait::unit),
                Codec.INT.optionalFieldOf("level", 1).forGetter(Trait::level)).apply(i, Trait::new));
    }

    /** Fields that only guards have, grouped because a codec takes at most 16. */
    private record Man(String entity, String type, String ability, int ammo, double dealt, double taken, List<Gear> gear, Mount mount, boolean freed, Map<String, List<Gear>> styles) {
        static final Man NONE = new Man("", "", "", 0, 0, 0, List.of(), new Mount(0, ""), false, Map.of());
        static final Codec<Man> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("entity").forGetter(Man::entity),
                Codec.STRING.fieldOf("type").forGetter(Man::type),
                Codec.STRING.optionalFieldOf("ability", "").forGetter(Man::ability),
                Codec.INT.optionalFieldOf("ammo", 0).forGetter(Man::ammo),
                Codec.DOUBLE.optionalFieldOf("dealt", 0.0).forGetter(Man::dealt),
                Codec.DOUBLE.optionalFieldOf("taken", 0.0).forGetter(Man::taken),
                Gear.CODEC.listOf().fieldOf("gear").forGetter(Man::gear),
                Mount.CODEC.optionalFieldOf("mount", new Mount(0, "")).forGetter(Man::mount),
                Codec.BOOL.optionalFieldOf("freed", false).forGetter(Man::freed),
                Codec.unboundedMap(Codec.STRING, Gear.CODEC.listOf()).optionalFieldOf("styles", Map.of()).forGetter(Man::styles)).apply(i, Man::new));
    }

    static Codec<RetinueDefinition> codec(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("order", 0).forGetter(RetinueDefinition::order),
                Codec.BOOL.optionalFieldOf("horse", false).forGetter(RetinueDefinition::horse),
                Codec.STRING.fieldOf("icon").forGetter(RetinueDefinition::icon),
                Codec.STRING.listOf().fieldOf("names").forGetter(RetinueDefinition::names),
                Codec.INT.optionalFieldOf("city_tier", 0).forGetter(RetinueDefinition::cityTier),
                CultureDefinition.Cost.CODEC.optionalFieldOf("cost", CultureDefinition.Cost.FREE).forGetter(RetinueDefinition::cost),
                Man.CODEC.optionalFieldOf("guard", Man.NONE).forGetter(d -> new Man(d.entity, d.type, d.ability, d.ammo, d.dealt, d.taken, d.gear, d.mount, d.freed, d.styles)),
                Codec.DOUBLE.fieldOf("health").forGetter(RetinueDefinition::health),
                Codec.DOUBLE.optionalFieldOf("health_per_level", 0.0).forGetter(RetinueDefinition::growth),
                Codec.DOUBLE.fieldOf("recovery_minutes").forGetter(RetinueDefinition::recovery),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(RetinueDefinition::attributes),
                Trait.CODEC.listOf().fieldOf("traits").forGetter(RetinueDefinition::traits),
                Codec.STRING.optionalFieldOf("animal", "minecraft:horse").forGetter(RetinueDefinition::animal)
        ).apply(i, (order, horse, icon, names, tier, cost, man, health, growth, recovery, attributes, traits, animal) -> new RetinueDefinition(id, order, horse, icon, names, tier, cost,
                man.entity, man.type, man.ability, man.ammo, health, growth, man.dealt, man.taken, recovery, attributes, man.gear, man.mount, traits, animal, man.freed, man.styles)));
    }

    public Trait trait(String t) {
        for (Trait x : traits) if (x.id.equals(t)) return x;
        return null;
    }

    /** What he wears at this rank; {@code legend}: who he is, "" = as most in his place. */
    public List<String> gearAt(int level, String legend) {
        List<String> best = List.of();
        for (Gear g : styles.getOrDefault(legend, gear)) if (g.level <= level) best = g.loadout;
        return best;
    }

    /** Number of the equipment stage, to see whether a new rank brings new gear. */
    public int stage(int level) {
        return (int) gear.stream().filter(g -> g.level <= level).count();
    }
}
