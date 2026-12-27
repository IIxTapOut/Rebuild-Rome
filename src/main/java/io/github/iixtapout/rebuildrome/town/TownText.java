package io.github.iixtapout.rebuildrome.town;

import io.github.iixtapout.rebuildrome.industry.Industry;
import io.github.iixtapout.rebuildrome.industry.IndustryRules;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentRules;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** What a building is good for, in words. */
public final class TownText {
    private TownText() {}

    private static Component item(String id) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(i -> i.getDescription()).orElse(Component.literal(id)); }

    /** @param level 1 for buildings without levels; {@code tier} of the town, for what the works bring */
    public static List<Component> does(String path, boolean leveled, int level, int tier) {
        List<Component> out = new ArrayList<>();
        TownBuilding b = TownBuilding.Registry.INSTANCE.of(path);
        if (level <= 0) return out;
        if (!b.role().isEmpty()) {
            String key = "rebuildrome.town.role." + b.role();
            if (!b.role().equals("yard")) out.add(Component.translatable(key, level));
        }
        num(out, "homes", TownBuilding.at(b.homes(), level));
        num(out, "mood", TownBuilding.at(b.mood(), level));
        num(out, "crews", TownBuilding.at(b.crews(), level));
        if (b.yard()) out.add(Component.translatable("rebuildrome.town.does.speed", (int) Math.round((TownRules.speed(level) - 1) * 100)));
        num(out, "tax", TownBuilding.at(b.tax(), level));
        b.goods().forEach((id, by) -> { if (TownBuilding.at(by, level) > 0) out.add(Component.translatable("rebuildrome.town.does.goods", TownBuilding.at(by, level), item(id))); });
        b.saves().forEach((s, by) -> { if (TownBuilding.at(by, level) > 0) out.add(Component.translatable("rebuildrome.town.does.saves", TownBuilding.at(by, level), Component.translatable("rebuildrome.town.stuff." + s))); });
        if (path.equals(IndustryService.STOREHOUSE)) out.add(Component.translatable("rebuildrome.town.does.store", IndustryRules.capacity(1)));
        for (Industry i : Industry.Registry.INSTANCE.all()) if (i.blueprint().equals(path)) {
            var goods = Component.empty();
            int n = 0;
            for (var e : i.products().entrySet()) {
                if (n++ == 3) break;
                if (n > 1) goods.append(", ");
                goods.append(IndustryRules.perDay(e.getValue(), 1, tier, io.github.iixtapout.rebuildrome.core.RRConfig.INDUSTRY_FACTOR.get()) >= 1
                        ? (int) IndustryRules.perDay(e.getValue(), 1, tier, io.github.iixtapout.rebuildrome.core.RRConfig.INDUSTRY_FACTOR.get()) + " " : "").append(item(e.getKey()));
            }
            out.add(Component.translatable("rebuildrome.town.does.works", goods));
        }
        MonumentRules.definitionFor(leveled ? path + level : path, MonumentRegistry.INSTANCE.all()).ifPresent(d -> { if (!d.bonuses().isEmpty()) out.add(MonumentService.describe(new java.util.EnumMap<>(d.bonuses()))); });
        return out;
    }

    private static void num(List<Component> out, String what, int n) { if (n != 0) out.add(Component.translatable("rebuildrome.town.does." + what, n)); }
}
