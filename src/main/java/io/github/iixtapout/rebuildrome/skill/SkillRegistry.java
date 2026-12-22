package io.github.iixtapout.rebuildrome.skill;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Loads the branches of the skill tree from data/<ns>/rebuildrome/skills/*.json (branch id = file name). */
public final class SkillRegistry extends SimpleJsonResourceReloadListener {
    public static final SkillRegistry INSTANCE = new SkillRegistry();

    private static Codec<Skill> skill(String branch) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Skill::id),
                Codec.INT.fieldOf("row").forGetter(Skill::row),
                Codec.INT.fieldOf("column").forGetter(Skill::column),
                Codec.STRING.optionalFieldOf("icon", "minecraft:book").forGetter(Skill::icon),
                Codec.intRange(1, 20).optionalFieldOf("ranks", 1).forGetter(Skill::ranks),
                Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(Skill::requires),
                Codec.STRING.fieldOf("effect").forGetter(Skill::effect),
                Codec.STRING.optionalFieldOf("attribute", "").forGetter(Skill::attribute),
                Codec.STRING.optionalFieldOf("operation", "add_value").forGetter(Skill::operation),
                Codec.DOUBLE.fieldOf("amount").forGetter(Skill::amount),
                Codec.STRING.optionalFieldOf("unit", "number").forGetter(Skill::unit),
                Codec.intRange(0, 3600).optionalFieldOf("cooldown", 0).forGetter(Skill::cooldown),
                Codec.STRING.optionalFieldOf("deed", "").forGetter(Skill::deed),
                Codec.intRange(1, 100000).optionalFieldOf("goal", 1).forGetter(Skill::goal)
        ).apply(i, (id, row, col, icon, ranks, req, eff, attr, op, am, unit, cd, deed, goal) ->
                new Skill(id, branch, row, col, icon, ranks, req, eff, attr, op, am, unit, cd, deed, goal)));
    }

    private static Codec<Skill.Branch> branch(String id) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("order", 0).forGetter(Skill.Branch::order),
                Codec.STRING.optionalFieldOf("icon", "minecraft:book").forGetter(Skill.Branch::icon),
                Codec.STRING.optionalFieldOf("color", "7A1712").forGetter(b -> Integer.toHexString(b.color())),
                Codec.STRING.optionalFieldOf("page", "tree").forGetter(Skill.Branch::page),
                Codec.BOOL.optionalFieldOf("way", false).forGetter(Skill.Branch::way),
                Codec.INT.optionalFieldOf("points", 0).forGetter(Skill.Branch::points),
                Codec.INT.listOf().optionalFieldOf("gates", List.of()).forGetter(Skill.Branch::gates),
                skill(id).listOf().fieldOf("skills").forGetter(Skill.Branch::skills)
        ).apply(i, (order, icon, color, page, way, points, gates, skills) ->
                new Skill.Branch(id, order, icon, Integer.parseInt(color, 16), page, way, points, gates, skills)));
    }

    private List<Skill.Branch> branches = List.of();
    private Map<String, Skill> skills = Map.of();
    private Map<String, Skill.Branch> byId = Map.of();

    private SkillRegistry() {
        super(new Gson(), "rebuildrome/skills");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Skill.Branch> loaded = new ArrayList<>();
        files.forEach((id, json) -> branch(id.getPath().substring(id.getPath().lastIndexOf('/') + 1)).parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid skill branch {}: {}", id, err)).ifPresent(loaded::add));
        loaded.sort(Comparator.comparingInt(Skill.Branch::order));
        Map<String, Skill> all = new LinkedHashMap<>();
        for (Skill.Branch b : loaded) for (Skill s : b.skills()) if (all.put(s.id(), s) != null) RebuildRome.LOGGER.error("Skill {} exists twice", s.id());
        for (Skill s : all.values()) for (String r : s.requires()) if (!all.containsKey(r)) RebuildRome.LOGGER.error("Skill {} needs unknown skill {}", s.id(), r);
        branches = List.copyOf(loaded);
        skills = Map.copyOf(all);
        Map<String, Skill.Branch> ids = new LinkedHashMap<>();
        for (Skill.Branch b : loaded) ids.put(b.id(), b);
        byId = Map.copyOf(ids);
        RebuildRome.LOGGER.info("Loaded {} skills in {} branches", all.size(), branches.size());
    }

    public List<Skill.Branch> branches() { return branches; }

    public Map<String, Skill> skills() { return skills; }

    public Skill.Branch byId(String id) { return byId.get(id); }
}
