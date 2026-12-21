#!/usr/bin/env python3
"""Balances Epic Knights: Antique Legacy gear so that ancient armour and weapons are worth wearing (Finn 21.12.:
"not weaker than iron or diamond"). Reads the mod's default configs from pack/defaults/antiquelegacy/ and writes the
tuned ones to pack/config/antiquelegacy/ (shipped in the modpack, copied to run/config by gradle syncPackConfig).

Armour tiers (defence helmet/chest/legs/boots, toughness, knockback resistance, durability like):
  LIGHT   linen, tunics, caps, cloaks          2/4/3/1  t0    ~ iron durability x0.8
  MEDIUM  bronze helmets, mail, bronze greaves 2/6/5/2  t1    ~ iron
  HEAVY   iron helmets, segmentata, cuirasses  3/8/6/3  t2.5  ~ diamond
  ELITE   gilded/parade/officer pieces          3/8/6/3  t3.5  kb 0.1  ~ netherite
Weapons: +1.5 base damage (a gladius then hits like a netherite sword, faster), shields hold more.
"""
import json, os, re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "pack", "defaults", "antiquelegacy")
DST = os.path.join(ROOT, "pack", "config", "antiquelegacy")

TIERS = {
    "LIGHT":  {"def": (2, 4, 3, 1), "tough": 0.0, "kb": 0.0,  "dur": (132, 192, 180, 156)},
    "MEDIUM": {"def": (2, 6, 5, 2), "tough": 1.0, "kb": 0.0,  "dur": (165, 240, 225, 195)},
    "HEAVY":  {"def": (3, 8, 6, 3), "tough": 2.5, "kb": 0.05, "dur": (363, 528, 495, 429)},
    "ELITE":  {"def": (3, 8, 6, 3), "tough": 3.5, "kb": 0.1,  "dur": (407, 592, 555, 481)},
}
LIGHT = {"linothorax", "chiton", "subarmalis", "celticTunic", "celticPants", "redCelticPants", "greenCelticPants",
         "brownCelticPants", "blackCelticPants", "phrygianCap", "shortPhrygianCap", "furCloak", "laurelWreath",
         "goldenLaurelWreath", "fabricLeftHandManika", "fabricRightHandManika", "weatheredCorinthianHelmet",
         "cardiophylax"}
ELITE = {"gildedGallea", "romanParadeHelmet", "goldenRidgeHelmet", "officerSquamata", "hamataOptio", "bronzedGallea"}
HEAVY = {"ironRidgeHelmet", "ironIntercisa", "ironMelos", "ironNiederbieberHelmet", "ironPilos", "gallea",
         "heddernheimHelmet", "corinthianHelmet", "bronzeApuloCorinthianHelmet", "ironScythianScaleHelmet",
         "scythianAtticHelmet", "murmilloHelmet", "secutorHelmet", "provocatorHelmet", "segmentata", "musculata",
         "lateHamata", "ironSquamata", "bronzeMuscleCuirass", "tinnedMuscleCuirass", "ironRomanGreaves",
         "ironLeftHandManika", "ironRightHandManika", "leftGladiatorShoulderPad", "rightGladiatorShoulderPad",
         "ironThorax", "bronzeRidgeHelmet", "scythianScaleThorax", "kubanHelmet", "thracianHelmet"}
# everything else: MEDIUM (bronze helmets, mail, bronze greaves, scale thoraxes, sandals …)
SLOTS = ("helmet", "chestplate", "leggings", "boots")

WEAPON_BONUS = 1.5
# weapons that need more than the general bonus: the long pike of the phalanx hits hard, but slowly
WEAPON_EXTRA = {"sarissa": 2.8}
SHIELD = {"republicScutum": (700, 15.0), "imperialScutum": (720, 15.5), "tureos": (640, 14.0),
          "hoplon": (760, 16.0), "pelta": (520, 10.0)}


def load(path):
    text = open(path).read()
    text = re.sub(r"(?m)^\s*//.*$", "", text)
    return json.loads(text)


def tier(name):
    if name in ELITE: return "ELITE"
    if name in HEAVY: return "HEAVY"
    if name in LIGHT: return "LIGHT"
    return "MEDIUM"


def main():
    os.makedirs(DST, exist_ok=True)
    armor = load(os.path.join(SRC, "armor.json5"))
    for name, a in armor["armor"].items():
        t = TIERS[tier(name)]
        for i, slot in enumerate(SLOTS):
            if a[slot + "Defense"] or a[slot + "Durability"]:
                a[slot + "Defense"] = t["def"][i]
                a[slot + "Durability"] = t["dur"][i]
        a["toughness"] = t["tough"]
        a["knockbackResistance"] = t["kb"]
    json.dump(armor, open(os.path.join(DST, "armor.json5"), "w"), indent="\t")

    weapons = load(os.path.join(SRC, "weapons.json5"))
    for name, w in weapons["meleeWeapons"].items():
        if "Standard" in name: continue
        w["baseAttackDamage"] = round(w["baseAttackDamage"] + WEAPON_BONUS + WEAPON_EXTRA.get(name, 0), 2)
    json.dump(weapons, open(os.path.join(DST, "weapons.json5"), "w"), indent="\t")

    shields = load(os.path.join(SRC, "shields.json5"))
    for name, (dur, block) in SHIELD.items():
        if name in shields["shields"]:
            shields["shields"][name]["baseDurability"] = dur
            shields["shields"][name]["maxBlockDamage"] = block
    json.dump(shields, open(os.path.join(DST, "shields.json5"), "w"), indent="\t")
    counts = {}
    for name in armor["armor"]: counts[tier(name)] = counts.get(tier(name), 0) + 1
    print("armour tiers:", counts, "| weapons +", WEAPON_BONUS, "| shields", len(SHIELD))


if __name__ == "__main__":
    main()
