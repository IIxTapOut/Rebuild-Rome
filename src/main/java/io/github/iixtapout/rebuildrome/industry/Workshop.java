package io.github.iixtapout.rebuildrome.industry;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The workshop of the storehouse: what the builders wait for and nobody in the city makes (stairs, slabs, roof tiles, barrels, lamps, tools …)
 * is made there from the goods in store and goes to the warehouse, or straight to the builder as long as there is none. So nobody has to
 * craft hundreds of small parts for a town. See docs/systeme/rohstoffe.md.
 */
public final class Workshop {
    private Workshop() {}

    private static final TagKey<Item> TRIFLES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "workshop_trifles"));
    private static final ResourceLocation TEXTURES = ResourceLocation.fromNamespaceAndPath("domum_ornamentum", "texture_data");

    /** Ways to make things that no crafting table knows: like for like, the wood and the stone the works deliver do for all others. */
    public static final class Equivalents extends net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener {
        public static final Equivalents INSTANCE = new Equivalents();
        private Map<String, List<WorkshopRules.Recipe>> all = Map.of();

        private Equivalents() { super(new com.google.gson.Gson(), "rebuildrome/workshop"); }

        @Override
        protected void apply(Map<ResourceLocation, com.google.gson.JsonElement> files, net.minecraft.server.packs.resources.ResourceManager manager, net.minecraft.util.profiling.ProfilerFiller profiler) {
            Map<String, List<WorkshopRules.Recipe>> m = new HashMap<>();
            files.forEach((file, json) -> {
                for (var e : json.getAsJsonObject().getAsJsonArray("recipes")) {
                    var r = e.getAsJsonObject();
                    List<List<String>> parts = new ArrayList<>();
                    r.getAsJsonArray("from").forEach(x -> parts.add(List.of(x.getAsString())));
                    m.computeIfAbsent(r.get("makes").getAsString(), k -> new ArrayList<>()).add(new WorkshopRules.Recipe(parts, r.has("count") ? r.get("count").getAsInt() : 1));
                }
            });
            all = m;
            synchronized (Workshop.class) { rules = null; }
        }
    }

    private static RecipeManager from;
    private static java.util.Collection<RecipeHolder<?>> read;
    private static WorkshopRules rules;

    /** What the storehouse can hold: products of the works and what the market sells for building. */
    private static Set<String> goods() {
        Set<String> out = new HashSet<>();
        Industry.Registry.INSTANCE.all().forEach(i -> out.addAll(i.products().keySet()));
        return out;
    }

    private static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }

    static synchronized WorkshopRules rules(ServerLevel level) {
        RecipeManager m = level.getRecipeManager();
        var all = m.getRecipes();
        if (rules != null && from == m && read == all) return rules;
        Map<String, List<WorkshopRules.Recipe>> by = new HashMap<>();
        for (RecipeHolder<?> h : all) {
            var r = h.value();
            boolean furnace = r.getType() == RecipeType.SMELTING;
            if (r.getType() != RecipeType.CRAFTING && r.getType() != RecipeType.STONECUTTING && !furnace || r.isSpecial()) continue;
            ItemStack made;
            try {
                made = r.getResultItem(level.registryAccess());
            } catch (RuntimeException e) { continue; }                                   // recipes of other mods that need a real grid
            if (made == null || made.isEmpty() || made.getComponentsPatch().size() > 0) continue;
            List<List<String>> parts = new ArrayList<>();
            for (Ingredient in : r.getIngredients()) if (!in.isEmpty()) parts.add(Arrays.stream(in.getItems()).map(s -> id(s.getItem())).distinct().toList());
            if (!parts.isEmpty()) by.computeIfAbsent(id(made.getItem()), k -> new ArrayList<>()).add(new WorkshopRules.Recipe(parts, made.getCount()));
        }
        Equivalents.INSTANCE.all.forEach((k, v) -> by.computeIfAbsent(k, x -> new ArrayList<>()).addAll(v));
        Set<String> goods = goods();
        rules = new WorkshopRules(goods::contains, x -> BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(x)).map(i -> i.builtInRegistryHolder().is(TRIFLES)).orElse(false), x -> by.getOrDefault(x, List.of()));
        from = m;
        read = all;
        return rules;
    }

    /** Goods for one piece of this, null if the workshop cannot make it. */
    public static Map<String, Double> cost(ServerLevel level, ItemStack s) {
        WorkshopRules r = rules(level);
        List<String> made = materials(level, s);
        if (made.isEmpty()) return r.cost(id(s.getItem()));
        // parts of Domum Ornamentum are cut from two or three materials: one block of each gives four pieces
        Map<String, Double> sum = new HashMap<>();
        for (String m : made) {
            Map<String, Double> c = r.cost(m);
            if (c == null) return null;
            c.forEach((g, n) -> sum.merge(g, n / 4, Double::sum));
        }
        return sum;
    }

    /** The blocks an ornament is made of, read from its data (its own classes are not needed for that). */
    private static List<String> materials(ServerLevel level, ItemStack s) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(TEXTURES);
        if (type == null || !s.has(type)) return List.of();
        return read(level, s, type);
    }

    private static <T> List<String> read(ServerLevel level, ItemStack s, DataComponentType<T> type) {
        List<String> out = new ArrayList<>();
        if (type.codec() != null) type.codec().encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), s.get(type)).result().ifPresent(t -> collect(t, out));
        return out;
    }

    private static void collect(Tag t, List<String> out) {
        if (t instanceof CompoundTag c) c.getAllKeys().forEach(k -> collect(c.get(k), out));
        else {
            ResourceLocation id = ResourceLocation.tryParse(t.getAsString());
            if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) out.add(id(BuiltInRegistries.BLOCK.get(id).asItem()));
        }
    }

    /** Makes up to {@code count} pieces from the store; returns how many. */
    public static int make(ServerLevel level, IndustryState.Store store, ItemStack thing, int count) { return make(level, store, thing, count, 1); }

    /** @param share of the goods that is needed: a master builder wastes less */
    private static int make(ServerLevel level, IndustryState.Store store, ItemStack thing, int count, double share) {
        Map<String, Double> full = cost(level, thing);
        if (full == null) return 0;
        Map<String, Double> cost = share == 1 ? full : new HashMap<>();
        if (share != 1) full.forEach((g, x) -> cost.put(g, x * share));
        int n = WorkshopRules.affordable(cost, store.goods, count);
        if (n > 0) cost.forEach((g, x) -> store.goods.merge(g, -x * n, Double::sum));
        return n;
    }

    /** Looks what the builders of a colony wait for, and makes it. Returns the pieces made. */
    public static int serve(ServerLevel level, ColonyAccess.ColonyInfo c) {
        if (IndustryService.count(level, c.id(), IndustryService.STOREHOUSE) == 0 || !level.hasChunkAt(c.center())) return 0;
        IndustryState st = IndustryState.get(level);
        IndustryState.Store store = st.of(c.id());
        double share = io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.goods(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(level, c.id(), io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.ARCHITECT));
        int made = Integrations.colonies().serveBuilders(level, c.id(), c.stats().level("warehouse") > 0, new ColonyAccess.Maker() {
            @Override public int make(ItemStack thing, int count) { return Workshop.make(level, store, thing, count, share); }

            @Override public boolean can(ItemStack thing) {
                Map<String, Double> cost = cost(level, thing);
                return cost != null && !cost.isEmpty() && WorkshopRules.affordable(cost, store.goods, 1) > 0;
            }
        });
        if (made > 0) {
            st.setDirty();
            RebuildRome.LOGGER.debug("[Workshop] {} pieces for the builders of colony {}", made, c.id());
        }
        return made;
    }
}
