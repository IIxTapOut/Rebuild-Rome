"""Builds docs/systeme/einheiten.md from the measurements.

    ./gradlew runGameTestServer -PplayerBalance=sheet   → log with [Sheet] lines
    ./gradlew runGameTestServer -PplayerBalance         → log with [Duel] lines (one or more runs)
    python3 tools/measure/unit_table.py sheet.log duel1.log [duel2.log …]
"""
import json, os, re, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
LANG = json.load(open(os.path.join(ROOT, "src/main/resources/assets/rebuildrome/lang/de_de.json"), encoding="utf-8"))
PEOPLES = [("roman", "Römer"), ("greek", "Griechen"), ("gallic", "Gallier"), ("germanic", "Germanen"), ("thracian", "Thraker und Daker"),
           ("illyrian", "Illyrer"), ("scythian", "Skythen"),
           ("carthaginian", "Karthager"), ("egyptian", "Ägypter")]
KITS = ["iron", "iron+shield", "diamond", "legionary", "diamond IV/V"]
ABILITY = {"rage": "Kampfrausch: unter 35 % Leben stärker (Elite: unter 50 %, auch schneller)", "javelin": "{ammo} Wurfspeere", "pilum": "{ammo} Pilum",
           "shieldwall": "Schild: −25 % Nahkampfschaden von vorn", "sunder": "umgeht Schilde (+15 % gegen Schildträger)",
           "rally": "Die 7 nächsten Angeschlagenen (unter 60 % Leben) in 12 Blöcken: −20 % Schaden", "eagle": "Die 14 nächsten Soldaten in 16 Blöcken: +3 Schaden; fällt er, verlieren sie den Mut",
           "charge": "Sturmritt alle 12 s", "": ""}


def lines(path, mark):
    return [l.split(mark, 1)[1].strip() for l in open(path, encoding="utf-8", errors="replace") if mark in l]


def main(sheet, duels):
    units, won, fights, threat = {}, {}, {}, {}
    for l in lines(sheet, "[Sheet] "):
        n, role, tier, hp, arm, tough, dmg, speed, _, elite, ability, ammo = l.split(";")
        num = lambda s: float(re.search(r"[\d.]+", s)[0])
        units[n] = dict(role=role, tier=int(num(tier)), hp=re.search(r"health (\d+) \((\d+)-(\d+)\)", hp).groups(), arm=num(arm), tough=num(tough), dmg=num(dmg),
                        speed=num(speed), elite=elite.endswith("true"), ability=ability.replace("ability", "").strip(), ammo=int(num(ammo)))
    for f in duels:
        for l in lines(f, "[Duel] "):
            m = re.match(r"([a-z]+/[a-z_]+) \|", l)
            if not m:
                continue
            for q in l.split("|")[1:]:
                kit, w, rest = re.match(r"\s*(.*?) (\d)/3 (.*)", q).groups()
                w = int(w)
                heart, foe = re.search(r"♥(\d+)", rest), re.search(r"foe (\d+)", rest)
                won[m[1], kit] = won.get((m[1], kit), 0) + w
                fights[m[1], kit] = fights.get((m[1], kit), 0) + 3
                # a won duel counts up to 0.5 for the blood it cost, a lost one 0.5 to 1 for what is left of the enemy
                t = w * (1 - min(20, int(heart[1]) if heart else 0) / 20) * 0.5 + (3 - w) * (0.5 + 0.5 * (int(foe[1]) / 100 if foe else 0.3))
                threat[m[1], kit] = threat.get((m[1], kit), 0) + t
    out = ["# Einheiten: Werte und Stärke", "",
           "Erzeugt mit `tools/measure/unit_table.py` aus Messungen im Spiel, nicht von Hand ändern. Leben und Schaden würfelt Villager",
           "Recruits bei jedem Mann neu, deshalb Mittelwerte aus 24 Mann (in Klammern der schwächste und der stärkste). Ein Spieler hat 20 Leben,",
           "Diamantrüstung 20 Rüstung und 8 Härte, ein Diamantschwert 7 Schaden.", "",
           f"**Stärke** (0–10) kommt aus {max(fights.values())} Zweikämpfen je Ausrüstung gegen einen einfachen Testspieler in Eisen, Eisen mit Schild, Diamant, römischer",
           "Rüstung und verzaubertem Diamant: 0 = er verliert keinen Tropfen Blut, 10 = er richtet nichts aus. Sie gilt für den Nahkampf Mann gegen Mann.",
           "Bogenschützen stehen deshalb bei 0, sind aber im Trupp hinter Schilden gefährlich.", ""]
    rank = {}
    for n in units:
        rank[n] = sum(threat[n, k] / fights[n, k] for k in KITS) / len(KITS) * 10
    for key, title in PEOPLES:
        out += [f"## {title}", "", "| Einheit | Rolle | ab Stufe | Leben | Rüstung / Härte | Schaden | Besonderheit | Spieler gewinnt in Eisen / Diamant / Diamant IV–V | Stärke |",
                "|---|---|---|---|---|---|---|---|---|"]
        for n, u in units.items():
            if not n.startswith(key + "/"):
                continue
            bow = u["role"] in ("archer", "horse_archer")
            w = " / ".join(f"{won[n, k]} von {fights[n, k]}" for k in ("iron", "diamond", "diamond IV/V"))
            extra = ABILITY[u["ability"]].format(ammo=u["ammo"])
            if u["role"] == "horse_archer":
                extra = "16 Pfeile, danach 20 s mit dem Schwert"
            out.append(f"| {LANG['rebuildrome.unit.' + n.split('/')[1]]} | {LANG['rebuildrome.role.' + u['role']]} | {u['tier']} | {u['hp'][0]} ({u['hp'][1]}–{u['hp'][2]}) | "
                       f"{u['arm']:.0f} / {u['tough']:.0f} | {'Pfeile' if bow else round(u['dmg'])} | {extra} | {w} | **{rank[n]:.1f}** |".replace(".", ",").replace(",blueprint", ".blueprint"))
        out.append("")
    out += ["## Wer gegen wen", "", "- Speere und Piken: +25 % gegen alles, was reitet.", "- Reiter: +25 % gegen Bogenschützen, +20 % gegen Plänkler, −15 % gegen Piken.",
            "- Fußvolk mit Schwert: +20 % gegen Piken, +10 % gegen Plänkler.", "- Bogenschützen: +20 % gegen Piken, −15 % gegen schwere Infanterie.",
            "- Plänkler: +20 % gegen Bogenschützen. Schwere Infanterie: +10 % gegen leichte.", "- Grenzen: höchstens +25 %, mindestens −15 % (`CounterRules`).", "",
            "Formationen stehen in `taktiken.md`, Völker gegeneinander und Gruppen gegen den Spieler in `balance.md`.", ""]
    path = os.path.join(ROOT, "docs/systeme/einheiten.md")
    open(path, "w", encoding="utf-8").write("\n".join(out))
    for n in sorted(rank, key=rank.get, reverse=True):
        u = units[n]
        print(f"{rank[n]:.1f} {n} hp {u['hp'][0]} arm {u['arm']:.0f}/{u['tough']:.0f} dmg {u['dmg']:.0f} tier {u['tier']}", [won[n, k] for k in ("iron", "iron+shield", "diamond", "legionary", "diamond IV/V")])


main(sys.argv[1], sys.argv[2:])
