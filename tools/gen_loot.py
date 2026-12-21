#!/usr/bin/env python3
"""Spreads the ancient gear (Antique Legacy) through the world's loot (Finn 21.12.: weapons and armour should be found
in chests and be worth using). Writes:
  data/rebuildrome/loot_table/chests/gear_{light,medium,heavy,elite}.json  – one random piece of that quality
  data/rebuildrome/loot_modifiers/*.json + data/neoforge/loot_modifiers/global_loot_modifiers.json – adds those
  tables (with a chance) to vanilla structure chests and to our bandit camps.
Quality matches tools/balance_gear.py (light < iron < medium, heavy ≈ diamond, elite ≈ netherite)."""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "src", "main", "resources", "data")
A = "antiquelegacy:"

GEAR = {
    "light": ["linothorax", "celtic_tunic", "celtic_pants", "brown_celtic_pants", "red_celtic_pants", "green_celtic_pants",
              "celtic_tunic_boots", "sandals", "phrygian_cap", "short_phrygian_cap", "iron_antique_dagger", "iron_sica",
              "iron_antique_spear", "pelta", "weathered_corinthian_helmet", "chiton_decoration", "fur_cloak_decoration"],
    "medium": ["bronze_montefortino_helmet", "bronze_coolus", "attic_helmet", "chalcidian_helmet", "thracian_helmet",
               "beotian_helmet", "bronze_pilos", "celtic_montefortino_helmet", "agen_port_helmet", "hamata", "bronze_squamata",
               "scale_thorax", "scythian_scale_thorax", "bell_cuirass", "bronze_roman_greaves", "greek_greaves",
               "iron_gladius", "iron_republic_gladius", "iron_kopis", "iron_xiphos", "iron_celtic_sword", "iron_spatha",
               "iron_doru", "bronze_tureos", "bronze_republic_scutum", "bronze_hoplon", "roman_crest_decoration",
               "greek_crest_decoration", "antique_cloak_decoration", "hair_plume_decoration"],
    "heavy": ["gallea", "iron_ridge_helmet", "iron_intercisa", "iron_niederbieber_helmet", "corinthian_helmet",
              "heddernheim_helmet", "iron_scythian_scale_helmet", "segmentata", "musculata", "late_hamata", "iron_squamata",
              "bronze_muscle_cuirass", "tinned_muscle_cuirass", "iron_roman_greaves", "iron_triarii_spear", "iron_rhomphaia",
              "iron_sarissa", "iron_early_spatha", "bronze_imperial_scutum", "greek_high_crest_decoration",
              "roman_crest_alt_decoration", "subarmalis_decoration"],
    "elite": ["gilded_gallea", "roman_parade_helmet", "golden_ridge_helmet", "officer_squamata", "hamata_optio",
              "bronzed_gallea", "golden_laurel_wreath_decoration", "eagle_standard"],
}

# vanilla chest → [(quality, chance)]
INJECT = {
    "minecraft:chests/simple_dungeon": [("medium", 0.35), ("heavy", 0.10)],
    "minecraft:chests/abandoned_mineshaft": [("light", 0.35), ("medium", 0.12)],
    "minecraft:chests/village/village_weaponsmith": [("light", 0.5), ("medium", 0.3)],
    "minecraft:chests/village/village_armorer": [("light", 0.5), ("medium", 0.3)],
    "minecraft:chests/pillager_outpost": [("medium", 0.35), ("heavy", 0.12)],
    "minecraft:chests/ruined_portal": [("medium", 0.25), ("heavy", 0.05)],
    "minecraft:chests/shipwreck_treasure": [("medium", 0.3), ("heavy", 0.08)],
    "minecraft:chests/desert_pyramid": [("heavy", 0.25), ("elite", 0.04)],
    "minecraft:chests/jungle_temple": [("heavy", 0.25), ("elite", 0.04)],
    "minecraft:chests/stronghold_corridor": [("heavy", 0.18), ("elite", 0.03)],
    "minecraft:chests/woodland_mansion": [("heavy", 0.4), ("elite", 0.1)],
    "minecraft:chests/bastion_treasure": [("heavy", 0.5), ("elite", 0.25)],
    "minecraft:chests/end_city_treasure": [("elite", 0.3)],
    "minecraft:chests/ancient_city": [("heavy", 0.3), ("elite", 0.08)],
    "rebuildrome:chests/bandit_camp": [("light", 0.6), ("medium", 0.4), ("heavy", 0.12)],
}


def table(items):
    return {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": A + i, "functions": [
            {"function": "minecraft:set_damage", "damage": {"type": "minecraft:uniform", "min": 0.55, "max": 1.0}}]}
        for i in items]}]}


def main():
    out = os.path.join(DATA, "rebuildrome", "loot_table", "chests")
    os.makedirs(out, exist_ok=True)
    for q, items in GEAR.items():
        json.dump(table(items), open(os.path.join(out, f"gear_{q}.json"), "w"), indent=2)
    mods = os.path.join(DATA, "rebuildrome", "loot_modifiers")
    os.makedirs(mods, exist_ok=True)
    names = []
    for target, adds in INJECT.items():
        for q, chance in adds:
            name = f"{target.split(':')[1].replace('/', '_').replace('chests_', '')}_{q}"
            json.dump({"type": "neoforge:add_table",
                       "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": target},
                                      {"condition": "minecraft:random_chance", "chance": chance}],
                       "table": f"rebuildrome:chests/gear_{q}"},
                      open(os.path.join(mods, name + ".json"), "w"), indent=2)
            names.append("rebuildrome:" + name)
    glm = os.path.join(DATA, "neoforge", "loot_modifiers")
    os.makedirs(glm, exist_ok=True)
    json.dump({"replace": False, "entries": names}, open(os.path.join(glm, "global_loot_modifiers.json"), "w"), indent=2)
    print(len(GEAR), "gear tables,", len(names), "loot modifiers")


if __name__ == "__main__":
    main()
